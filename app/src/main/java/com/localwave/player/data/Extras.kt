package com.localwave.player.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.localwave.player.util.approxLoudnessGainDb
import com.localwave.player.util.parseReplayGainDb
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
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
 * Tag editor writer (1.9.0). MP3 ID3v2 title/artist/album/cover
 * are rewritten in place, preserving other frames. Other formats
 * are reported unsupported for file writing (the UI still updates
 * MediaStore display fields where Android allows); no silent
 * partial writes.
 */
object TagEditor {
    fun isMp3(song: Song): Boolean =
        song.mimeType?.contains("mpeg") == true ||
            song.path?.lowercase()?.endsWith(".mp3") == true

    fun writeMp3Tags(
        context: Context, song: Song,
        title: String, artist: String, album: String,
        cover: ByteArray?
    ) {
        val descriptor = context.contentResolver
            .openFileDescriptor(song.uri, "rw")
            ?: error("Could not open the file for writing")
        descriptor.use { pfd ->
            val channel = java.io.FileInputStream(pfd.fileDescriptor).channel
            val size = channel.size()
            require(size in 1..200_000_000L) { "File is too large to edit safely" }
            val original = ByteArray(size.toInt())
            val buffer = ByteBuffer.wrap(original)
            var readTotal = 0
            while (buffer.hasRemaining()) {
                val read = channel.read(buffer, readTotal.toLong())
                if (read < 0) break
                readTotal += read
            }
            val updated = rewriteId3(
                original.copyOf(readTotal), title, artist, album, cover
            )
            val outChannel = java.io.FileOutputStream(
                pfd.fileDescriptor
            ).channel
            outChannel.truncate(0)
            val outBuffer = ByteBuffer.wrap(updated)
            var written = 0L
            while (outBuffer.hasRemaining()) {
                written += outChannel.write(outBuffer, written)
            }
            outChannel.force(true)
        }
    }

    internal fun rewriteId3(
        file: ByteArray, title: String, artist: String,
        album: String, cover: ByteArray?
    ): ByteArray {
        var audioStart = 0
        val kept = mutableListOf<Pair<String, ByteArray>>()
        if (file.size >= 10 && file[0] == 'I'.code.toByte() &&
            file[1] == 'D'.code.toByte() && file[2] == '3'.code.toByte()
        ) {
            val major = file[3].toInt() and 0xFF
            val tagSize = synchsafe(file, 6)
            audioStart = (10 + tagSize).coerceAtMost(file.size)
            var pos = 10
            while (pos + 10 <= audioStart) {
                val id = String(file, pos, 4, Charsets.ISO_8859_1)
                if (!id.all { it.isLetterOrDigit() }) break
                val frameSize = if (major >= 4) synchsafe(file, pos + 4)
                else int32(file, pos + 4)
                if (frameSize < 0 || pos + 10 + frameSize > audioStart) break
                if (id !in setOf("TIT2", "TPE1", "TALB", "APIC")) {
                    kept += id to file.copyOfRange(
                        pos + 10, pos + 10 + frameSize
                    )
                }
                pos += 10 + frameSize
            }
        }
        fun textFrame(id: String, value: String): Pair<String, ByteArray> =
            id to (byteArrayOf(3) + value.toByteArray(Charsets.UTF_8))
        val frames = mutableListOf<Pair<String, ByteArray>>()
        if (title.isNotBlank()) frames += textFrame("TIT2", title.trim())
        if (artist.isNotBlank()) frames += textFrame("TPE1", artist.trim())
        if (album.isNotBlank()) frames += textFrame("TALB", album.trim())
        if (cover != null && cover.isNotEmpty()) {
            val mime = if (cover.size >= 8 &&
                cover[0] == 0x89.toByte()
            ) "image/png" else "image/jpeg"
            val payload = ByteArrayOutputStream().apply {
                write(3)
                write(mime.toByteArray(Charsets.ISO_8859_1)); write(0)
                write(3) // front cover
                write(0) // empty description
                write(cover)
            }.toByteArray()
            frames += "APIC" to payload
        }
        frames += kept
        val body = ByteArrayOutputStream()
        for ((id, payload) in frames) {
            body.write(id.toByteArray(Charsets.ISO_8859_1))
            body.write(synchsafeBytes(payload.size))
            body.write(byteArrayOf(0, 0))
            body.write(payload)
        }
        val bodyBytes = body.toByteArray()
        val header = ByteArrayOutputStream().apply {
            write("ID3".toByteArray(Charsets.ISO_8859_1))
            write(byteArrayOf(4, 0, 0))
            write(synchsafeBytes(bodyBytes.size))
        }.toByteArray()
        return header + bodyBytes + file.copyOfRange(audioStart, file.size)
    }

    private fun synchsafe(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0x7F) shl 21) or
            ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
            ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
            (bytes[offset + 3].toInt() and 0x7F)

    private fun int32(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) shl 24) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
            (bytes[offset + 3].toInt() and 0xFF)

    private fun synchsafeBytes(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7F).toByte(),
        ((value shr 14) and 0x7F).toByte(),
        ((value shr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )
}
