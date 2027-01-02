package com.localwave.player.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.localwave.player.util.approxLoudnessGainDb
import com.localwave.player.util.parseReplayGainDb
import com.localwave.player.util.ChannelTarget
import com.localwave.player.util.RECOVERY_BACKING_UP
import com.localwave.player.util.RECOVERY_INSTALLED
import com.localwave.player.util.RECOVERY_PREPARED
import com.localwave.player.util.fileSha256Hex
import com.localwave.player.util.installFile
import com.localwave.player.util.readRecoveryManifest
import com.localwave.player.util.safeRewriteMp3
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * ReplayGain / approximate loudness (1.9.0).
 * Reads ReplayGain track gain from tags when present (ID3 TXXX,
 * Vorbis comments in FLAC/OGG, MP4 freeform text found by a bounded
 * scan). Otherwise decodes up to ~20 seconds and estimates RMS
 * loudness — an approximation, not true LUFS, and labelled so.
 */
object Loudness {
    fun gainDb(context: Context, song: Song): Float? {
        replayGain(context, song.uri)?.let { return it }
        return approxGain(context, song.uri)
    }

    private fun replayGain(context: Context, uri: Uri): Float? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val cap = 4 * 1024 * 1024
                val out = ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (out.size() < cap) {
                    val read = input.read(
                        buffer, 0, minOf(buffer.size, cap - out.size())
                    )
                    if (read < 0) break
                    out.write(buffer, 0, read)
                }
                val bytes = out.toByteArray()
                // Tags are text in several encodings; scan both.
                parseReplayGainDb(String(bytes, Charsets.ISO_8859_1))
                    ?: parseReplayGainDb(
                        String(bytes, Charsets.UTF_16LE)
                    )
            }
        }.getOrNull()
    }

    private fun approxGain(context: Context, uri: Uri): Float? {
        var extractor: MediaExtractor? = null
        var codec: MediaCodec? = null
        return try {
            extractor = MediaExtractor()
            extractor.setDataSource(context, uri, null)
            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if (f.getString(MediaFormat.KEY_MIME)
                        ?.startsWith("audio/") == true
                ) { track = i; format = f; break }
            }
            if (track < 0 || format == null) return null
            extractor.selectTrack(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()
            val info = MediaCodec.BufferInfo()
            var sumSquares = 0.0
            var samples = 0L
            var peak = 0.0
            var inputDone = false
            var outputDone = false
            val deadline = System.currentTimeMillis() + 15_000
            while (!outputDone && System.currentTimeMillis() < deadline &&
                samples < 48_000L * 20
            ) {
                if (!inputDone) {
                    val inIndex = codec.dequeueInputBuffer(10_000)
                    if (inIndex >= 0) {
                        val buffer = codec.getInputBuffer(inIndex)
                        val size = if (buffer == null) -1 else
                            extractor.readSampleData(buffer, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(
                                inIndex, 0, 0, 0,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(
                                inIndex, 0, size,
                                extractor.sampleTime.coerceAtLeast(0), 0
                            )
                            extractor.advance()
                        }
                    }
                }
                val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                if (outIndex >= 0) {
                    val buffer = codec.getOutputBuffer(outIndex)
                    if (buffer != null && info.size > 0) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        val shorts = buffer.order(ByteOrder.LITTLE_ENDIAN)
                            .asShortBuffer()
                        while (shorts.hasRemaining() &&
                            samples < 48_000L * 20
                        ) {
                            val value = shorts.get().toDouble() / 32768.0
                            sumSquares += value * value
                            samples++
                            val abs = kotlin.math.abs(value)
                            if (abs > peak) peak = abs
                        }
                    }
                    codec.releaseOutputBuffer(outIndex, false)
                    if (info.flags and
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    ) outputDone = true
                }
            }
            if (samples < 48_000) return null
            val rms = sqrt(sumSquares / samples)
            if (rms <= 0.0) return null
            val rmsDb = (20 * log10(rms)).toFloat()
            val peakDb = if (peak > 0) (20 * log10(peak)).toFloat() else -90f
            approxLoudnessGainDb(rmsDb, peakDb)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor?.release() }
        }
    }
}

/**
 * Tag editor writer for MP3; streaming and recovery are in
 * [safeRewriteMp3] (2.0.32). Saving needs free space for about two
 * copies of the song (staged new file + verified backup). If the
 * app is killed mid-save, [recoverPending] on the next launch
 * restores the original from the backup and says so.
 */
object TagEditor {
    private val MP3_MIME_TYPES = setOf(
        "audio/mpeg", "audio/mp3", "audio/x-mp3"
    )

    // One tag write / recovery at a time, so launch recovery can
    // never race an edit the user just started.
    private val lock = Any()

    fun isMp3(song: Song): Boolean =
        song.mimeType?.trim()?.lowercase(Locale.ROOT)
            ?.let { it in MP3_MIME_TYPES } == true ||
            song.path?.lowercase(Locale.ROOT)?.endsWith(".mp3") == true

    private fun recoveryDirs(context: Context): List<java.io.File> =
        listOfNotNull(
            context.getExternalFilesDir("tag-recovery"),
            java.io.File(context.filesDir, "tag-recovery")
        ).distinctBy { runCatching { it.canonicalPath }.getOrDefault(it.path) }

    fun writeMp3Tags(
        context: Context, song: Song,
        title: String, artist: String, album: String,
        cover: ByteArray?
    ) {
        synchronized(lock) {
            val descriptor = context.contentResolver
                .openFileDescriptor(song.uri, "rw")
                ?: error("Could not open the file for writing")
            descriptor.use { pfd ->
                val recovery = recoveryDirs(context).first()
                    .apply { mkdirs() }
                val input = java.io.FileInputStream(pfd.fileDescriptor).channel
                val output = java.io.FileOutputStream(pfd.fileDescriptor).channel
                safeRewriteMp3(
                    ChannelTarget(input, output), context.cacheDir, recovery,
                    title, artist, album, cover,
                    recoveryUri = song.uri.toString()
                )
            }
        }
    }

    /**
     * Finishes any tag save interrupted by the app being killed.
     * Returns plain messages for the user; empty when there was
     * nothing to recover. A backup that cannot be restored is
     * kept, never deleted, and its location is reported.
     */
    fun recoverPending(context: Context): List<String> = synchronized(lock) {
        // Staged files from a killed save are safe to drop: the
        // original was never replaced from cache alone.
        context.cacheDir.listFiles()
            ?.filter { it.name.startsWith("tag-") && it.name.endsWith(".mp3") }
            ?.forEach { it.delete() }
        val messages = mutableListOf<String>()
        for (dir in recoveryDirs(context)) {
            val manifests = dir.listFiles()
                ?.filter { it.name.endsWith(".mp3.manifest") } ?: continue
            for (manifestFile in manifests) {
                val manifest = readRecoveryManifest(manifestFile)
                if (manifest == null) {
                    messages += "A tag-edit backup could not be read and was kept in ${dir.absolutePath}"
                    continue
                }
                val backup = java.io.File(dir, manifest.backupName)
                when (manifest.phase) {
                    // Original untouched / new file already verified:
                    // only cleanup remains.
                    RECOVERY_BACKING_UP, RECOVERY_INSTALLED -> {
                        backup.delete()
                        manifestFile.delete()
                    }
                    RECOVERY_PREPARED -> {
                        val restored = runCatching {
                            check(backup.isFile && backup.length() == manifest.size) {
                                "backup missing"
                            }
                            check(fileSha256Hex(backup) == manifest.sha256) {
                                "backup damaged"
                            }
                            val uri = Uri.parse(manifest.uri)
                            val descriptor = context.contentResolver
                                .openFileDescriptor(uri, "rw")
                                ?: error("could not open")
                            descriptor.use { pfd ->
                                val input = java.io.FileInputStream(
                                    pfd.fileDescriptor
                                ).channel
                                val output = java.io.FileOutputStream(
                                    pfd.fileDescriptor
                                ).channel
                                installFile(backup, ChannelTarget(input, output))
                            }
                        }.isSuccess
                        if (restored) {
                            backup.delete()
                            manifestFile.delete()
                            messages += "An interrupted tag edit was undone and the original song restored."
                        } else {
                            messages += "An interrupted tag edit could not be restored. " +
                                "A copy of the original song is kept at ${backup.absolutePath}"
                        }
                    }
                }
            }
            // Backups with no manifest (should not happen) are kept
            // and reported, never silently deleted or left hidden.
            val known = manifests.mapNotNull {
                readRecoveryManifest(it)?.backupName
            }.toSet()
            dir.listFiles()
                ?.filter {
                    it.name.startsWith("original-") &&
                        it.name.endsWith(".mp3") && it.name !in known
                }
                ?.forEach {
                    messages += "A tag-edit backup copy is kept at ${it.absolutePath}"
                }
        }
        messages
    }
}
