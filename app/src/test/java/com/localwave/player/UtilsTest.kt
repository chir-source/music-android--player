package com.localwave.player

import com.localwave.player.util.showPauseIcon
import com.localwave.player.util.isPlaylistFileName
import com.localwave.player.util.looksLikePlaylistContent
import com.localwave.player.util.PLAYLIST_IMPORT_MIME_TYPES
import com.localwave.player.util.BACKUP_IMPORT_MIME_TYPES
import com.localwave.player.util.widgetThemeWriteAccepted
import com.localwave.player.util.WidgetKind
import com.localwave.player.util.WidgetVariant
import com.localwave.player.util.widgetBoundsDp
import com.localwave.player.util.widgetPlan
import com.localwave.player.util.replaceById
import com.localwave.player.util.DatedSong
import com.localwave.player.util.recentlyAddedIds
import com.localwave.player.util.pinnedPlaylistOrder
import com.localwave.player.util.PLAYLIST_KEY_ADDED
import com.localwave.player.util.parseReplayGainDb
import com.localwave.player.util.normalizationFactor
import com.localwave.player.util.approxLoudnessGainDb
import com.localwave.player.util.abLoopShouldSeek
import com.localwave.player.util.SleepMode
import com.localwave.player.util.sleepShouldPause
import com.localwave.player.util.lyricSnippet
import com.localwave.player.util.settingsSectionVisible
import com.localwave.player.util.isMusicBackup
import com.localwave.player.util.validatedBackupSetting
import com.localwave.player.util.isLibrarySongId
import com.localwave.player.util.libraryScanErrorMessage
import com.localwave.player.util.EditedSongOverride
import com.localwave.player.util.editedOverrideStillNeeded
import com.localwave.player.util.DiscTrack
import com.localwave.player.util.discAndTrack
import com.localwave.player.util.displayTrackNumber
import com.localwave.player.util.folderKey
import com.localwave.player.util.folderLeaf
import com.localwave.player.util.folderDisplayLabels
import com.localwave.player.util.filteredQueueIndex
import com.localwave.player.util.cleanTagField
import com.localwave.player.util.jsonEscape
import com.localwave.player.util.DuplicateInput
import com.localwave.player.util.LyricLine
import com.localwave.player.util.M3uEntry
import com.localwave.player.util.M3uLibrarySong
import com.localwave.player.util.PlayStatInput
import com.localwave.player.util.buildM3u
import com.localwave.player.util.decodeM3uBytes
import com.localwave.player.util.m3uEntryLabel
import com.localwave.player.util.matchM3uEntries
import com.localwave.player.util.parseM3u
import com.localwave.player.util.playlistNameFromFileName
import com.localwave.player.util.uniquePlaylistName
import com.localwave.player.util.canSwipeRemoveQueueRow
import com.localwave.player.util.queueEntryKey
import com.localwave.player.util.queueDragCrossing
import com.localwave.player.util.BACKGROUND_TRANSITION_MS
import com.localwave.player.util.queueNextUpIndices
import com.localwave.player.util.queueEarlierIndices
import com.localwave.player.util.fullQueueOrderAfterNextReorder
import com.localwave.player.util.playNextTargetIndex
import com.localwave.player.util.queueEdgeScrollSpeedPxPerSec
import com.localwave.player.util.NativeQueueGesture
import com.localwave.player.util.nativeQueueGestureOutcome
import com.localwave.player.util.nativeQueueCommitOrder
import com.localwave.player.util.nativeQueueSectionSwap
import com.localwave.player.util.queueReorderMoves
import com.localwave.player.util.BulkPlaylistAdd
import com.localwave.player.util.bulkPlaylistAddMessage
import com.localwave.player.util.planBulkPlaylistAdd
import com.localwave.player.util.selectAllKeys
import com.localwave.player.util.selectedIndicesInOrder
import com.localwave.player.util.selectionKey
import com.localwave.player.util.toggleSelection
import com.localwave.player.util.PLAYLIST_KEY_LIKED
import com.localwave.player.util.PLAYLIST_KEY_MOST
import com.localwave.player.util.PLAYLIST_KEY_RECENT
import com.localwave.player.util.movePlaylistEntry
import com.localwave.player.util.parsePlaylistEntryOrder
import com.localwave.player.util.playlistEntryOrder
import com.localwave.player.util.playlistRowHeightDp
import com.localwave.player.util.albumGridColumns
import com.localwave.player.util.playlistGridDragCrossing
import com.localwave.player.util.tabPagerScrollEnabled
import com.localwave.player.util.appVersionLabel
import com.localwave.player.util.collageCoverKeys
import com.localwave.player.util.dynamicAccentArgb
import com.localwave.player.util.shuffledNextUpOrder
import com.localwave.player.util.SmartContinueSong
import com.localwave.player.util.smartContinueIds
import com.localwave.player.util.isAlreadyInQueue
import com.localwave.player.util.queueSourceLabel
import com.localwave.player.util.vividArtStop
import com.localwave.player.util.serializePlaylistEntryOrder
import com.localwave.player.util.userPlaylistIdFromKey
import com.localwave.player.util.userPlaylistKey
import com.localwave.player.util.combinedVolumeFactor
import com.localwave.player.util.crossfadeVolumeFactor
import com.localwave.player.util.currentLyricIndex
import com.localwave.player.util.duplicateGroups
import com.localwave.player.util.lyricsAreSynced
import com.localwave.player.util.mostPlayedIds
import com.localwave.player.util.effectivePlayCount
import com.localwave.player.util.shouldRecordPlay
import com.localwave.player.util.movedOrder
import com.localwave.player.util.normalizeForDuplicate
import com.localwave.player.util.pagerCoverLeftPx
import com.localwave.player.util.pagerNeighbourVisibleAtRest
import com.localwave.player.util.recentlyPlayedIds
import com.localwave.player.util.sleepFadeFactor
import com.localwave.player.util.ArtworkSourceKind
import com.localwave.player.util.artColorTarget
import com.localwave.player.util.artworkCacheKey
import com.localwave.player.util.artworkSampleSize
import com.localwave.player.util.artworkSourceKind
import com.localwave.player.util.artworkTargetBucket
import com.localwave.player.util.blendArgb
import com.localwave.player.util.oklabLerpArgb
import com.localwave.player.util.contrastRatio
import com.localwave.player.util.hslOf
import com.localwave.player.util.GestureAxis
import com.localwave.player.util.SwipeArtAction
import com.localwave.player.util.gestureAxis
import com.localwave.player.util.miniSwipeUpOpens
import com.localwave.player.util.playerArtworkHeightDp
import com.localwave.player.util.queueRemovalSuccessor
import com.localwave.player.util.miniReleaseOpens
import com.localwave.player.util.pullTravelFraction
import com.localwave.player.util.rootFingerDelta
import com.localwave.player.util.sheetTravelPx
import com.localwave.player.util.pullProgress
import com.localwave.player.util.shouldMinimisePull
import com.localwave.player.util.queueSheetShouldClose
import com.localwave.player.util.swipeArtAction
import com.localwave.player.util.pagerDragOffset
import com.localwave.player.util.pagerReleaseAction
import com.localwave.player.util.pagerSnapTarget
import com.localwave.player.util.pagerPitchPx
import com.localwave.player.util.pagerSlotIndex
import com.localwave.player.util.shouldAutoScrollQueue
import com.localwave.player.util.queueScrollTargetIndex
import com.localwave.player.util.shownSeekPositionMs
import com.localwave.player.util.blendGradientStops
import com.localwave.player.util.pagerNeighbourVisibleAtRest
import com.localwave.player.util.pagerCoverLeftPx
import com.localwave.player.util.withoutSong
import com.localwave.player.util.artScaleForExpand
import com.localwave.player.util.artTransitionDirection
import com.localwave.player.util.miniPlayerAlpha
import com.localwave.player.util.topBarAlpha
import com.localwave.player.util.playerAlpha
import com.localwave.player.util.usePlainPlayerTransition
import com.localwave.player.util.playerCornerDp
import com.localwave.player.util.playerScale
import com.localwave.player.util.playerTranslationFraction
import com.localwave.player.util.vividArtStop
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import com.localwave.player.util.dynamicGradientStops
import com.localwave.player.util.formatDuration
import com.localwave.player.util.formatSize
import com.localwave.player.util.parseLrc
import com.localwave.player.util.originalArtBoxFractions
import com.localwave.player.util.resumeStartPosition
import com.localwave.player.util.resumablePosition
import com.localwave.player.util.seekFeedbackTotalSec
import com.localwave.player.util.volumeFraction
import com.localwave.player.util.volumeStep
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
    fun resumeStartsTwentySecondsEarlyWithoutDrift() {
        assertEquals(40_000L, resumeStartPosition(60_000, 180_000))
        assertEquals(0L, resumeStartPosition(15_000, 180_000))
        assertEquals(0L, resumeStartPosition(3_000, 180_000))
        assertEquals(0L, resumeStartPosition(175_000, 180_000))
        // Stored position stays true: resumable unchanged, so a save
        // after resume cannot drift another 20s earlier.
        assertEquals(60_000L, resumablePosition(60_000, 180_000))
    }

    @Test
    fun doubleTapSeekTotalAccumulatesAndNets() {
        var total = 0
        repeat(3) { total = seekFeedbackTotalSec(total, 10) }
        assertEquals(30, total)
        assertEquals(20, seekFeedbackTotalSec(total, -10))
        assertEquals(-20, seekFeedbackTotalSec(0, -20))
    }

    @Test
    fun widgetHoursFormat() {
        assertEquals("1:05:20", formatDuration(3_920_000))
        assertEquals("3:07", formatDuration(187_000))
    }

    @Test
    fun volumeMappingBothWays() {
        assertEquals(0.5f, volumeFraction(8, 16), 0.001f)
        assertEquals(1f, volumeFraction(99, 16), 0.001f)
        assertEquals(8, volumeStep(0.5f, 16))
        assertEquals(9, volumeStep(0.56f, 16)) // rounds, not truncates
        assertEquals(0, volumeStep(-1f, 16))
        assertEquals(16, volumeStep(2f, 16))
    }

    @Test
    fun originalArtFit() {
        assertEquals(1f to 1f, originalArtBoxFractions(500, 500))
        assertEquals(1f to 0.5f, originalArtBoxFractions(1000, 500))
        assertEquals(0.5f to 1f, originalArtBoxFractions(500, 1000))
        // Extreme ratios clamped to 2:1 / 1:2 box.
        assertEquals(1f to 0.5f, originalArtBoxFractions(4000, 500))
        assertEquals(0.5f to 1f, originalArtBoxFractions(500, 4000))
        assertEquals(1f to 1f, originalArtBoxFractions(0, 0))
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
        assertTrue("dark muted top tinted red, darker bottom", topRed > topGreen && topRed < 110 && ((dark[2] ushr 16) and 0xFF) < topRed)
        // Light appearance: bright saturated pink/red, not pale mauve.
        val light = dynamicGradientStops(lightBase, art, darkBackground = false)
        val lightRed = (light[0] ushr 16) and 0xFF
        val lightGreen = (light[0] ushr 8) and 0xFF
        assertTrue("light top muted tint", lightRed > 210 && lightRed > lightGreen)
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
    fun oklabColourBlendIsDirectNotMuddy() {
        val olive = 0xFF6B6B1E.toInt()
        val magenta = 0xFFB81E6B.toInt()
        // Endpoints exact, fraction clamped.
        assertEquals(olive, oklabLerpArgb(olive, magenta, 0f))
        assertEquals(magenta, oklabLerpArgb(olive, magenta, 1f))
        assertEquals(magenta, oklabLerpArgb(olive, magenta, 2f))
        assertEquals(olive, oklabLerpArgb(olive, magenta, -1f))
        // Midpoint stays clearly coloured (sRGB lerp went muddy
        // brown/grey, then the vivid boost flashed unrelated hues).
        val mid = oklabLerpArgb(olive, magenta, 0.5f)
        assertTrue("midpoint saturation", hslOf(mid)[1] > 0.25f)
        // Lightness stays between the endpoints (no dark flash).
        val midLightness = hslOf(mid)[2]
        assertTrue(
            midLightness >= minOf(hslOf(olive)[2], hslOf(magenta)[2]) - 0.05f &&
                midLightness <= maxOf(hslOf(olive)[2], hslOf(magenta)[2]) + 0.05f
        )
        // Same colour blends to itself (within rounding); alpha kept.
        val same = oklabLerpArgb(olive, olive, 0.5f)
        for (shift in listOf(16, 8, 0)) {
            assertTrue(
                kotlin.math.abs(
                    ((same ushr shift) and 0xFF) - ((olive ushr shift) and 0xFF)
                ) <= 1
            )
        }
        assertEquals(
            0xFF, (oklabLerpArgb(olive, magenta, 0.3f) ushr 24) and 0xFF
        )
        // Monotonic approach: quarter is nearer olive than three-quarter.
        fun dist(a: Int, b: Int): Int {
            var d = 0
            for (shift in listOf(16, 8, 0)) {
                val diff = ((a ushr shift) and 0xFF) - ((b ushr shift) and 0xFF)
                d += diff * diff
            }
            return d
        }
        assertTrue(
            dist(oklabLerpArgb(olive, magenta, 0.25f), olive) <
                dist(oklabLerpArgb(olive, magenta, 0.75f), olive)
        )
    }

    @Test
    fun pullDownMinimiseThreshold() {
        val threshold = 72f
        // Small pull, slow release: snap back.
        assertFalse(shouldMinimisePull(40f, 0f, threshold))
        assertFalse(shouldMinimisePull(71f, 300f, threshold))
        // Pulled past the threshold: minimise even with no fling.
        assertTrue(shouldMinimisePull(72f, 0f, threshold))
        assertTrue(shouldMinimisePull(200f, -500f, threshold))
        // Shorter pull with a fast downward fling: minimise.
        assertTrue(shouldMinimisePull(30f, 900f, threshold))
        // Fast fling from almost no pull (e.g. scroll fling): no.
        assertFalse(shouldMinimisePull(10f, 3000f, threshold))
        // Upward fling never minimises by itself.
        assertFalse(shouldMinimisePull(60f, -2000f, threshold))
    }

    @Test
    fun queueSheetCloseThreshold() {
        val t = 72f
        assertFalse(queueSheetShouldClose(0f, 3000f, t)) // pure fling to top
        assertFalse(queueSheetShouldClose(71f, 0f, t))
        assertTrue(queueSheetShouldClose(72f, 0f, t))
        assertTrue(queueSheetShouldClose(30f, 900f, t))
        assertFalse(queueSheetShouldClose(10f, 3000f, t))
        assertFalse(queueSheetShouldClose(60f, -2000f, t))
        assertTrue(queueSheetShouldClose(200f, -500f, t))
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
        val threshold = 56f
        // Swipe left past threshold: next. Right: previous.
        assertEquals(SwipeArtAction.NEXT, swipeArtAction(-56f, 0f, threshold))
        assertEquals(SwipeArtAction.NEXT, swipeArtAction(-200f, 500f, threshold))
        assertEquals(SwipeArtAction.PREVIOUS, swipeArtAction(56f, 0f, threshold))
        assertEquals(SwipeArtAction.PREVIOUS, swipeArtAction(200f, -500f, threshold))
        // Short fast flings count.
        assertEquals(SwipeArtAction.NEXT, swipeArtAction(-25f, -900f, threshold))
        assertEquals(SwipeArtAction.PREVIOUS, swipeArtAction(25f, 900f, threshold))
        // Small slow swipes snap back.
        assertEquals(SwipeArtAction.NONE, swipeArtAction(-25f, -300f, threshold))
        assertEquals(SwipeArtAction.NONE, swipeArtAction(25f, 300f, threshold))
        assertEquals(SwipeArtAction.NONE, swipeArtAction(0f, 0f, threshold))
        // Wrong-direction velocity does not trigger.
        assertEquals(SwipeArtAction.NONE, swipeArtAction(-25f, 2000f, threshold))
    }

    @Test
    fun artworkPagerDragSnapAndCommit() {
        val page = 1000f
        val threshold = 56f
        // With a neighbour the strip follows the finger 1:1,
        // clamped to one page.
        assertEquals(-300f, pagerDragOffset(-300f, page, true, true), 0.001f)
        assertEquals(450f, pagerDragOffset(450f, page, true, true), 0.001f)
        assertEquals(-page, pagerDragOffset(-5000f, page, true, true), 0.001f)
        assertEquals(page, pagerDragOffset(5000f, page, true, true), 0.001f)
        // Queue end: rubber-band resistance, capped under a page,
        // still moving at first so the drag feels alive.
        val endDrag = pagerDragOffset(-5000f, page, true, false)
        assertTrue(endDrag < 0f && endDrag > -page * 0.28f - 0.01f)
        assertTrue(pagerDragOffset(-40f, page, true, false) < -20f)
        assertTrue(pagerDragOffset(5000f, page, false, true) < page * 0.28f + 0.01f)
        // Degenerate page width is safe.
        assertEquals(0f, pagerDragOffset(-300f, 0f, true, true), 0.001f)
        // Release commits only past threshold/fling AND with a
        // neighbour on that side; otherwise snap back.
        assertEquals(SwipeArtAction.NEXT,
            pagerReleaseAction(-300f, 0f, threshold, true, true))
        assertEquals(SwipeArtAction.PREVIOUS,
            pagerReleaseAction(300f, 0f, threshold, true, true))
        assertEquals(SwipeArtAction.NEXT,
            pagerReleaseAction(-25f, -900f, threshold, true, true))
        assertEquals(SwipeArtAction.NONE,
            pagerReleaseAction(-25f, -300f, threshold, true, true))
        assertEquals(SwipeArtAction.NONE,
            pagerReleaseAction(-300f, 0f, threshold, true, false))
        assertEquals(SwipeArtAction.NONE,
            pagerReleaseAction(300f, 0f, threshold, false, true))
        // Snap targets: neighbour centred, or back to current.
        assertEquals(-page, pagerSnapTarget(SwipeArtAction.NEXT, page), 0.001f)
        assertEquals(page, pagerSnapTarget(SwipeArtAction.PREVIOUS, page), 0.001f)
        assertEquals(0f, pagerSnapTarget(SwipeArtAction.NONE, page), 0.001f)
        // Slots by queue order; wrap only with repeat-all.
        assertEquals(3, pagerSlotIndex(3, 0, 10, false))
        assertEquals(5, pagerSlotIndex(3, 2, 10, false))
        assertEquals(-1, pagerSlotIndex(0, -1, 10, false))
        assertEquals(9, pagerSlotIndex(0, -1, 10, true))
        assertEquals(0, pagerSlotIndex(9, 1, 10, true))
        assertEquals(1, pagerSlotIndex(9, 2, 10, true))
        assertEquals(-1, pagerSlotIndex(0, 1, 1, true))
        assertEquals(-1, pagerSlotIndex(-1, 1, 10, true))
        assertEquals(-1, pagerSlotIndex(0, 1, 0, true))
    }

    @Test
    fun pagerNeighboursOutsideViewportAtRest() {
        // 1.5.9 geometry: cover fills the padded viewport, 16dp gap
        // (48px at 3x). Neighbours fully outside at rest.
        val viewport = 984f
        val gap = 48f
        assertTrue(!pagerNeighbourVisibleAtRest(viewport, viewport, gap))
        // Centre cover exactly fills the viewport, unclipped.
        assertEquals(0f, pagerCoverLeftPx(0, viewport, gap, 0f), 0.001f)
        // Next cover's inner edge is a gap beyond the viewport;
        // previous cover's inner edge a gap before it.
        assertEquals(viewport + gap,
            pagerCoverLeftPx(1, viewport, gap, 0f), 0.001f)
        assertEquals(-gap,
            pagerCoverLeftPx(-1, viewport, gap, 0f) + viewport, 0.001f)
        // Dragging left by gap+100 brings the next cover 100px in.
        assertEquals(viewport - 100f,
            pagerCoverLeftPx(1, viewport, gap, -(gap + 100f)), 0.001f)
        // The 1.5.8 geometry (94% cover, unclipped) peeked at rest.
        assertTrue(pagerNeighbourVisibleAtRest(viewport, viewport * 0.94f, gap))
        assertTrue(!pagerNeighbourVisibleAtRest(0f, viewport, gap))
    }

    @Test
    fun fullScreenPagerPitchIsScreenWidth() {
        // 2.0.32: Full screen cover is edge-to-edge (screen
        // 1080px) while the padded slot is 984px + 48px gap.
        // Pitch must be the screen width: neighbour fully
        // off-screen at rest, entering 1:1 while sliding, and
        // exactly centred at the settle (no jump on anchor
        // swap). The old padded pitch (1032) would peek 48px
        // in at rest and land 48px off-centre.
        val slot = 984f
        val gap = 48f
        val screen = 1080f
        val pitch = pagerPitchPx(slot, gap, screen)
        assertEquals(screen, pitch, 0.001f)
        // At rest the next cover starts at the screen edge.
        assertEquals(screen, pitch + 0f, 0.001f)
        // Half-way through the slide both covers are half in.
        assertEquals(screen / 2, pitch - pitch / 2, 0.001f)
        // Settle: offset -pitch centres the next cover.
        assertEquals(0f, pitch +
            pagerSnapTarget(SwipeArtAction.NEXT, pitch), 0.001f)
        assertEquals(0f, -pitch +
            pagerSnapTarget(SwipeArtAction.PREVIOUS, pitch), 0.001f)
        // Normal shapes keep the padded pitch.
        assertEquals(slot + gap, pagerPitchPx(slot, gap, 0f), 0.001f)
        assertEquals(slot + gap,
            pagerPitchPx(slot, gap, slot), 0.001f)
    }

    @Test
    fun gradientStopsBlendDirectlyAndSeekDisplay() {
        val from = listOf(0xFF800000.toInt(), 0xFF400000.toInt(), 0xFF200000.toInt())
        val to = listOf(0xFF000080.toInt(), 0xFF000040.toInt(), 0xFF000020.toInt())
        assertEquals(from, blendGradientStops(from, to, 0f))
        assertEquals(to, blendGradientStops(from, to, 1f))
        val mid = blendGradientStops(from, to, 0.5f)
        // Every mid stop is between its endpoints on both channels:
        // a plain mix, no hue swing to a third colour family.
        for (i in 0..2) {
            val r = (mid[i] ushr 16) and 0xFF
            val b = mid[i] and 0xFF
            val g = (mid[i] ushr 8) and 0xFF
            assertTrue(r in 1..0x80 && b in 1..0x80 && g < 40)
        }
        assertEquals(to, blendGradientStops(emptyList(), to, 0.5f))
        // Seek display: 0 while the anchor is ahead of the player,
        // clamped to the displayed duration once current.
        assertEquals(0L, shownSeekPositionMs(false, 120_000L, 180_000L))
        assertEquals(5_000L, shownSeekPositionMs(true, 5_000L, 180_000L))
        assertEquals(180_000L, shownSeekPositionMs(true, 999_000L, 180_000L))
        assertEquals(0L, shownSeekPositionMs(true, -5L, 180_000L))
    }

    @Test
    fun queueAnchorsCurrentSongAtTop() {
        assertEquals(0, queueScrollTargetIndex(0, 10))
        assertEquals(5, queueScrollTargetIndex(5, 10))
        assertEquals(9, queueScrollTargetIndex(9, 10))
        assertEquals(-1, queueScrollTargetIndex(-1, 10))
        assertEquals(-1, queueScrollTargetIndex(10, 10))
        assertEquals(-1, queueScrollTargetIndex(0, 0))
        // Auto-scroll only when the user is not touching the list.
        assertTrue(shouldAutoScrollQueue(false, false))
        assertTrue(!shouldAutoScrollQueue(true, false))
        assertTrue(!shouldAutoScrollQueue(false, true))
        assertTrue(!shouldAutoScrollQueue(true, true))
    }

    @Test
    fun deletedSongRemovedFromListState() {
        val songs = listOf(1L, 2L, 3L, 2L)
        assertEquals(listOf(1L, 3L), withoutSong(songs, 2L) { it })
        assertEquals(songs, withoutSong(songs, 99L) { it })
        assertEquals(emptyList<Long>(), withoutSong(listOf(5L), 5L) { it })
    }

    @Test
    fun artworkSamplingBoundsExtremeAspectRatios() {
        fun decoded(dim: Int, sample: Int) = (dim + sample - 1) / sample
        fun assertBounded(width: Int, height: Int, bucket: Int) {
            val sample = artworkSampleSize(width, height, bucket)
            assertTrue("sample is a power of two", sample > 0 && sample and (sample - 1) == 0)
            assertTrue("decoded width bounded", decoded(width, sample) <= 2 * bucket)
            assertTrue("decoded height bounded", decoded(height, sample) <= 2 * bucket)
            assertTrue(
                "decoded pixels bounded",
                decoded(width, sample).toLong() * decoded(height, sample) <=
                    4L * bucket * bucket
            )
        }
        // The 1.5.4 audit edge: extremely wide-but-short embedded art
        // used to sample by 1 at the player bucket (~102M pixels).
        assertEquals(64, artworkSampleSize(100_000, 1_024, 1_024))
        assertEquals(64, artworkSampleSize(1_024, 100_000, 1_024))
        assertEquals(256, artworkSampleSize(100_000, 1_024, 256))
        assertBounded(100_000, 1_024, 1_024)
        assertBounded(1_024, 100_000, 512)
        assertBounded(Int.MAX_VALUE, 1, 1_024)
        assertBounded(1, Int.MAX_VALUE, 256)
        // Normal covers keep the previous quality exactly.
        assertEquals(2, artworkSampleSize(3_000, 3_000, 1_024))
        assertEquals(2, artworkSampleSize(2_048, 2_048, 1_024))
        assertEquals(1, artworkSampleSize(1_024, 1_024, 1_024))
        assertEquals(2, artworkSampleSize(4_000, 2_000, 1_024))
        assertEquals(2, artworkSampleSize(800, 600, 256))
        // Tiny art is never upscaled or sampled away.
        assertEquals(1, artworkSampleSize(100, 50, 256))
        assertEquals(1, artworkSampleSize(1, 1, 1_024))
        // Invalid input is safe; callers reject bad bounds first.
        assertEquals(1, artworkSampleSize(0, 1_024, 1_024))
        assertEquals(1, artworkSampleSize(1_024, 0, 1_024))
        assertEquals(1, artworkSampleSize(-5, -5, 256))
        assertEquals(1, artworkSampleSize(1_024, 1_024, 0))
        assertEquals(1, artworkSampleSize(1_024, 1_024, -1))
    }

    @Test
    fun artTransitionDirections() {
        // Fresh user intent wins (swipe / buttons), even on a shuffle jump.
        assertEquals(1, artTransitionDirection(3, 7, 10, 1, 100))
        assertEquals(-1, artTransitionDirection(3, 7, 10, -1, 100))
        assertEquals(-1, artTransitionDirection(0, 9, 10, -1, 0))
        // Stale intent (Previous restarted the track) is ignored.
        assertEquals(1, artTransitionDirection(3, 4, 10, -1, 5_000))
        // No intent: auto-advance and shuffle jumps go forward,
        // an exact step back (incl. wrap) goes backward.
        assertEquals(1, artTransitionDirection(3, 4, 10, 0, 0))
        assertEquals(1, artTransitionDirection(9, 0, 10, 0, 0))
        assertEquals(1, artTransitionDirection(3, 8, 10, 0, 0))
        assertEquals(-1, artTransitionDirection(4, 3, 10, 0, 0))
        assertEquals(-1, artTransitionDirection(0, 9, 10, 0, 0))
        // Degenerate queues / unknown indices default to forward.
        assertEquals(1, artTransitionDirection(-1, 0, 10, 0, 0))
        assertEquals(1, artTransitionDirection(0, 0, 1, 0, 0))
        assertEquals(1, artTransitionDirection(0, 0, 0, 0, 0))
    }

    @Test
    fun playerExpandProgressMapping() {
        fun close(expected: Float, actual: Float) =
            assertTrue("$expected vs $actual", kotlin.math.abs(expected - actual) < 0.001f)
        // Endpoints: mini only -> full player.
        close(0.94f, playerTranslationFraction(0f))
        close(0f, playerTranslationFraction(1f))
        close(0.92f, playerScale(0f))
        close(1f, playerScale(1f))
        close(0f, playerAlpha(0f))
        // 2.0.19: travelling sheet is fully opaque whenever it
        // exists, so a pull-down reveals the library only above
        // the sheet, never through it or under a black layer.
        close(1f, playerAlpha(0.01f))
        close(1f, playerAlpha(0.5f))
        // 1.9.7: Android 11 (API 30) and older get the plain
        // immediate player; Android 12+ keep the morph.
        assertTrue(usePlainPlayerTransition(26))
        assertTrue(usePlainPlayerTransition(30))
        assertTrue(usePlainPlayerTransition(31))
        assertTrue(!usePlainPlayerTransition(32))
        assertTrue(!usePlainPlayerTransition(35))
        // 2.0.17 regression: no discontinuity at 0.98 (slow-pull
        // blink). Adjacent progress values differ only slightly.
        close(0.0188f, playerTranslationFraction(0.98f))
        close(0.9984f, playerScale(0.98f))
        close(1f, playerAlpha(0.98f))
        close(0.56f, playerCornerDp(0.98f))
        assertTrue(kotlin.math.abs(
            playerTranslationFraction(0.979f) -
                playerTranslationFraction(0.981f)) < 0.003f)
        close(1f, playerAlpha(1f))
        close(1f, miniPlayerAlpha(0f))
        close(0f, miniPlayerAlpha(1f))
        // 2.0.19: top bar reveals with the library early in a
        // pull-down, long before the bottom bar.
        close(0f, topBarAlpha(1f))
        close(0f, topBarAlpha(0.88f))
        close(0.5f, topBarAlpha(0.79f))
        close(1f, topBarAlpha(0.70f))
        close(1f, topBarAlpha(0f))
        close(0.72f, artScaleForExpand(0f))
        close(1f, artScaleForExpand(1f))
        close(28f, playerCornerDp(0f))
        close(0f, playerCornerDp(1f))
        // Out-of-range progress is clamped, never wild.
        close(0.94f, playerTranslationFraction(-2f))
        close(0f, playerTranslationFraction(3f))
        close(1f, playerAlpha(3f))
        close(0f, miniPlayerAlpha(3f))
        close(1f, artScaleForExpand(3f))
        // Monotonic through the travel.
        var prevTranslation = Float.MAX_VALUE
        var prevAlpha = -1f
        for (i in 0..10) {
            val p = i / 10f
            assertTrue(playerTranslationFraction(p) <= prevTranslation)
            assertTrue(playerAlpha(p) >= prevAlpha)
            prevTranslation = playerTranslationFraction(p)
            prevAlpha = playerAlpha(p)
        }
    }

    @Test
    fun gestureDirectionLock() {
        val slop = 24f
        // Below slop on both axes: not locked yet.
        assertEquals(GestureAxis.NONE, gestureAxis(10f, 12f, slop))
        assertEquals(GestureAxis.NONE, gestureAxis(0f, 0f, slop))
        // Diagonal artwork swipe (sideways with vertical drift):
        // horizontal owns it, so the cover moves and the song changes
        // instead of the scrolling content stealing the touch.
        assertEquals(GestureAxis.HORIZONTAL, gestureAxis(-80f, 45f, slop))
        assertEquals(GestureAxis.NONE, gestureAxis(70f, -60f, slop))
        // Downward tie/diagonal: pull-down owns it (2.0.18).
        assertEquals(GestureAxis.VERTICAL, gestureAxis(-50f, 50f, slop))
        assertEquals(GestureAxis.VERTICAL, gestureAxis(20f, 90f, slop))
        // Upward drag locks vertical too (2.0.25): slide up
        // anywhere opens the queue.
        assertEquals(GestureAxis.VERTICAL, gestureAxis(-30f, -80f, slop))
        assertEquals(GestureAxis.NONE, gestureAxis(50f, -50f, slop))
        // Slow-pull simulation: 2px local deltas, sheet follows each
        // time; root travel must still accumulate past threshold.
        var total = 0f; var progress = 1f
        repeat(60) {
            val sheet = sheetTravelPx(progress, progress - 2f / 1880f, 2000f)
            total += rootFingerDelta(0f, sheet)
            progress -= 2f / 1880f
        }
        assertEquals(120f, total, 1f)
        assertEquals(0.6f, pullProgress(0.7f, 0.1f), 0.001f)
        assertEquals(0f, pullProgress(0.2f, 0.5f), 0.001f)
        // Simulated swipe sequence: lock once, stays locked even if
        // later movement drifts the other way (axis is only chosen
        // while NONE in the detector; the pure rule agrees at lock).
        var axis = GestureAxis.NONE
        for ((dx, dy) in listOf(-8f to 5f, -30f to 18f, -75f to 40f)) {
            if (axis == GestureAxis.NONE) axis = gestureAxis(dx, dy, slop)
        }
        assertEquals(GestureAxis.HORIZONTAL, axis)
    }

    @Test
    fun artworkFitAndQueueDeleteSuccessor() {
        // Volume slider shown: cover keeps its full size.
        assertEquals(
            360f, playerArtworkHeightDp(360f, 800f, 488f, true), 0.01f
        )
        // Slider hidden: capped so two-line title + controls fit
        // with no scrolling; tall screens keep the full cover.
        assertEquals(
            312f, playerArtworkHeightDp(360f, 800f, 488f, false), 0.01f
        )
        assertEquals(
            360f, playerArtworkHeightDp(360f, 915f, 488f, false), 0.01f
        )
        assertEquals(
            160f, playerArtworkHeightDp(360f, 500f, 488f, false), 0.01f
        )
        // Deleting the playing song: next wins, then previous,
        // repeat-one self is not a successor, only song = none.
        assertEquals(3, queueRemovalSuccessor(5, 2, 3, 1))
        assertEquals(0, queueRemovalSuccessor(5, 2, 0, 1))
        assertEquals(1, queueRemovalSuccessor(3, 2, 2, 1))
        assertEquals(1, queueRemovalSuccessor(3, 2, -1, -1))
        assertEquals(0, queueRemovalSuccessor(2, 1, 1, 1))
        assertEquals(-1, queueRemovalSuccessor(1, 0, 0, 0))
        assertEquals(-1, queueRemovalSuccessor(0, -1, -1, -1))
    }

    @Test
    fun miniSwipeUpAndPullFraction() {
        val threshold = 36f
        assertTrue(miniSwipeUpOpens(-36f, 0f, threshold))
        assertTrue(miniSwipeUpOpens(-80f, 200f, threshold))
        assertTrue(miniSwipeUpOpens(-15f, -900f, threshold))
        assertFalse(miniSwipeUpOpens(-15f, -200f, threshold))
        assertFalse(miniSwipeUpOpens(50f, -2000f, threshold))
        assertFalse(miniSwipeUpOpens(0f, 0f, threshold))
        // 1.9.5 tap opens, swipe up opens, sideways/down do not.
        assertTrue(miniReleaseOpens(2f, -3f, 0f, 18f, threshold))
        assertTrue(miniReleaseOpens(0f, -80f, 0f, 18f, threshold))
        assertFalse(miniReleaseOpens(80f, 0f, 0f, 18f, threshold))
        assertFalse(miniReleaseOpens(0f, 80f, 0f, 18f, threshold))
        // Sheet follows the finger: half the full travel = 0.5.
        assertEquals(0f, pullTravelFraction(0f, 2000f), 0.001f)
        assertEquals(0.5f, pullTravelFraction(940f, 2000f), 0.001f)
        assertEquals(1f, pullTravelFraction(5000f, 2000f), 0.001f)
        assertEquals(0f, pullTravelFraction(100f, 0f), 0.001f)
    }

    @Test
    fun crossfadeAndSleepVolumeCurves() {
        // Off = full volume everywhere.
        assertEquals(1f, crossfadeVolumeFactor(0, 200_000, 0), 0.001f)
        // 4s crossfade: silent-ish at very start/end, full in middle.
        assertEquals(0f, crossfadeVolumeFactor(0, 200_000, 4_000), 0.001f)
        assertEquals(0.5f, crossfadeVolumeFactor(2_000, 200_000, 4_000), 0.01f)
        assertEquals(1f, crossfadeVolumeFactor(100_000, 200_000, 4_000), 0.001f)
        assertEquals(0.5f, crossfadeVolumeFactor(198_000, 200_000, 4_000), 0.01f)
        assertEquals(0f, crossfadeVolumeFactor(200_000, 200_000, 4_000), 0.001f)
        // Short track: window capped at a quarter, middle stays full.
        assertEquals(1f, crossfadeVolumeFactor(4_000, 8_000, 6_000), 0.001f)
        // Manual skip: short fade-in only.
        assertEquals(1f, crossfadeVolumeFactor(1_500, 200_000, 4_000, 1_000), 0.001f)
        // Sleep: full until last minute, then ramp to 0.
        assertEquals(1f, sleepFadeFactor(120_000, 1_800_000), 0.001f)
        assertEquals(0.5f, sleepFadeFactor(30_000, 1_800_000), 0.01f)
        assertEquals(0f, sleepFadeFactor(0, 1_800_000), 0.001f)
        // Short timer: last 10% window.
        assertEquals(1f, sleepFadeFactor(40_000, 300_000), 0.001f)
        assertEquals(0.5f, sleepFadeFactor(15_000, 300_000), 0.01f)
        // Combined owner multiplies and clamps.
        assertEquals(0.25f, combinedVolumeFactor(0.5f, 0.5f), 0.001f)
        assertEquals(1f, combinedVolumeFactor(2f, 1f), 0.001f)
    }

    @Test
    fun smartPlaylistRanking() {
        val stats = listOf(
            PlayStatInput(1, 5, 100), PlayStatInput(2, 9, 50),
            PlayStatInput(3, 9, 200), PlayStatInput(4, 0, 300),
            PlayStatInput(5, 1, 0)
        )
        // id 4 was played (lastPlayedAt set) with count left at 0 by
        // an older build: it must appear in Most played (1.9.2).
        assertEquals(listOf(3L, 2L, 1L, 4L, 5L), mostPlayedIds(stats))
        assertEquals(1, effectivePlayCount(PlayStatInput(4, 0, 300)))
        assertEquals(0, effectivePlayCount(PlayStatInput(6, 0, 0)))
        assertTrue(shouldRecordPlay(7L, 7L, 2))
        assertTrue(shouldRecordPlay(7L, 8L, 0))
        assertFalse(shouldRecordPlay(7L, 7L, 1))
        assertFalse(shouldRecordPlay(null, null, 2))
        assertEquals(listOf(4L, 3L, 1L, 2L), recentlyPlayedIds(stats))
        assertEquals(listOf(3L, 2L), mostPlayedIds(stats, limit = 2))
        assertTrue(mostPlayedIds(emptyList()).isEmpty())
    }

    @Test
    fun m3uExportFormat() {
        val text = buildM3u(listOf(
            M3uEntry("আমি চিনি গো", "Kishore Kumar", 168_000,
                "/storage/Music/ami.mp3"),
            M3uEntry("Line\nBreak", "", 0, "content://media/1")
        ))
        assertTrue(text.startsWith("#EXTM3U\n"))
        assertTrue(text.contains("#EXTINF:168,Kishore Kumar - আমি চিনি গো"))
        assertTrue(text.contains("/storage/Music/ami.mp3"))
        assertTrue(text.contains("#EXTINF:0,Line Break"))
        assertFalse(text.contains("Line\nBreak"))
    }

    @Test
    fun duplicateGrouping() {
        val inputs = listOf(
            DuplicateInput(1, "Ami Chini Go!", "Kishore Kumar", 168_000, 5_000),
            DuplicateInput(2, "ami chini go", "kishore kumar", 168_900, 9_000),
            DuplicateInput(3, "Ami Chini Go", "Other Artist", 168_000, 7_000),
            DuplicateInput(4, "Unique", "Kishore Kumar", 100_000, 1_000)
        )
        val groups = duplicateGroups(inputs)
        assertEquals(1, groups.size)
        // Biggest file first = the copy to keep.
        assertEquals(listOf(2L, 1L), groups[0].map { it.songId })
        assertEquals("ami chini go", normalizeForDuplicate(" Ami--Chini  Go! "))
    }

    @Test
    fun lyricTimingAndQueueRules() {
        val synced = listOf(
            LyricLine(0, "intro"), LyricLine(10_000, "a"),
            LyricLine(20_000, "b")
        )
        assertTrue(lyricsAreSynced(synced))
        assertEquals(0, currentLyricIndex(synced, 5_000))
        assertEquals(1, currentLyricIndex(synced, 10_000))
        assertEquals(2, currentLyricIndex(synced, 99_000))
        val plain = listOf(LyricLine(0, "a"), LyricLine(0, "b"))
        assertFalse(lyricsAreSynced(plain))
        assertEquals(-1, currentLyricIndex(plain, 50_000))
        // Queue reorder + swipe-remove protection.
        assertEquals(listOf(1, 3, 2, 4), movedOrder(listOf(1, 2, 3, 4), 2, 1))
        assertEquals(listOf(1, 2), movedOrder(listOf(1, 2), 5, 0))
        assertFalse(canSwipeRemoveQueueRow(2, 2, 5))
        assertTrue(canSwipeRemoveQueueRow(3, 2, 5))
        assertFalse(canSwipeRemoveQueueRow(9, 2, 5))
        // Queue row identity (1.6.1): key follows the ENTRY when
        // indices shift after a removal, so a dismissed row's
        // state can never land on the next song (blank rows).
        assertEquals(queueEntryKey(7L, 42L, 3), queueEntryKey(7L, 42L, 2))
        // Same song queued twice = two different entries/keys.
        assertFalse(queueEntryKey(7L, 42L, 3) == queueEntryKey(8L, 42L, 4))
        // Legacy entries without an id still get distinct keys.
        assertFalse(queueEntryKey(0L, 42L, 3) == queueEntryKey(0L, 42L, 4))
        // Drag-reorder target/shift (1.6.1): list not mutated
        // mid-drag; rows between from and target shift one row.
        // Live crossing: midpoint swaps, residual stays under finger.
        assertEquals(0 to 30f, queueDragCrossing(0, 30f, 100f, 10))
        assertEquals(1 to -40f, queueDragCrossing(0, 60f, 100f, 10))
        assertEquals(3 to -40f, queueDragCrossing(0, 260f, 100f, 10))
        assertEquals(9 to 50f, queueDragCrossing(0, 5000f, 100f, 10))
        assertEquals(0 to -50f, queueDragCrossing(2, -5000f, 100f, 10))
        assertEquals(1 to 40f, queueDragCrossing(2, -60f, 100f, 10))
        assertEquals(0 to 0f, queueDragCrossing(0, 10f, 0f, 10))
        // Native queue gestures (2.0.13): one explicit state
        // machine, because a clickable row descendant suppresses
        // ListView item click/long-click entirely.
        assertEquals(NativeQueueGesture.TAP,
            nativeQueueGestureOutcome(3, 3, 2f, 3f, 120, 24f, 350, false, false))
        assertEquals(NativeQueueGesture.SCROLL,
            nativeQueueGestureOutcome(3, 5, 0f, 90f, 120, 24f, 350, false, false))
        assertEquals(NativeQueueGesture.DRAG,
            nativeQueueGestureOutcome(3, 6, 0f, 200f, 900, 24f, 350, true, false))
        assertEquals(NativeQueueGesture.NONE,
            nativeQueueGestureOutcome(3, 3, 0f, 0f, 900, 24f, 350, false, false))
        assertEquals(NativeQueueGesture.NONE,
            nativeQueueGestureOutcome(3, 4, 0f, 0f, 100, 24f, 350, false, false))
        assertEquals(NativeQueueGesture.NONE,
            nativeQueueGestureOutcome(3, 3, 0f, 0f, 100, 24f, 350, false, true))
        // Section swap: rows are now(0) header(-1) next(1)x3
        // header(-1) earlier(2)x2, order = original indices.
        val order = listOf(2, -1, 3, 4, 5, -1, 0, 1)
        val sections = listOf(0, -1, 1, 1, 1, -1, 2, 2)
        assertEquals(listOf(2, -1, 4, 5, 3, -1, 0, 1) to 4,
            nativeQueueSectionSwap(order, sections, 2, 4))
        // Never crosses a header into another section.
        assertEquals(listOf(2, -1, 4, 5, 3, -1, 0, 1) to 4,
            nativeQueueSectionSwap(order, sections, 2, 7))
        assertEquals(order to 2,
            nativeQueueSectionSwap(order, sections, 2, 0))
        // Now-playing row is never draggable.
        assertEquals(order to 0,
            nativeQueueSectionSwap(order, sections, 0, 3))
        // Earlier section reorders within itself.
        assertEquals(listOf(2, -1, 3, 4, 5, -1, 1, 0) to 7,
            nativeQueueSectionSwap(order, sections, 6, 7))
        // Drag commit (2.0.14): display now/next/earlier must
        // commit as physical earlier/now/next, keeping the
        // dragged next-up order (4,5,3) and earlier order.
        assertEquals(listOf(0, 1, 2, 4, 5, 3),
            nativeQueueCommitOrder(
                listOf(2, -1, 4, 5, 3, -1, 0, 1), sections))
        assertEquals(listOf(1, 0, 2, 3, 4, 5),
            nativeQueueCommitOrder(
                listOf(2, -1, 3, 4, 5, -1, 1, 0), sections))
        assertEquals(emptyList<Int>(),
            nativeQueueCommitOrder(listOf(1, 0), listOf(1)))
        // Reorder moves start from identity, not the target
        // order (the snap-back bug): applying them to
        // [0,1,2,3,4,5] must yield the target permutation.
        fun applied(target: List<Int>): List<Int> {
            val cur = target.indices.toMutableList()
            for ((from, to) in queueReorderMoves(target)) {
                cur.add(to, cur.removeAt(from))
            }
            return cur
        }
        assertEquals(listOf(0, 1, 2, 4, 5, 3),
            applied(listOf(0, 1, 2, 4, 5, 3)))
        assertEquals(listOf(5, 4, 3, 2, 1, 0),
            applied(listOf(5, 4, 3, 2, 1, 0)))
        assertEquals(emptyList<Pair<Int, Int>>(),
            queueReorderMoves(listOf(0, 1, 2)))
        assertEquals(emptyList<Pair<Int, Int>>(),
            queueReorderMoves(listOf(0, 0, 2)))
        assertTrue(queueReorderMoves(listOf(0, 2, 1)).isNotEmpty())
    }

    @Test
    fun m3uImportParsing() {
        // BOM + CRLF + EXTINF duration/artist-title + directives.
        val text = "\uFEFF#EXTM3U\r\n" +
            "#EXTINF:168,Kishore Kumar - আমি চিনি গো\r\n" +
            "/storage/emulated/0/Music/ami.mp3\r\n" +
            "#EXTGRP:Favourites\r\n" +
            "#EXTINF:200.5,Other Artist – En Dash Song\n" +
            "relative/path/song.flac\n" +
            // No EXTINF: bare path line.
            "C:\\Music\\Bare Song.mp3\n" +
            // EXTINF with attributes and no artist separator.
            "#EXTINF:-1 tvg-id=\"x,y\" group-title=\"Music\",Just A Title\n" +
            "content://media/external/audio/media/42\n" +
            // Dangling EXTINF at end of file is dropped.
            "#EXTINF:100,Ghost - Never Lands\n"
        val entries = parseM3u(text)
        assertEquals(4, entries.size)
        assertEquals("আমি চিনি গো", entries[0].title)
        assertEquals("Kishore Kumar", entries[0].artist)
        assertEquals(168_000L, entries[0].durationMs)
        assertEquals("/storage/emulated/0/Music/ami.mp3", entries[0].location)
        assertEquals("En Dash Song", entries[1].title)
        assertEquals("Other Artist", entries[1].artist)
        assertEquals(200_500L, entries[1].durationMs)
        assertEquals("", entries[2].title)
        assertEquals("C:\\Music\\Bare Song.mp3", entries[2].location)
        assertEquals("Bare Song", m3uEntryLabel(entries[2]))
        assertEquals("Just A Title", entries[3].title)
        assertEquals("", entries[3].artist)
        assertEquals(0L, entries[3].durationMs)
        // Empty / directive-only files parse to no entries.
        assertTrue(parseM3u("").isEmpty())
        assertTrue(parseM3u("#EXTM3U\n\n#EXTINF:10,A - B\n").isEmpty())
    }

    @Test
    fun m3uImportDecoding() {
        val body = "#EXTM3U\n#EXTINF:10,A - B\n/song.mp3\n"
        val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) +
            body.toByteArray(Charsets.UTF_8)
        assertEquals(body, decodeM3uBytes(utf8Bom))
        assertEquals(body, decodeM3uBytes(body.toByteArray(Charsets.UTF_8)))
        val utf16 = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) +
            body.toByteArray(Charsets.UTF_16LE)
        assertEquals(body, decodeM3uBytes(utf16))
        assertEquals(1, parseM3u(decodeM3uBytes(utf16)).size)
    }

    @Test
    fun m3uImportMatching() {
        val library = listOf(
            M3uLibrarySong(1, "Ami Chini Go", "Kishore Kumar", 168_000,
                "/storage/Music/ami.mp3", "content://media/external/audio/media/1"),
            // Same filename in another folder: exact path must win,
            // and filename-only matching must use the label to choose.
            M3uLibrarySong(2, "Ami Chini Go (Live)", "Other Artist", 300_000,
                "/storage/Other/ami.mp3", "content://media/external/audio/media/2"),
            M3uLibrarySong(3, "Blue Sky", "The Band", 200_000,
                "/storage/Music/Blue Sky.flac",
                "content://media/external/audio/media/3"),
            M3uLibrarySong(4, "Solo Title", "Someone", 100_000,
                "/storage/Music/track04.mp3",
                "content://media/external/audio/media/4")
        )
        val entries = listOf(
            // 1. Exact path beats the same-filename song.
            M3uEntry("Wrong Label", "Nobody", 0, "/storage/Music/ami.mp3"),
            // 2. Filename, case-insensitive, Windows separators; the
            // EXTINF label picks between the two ami.mp3 copies.
            M3uEntry("Ami Chini Go (Live)", "Other Artist", 0,
                "D:\\Songs\\AMI.MP3"),
            // file:// URI with percent-encoding -> exact path.
            M3uEntry("", "", 0, "file:///storage/Music/Blue%20Sky.flac"),
            // Exact content URI (our own export fallback).
            M3uEntry("", "", 0, "content://media/external/audio/media/4"),
            // 3. Normalised title+artist (punctuation/case differ).
            M3uEntry("blue sky!", "THE BAND", 0, "/elsewhere/renamed.xyz"),
            // Title only when no artist is named.
            M3uEntry("Solo Title", "", 0, "/elsewhere/whatever.xyz"),
            // Duplicate of the first entry: order + duplicates kept.
            M3uEntry("Wrong Label", "Nobody", 0, "/storage/Music/ami.mp3"),
            // Unmatched.
            M3uEntry("Missing Song", "Ghost", 0, "/nowhere/missing.mp3")
        )
        val matches = matchM3uEntries(entries, library)
        assertEquals(
            listOf(1L, 2L, 3L, 4L, 3L, 4L, 1L, null),
            matches.map { it.songId }
        )
        // Round trip: our export parses and matches back by path.
        val exported = buildM3u(listOf(
            M3uEntry("Ami Chini Go", "Kishore Kumar", 168_000,
                "/storage/Music/ami.mp3"),
            M3uEntry("Blue Sky", "The Band", 200_000,
                "/storage/Music/Blue Sky.flac")
        ))
        assertEquals(
            listOf(1L, 3L),
            matchM3uEntries(parseM3u(exported), library).map { it.songId }
        )
        // Empty library matches nothing.
        assertTrue(matchM3uEntries(entries, emptyList())
            .all { it.songId == null })
    }

    @Test
    fun m3uImportNaming() {
        assertEquals("My Favourites",
            playlistNameFromFileName("My Favourites.m3u"))
        assertEquals("Road Trip",
            playlistNameFromFileName("/storage/Download/Road Trip.M3U8"))
        assertEquals("Imported playlist", playlistNameFromFileName(null))
        assertEquals("Imported playlist", playlistNameFromFileName(".m3u"))
        assertEquals("New", uniquePlaylistName("New", listOf("Old")))
        assertEquals("Mix (2)",
            uniquePlaylistName("Mix", listOf("mix", "Other")))
        assertEquals("Mix (3)",
            uniquePlaylistName("Mix", listOf("Mix", "Mix (2)")))
    }

    @Test
    fun pagerNeighboursFullyOffScreenAtRest() {
        // Device-density maths: 1080px screen, 24dp padding each
        // side at density 2.75 -> viewport = 1080 - 132 = 948px.
        // Cover fills the viewport, gap 16dp = 44px.
        val viewport = 948f
        val cover = viewport
        val gap = 44f
        assertFalse(pagerNeighbourVisibleAtRest(viewport, cover, gap))
        // Next cover starts a full gap beyond the right edge;
        // previous cover ends a full gap before the left edge.
        assertEquals(viewport + gap, pagerCoverLeftPx(1, cover, gap, 0f), 0.01f)
        assertEquals(
            -gap,
            pagerCoverLeftPx(-1, cover, gap, 0f) + cover, 0.01f
        )
        // No shadow is drawn on pager covers (1.6.0), so nothing
        // can blur across that gap into the viewport at rest.
        // During a drag the neighbour enters exactly with the
        // finger: 100px drag -> next cover 100px into view.
        assertEquals(
            viewport + gap - 100f,
            pagerCoverLeftPx(1, cover, gap, -100f), 0.01f
        )
        // The old 94%-width cover DID peek at rest (regression).
        assertTrue(
            pagerNeighbourVisibleAtRest(viewport, viewport * 0.94f, gap)
        )
    }

    @Test
    fun backgroundTransitionIsOneSecondAndQueueSections() {
        // 1.6.4: every background blend runs exactly 1s together.
        assertEquals(1000, BACKGROUND_TRANSITION_MS)
        // Vivid 1.6.2 stops restored: a muted art colour still
        // gets saturation boosted to at least 0.75 (dark) /
        // 0.70 (light), never capped at 1.6.3's 0.60/0.50.
        val muted = 0xFF808080.toInt()
        // 1.9.5 muted: saturation capped, lightness dark top->bottom.
        assertTrue(hslOf(vividArtStop(muted, true, 0))[1] <= 0.46f)
        assertTrue(hslOf(vividArtStop(muted, true, 0))[2] > hslOf(vividArtStop(muted, true, 2))[2])
        // Queue sections: now playing pinned, next up after it,
        // played earlier before it.
        assertEquals(listOf(3, 4, 5), queueNextUpIndices(6, 2))
        assertEquals(listOf(0, 1), queueEarlierIndices(6, 2))
        assertEquals(emptyList<Int>(), queueNextUpIndices(6, 5))
        assertEquals(emptyList<Int>(), queueEarlierIndices(6, 0))
        assertEquals(emptyList<Int>(), queueNextUpIndices(0, -1))
        // Committing a Next-up reorder keeps earlier + current
        // in place; a stale/invalid order falls back to identity
        // so no entry is dropped or duplicated.
        assertEquals(
            listOf(0, 1, 2, 5, 3, 4),
            fullQueueOrderAfterNextReorder(6, 2, listOf(5, 3, 4))
        )
        assertEquals(
            listOf(0, 1, 2, 3, 4, 5),
            fullQueueOrderAfterNextReorder(6, 2, listOf(3, 3, 4))
        )
        assertEquals(
            listOf(0, 1, 2, 3, 4, 5),
            fullQueueOrderAfterNextReorder(6, 2, listOf(3, 4))
        )
        // Play next lands immediately after the playing song
        // from either side; the playing song itself stays.
        assertEquals(3, playNextTargetIndex(5, 2))
        assertEquals(2, playNextTargetIndex(0, 2))
        assertEquals(2, playNextTargetIndex(2, 2))
        // Edge auto-scroll: still in the middle, ramps at edges.
        assertEquals(
            0f, queueEdgeScrollSpeedPxPerSec(500f, 1000f, 100f, 800f)
        )
        assertTrue(
            queueEdgeScrollSpeedPxPerSec(0f, 1000f, 100f, 800f) < -700f
        )
        assertTrue(
            queueEdgeScrollSpeedPxPerSec(1000f, 1000f, 100f, 800f) > 700f
        )
        assertEquals(
            0f, queueEdgeScrollSpeedPxPerSec(0f, 0f, 100f, 800f)
        )
    }


    @Test
    fun bulkAddToPlaylistDedupesAndKeepsOrder() {
        // Displayed order kept; songs already in the playlist and
        // repeats inside the folder/album are skipped once each.
        val plan = planBulkPlaylistAdd(
            candidateIds = listOf(5L, 2L, 9L, 2L, 7L),
            existingIds = listOf(9L, 1L)
        )
        assertEquals(listOf(5L, 2L, 7L), plan.songIdsToAdd)
        assertEquals(2, plan.skippedCount)
        // Empty folder/album and all-already-there both add nothing.
        assertEquals(
            BulkPlaylistAdd(emptyList(), 0),
            planBulkPlaylistAdd(emptyList(), listOf(1L))
        )
        assertEquals(
            BulkPlaylistAdd(emptyList(), 2),
            planBulkPlaylistAdd(listOf(1L, 2L), listOf(2L, 1L, 1L))
        )
        // New playlist (nothing existing): distinct, in order.
        assertEquals(
            listOf(3L, 1L),
            planBulkPlaylistAdd(listOf(3L, 1L, 3L), emptyList()).songIdsToAdd
        )
        assertEquals(
            "Added 12 songs to \u201cRoad\u201d (3 already there)",
            bulkPlaylistAddMessage(12, 3, "Road")
        )
        assertEquals(
            "Added 1 song to \u201cRoad\u201d",
            bulkPlaylistAddMessage(1, 0, "Road")
        )
        assertEquals(
            "Added 0 songs to \u201cRoad\u201d (4 already there)",
            bulkPlaylistAddMessage(0, 4, "Road")
        )
    }


    @Test
    fun batchSelectionToggleSelectAllAndOrder() {
        val ids = listOf(10L, 20L, 10L, 30L) // duplicate entry kept apart
        var selected = emptySet<String>()
        // Long-press enters with that row; taps toggle.
        selected = toggleSelection(selected, selectionKey(2, 10L))
        selected = toggleSelection(selected, selectionKey(0, 10L))
        assertEquals(2, selected.size)
        selected = toggleSelection(selected, selectionKey(2, 10L))
        assertEquals(setOf(selectionKey(0, 10L)), selected)
        // Actions always run in displayed order, not tap order.
        val tapped = setOf(
            selectionKey(3, 30L), selectionKey(0, 10L), selectionKey(2, 10L)
        )
        assertEquals(listOf(0, 2, 3), selectedIndicesInOrder(tapped, ids))
        // Select all covers every row incl. the duplicate entry.
        assertEquals(4, selectAllKeys(ids).size)
        assertEquals(
            listOf(0, 1, 2, 3),
            selectedIndicesInOrder(selectAllKeys(ids), ids)
        )
        // Stale keys from a previous list are ignored; clear = empty.
        assertEquals(
            emptyList<Int>(),
            selectedIndicesInOrder(setOf("9:99", "0:77"), ids)
        )
        assertEquals(
            emptyList<Int>(),
            selectedIndicesInOrder(emptySet(), ids)
        )
    }

    @Test
    fun playlistEntryOrderDefaultsAppendAndCleanup() {
        // Default = old pinned layout.
        assertEquals(
            listOf("liked", "most", "recent", "user:1", "user:2"),
            playlistEntryOrder(emptyList(), listOf(1L, 2L))
        )
        // Saved order wins; smart entries can sit anywhere.
        assertEquals(
            listOf("user:2", "recent", "liked", "most", "user:1"),
            playlistEntryOrder(
                listOf("user:2", "recent", "liked", "most", "user:1"),
                listOf(1L, 2L)
            )
        )
        // New playlist appends at the end.
        assertEquals(
            listOf("recent", "liked", "most", "user:1", "user:9"),
            playlistEntryOrder(
                listOf("recent", "liked", "most", "user:1"),
                listOf(1L, 9L)
            )
        )
        // Deleted playlist dropped, duplicates removed, junk ignored.
        assertEquals(
            listOf("most", "liked", "recent", "user:1"),
            playlistEntryOrder(
                listOf("most", "user:7", "most", "junk", "liked"),
                listOf(1L)
            )
        )
        // No user playlists: just the three built-ins, saved order.
        assertEquals(
            listOf("recent", "most", "liked"),
            playlistEntryOrder(listOf("recent", "most", "liked"), emptyList())
        )
        // Persist round-trip.
        val order = listOf("user:3", "liked", "recent", "most")
        assertEquals(order, parsePlaylistEntryOrder(serializePlaylistEntryOrder(order)))
        assertEquals(emptyList<String>(), parsePlaylistEntryOrder(null))
        assertEquals(emptyList<String>(), parsePlaylistEntryOrder(""))
        // Keys.
        assertEquals("user:42", userPlaylistKey(42L))
        assertEquals(42L, userPlaylistIdFromKey("user:42"))
        assertEquals(null, userPlaylistIdFromKey(PLAYLIST_KEY_LIKED))
        assertEquals(null, userPlaylistIdFromKey("user:abc"))
        assertEquals("liked", PLAYLIST_KEY_LIKED)
        assertEquals("most", PLAYLIST_KEY_MOST)
        assertEquals("recent", PLAYLIST_KEY_RECENT)
        // Move up/down, clamped at both ends, unknown key no-op.
        val base = listOf("liked", "most", "recent", "user:1")
        assertEquals(
            listOf("most", "liked", "recent", "user:1"),
            movePlaylistEntry(base, "liked", 1)
        )
        assertEquals(
            listOf("liked", "recent", "most", "user:1"),
            movePlaylistEntry(base, "recent", -1)
        )
        assertEquals(base, movePlaylistEntry(base, "liked", -1))
        assertEquals(base, movePlaylistEntry(base, "user:1", 1))
        assertEquals(base, movePlaylistEntry(base, "user:99", 1))
    }


    @Test
    fun playlistRowHeightGrowsWithFontScale() {
        // 1.6.7: fixed 76dp clipped the first card title.
        assertEquals(88f, playlistRowHeightDp(1f), 0.01f)
        assertEquals(88f, playlistRowHeightDp(0.85f), 0.01f)
        assertEquals(105.6f, playlistRowHeightDp(1.2f), 0.01f)
        // Capped so drag crossing stays predictable.
        assertEquals(118.8f, playlistRowHeightDp(1.5f), 0.01f)
    }


    @Test
    fun albumGridColumnsPortraitAndWide() {
        assertEquals(2, albumGridColumns(360f))
        assertEquals(2, albumGridColumns(599f))
        assertEquals(3, albumGridColumns(600f))
        assertEquals(3, albumGridColumns(900f))
    }

    @Test
    fun playlistGridDragCrossingMovesAndClamps() {
        // Right past midpoint: pos 0 -> 1, residual shrinks.
        val r = playlistGridDragCrossing(0, 60f, 0f, 100f, 160f, 2, 7)
        assertEquals(1, r.first)
        assertEquals(-40f, r.second, 0.01f)
        // Down a row: pos 0 -> 2.
        assertEquals(2, playlistGridDragCrossing(0, 0f, 90f, 100f, 160f, 2, 7).first)
        // Diagonal: pos 1 -> 2 (row+1, col-1).
        assertEquals(2, playlistGridDragCrossing(1, -60f, 90f, 100f, 160f, 2, 7).first)
        // Clamp at ends / last partial row.
        assertEquals(0, playlistGridDragCrossing(0, -500f, -500f, 100f, 160f, 2, 7).first)
        assertEquals(6, playlistGridDragCrossing(5, 500f, 500f, 100f, 160f, 2, 7).first)
        // Small drag stays.
        assertEquals(3, playlistGridDragCrossing(3, 20f, 30f, 100f, 160f, 2, 7).first)
    }

    @Test
    fun tabPagerScrollGuard() {
        // Free to swipe between tabs normally.
        assertEquals(true, tabPagerScrollEnabled(false, false))
        // Locked during batch selection or drag-reorder.
        assertEquals(false, tabPagerScrollEnabled(true, false))
        assertEquals(false, tabPagerScrollEnabled(false, true))
        assertEquals(false, tabPagerScrollEnabled(true, true))
    }

    @Test
    fun appVersionLabelUsesInstalledVersion() {
        assertEquals(
            "Music 1.8.0 (build 35)", appVersionLabel("1.8.0", 35)
        )
        assertEquals(
            "Music 2.0 (build 40)", appVersionLabel(" 2.0 ", 40)
        )
        assertEquals("Music (build 34)", appVersionLabel(null, 34))
        assertEquals("Music (build 34)", appVersionLabel(" ", 34))
    }

    @Test
    fun collageCoverKeysDistinctFirstFour() {
        assertEquals(
            listOf("a", "b", "c", "d"),
            collageCoverKeys(listOf("a", "b", "a", "c", "d", "e"))
        )
        assertEquals(listOf("a"), collageCoverKeys(listOf("a", "a")))
        assertEquals(emptyList<String>(), collageCoverKeys(emptyList()))
        assertEquals(
            listOf("a", "b"),
            collageCoverKeys(listOf("a", "b", "c"), max = 2)
        )
    }

    @Test
    fun dynamicAccentSameHueLighterInDark() {
        // Deep red cover (Sathi's screenshot): accent stays red
        // family, lighter, strong contrast on the deep stop.
        val art = 0xFF8B0000.toInt()
        val accent = dynamicAccentArgb(art, darkBackground = true)
        val hueDiff = kotlin.math.abs(hslOf(accent)[0] - hslOf(art)[0])
        assertTrue(hueDiff < 20f || hueDiff > 340f)
        assertTrue(hslOf(accent)[2] > hslOf(art)[2])
        assertTrue(contrastRatio(accent, vividArtStop(art, true, 1)) >= 4.5)
        // Blue cover stays blue, never wallpaper purple/red.
        val blue = dynamicAccentArgb(0xFF0D47A1.toInt(), true)
        assertTrue(hslOf(blue)[0] in 190f..240f)
        // Grey cover gets a neutral accent.
        assertEquals(0xFFF2F2F2.toInt(),
            dynamicAccentArgb(0xFF808080.toInt(), true))
        // Light appearance: deeper accent, still same hue.
        val light = dynamicAccentArgb(art, darkBackground = false)
        assertTrue(hslOf(light)[2] < 0.6f)
        assertTrue(contrastRatio(light, vividArtStop(art, false, 1)) >= 4.5)
    }

    @Test
    fun shuffledNextUpKeepsCurrentAndEarlier() {
        val order = shuffledNextUpOrder(10, 3, seed = 42L)
        assertEquals(listOf(0, 1, 2, 3), order.take(4))
        assertEquals((4..9).toSet(), order.drop(4).toSet())
        assertEquals((0..9).toList(), shuffledNextUpOrder(10, 9, 1L))
        assertEquals(emptyList<Int>(), shuffledNextUpOrder(0, 0, 1L))
    }

    @Test
    fun smartContinueArtistAlbumFolderOrder() {
        val last = SmartContinueSong(1, "Arijit", "AlbumX", "Hindi")
        val library = listOf(
            last,
            SmartContinueSong(2, "Other", "Other", "Hindi"),
            SmartContinueSong(3, "arijit", "Other", "Else"),
            SmartContinueSong(4, "Other", "AlbumX", "Else"),
            SmartContinueSong(5, "Nobody", "None", "Nowhere"),
            SmartContinueSong(6, "Arijit", "AlbumX", "Hindi")
        )
        // 6 already queued, 1 is last, 5 unrelated.
        assertEquals(
            listOf(3L, 4L, 2L),
            smartContinueIds(library, last, queueIds = listOf(1L, 6L))
        )
        assertEquals(
            emptyList<Long>(),
            smartContinueIds(library, null, emptyList())
        )
    }

    @Test
    fun duplicateAndSourceLabel() {
        assertTrue(isAlreadyInQueue(listOf(1L, 2L), 2L))
        assertEquals(false, isAlreadyInQueue(listOf(1L), 9L))
        assertEquals("Playlist \u2022 Hindi Hits",
            queueSourceLabel("Playlist", "Hindi Hits"))
        assertEquals("Songs", queueSourceLabel("Songs"))
        assertEquals("Songs", queueSourceLabel("Songs", "  "))
    }

    @Test
    fun pauseIconFollowsIntendedState() {
        // Paused + buffering during song change: triangle stays.
        assertEquals(false, showPauseIcon(false, false))
        assertEquals(true, showPauseIcon(true, false))
        assertEquals(false, showPauseIcon(true, true))
    }

    @Test
    fun playlistImportValidation() {
        assertTrue(isPlaylistFileName("Hindi.m3u"))
        assertTrue(isPlaylistFileName("list.M3U8"))
        assertEquals(false, isPlaylistFileName("photo.jpg"))
        assertTrue(looksLikePlaylistContent("#EXTM3U\n#EXTINF:10,A - B\n/song.mp3"))
        assertTrue(looksLikePlaylistContent("/music/song.flac"))
        assertEquals(false, looksLikePlaylistContent("hello world"))
        assertEquals(
            listOf("audio/x-mpegurl", "application/vnd.apple.mpegurl",
                "audio/mpegurl", "application/x-mpegurl"),
            PLAYLIST_IMPORT_MIME_TYPES.toList()
        )
    }

    @Test
    fun recentlyAddedAndPinnedOrder() {
        val now = 100L * 86400
        val songs = listOf(
            DatedSong(1, now - 86400), DatedSong(2, now - 40L * 86400),
            DatedSong(3, now - 3600)
        )
        assertEquals(listOf(3L, 1L), recentlyAddedIds(songs, now, 7))
        assertEquals(listOf(3L, 1L), recentlyAddedIds(songs, now, 30))
        assertEquals(
            listOf("b", "a", "c"),
            pinnedPlaylistOrder(listOf("a", "b", "c"), setOf("b"))
        )
        // Recently added is its own card, not a reorderable entry.
        assertTrue(
            !playlistEntryOrder(emptyList(), emptyList())
                .contains(PLAYLIST_KEY_ADDED)
        )
    }

    @Test
    fun replayGainAndNormalization() {
        assertEquals(-6.5f, parseReplayGainDb(
            "REPLAYGAIN_TRACK_GAIN = -6.50 dB")!!, 0.01f)
        assertEquals(3f, parseReplayGainDb(
            "replaygain_track_gain: +3.00 dB")!!, 0.01f)
        assertEquals(null, parseReplayGainDb("no gain here"))
        assertEquals(1f, normalizationFactor(null), 0.001f)
        assertTrue(normalizationFactor(-6f) in 0.45f..0.55f)
        assertTrue(normalizationFactor(20f) <= 2f)
        // Quiet song gains, loud song reduced, peak protected.
        assertTrue(approxLoudnessGainDb(-30f, -10f) > 0f)
        assertTrue(approxLoudnessGainDb(-10f, -1f) < 0f)
    }

    @Test
    fun abSleepLyricsSettingsBackup() {
        assertTrue(abLoopShouldSeek(5000, 1000, 5000))
        assertEquals(false, abLoopShouldSeek(4000, 1000, 5000))
        assertTrue(sleepShouldPause(SleepMode.END_OF_SONG, false, true))
        assertEquals(false,
            sleepShouldPause(SleepMode.END_OF_QUEUE, false, true))
        assertTrue(sleepShouldPause(SleepMode.END_OF_QUEUE, true, true))
        assertEquals(
            "bandhu chol",
            lyricSnippet(listOf(LyricLine(0, "Bandhu Chol")), "bandhu")
                ?.lowercase()
        )
        assertTrue(settingsSectionVisible("gapless", "playback gapless"))
        assertEquals(false, settingsSectionVisible("xyz", "playback"))
        assertTrue(settingsSectionVisible("", "anything"))
        assertTrue(isMusicBackup(
            "{\"app\":\"com.localwave.player\",\"backupVersion\":1}"
        ))
        assertEquals(false, isMusicBackup("{}"))
        assertEquals("a\\\"b", jsonEscape("a\"b"))
    }

    @Test
    fun widgetThemeAndTagEditAndPickers191() {
        assertTrue(widgetThemeWriteAccepted(null, "song:2|DYNAMIC|true"))
        assertTrue(widgetThemeWriteAccepted("song:2|DYNAMIC|true", "song:2|DYNAMIC|true"))
        assertEquals(false, widgetThemeWriteAccepted("song:2|DYNAMIC|true", "song:1|DYNAMIC|true"))
        assertEquals(listOf("a", "B", "c"),
            replaceById(listOf("a", "b", "c"), 2L, { it[0].code.toLong() - 96 }, "B"))
        assertTrue(PLAYLIST_IMPORT_MIME_TYPES.contains("audio/mpegurl"))
        assertEquals(listOf("application/json"), BACKUP_IMPORT_MIME_TYPES.toList())
    }

    @Test
    fun widgetResponsiveVariants193() {
        // Other-phone screenshot: large shuffle/repeat clipped,
        // compact previous squeezed. Narrow bounds must hide the
        // secondary controls and always fit prev/play/next.
        val largeNarrow = widgetPlan(WidgetKind.LARGE, 260, 110)
        assertEquals(WidgetVariant.LARGE_NARROW, largeNarrow.variant)
        assertEquals(false, largeNarrow.showHeart)
        assertEquals(false, largeNarrow.showShuffleRepeat)
        assertTrue(largeNarrow.requiredWidthDp <= 260)
        val largeMedium = widgetPlan(WidgetKind.LARGE, 320, 120)
        assertEquals(WidgetVariant.LARGE_MEDIUM, largeMedium.variant)
        assertTrue(largeMedium.showHeart)
        assertEquals(false, largeMedium.showShuffleRepeat)
        assertTrue(largeMedium.requiredWidthDp <= 320)
        val largeFull = widgetPlan(WidgetKind.LARGE, 380, 140)
        assertEquals(WidgetVariant.LARGE_FULL, largeFull.variant)
        assertTrue(largeFull.showHeart && largeFull.showShuffleRepeat)
        assertTrue(largeFull.requiredWidthDp <= 380)
        // Wide but short large widget still drops to narrow.
        assertEquals(
            WidgetVariant.LARGE_NARROW,
            widgetPlan(WidgetKind.LARGE, 380, 80).variant
        )
        // Unknown bounds (launcher reports none) never clip.
        assertEquals(
            WidgetVariant.LARGE_NARROW,
            widgetPlan(WidgetKind.LARGE, 0, 0).variant
        )
        assertEquals(
            WidgetVariant.COMPACT_NARROW,
            widgetPlan(WidgetKind.COMPACT, 0, 0).variant
        )
        val compactNarrow = widgetPlan(WidgetKind.COMPACT, 240, 60)
        assertEquals(WidgetVariant.COMPACT_NARROW, compactNarrow.variant)
        assertEquals(false, compactNarrow.showHeart)
        assertTrue(compactNarrow.requiredWidthDp <= 240)
        val compactMedium = widgetPlan(WidgetKind.COMPACT, 300, 60)
        assertEquals(WidgetVariant.COMPACT_MEDIUM, compactMedium.variant)
        assertEquals(false, compactMedium.showHeart)
        assertTrue(compactMedium.requiredWidthDp <= 300)
        val compactFull = widgetPlan(WidgetKind.COMPACT, 360, 60)
        assertEquals(WidgetVariant.COMPACT_FULL, compactFull.variant)
        assertTrue(compactFull.showHeart)
        assertTrue(compactFull.requiredWidthDp <= 360)
        // Every variant fits at the smallest width that selects it.
        for (w in listOf(216, 260, 290, 320, 349, 350, 400)) {
            assertTrue(widgetPlan(WidgetKind.LARGE, w, 140)
                .requiredWidthDp <= w)
        }
        for (w in listOf(184, 240, 265, 300, 329, 330, 400)) {
            assertTrue(widgetPlan(WidgetKind.COMPACT, w, 60)
                .requiredWidthDp <= w)
        }
        // Bounds orientation mapping.
        assertEquals(300 to 120, widgetBoundsDp(300, 500, 60, 120, false))
        assertEquals(500 to 60, widgetBoundsDp(300, 500, 60, 120, true))
    }

    @Test
    fun audit2030BackupSettingsAndGuards() {
        // Valid settings pass with exact types.
        assertEquals("DARK", validatedBackupSetting("theme", "DARK"))
        assertEquals(true, validatedBackupSetting("gapless", true))
        assertEquals(false, validatedBackupSetting("gapless", false))
        assertEquals(10, validatedBackupSetting("double_tap_seek_sec", 10))
        assertEquals(4, validatedBackupSetting("crossfade_sec", 4L))
        assertEquals(
            setOf("liked", "most"),
            validatedBackupSetting("pinned_playlists", listOf("liked", "most"))
        )
        // Type-poisoned / unknown / out-of-range settings are skipped.
        assertEquals(null, validatedBackupSetting("theme", true))
        assertEquals(null, validatedBackupSetting("theme", "NEON"))
        assertEquals(null, validatedBackupSetting("gapless", "yes"))
        assertEquals(null, validatedBackupSetting("gapless", 1))
        assertEquals(null, validatedBackupSetting("crossfade_sec", 3))
        assertEquals(null, validatedBackupSetting("crossfade_sec", 4.0))
        assertEquals(null, validatedBackupSetting("unknown_key", true))
        assertEquals(null, validatedBackupSetting("loudness_1_2", 0.5))
        assertEquals(
            null,
            validatedBackupSetting("pinned_playlists", listOf("ok", 7))
        )
        assertEquals(
            null,
            validatedBackupSetting("playlist_entry_order", "x".repeat(20_001))
        )
        // External (negative) ids never write library stats/positions.
        assertTrue(isLibrarySongId(42L))
        assertEquals(false, isLibrarySongId(-42L))
        assertEquals(false, isLibrarySongId(0L))
        // Scan errors are plain and mention the preserved library.
        assertTrue(libraryScanErrorMessage(true, null).contains("permission"))
        assertTrue(
            libraryScanErrorMessage(false, "boom")
                .contains("previous library")
        )
    }

    @Test
    fun audit2030EditedOverrideEviction() {
        val edited = EditedSongOverride("New", "A", "B", 100L)
        // MediaStore still stale: keep the override.
        assertTrue(
            editedOverrideStillNeeded(
                edited, EditedSongOverride("Old", "A", "B", 90L)
            )
        )
        // MediaStore caught up: evict.
        assertEquals(
            false,
            editedOverrideStillNeeded(
                edited, EditedSongOverride("New", "A", "B", 100L)
            )
        )
        // A newer external edit wins over the stale override.
        assertEquals(
            false,
            editedOverrideStillNeeded(
                edited, EditedSongOverride("Other", "A", "B", 101L)
            )
        )
    }

    @Test
    fun multiDiscTrackDecoding() {
        // Plain track numbers are disc 1.
        assertEquals(DiscTrack(1, 5), discAndTrack(5))
        assertEquals(DiscTrack(1, 5), discAndTrack(1005))
        assertEquals(DiscTrack(2, 1), discAndTrack(2001))
        assertEquals(DiscTrack(3, 12), discAndTrack(3012))
        // Unknown / malformed values stay unknown, never crash.
        assertEquals(DiscTrack(0, 0), discAndTrack(0))
        assertEquals(DiscTrack(0, 0), discAndTrack(-2001))
        assertEquals(DiscTrack(2, 0), discAndTrack(2000))
        // Display strips the disc part.
        assertEquals(1, displayTrackNumber(2001))
        assertEquals(5, displayTrackNumber(5))
        assertEquals(0, displayTrackNumber(0))
        // Disc 1 plain numbers order before Disc 2, and a plain
        // Disc 1 track 12 still precedes Disc 2 track 1.
        val order = listOf(2001, 12, 1002, 1, 2002)
            .map { discAndTrack(it) }
            .sortedWith(compareBy({ it.disc }, { it.track }))
        assertEquals(
            listOf(
                DiscTrack(1, 1), DiscTrack(1, 2), DiscTrack(1, 12),
                DiscTrack(2, 1), DiscTrack(2, 2)
            ),
            order
        )
    }

    @Test
    fun folderIdentityAndLabels() {
        // Internal absolute paths canonicalise to relative, so
        // mixed DATA/RELATIVE_PATH rows share one folder.
        assertEquals(
            "Download/Music",
            folderKey(
                "Download/Music/",
                "/storage/emulated/0/Download/Music/song.mp3"
            )
        )
        assertEquals(
            "Download/Music",
            folderKey("Download/Music/", null)
        )
        assertEquals(
            "Music",
            folderKey(null, "/storage/self/primary/Music/song.mp3")
        )
        // SD card keeps its absolute identity: same relative
        // path, different folder.
        assertEquals(
            "/storage/1234-5678/Music",
            folderKey("Music/", "/storage/1234-5678/Music/song.mp3")
        )
        // Volume name separates SD from phone even with no
        // absolute path; external_primary is the phone itself.
        assertEquals(
            "/storage/1234-5678/Music",
            folderKey("Music/", null, "1234-5678")
        )
        assertEquals(
            "Music", folderKey("Music/", null, "external_primary")
        )
        assertEquals("", folderKey(null, null))
        assertEquals("", folderKey("", ""))
        assertEquals("Music", folderLeaf("Download/Music"))
        assertEquals("Music", folderLeaf("/storage/1234-5678/Music"))

        // Unique leaves are shown unchanged.
        assertEquals(
            mapOf("Podcasts" to "Podcasts", "Download/Music" to "Music"),
            folderDisplayLabels(listOf("Podcasts", "Download/Music"))
        )
        // Clashing leaves gain their parent; no empty brackets
        // for a root-level folder.
        val labels = folderDisplayLabels(
            listOf("Music", "Download/Music", "/storage/1234-5678/Music")
        )
        assertEquals("Music (Internal storage)", labels["Music"])
        assertEquals("Music (Download)", labels["Download/Music"])
        assertEquals(
            "Music (SD card)", labels["/storage/1234-5678/Music"]
        )
        // Parents clash too (Download/Music on phone and SD):
        // labels must still differ.
        val deep = folderDisplayLabels(
            listOf(
                "Download/Music",
                "/storage/1234-5678/Download/Music"
            )
        )
        assertEquals(2, deep.values.distinct().size)
        assertTrue(deep.values.none { it.contains("()") })
        // Case-only difference still counts as a clash.
        val cased = folderDisplayLabels(listOf("Music", "music"))
        assertEquals(2, cased.values.distinct().size)
    }

    @Test
    fun savedQueueRestoreIndexMapping() {
        val queue = listOf(10L, 20L, 30L, 20L)
        val all = setOf(10L, 20L, 30L)
        // Exact saved entry wins, including a duplicated song.
        assertEquals(3, filteredQueueIndex(queue, all, 3, 20L))
        assertEquals(1, filteredQueueIndex(queue, all, 1, 20L))
        // A deleted song before the current one shifts the index.
        assertEquals(
            2, filteredQueueIndex(queue, setOf(20L, 30L), 3, 20L)
        )
        // Saved entry deleted: first surviving copy of the song.
        assertEquals(
            0, filteredQueueIndex(queue, setOf(20L, 30L), 0, 20L)
        )
        // Current song gone entirely: clamped saved position.
        assertEquals(
            1, filteredQueueIndex(queue, setOf(10L, 30L), 3, 20L)
        )
        // Nothing survives.
        assertEquals(
            -1, filteredQueueIndex(queue, emptySet(), 0, 10L)
        )
        assertEquals(
            -1, filteredQueueIndex(emptyList(), all, 0, null)
        )
    }

    @Test
    fun tagFieldsRemoveCrLf() {
        assertEquals("abc def", cleanTagField("abc\ndef"))
        assertEquals("abc def", cleanTagField("abc\r\ndef"))
        assertEquals("abc def", cleanTagField("abc\rdef"))
        assertEquals("abc  def ", cleanTagField("abc  def "))
    }
}
