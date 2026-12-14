package com.localwave.player

import com.localwave.player.util.formatDuration
import com.localwave.player.util.formatSize
import com.localwave.player.util.parseLrc
import com.localwave.player.util.resumablePosition
import com.localwave.player.util.seekTarget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UtilsTest {

    @Test
    fun durationFormatting() {
        assertEquals("0:00", formatDuration(0))
        assertEquals("3:07", formatDuration(187_000))
        assertEquals("1:02:33", formatDuration(3_753_000))
    }

    @Test
    fun sizeFormatting() {
        assertEquals("—", formatSize(0))
        assertEquals("5.0 MB", formatSize(5L * 1024 * 1024))
    }

    @Test
    fun doubleTapSeekClamping() {
        assertEquals(70_000L, seekTarget(60_000, 10_000, 180_000))   // forward 10s
        assertEquals(50_000L, seekTarget(60_000, -10_000, 180_000))  // back 10s
        assertEquals(0L, seekTarget(5_000, -10_000, 180_000))        // clamp at start
        assertEquals(180_000L, seekTarget(175_000, 10_000, 180_000)) // clamp at end
        assertEquals(70_000L, seekTarget(60_000, 10_000, 0))         // unknown duration
    }

    @Test
    fun resumablePositions() {
        assertEquals(60_000L, resumablePosition(60_000, 180_000)) // partial play resumes
        assertNull(resumablePosition(3_000, 180_000))              // barely started
        assertNull(resumablePosition(175_000, 180_000))            // effectively finished
        assertEquals(60_000L, resumablePosition(60_000, 0))        // unknown duration
    }

    @Test
    fun lrcParsing() {
        val lines = parseLrc(
            """
            [ti:Test Song]
            [00:01.50]First line
            [00:05.25][00:20.00]Repeated line
            plain line
            """.trimIndent()
        )
        assertEquals(4, lines.size)
        assertEquals(0L, lines[0].timeMs)
        assertEquals(1500L, lines[1].timeMs)
        assertEquals("First line", lines[1].text)
        assertEquals(5250L, lines[2].timeMs)
        assertEquals(20000L, lines[3].timeMs)
    }
}
