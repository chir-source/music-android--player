package com.localwave.player

import com.localwave.player.util.ArtworkSourceKind
import com.localwave.player.util.artColorTarget
import com.localwave.player.util.artworkCacheKey
import com.localwave.player.util.artworkSourceKind
import com.localwave.player.util.artworkTargetBucket
import com.localwave.player.util.blendArgb
import com.localwave.player.util.contrastRatio
import com.localwave.player.util.hslOf
import com.localwave.player.util.SwipeArtAction
import com.localwave.player.util.shouldMinimisePull
import com.localwave.player.util.swipeArtAction
import com.localwave.player.util.withoutSong
import com.localwave.player.util.vividArtStop
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.localwave.player.util.dynamicGradientStops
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

    @Test
    fun artColorSticksForWholeSong() {
        val fallback = 0xFF111111.toInt()
        val songColour = 0xFFCC3333.toInt()
        val previousColour = 0xFF3366CC.toInt()
        // Extracted colour wins over fallback and previous song.
        assertEquals(songColour, artColorTarget(true, songColour, previousColour, fallback))
        // Reload/recomposition with no fresh extraction: keep last colour,
        // never flash back to the static theme colour.
        assertEquals(songColour, artColorTarget(true, null, songColour, fallback))
        // Next song still extracting: keep previous colour meanwhile.
        assertEquals(previousColour, artColorTarget(true, null, previousColour, fallback))
        // Nothing extracted yet: fallback.
        assertEquals(fallback, artColorTarget(true, null, null, fallback))
        // Genuinely no cover art: fallback even if a colour was seen before.
        assertEquals(fallback, artColorTarget(false, songColour, previousColour, fallback))
    }

    @Test
    fun dynamicBackgroundGradientStops() {
        val darkBase = 0xFF0F0D17.toInt()
        val lightBase = 0xFFFFFBFE.toInt()
        val art = 0xFFCC3333.toInt() // Bulbuli-like red/pink cover
        // No art colour, or faded out: plain theme background everywhere.
        assertEquals(listOf(darkBase, darkBase, darkBase),
            dynamicGradientStops(darkBase, null, darkBackground = true))
        assertEquals(listOf(darkBase, darkBase, darkBase),
            dynamicGradientStops(darkBase, art, darkBackground = true, strength = 0f))
        // With art at full strength: vivid art stops, NOT a washed-out
        // blend toward the theme base (the 1.5.2 bug Sathi reported).
        val dark = dynamicGradientStops(darkBase, art, darkBackground = true)
        assertEquals(vividArtStop(art, true, 0), dark[0])
        assertEquals(vividArtStop(art, true, 1), dark[1])
        assertEquals(vividArtStop(art, true, 2), dark[2])
        // Clearly red: red channel dominates, and far from near-black.
        val topRed = (dark[0] ushr 16) and 0xFF
        val topGreen = (dark[0] ushr 8) and 0xFF
        assertTrue("dark top stop should be clearly red", topRed > 110 && topRed > topGreen * 3)
        // Light appearance: bright saturated pink/red, not pale mauve.
        val light = dynamicGradientStops(lightBase, art, darkBackground = false)
        val lightRed = (light[0] ushr 16) and 0xFF
        val lightGreen = (light[0] ushr 8) and 0xFF
        assertTrue("light top stop should be clearly coloured",
            lightRed > 220 && lightRed - lightGreen > 70)
        // Half strength fades halfway toward the theme base (no-art fade).
        assertEquals(blendArgb(darkBase, vividArtStop(art, true, 0), 0.5f),
            dynamicGradientStops(darkBase, art, true, strength = 0.5f)[0])
        // Blend endpoints and clamping.
        assertEquals(darkBase, blendArgb(darkBase, art, 0f))
        assertEquals(art, blendArgb(darkBase, art, 1f))
        assertEquals(art, blendArgb(darkBase, art, 2f))
    }

    @Test
    fun vividStopsKeepTextReadableForEveryHue() {
        val white = 0xFFFFFFFF.toInt()
        val black = 0xFF000000.toInt()
        // Sample hues incl. the hard cases: bright yellow/green (dark
        // appearance) and deep blue/purple (light appearance), plus a
        // muted/dark extracted colour like a shadow-heavy cover.
        val arts = listOf(
            0xFFCC3333, 0xFFE91E63, 0xFFF2C200, 0xFF2E9E4F,
            0xFF1E5FCC, 0xFF6A1EBB, 0xFF00897B, 0xFF5A2A2A, 0xFF333333
        ).map { it.toInt() }
        for (art in arts) {
            for (stop in 0..2) {
                val darkStop = vividArtStop(art, darkBackground = true, stop = stop)
                assertTrue(
                    "white on dark stop $stop of ${Integer.toHexString(art)}: " +
                        contrastRatio(white, darkStop),
                    contrastRatio(white, darkStop) >= 4.5
                )
                val lightStop = vividArtStop(art, darkBackground = false, stop = stop)
                assertTrue(
                    "black on light stop $stop of ${Integer.toHexString(art)}: " +
                        contrastRatio(black, lightStop),
                    contrastRatio(black, lightStop) >= 4.5
                )
            }
            // Hue is preserved (except near-grey art, where hue is
            // meaningless and any vivid colour is acceptable).
            val (hue, saturation, _) = hslOf(art)
            if (saturation > 0.15f) {
                val stopHue = hslOf(vividArtStop(art, true, 0))[0]
                val diff = kotlin.math.abs(hue - stopHue)
                assertTrue("hue preserved", minOf(diff, 360f - diff) < 12f)
            }
        }
    }

    @Test
    fun pullDownMinimiseThreshold() {
        val threshold = 110f
        // Small pull, slow release: snap back.
        assertFalse(shouldMinimisePull(40f, 0f, threshold))
        assertFalse(shouldMinimisePull(109f, 300f, threshold))
        // Pulled past the threshold: minimise even with no fling.
        assertTrue(shouldMinimisePull(110f, 0f, threshold))
        assertTrue(shouldMinimisePull(200f, -500f, threshold))
        // Shorter pull with a fast downward fling: minimise.
        assertTrue(shouldMinimisePull(50f, 1500f, threshold))
        // Fast fling from almost no pull (e.g. scroll fling): no.
        assertFalse(shouldMinimisePull(10f, 3000f, threshold))
        // Upward fling never minimises by itself.
        assertFalse(shouldMinimisePull(60f, -2000f, threshold))
    }

    @Test
    fun embeddedArtWinsOverSharedAlbumArt() {
        // Same album tag: embedded per-song cover first, album fallback.
        assertEquals(ArtworkSourceKind.EMBEDDED, artworkSourceKind(true, true))
        assertEquals(ArtworkSourceKind.EMBEDDED, artworkSourceKind(true, false))
        assertEquals(ArtworkSourceKind.ALBUM, artworkSourceKind(false, true))
        assertEquals(ArtworkSourceKind.NONE, artworkSourceKind(false, false))
    }

    @Test
    fun artworkCacheKeyIsPerSongNotPerAlbum() {
        val albumArt = "content://media/external/audio/albumart/42"
        val songA = artworkCacheKey(
            "song:1", "content://media/external/audio/media/1",
            albumArt, 5_000_000, 1_700_000_000, 256
        )
        val songB = artworkCacheKey(
            "song:2", "content://media/external/audio/media/2",
            albumArt, 6_000_000, 1_700_000_000, 256
        )
        // Same album-art uri, different songs: different entries, so
        // different embedded covers can never collide in the cache.
        assertTrue(songA != songB)
        // Same song, same file: stable key (no re-extraction).
        assertEquals(songA, artworkCacheKey(
            "song:1", "content://media/external/audio/media/1",
            albumArt, 5_000_000, 1_700_000_000, 200
        ))
        // File changed (size or modified time): new key.
        assertTrue(songA != artworkCacheKey(
            "song:1", "content://media/external/audio/media/1",
            albumArt, 5_100_000, 1_700_000_000, 256
        ))
        assertTrue(songA != artworkCacheKey(
            "song:1", "content://media/external/audio/media/1",
            albumArt, 5_000_000, 1_700_100_000, 256
        ))
        // Size buckets: list/card/player decode separately.
        assertEquals(256, artworkTargetBucket(160))
        assertEquals(512, artworkTargetBucket(400))
        assertEquals(1024, artworkTargetBucket(900))
        assertTrue(songA != artworkCacheKey(
            "song:1", "content://media/external/audio/media/1",
            albumArt, 5_000_000, 1_700_000_000, 1024
        ))
    }

    @Test
    fun swipeArtworkNextPrevious() {
        val threshold = 90f
        // Swipe left past threshold: next. Right: previous.
        assertEquals(SwipeArtAction.NEXT, swipeArtAction(-90f, 0f, threshold))
        assertEquals(SwipeArtAction.NEXT, swipeArtAction(-200f, 500f, threshold))
        assertEquals(SwipeArtAction.PREVIOUS, swipeArtAction(90f, 0f, threshold))
        assertEquals(SwipeArtAction.PREVIOUS, swipeArtAction(200f, -500f, threshold))
        // Short fast flings count.
        assertEquals(SwipeArtAction.NEXT, swipeArtAction(-40f, -1500f, threshold))
        assertEquals(SwipeArtAction.PREVIOUS, swipeArtAction(40f, 1500f, threshold))
        // Small slow swipes snap back.
        assertEquals(SwipeArtAction.NONE, swipeArtAction(-40f, -300f, threshold))
        assertEquals(SwipeArtAction.NONE, swipeArtAction(40f, 300f, threshold))
        assertEquals(SwipeArtAction.NONE, swipeArtAction(0f, 0f, threshold))
        // Wrong-direction velocity does not trigger.
        assertEquals(SwipeArtAction.NONE, swipeArtAction(-40f, 2000f, threshold))
    }

    @Test
    fun deletedSongRemovedFromListState() {
        val songs = listOf(1L, 2L, 3L, 2L)
        assertEquals(listOf(1L, 3L), withoutSong(songs, 2L) { it })
        assertEquals(songs, withoutSong(songs, 99L) { it })
        assertEquals(emptyList<Long>(), withoutSong(listOf(5L), 5L) { it })
    }
}
