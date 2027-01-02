package com.localwave.player.util

/**
 * Pure ID3v2 rewrite for the MP3 tag editor.
 *
 * Safety contract: this function never guesses. Anything it does not
 * fully understand — an unsupported tag version, extended header,
 * unsynchronisation or footer, a malformed frame, a frame using
 * compression/encryption/grouping, audio that does not start with an
 * MPEG sync — throws [IllegalArgumentException] with a plain message
 * BEFORE the caller has written anything, so the file on disk stays
 * exactly as it was. Frames that are kept (everything except the
 * replaced title/artist/album and, when a new cover is supplied,
 * parseable front-cover pictures) are preserved byte-for-byte in
 * payload, with their status flags preserved (translated from the
 * v2.3 flag layout to v2.4 when the tag is upgraded). The audio
 * payload after the tag is copied byte-for-byte.
 *
 * Output is always ID3v2.4 with synchsafe frame sizes, no padding,
 * and is idempotent: rewriting the output with the same values
 * returns identical bytes (the caller uses this to verify before
 * truncating the real file).
 */

private const val MAX_COVER_BYTES = 2_000_000
private const val MAX_SYNCHSAFE = 0x0FFF_FFFF

private val PNG_SIGNATURE = byteArrayOf(
    0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
)

private class OutFrame(
    val id: String,
    val flagByte1: Byte,
    val flagByte2: Byte,
    val payload: ByteArray
)

private fun unsafe(message: String): Nothing =
    throw IllegalArgumentException(message)

class Id3Plan(val tag: ByteArray, val audioStart: Int)

fun rewriteId3(
    file: ByteArray, title: String, artist: String, album: String, cover: ByteArray?
): ByteArray {
    val plan = planId3(file, file.size.toLong(), title, artist, album, cover)
    val out = plan.tag.copyOf(plan.tag.size + file.size - plan.audioStart)
    file.copyInto(out, plan.tag.size, plan.audioStart)
    return out
}

/** Builds the new tag from [file], which need only hold the old tag and first frames. */
fun planId3(
    file: ByteArray,
    fileSize: Long,
    title: String,
    artist: String,
    album: String,
    cover: ByteArray?
): Id3Plan {
    // Validate the cover first: only PNG or JPEG may be embedded.
    // Anything else (WebP, GIF, a truncated/empty pick) aborts the
    // whole edit instead of being stored under a wrong MIME type.
    val coverMime: String? = when {
        cover == null -> null
        cover.size > MAX_COVER_BYTES ->
            unsafe("Cover image is too large (max 2 MB); nothing was changed")
        cover.size >= PNG_SIGNATURE.size &&
            PNG_SIGNATURE.indices.all { cover[it] == PNG_SIGNATURE[it] } ->
            "image/png"
        cover.size >= 3 &&
            cover[0] == 0xFF.toByte() && cover[1] == 0xD8.toByte() &&
            cover[2] == 0xFF.toByte() ->
            "image/jpeg"
        else ->
            unsafe("Cover image must be a PNG or JPEG; nothing was changed")
    }

    val kept = mutableListOf<OutFrame>()
    var audioStart = 0

    val hasTag = file.size >= 3 &&
        file[0] == 'I'.code.toByte() &&
        file[1] == 'D'.code.toByte() &&
        file[2] == '3'.code.toByte()
    if (hasTag) {
        if (file.size < 10) {
            unsafe("This file's ID3 tag is incomplete; nothing was changed")
        }
        val major = file[3].toInt() and 0xFF
        if (major != 3 && major != 4) {
            // Covers v2.2 (different frame layout) and anything newer
            // or older that this writer does not understand.
            unsafe(
                "This MP3 uses ID3v2.$major tags, which cannot be " +
                    "edited safely; nothing was changed"
            )
        }
        val headerFlags = file[5].toInt() and 0xFF
        // Unsynchronisation (0x80), extended header (0x40), footer
        // (0x10, v2.4; reserved in v2.3) and the reserved low bits
        // change or obscure the byte layout, so abort rather than
        // risk dropping or corrupting part of the tag. The
        // experimental bit (0x20) does not affect parsing and is
        // simply not carried into the rewritten tag.
        if (headerFlags and 0xDF != 0) {
            unsafe(
                "This MP3's ID3 tag uses a feature that cannot be " +
                    "edited safely; nothing was changed"
            )
        }
        val tagSize = readSynchsafe(file, 6, "tag size")
        val audioStartLong = 10L + tagSize
        if (audioStartLong >= fileSize || audioStartLong > file.size) {
            unsafe(
                "This MP3's ID3 tag is damaged (it claims the whole " +
                    "file); nothing was changed"
            )
        }
        audioStart = audioStartLong.toInt()
        parseFrames(file, major, audioStart, cover != null, kept)
    }

    // The audio must start with an MPEG frame sync, whether it
    // follows a tag or is the whole file. Without this check a
    // mis-detected file (or a tag size pointing into the middle of
    // the audio) would be rewritten around the wrong bytes.
    if (!startsWithMpegAudio(file, audioStart)) {
        unsafe("This file does not look like an MP3 (no valid audio frame); nothing was changed")
    }

    val frames = mutableListOf<OutFrame>()
    fun textFrame(id: String, value: String) {
        // Blank removes the frame (existing UI semantics).
        if (value.isNotBlank()) {
            frames += OutFrame(
                id, 0, 0,
                byteArrayOf(3) + value.trim().toByteArray(Charsets.UTF_8)
            )
        }
    }
    textFrame("TIT2", title)
    textFrame("TPE1", artist)
    textFrame("TALB", album)
    if (cover != null && coverMime != null) {
        val mimeBytes = coverMime.toByteArray(Charsets.ISO_8859_1)
        val payload = ByteArray(1 + mimeBytes.size + 1 + 1 + 1 + cover.size)
        var p = 0
        payload[p++] = 3 // UTF-8 description encoding
        mimeBytes.copyInto(payload, p); p += mimeBytes.size
        payload[p++] = 0 // MIME terminator
        payload[p++] = 3 // picture type: front cover
        payload[p++] = 0 // empty description terminator
        cover.copyInto(payload, p)
        frames += OutFrame("APIC", 0, 0, payload)
    }
    frames += kept

    var bodySize = 0L
    for (frame in frames) bodySize += 10L + frame.payload.size
    if (bodySize > MAX_SYNCHSAFE) {
        unsafe("The resulting tag is too large; nothing was changed")
    }
    val totalSize = 10L + bodySize + (fileSize - audioStart)
    if (totalSize > Int.MAX_VALUE) {
        unsafe("This file is too large to edit safely; nothing was changed")
    }
    val out = ByteArray((10L + bodySize).toInt())
    out[0] = 'I'.code.toByte()
    out[1] = 'D'.code.toByte()
    out[2] = '3'.code.toByte()
    out[3] = 4 // ID3v2.4
    out[4] = 0 // revision
    out[5] = 0 // no unsync / extended header / footer
    writeSynchsafe(out, 6, bodySize.toInt())
    var pos = 10
    for (frame in frames) {
        frame.id.toByteArray(Charsets.ISO_8859_1).copyInto(out, pos)
        writeSynchsafe(out, pos + 4, frame.payload.size)
        out[pos + 8] = frame.flagByte1
        out[pos + 9] = frame.flagByte2
        frame.payload.copyInto(out, pos + 10)
        pos += 10 + frame.payload.size
    }
    return Id3Plan(out, audioStart)
}

/**
 * Walk the frames of a v2.3/v2.4 tag in `file[10, audioStart)`,
 * appending every frame that must survive the rewrite to [kept].
 * Replaced frames (title/artist/album, and parseable front-cover
 * APICs when [replacingCover]) are dropped here; their replacement
 * is added by the caller. Any malformed frame aborts the edit —
 * frames are never silently dropped.
 */
private fun parseFrames(
    file: ByteArray,
    major: Int,
    audioStart: Int,
    replacingCover: Boolean,
    kept: MutableList<OutFrame>
) {
    var pos = 10
    while (pos < audioStart) {
        // Zero padding ends the frame area; anything non-zero after
        // a zero byte is damage, not padding.
        if (file[pos] == 0.toByte()) {
            for (i in pos until audioStart) {
                if (file[i] != 0.toByte()) {
                    unsafe(
                        "This MP3's ID3 tag is damaged; nothing was changed"
                    )
                }
            }
            return
        }
        if (audioStart - pos < 10) {
            unsafe("This MP3's ID3 tag is damaged; nothing was changed")
        }
        for (i in pos until pos + 4) {
            val c = file[i].toInt() and 0xFF
            val validIdChar = c in 'A'.code..'Z'.code || c in '0'.code..'9'.code
            if (!validIdChar) {
                unsafe("This MP3's ID3 tag is damaged; nothing was changed")
            }
        }
        val id = String(file, pos, 4, Charsets.ISO_8859_1)
        val frameSize: Long = if (major == 4) {
            readSynchsafe(file, pos + 4, "frame size").toLong()
        } else {
            // v2.3 frame sizes are plain 32-bit, read unsigned.
            ((file[pos + 4].toLong() and 0xFF) shl 24) or
                ((file[pos + 5].toLong() and 0xFF) shl 16) or
                ((file[pos + 6].toLong() and 0xFF) shl 8) or
                (file[pos + 7].toLong() and 0xFF)
        }
        val payloadStart = pos + 10
        if (frameSize > audioStart - payloadStart) {
            unsafe("This MP3's ID3 tag is damaged; nothing was changed")
        }
        val payloadEnd = payloadStart + frameSize.toInt()
        val payload = file.copyOfRange(payloadStart, payloadEnd)

        val replaced = when {
            id == "TIT2" || id == "TPE1" || id == "TALB" -> true
            // Only a parseable front cover is replaced. Other
            // pictures (back cover, artist, ...) and pictures whose
            // header cannot be parsed are kept as they are; the new
            // front cover is added alongside them.
            id == "APIC" && replacingCover &&
                apicPictureType(payload) == 3 -> true
            else -> false
        }
        if (!replaced) {
            val (flag1, flag2) = checkedKeptFlags(
                major,
                file[pos + 8].toInt() and 0xFF,
                file[pos + 9].toInt() and 0xFF
            )
            kept += OutFrame(id, flag1, flag2, payload)
        }
        pos = payloadEnd
    }
}

/**
 * Validate a kept frame's flags and return them in v2.4 layout.
 *
 * A kept frame whose payload is compressed, encrypted, grouped, or
 * (v2.4) unsynchronised / carrying a data-length indicator cannot be
 * copied blindly into a v2.4 tag, so the edit aborts. Reserved flag
 * bits must be zero per spec; a frame setting them is not understood
 * well enough to preserve. The first-byte status flags (tag/file
 * alter preservation, read-only) are preserved, translated from the
 * v2.3 bit positions (0x80/0x40/0x20) to v2.4 (0x40/0x20/0x10).
 */
private fun checkedKeptFlags(
    major: Int,
    flagByte1: Int,
    flagByte2: Int
): Pair<Byte, Byte> {
    if (major == 3) {
        // Second byte: compression 0x80, encryption 0x40, grouping
        // 0x20; the rest is reserved.
        if (flagByte2 != 0) {
            unsafe(
                "This MP3's ID3 tag uses a frame feature that cannot " +
                    "be edited safely; nothing was changed"
            )
        }
        if (flagByte1 and 0x1F != 0) {
            unsafe("This MP3's ID3 tag is damaged; nothing was changed")
        }
        return ((flagByte1 shr 1) and 0x70).toByte() to 0.toByte()
    }
    // v2.4 second byte: grouping 0x40, compression 0x08, encryption
    // 0x04, unsynchronisation 0x02, data-length indicator 0x01; the
    // rest is reserved.
    if (flagByte2 != 0) {
        unsafe(
            "This MP3's ID3 tag uses a frame feature that cannot be " +
                "edited safely; nothing was changed"
        )
    }
    if (flagByte1 and 0x8F != 0) {
        unsafe("This MP3's ID3 tag is damaged; nothing was changed")
    }
    return (flagByte1 and 0x70).toByte() to 0.toByte()
}

/**
 * Picture type of an APIC payload, or null when the payload header
 * cannot be parsed confidently (unknown text encoding, unterminated
 * MIME type or description, non-ASCII MIME type). Callers keep such
 * frames untouched rather than guessing they are the front cover.
 */
private fun apicPictureType(payload: ByteArray): Int? {
    if (payload.size < 4) return null
    val encoding = payload[0].toInt() and 0xFF
    if (encoding > 3) return null
    var mimeEnd = -1
    for (i in 1 until payload.size) {
        val b = payload[i].toInt() and 0xFF
        if (b == 0) {
            mimeEnd = i
            break
        }
        // MIME types are printable ASCII ("image/jpeg", "-->", ...).
        if (b !in 0x21..0x7E) return null
    }
    if (mimeEnd <= 1) return null // no terminator, or empty MIME type
    val typeIndex = mimeEnd + 1
    if (typeIndex >= payload.size) return null
    val pictureType = payload[typeIndex].toInt() and 0xFF
    // The description must be terminated: one zero byte for
    // ISO-8859-1/UTF-8, an aligned zero pair for UTF-16.
    val descStart = typeIndex + 1
    val terminated = if (encoding == 1 || encoding == 2) {
        var i = descStart
        var found = false
        while (i + 1 < payload.size) {
            if (payload[i] == 0.toByte() && payload[i + 1] == 0.toByte()) {
                found = true
                break
            }
            i += 2
        }
        found
    } else {
        (descStart until payload.size).any { payload[it] == 0.toByte() }
    }
    return if (terminated) pictureType else null
}

private fun readSynchsafe(file: ByteArray, offset: Int, what: String): Int {
    var value = 0
    for (i in 0 until 4) {
        val b = file[offset + i].toInt() and 0xFF
        if (b and 0x80 != 0) {
            unsafe(
                "This MP3's ID3 tag is damaged (bad $what); " +
                    "nothing was changed"
            )
        }
        value = (value shl 7) or b
    }
    return value
}

private fun writeSynchsafe(out: ByteArray, offset: Int, value: Int) {
    // Callers guarantee 0 <= value <= MAX_SYNCHSAFE (tag body checked
    // explicitly; a single frame payload cannot exceed the body).
    out[offset] = ((value shr 21) and 0x7F).toByte()
    out[offset + 1] = ((value shr 14) and 0x7F).toByte()
    out[offset + 2] = ((value shr 7) and 0x7F).toByte()
    out[offset + 3] = (value and 0x7F).toByte()
}

/** Frame length, 0 for free format, or null for an invalid or reserved header. */
private fun mpegFrameLength(b: ByteArray, at: Int): Int? {
    if (at + 4 > b.size || b[at] != 0xFF.toByte()) return null
    val b1 = b[at + 1].toInt() and 0xFF
    val b2 = b[at + 2].toInt() and 0xFF
    val version = (b1 shr 3) and 3
    val layer = 4 - ((b1 shr 1) and 3)
    val bitIndex = b2 shr 4
    val rateIndex = (b2 shr 2) and 3
    if (b1 and 0xE0 != 0xE0 || version == 1 || layer == 4 || bitIndex == 15 ||
        rateIndex == 3 || (b[at + 3].toInt() and 3) == 2
    ) return null
    if (bitIndex == 0) return 0
    val v1 = version == 3
    val table = when {
        v1 && layer == 1 -> intArrayOf(32, 64, 96, 128, 160, 192, 224, 256, 288, 320, 352, 384, 416, 448)
        v1 && layer == 2 -> intArrayOf(32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384)
        v1 -> intArrayOf(32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320)
        layer == 1 -> intArrayOf(32, 48, 56, 64, 80, 96, 112, 128, 144, 160, 176, 192, 224, 256)
        else -> intArrayOf(8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160)
    }
    val bits = table[bitIndex - 1] * 1000
    val rate = intArrayOf(44100, 48000, 32000)[rateIndex] /
        (if (v1) 1 else if (version == 2) 2 else 4)
    val pad = (b2 shr 1) and 1
    return if (layer == 1) (12 * bits / rate + pad) * 4
    else (if (layer == 3 && !v1) 72 else 144) * bits / rate + pad
}

/** Valid first header; a second frame, when present, must agree with it. */
private fun startsWithMpegAudio(b: ByteArray, at: Int): Boolean {
    val length = mpegFrameLength(b, at) ?: return false
    val next = at + length
    if (length == 0 || next + 4 > b.size) return true
    if (String(b, next, 3, Charsets.ISO_8859_1) == "TAG") return true
    return mpegFrameLength(b, next) != null &&
        (b[next + 1].toInt() and 0xFE) == (b[at + 1].toInt() and 0xFE) &&
        (b[next + 2].toInt() and 0x0C) == (b[at + 2].toInt() and 0x0C)
}
