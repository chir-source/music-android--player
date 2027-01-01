package com.localwave.player

import com.localwave.player.util.rewriteId3
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Fixtures are built byte-by-byte so each test states exactly the
 * tag layout it exercises. The audio payload starts with an MPEG
 * sync (FF FB) and must survive every rewrite byte-for-byte.
 */
class Id3Test {

    private val audio: ByteArray =
        byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0) +
            "audio-payload-0123456789".toByteArray(Charsets.ISO_8859_1)

    private val pngCover: ByteArray = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3
    ) + "NEW-PNG".toByteArray(Charsets.ISO_8859_1)

    private val jpegCover: ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) +
            "NEW-JPEG".toByteArray(Charsets.ISO_8859_1)

    // -- fixture builders -------------------------------------------------

    private fun synchsafeBytes(value: Int): ByteArray = byteArrayOf(
        ((value shr 21) and 0x7F).toByte(),
        ((value shr 14) and 0x7F).toByte(),
        ((value shr 7) and 0x7F).toByte(),
        (value and 0x7F).toByte()
    )

    private fun frame(
        id: String,
        payload: ByteArray,
        flag1: Int = 0,
        flag2: Int = 0,
        major: Int = 4
    ): ByteArray {
        val size = if (major == 4) synchsafeBytes(payload.size)
        else byteArrayOf(
            (payload.size shr 24).toByte(),
            (payload.size shr 16).toByte(),
            (payload.size shr 8).toByte(),
            payload.size.toByte()
        )
        return id.toByteArray(Charsets.ISO_8859_1) + size +
            byteArrayOf(flag1.toByte(), flag2.toByte()) + payload
    }

    private fun textPayload(value: String): ByteArray =
        byteArrayOf(3) + value.toByteArray(Charsets.UTF_8)

    private fun textFrame(
        id: String, value: String, major: Int = 4,
        flag1: Int = 0, flag2: Int = 0
    ): ByteArray = frame(id, textPayload(value), flag1, flag2, major)

    private fun apicPayload(
        pictureType: Int,
        image: ByteArray,
        mime: String = "image/jpeg",
        encoding: Int = 3,
        description: ByteArray = byteArrayOf(0)
    ): ByteArray = byteArrayOf(encoding.toByte()) +
        mime.toByteArray(Charsets.ISO_8859_1) + byteArrayOf(0) +
        byteArrayOf(pictureType.toByte()) + description + image

    private fun apicFrame(
        pictureType: Int,
        image: ByteArray,
        mime: String = "image/jpeg",
        encoding: Int = 3,
        description: ByteArray = byteArrayOf(0),
        major: Int = 4
    ): ByteArray = frame(
        "APIC",
        apicPayload(pictureType, image, mime, encoding, description),
        major = major
    )

    private fun tagFile(
        frames: List<ByteArray>,
        major: Int = 4,
        headerFlags: Int = 0,
        padding: Int = 0,
        audioBytes: ByteArray = audio,
        declaredTagSize: Int? = null
    ): ByteArray {
        var body = ByteArray(0)
        for (f in frames) body += f
        body += ByteArray(padding)
        val header = "ID3".toByteArray(Charsets.ISO_8859_1) +
            byteArrayOf(major.toByte(), 0, headerFlags.toByte()) +
            synchsafeBytes(declaredTagSize ?: body.size)
        return header + body + audioBytes
    }

    // -- output parsing (output is always ID3v2.4) ------------------------

    private data class Parsed(
        val id: String, val flag1: Int, val flag2: Int,
        val payload: ByteArray
    )

    private fun synchsafeAt(file: ByteArray, offset: Int): Int =
        ((file[offset].toInt() and 0x7F) shl 21) or
            ((file[offset + 1].toInt() and 0x7F) shl 14) or
            ((file[offset + 2].toInt() and 0x7F) shl 7) or
            (file[offset + 3].toInt() and 0x7F)

    private fun parse(file: ByteArray): List<Parsed> {
        assertEquals("ID3", String(file, 0, 3, Charsets.ISO_8859_1))
        assertEquals(4, file[3].toInt())
        val end = 10 + synchsafeAt(file, 6)
        val out = mutableListOf<Parsed>()
        var pos = 10
        while (pos + 10 <= end && file[pos] != 0.toByte()) {
            val size = synchsafeAt(file, pos + 4)
            out += Parsed(
                String(file, pos, 4, Charsets.ISO_8859_1),
                file[pos + 8].toInt() and 0xFF,
                file[pos + 9].toInt() and 0xFF,
                file.copyOfRange(pos + 10, pos + 10 + size)
            )
            pos += 10 + size
        }
        assertEquals("no padding expected", end, pos)
        return out
    }

    private fun audioOf(file: ByteArray): ByteArray =
        file.copyOfRange(10 + synchsafeAt(file, 6), file.size)

    private fun framesOf(file: ByteArray, id: String): List<Parsed> =
        parse(file).filter { it.id == id }

    private fun textOf(frame: Parsed): String =
        String(frame.payload, 1, frame.payload.size - 1, Charsets.UTF_8)

    private fun assertUnsafe(block: () -> Unit) {
        try {
            block()
            fail("expected IllegalArgumentException")
        } catch (e: IllegalArgumentException) {
            assertFalse(e.message.isNullOrBlank())
        }
    }

    private fun contains(file: ByteArray, marker: String): Boolean =
        String(file, Charsets.ISO_8859_1).contains(marker)

    // -- preservation -----------------------------------------------------

    @Test
    fun apicPreservedOnTextOnlyEdit() {
        val front = apicPayload(3, jpegCover + "OLD-FRONT".toByteArray())
        val back = apicPayload(4, jpegCover + "BACK".toByteArray())
        val file = tagFile(
            listOf(
                textFrame("TIT2", "Old Title"),
                frame("APIC", front),
                frame("APIC", back),
                textFrame("TCON", "Folk")
            )
        )
        val out = rewriteId3(file, "New Title", "Artist", "Album", null)
        val apics = framesOf(out, "APIC")
        assertEquals(2, apics.size)
        assertArrayEquals(front, apics[0].payload)
        assertArrayEquals(back, apics[1].payload)
        assertEquals("New Title", textOf(framesOf(out, "TIT2").single()))
        assertEquals("Folk", textOf(framesOf(out, "TCON").single()))
        assertArrayEquals(audio, audioOf(out))
    }

    @Test
    fun frontCoverReplacedBackCoverKept() {
        val back = apicPayload(4, jpegCover + "BACK".toByteArray())
        // Front cover with a UTF-16 description must still be
        // recognised as the front cover and replaced.
        val utf16Desc = byteArrayOf(0x78, 0, 0, 0) // "x" + terminator
        val file = tagFile(
            listOf(
                apicFrame(
                    3, jpegCover + "OLD-FRONT".toByteArray(),
                    encoding = 1, description = utf16Desc
                ),
                frame("APIC", back),
                apicFrame(3, jpegCover + "OLD-FRONT-2".toByteArray())
            )
        )
        val out = rewriteId3(file, "T", "A", "Al", pngCover)
        val apics = framesOf(out, "APIC")
        assertEquals(2, apics.size) // new front + kept back
        assertTrue(contains(apics[0].payload, "image/png"))
        assertTrue(contains(apics[0].payload, "NEW-PNG"))
        assertArrayEquals(back, apics[1].payload)
        assertFalse(contains(out, "OLD-FRONT"))
        assertArrayEquals(audio, audioOf(out))
    }

    @Test
    fun unparseableApicKeptAndNewFrontAdded() {
        val garbage = byteArrayOf(9, 1, 2, 3, 4, 5) // bad text encoding
        val file = tagFile(listOf(frame("APIC", garbage)))
        val out = rewriteId3(file, "T", "A", "Al", jpegCover)
        val apics = framesOf(out, "APIC")
        assertEquals(2, apics.size)
        assertTrue(contains(apics[0].payload, "image/jpeg"))
        assertArrayEquals(garbage, apics[1].payload)
    }

    @Test
    fun unknownFramePayloadAndFlagsPreserved() {
        val payload = byteArrayOf(0, 1, 2, 0x7F, 0xFF.toByte(), 0, 9)
        val file = tagFile(
            listOf(
                frame("X123", payload, flag1 = 0x40, flag2 = 0),
                textFrame("TCON", "Folk", flag1 = 0x10)
            )
        )
        val out = rewriteId3(file, "T", "A", "Al", null)
        val unknown = framesOf(out, "X123").single()
        assertArrayEquals(payload, unknown.payload)
        assertEquals(0x40, unknown.flag1)
        assertEquals(0, unknown.flag2)
        assertEquals(0x10, framesOf(out, "TCON").single().flag1)
    }

    @Test
    fun v23UpgradedToV24WithFlagTranslation() {
        // 200-byte payload: synchsafe and plain sizes differ, so a
        // correct parse of the output proves synchsafe was written.
        val genre = ByteArray(200) { 'x'.code.toByte() }
        val file = tagFile(
            listOf(
                textFrame("TIT2", "Old", major = 3),
                // v2.3 status flags: tag-alter 0x80 -> v2.4 0x40.
                frame("TCON", genre, flag1 = 0x80, major = 3),
                apicFrame(3, jpegCover, major = 3)
            ),
            major = 3
        )
        val out = rewriteId3(file, "New", "A", "Al", null)
        assertEquals(4, out[3].toInt())
        assertEquals("New", textOf(framesOf(out, "TIT2").single()))
        val keptGenre = framesOf(out, "TCON").single()
        assertArrayEquals(genre, keptGenre.payload)
        assertEquals(0x40, keptGenre.flag1)
        assertEquals(1, framesOf(out, "APIC").size)
        assertArrayEquals(audio, audioOf(out))
    }

    @Test
    fun noTagPrependsTagAndKeepsAudio() {
        val out = rewriteId3(audio, "T", "A", "Al", jpegCover)
        assertEquals("T", textOf(framesOf(out, "TIT2").single()))
        assertEquals(1, framesOf(out, "APIC").size)
        assertArrayEquals(audio, audioOf(out))
    }

    @Test
    fun bengaliTextRoundTrips() {
        val file = tagFile(listOf(textFrame("TIT2", "Old")))
        val out = rewriteId3(
            file, "আমি চিনি গো", "কিশোর কুমার", "বাংলা গান", null
        )
        assertEquals("আমি চিনি গো", textOf(framesOf(out, "TIT2").single()))
        assertEquals("কিশোর কুমার", textOf(framesOf(out, "TPE1").single()))
        assertEquals("বাংলা গান", textOf(framesOf(out, "TALB").single()))
    }

    @Test
    fun paddingDroppedAndBlankTextRemovesFrame() {
        val file = tagFile(
            listOf(
                textFrame("TIT2", "Old"),
                textFrame("TPE1", "Old Artist"),
                textFrame("TALB", "Old Album")
            ),
            padding = 64
        )
        val out = rewriteId3(file, "  New  ", "", "   ", null)
        assertEquals("New", textOf(framesOf(out, "TIT2").single()))
        assertTrue(framesOf(out, "TPE1").isEmpty())
        assertTrue(framesOf(out, "TALB").isEmpty())
        assertArrayEquals(audio, audioOf(out)) // parse() also checks padding
    }

    @Test
    fun rewriteIsIdempotent() {
        val file = tagFile(
            listOf(
                textFrame("TIT2", "Old", major = 3),
                apicFrame(4, jpegCover, major = 3),
                textFrame("TCON", "Folk", major = 3)
            ),
            major = 3, padding = 32
        )
        val once = rewriteId3(file, "T", "A", "Al", pngCover)
        val twice = rewriteId3(once, "T", "A", "Al", pngCover)
        assertArrayEquals(once, twice)
        val textOnly = rewriteId3(file, "T", "A", "Al", null)
        assertArrayEquals(
            textOnly, rewriteId3(textOnly, "T", "A", "Al", null)
        )
    }

    // -- cover validation -------------------------------------------------

    @Test
    fun pngAndJpegCoversAcceptedWithRightMime() {
        val pngOut = rewriteId3(audio, "T", "A", "Al", pngCover)
        assertTrue(
            contains(framesOf(pngOut, "APIC").single().payload, "image/png")
        )
        val jpegOut = rewriteId3(audio, "T", "A", "Al", jpegCover)
        assertTrue(
            contains(framesOf(jpegOut, "APIC").single().payload, "image/jpeg")
        )
    }

    @Test
    fun webpAndOtherCoversRejected() {
        val webp = "RIFF".toByteArray() + byteArrayOf(0x24, 0, 0, 0) +
            "WEBPVP8 ".toByteArray()
        assertUnsafe { rewriteId3(audio, "T", "A", "Al", webp) }
        assertUnsafe {
            rewriteId3(audio, "T", "A", "Al", "GIF89a".toByteArray())
        }
        assertUnsafe { rewriteId3(audio, "T", "A", "Al", ByteArray(0)) }
        // Truncated PNG signature is not a PNG.
        assertUnsafe {
            rewriteId3(audio, "T", "A", "Al", pngCover.copyOf(7))
        }
        val oversized = ByteArray(2_000_001)
        pngCover.copyInto(oversized)
        assertUnsafe { rewriteId3(audio, "T", "A", "Al", oversized) }
    }

    // -- abort on unsafe input --------------------------------------------

    @Test
    fun unsupportedVersionsAndHeaderFlagsAbort() {
        assertUnsafe {
            rewriteId3(
                tagFile(listOf(textFrame("TIT2", "Old")), major = 2),
                "T", "A", "Al", null
            )
        }
        assertUnsafe {
            rewriteId3(
                tagFile(listOf(textFrame("TIT2", "Old")), major = 5),
                "T", "A", "Al", null
            )
        }
        for (flags in listOf(0x80, 0x40, 0x10)) { // unsync, extended, footer
            assertUnsafe {
                rewriteId3(
                    tagFile(
                        listOf(textFrame("TIT2", "Old")),
                        headerFlags = flags
                    ),
                    "T", "A", "Al", null
                )
            }
        }
    }

    @Test
    fun malformedTagsAbort() {
        // Tag size claims far more than the file holds.
        assertUnsafe {
            rewriteId3(
                tagFile(
                    listOf(textFrame("TIT2", "Old")),
                    declaredTagSize = 100_000
                ),
                "T", "A", "Al", null
            )
        }
        // Non-synchsafe tag size (high bit set).
        val badSize = tagFile(listOf(textFrame("TIT2", "Old")))
        badSize[6] = 0x80.toByte()
        assertUnsafe { rewriteId3(badSize, "T", "A", "Al", null) }
        // Lowercase frame id.
        assertUnsafe {
            rewriteId3(
                tagFile(listOf(frame("tit2", textPayload("Old")))),
                "T", "A", "Al", null
            )
        }
        // Frame size runs past the end of the tag.
        val oversizedFrame = "TCON".toByteArray() +
            synchsafeBytes(9_999) + byteArrayOf(0, 0) +
            textPayload("Folk")
        assertUnsafe {
            rewriteId3(tagFile(listOf(oversizedFrame)), "T", "A", "Al", null)
        }
        // Non-zero garbage after zero padding.
        val garbageAfterPadding = tagFile(
            listOf(textFrame("TIT2", "Old") + byteArrayOf(0, 0, 5, 0, 0))
        )
        assertUnsafe {
            rewriteId3(garbageAfterPadding, "T", "A", "Al", null)
        }
        // Truncated frame header at the end of the tag.
        val truncated = tagFile(
            listOf(textFrame("TIT2", "Old") + "TCO".toByteArray())
        )
        assertUnsafe { rewriteId3(truncated, "T", "A", "Al", null) }
    }

    @Test
    fun missingAudioSyncAborts() {
        assertUnsafe {
            rewriteId3(
                tagFile(
                    listOf(textFrame("TIT2", "Old")),
                    audioBytes = "not-mpeg-audio".toByteArray()
                ),
                "T", "A", "Al", null
            )
        }
        assertUnsafe {
            rewriteId3("hello world, not an mp3".toByteArray(), "T", "A", "Al", null)
        }
        assertUnsafe { rewriteId3(ByteArray(0), "T", "A", "Al", null) }
        assertUnsafe {
            rewriteId3(byteArrayOf(0xFF.toByte()), "T", "A", "Al", null)
        }
    }

    @Test
    fun dangerousKeptFrameFlagsAbort() {
        // v2.4: compression, encryption, grouping, unsync, DLI.
        for (flag2 in listOf(0x08, 0x04, 0x40, 0x02, 0x01)) {
            assertUnsafe {
                rewriteId3(
                    tagFile(
                        listOf(
                            frame(
                                "TCON", textPayload("Folk"),
                                flag2 = flag2
                            )
                        )
                    ),
                    "T", "A", "Al", null
                )
            }
        }
        // v2.3: compression 0x80, encryption 0x40, grouping 0x20.
        for (flag2 in listOf(0x80, 0x40, 0x20)) {
            assertUnsafe {
                rewriteId3(
                    tagFile(
                        listOf(
                            frame(
                                "TCON", textPayload("Folk"),
                                flag2 = flag2, major = 3
                            )
                        ),
                        major = 3
                    ),
                    "T", "A", "Al", null
                )
            }
        }
        // A kept APIC with compression aborts even on a text edit.
        assertUnsafe {
            rewriteId3(
                tagFile(
                    listOf(
                        frame(
                            "APIC", apicPayload(3, jpegCover),
                            flag2 = 0x08
                        )
                    )
                ),
                "T", "A", "Al", null
            )
        }
    }

    @Test
    fun dangerousFlagsOnReplacedFramesDoNotAbort() {
        // The old title is being replaced, so its compression flag
        // does not matter; likewise a replaced front cover.
        val file = tagFile(
            listOf(
                frame("TIT2", textPayload("Old"), flag2 = 0x08),
                frame("APIC", apicPayload(3, jpegCover), flag2 = 0x08)
            )
        )
        val out = rewriteId3(file, "New", "A", "Al", pngCover)
        assertEquals("New", textOf(framesOf(out, "TIT2").single()))
        assertEquals(1, framesOf(out, "APIC").size)
        // But with no new cover the APIC would be kept, so abort.
        assertUnsafe { rewriteId3(file, "New", "A", "Al", null) }
    }
}
