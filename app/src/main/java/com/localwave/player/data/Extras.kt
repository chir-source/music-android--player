package com.localwave.player.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.localwave.player.util.approxLoudnessGainDb
import com.localwave.player.util.parseReplayGainDb
import com.localwave.player.util.rewriteId3
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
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
 * Tag editor writer. MP3 ID3v2 title/artist/album/cover are
 * rewritten in place by the pure, abort-on-anything-unsafe
 * [rewriteId3]; other formats are reported unsupported for file
 * writing (the UI still updates MediaStore display fields where
 * Android allows). No silent partial writes: the new bytes are
 * built and verified in memory before the file is truncated, and
 * any failure during the write attempts to restore the original
 * bytes before the error is reported.
 */
object TagEditor {
    private val MP3_MIME_TYPES = setOf(
        "audio/mpeg", "audio/mp3", "audio/x-mp3"
    )

    fun isMp3(song: Song): Boolean =
        song.mimeType?.trim()?.lowercase(Locale.ROOT)
            ?.let { it in MP3_MIME_TYPES } == true ||
            song.path?.lowercase(Locale.ROOT)?.endsWith(".mp3") == true

    fun writeMp3Tags(
        context: Context, song: Song,
        title: String, artist: String, album: String,
        cover: ByteArray?
    ) {
        val descriptor = context.contentResolver
            .openFileDescriptor(song.uri, "rw")
            ?: error("Could not open the file for writing")
        descriptor.use { pfd ->
            val readChannel = java.io.FileInputStream(
                pfd.fileDescriptor
            ).channel
            val writeChannel = java.io.FileOutputStream(
                pfd.fileDescriptor
            ).channel
            val size = readChannel.size()
            if (size <= 0L) {
                throw IllegalArgumentException(
                    "This file is empty; nothing was changed"
                )
            }
            if (size > 200_000_000L) {
                throw IllegalArgumentException(
                    "File is too large to edit safely; nothing was changed"
                )
            }
            // Read the whole file exactly; a short read aborts
            // before anything is written. The array is used as-is
            // (no copy) as both the rewrite input and the restore
            // image if the write later fails.
            val original = ByteArray(size.toInt())
            val readBuffer = ByteBuffer.wrap(original)
            var readTotal = 0L
            while (readBuffer.hasRemaining()) {
                val read = readChannel.read(readBuffer, readTotal)
                if (read < 0) break
                if (read == 0) {
                    throw IOException(
                        "Could not read the whole file; " +
                            "nothing was changed"
                    )
                }
                readTotal += read
            }
            if (readTotal != size) {
                throw IOException(
                    "Could not read the whole file; nothing was changed"
                )
            }

            // Build and verify the replacement entirely in memory.
            // rewriteId3 throws on any unsafe input, and rewriting
            // its own output with the same values must reproduce it
            // byte-for-byte; either failure leaves the file untouched.
            val updated = rewriteId3(original, title, artist, album, cover)
            val reverified = rewriteId3(updated, title, artist, album, cover)
            if (!reverified.contentEquals(updated)) {
                throw IllegalStateException(
                    "The new tags did not verify; nothing was changed"
                )
            }

            try {
                writeAll(writeChannel, updated)
                verifyChannel(readChannel, updated)
            } catch (failure: Exception) {
                // The file may now be truncated or half-written:
                // put the original bytes back before reporting.
                val restoreFailure = runCatching {
                    writeAll(writeChannel, original)
                    verifyChannel(readChannel, original)
                }.exceptionOrNull()
                if (restoreFailure == null) throw failure
                throw IllegalStateException(
                    (failure.message ?: "Saving tags failed") +
                        " The original file could not be restored " +
                        "and may be damaged.",
                    failure
                ).apply { addSuppressed(restoreFailure) }
            }
        }
    }

    /** Truncate, write every byte (zero progress is a failure), fsync. */
    private fun writeAll(channel: FileChannel, bytes: ByteArray) {
        channel.truncate(0)
        val buffer = ByteBuffer.wrap(bytes)
        var written = 0L
        while (buffer.hasRemaining()) {
            val count = channel.write(buffer, written)
            if (count <= 0) {
                throw IOException("Writing the file made no progress")
            }
            written += count
        }
        channel.force(true)
    }

    /**
     * Re-read the file in chunks and compare it byte-for-byte with
     * [expected], so a short or corrupted write is caught while the
     * original bytes are still in memory for restore.
     */
    private fun verifyChannel(channel: FileChannel, expected: ByteArray) {
        if (channel.size() != expected.size.toLong()) {
            throw IOException(
                "The written file has the wrong size; " +
                    "the original will be restored"
            )
        }
        val chunk = ByteArray(64 * 1024)
        var offset = 0
        while (offset < expected.size) {
            val wanted = minOf(chunk.size, expected.size - offset)
            val buffer = ByteBuffer.wrap(chunk, 0, wanted)
            var got = 0
            while (got < wanted) {
                val count = channel.read(buffer, (offset + got).toLong())
                if (count <= 0) {
                    throw IOException(
                        "The written file could not be read back; " +
                            "the original will be restored"
                    )
                }
                got += count
            }
            for (i in 0 until wanted) {
                if (chunk[i] != expected[offset + i]) {
                    throw IOException(
                        "The written file did not match the new tags; " +
                            "the original will be restored"
                    )
                }
            }
            offset += wanted
        }
    }
}
