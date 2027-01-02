package com.localwave.player.util

import java.io.File
import java.util.Locale

/** 3:07  /  1:02:33 */
fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatTotalDuration(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes < 1 -> "under a minute"
        minutes < 60 -> "$minutes min"
        else -> "${minutes / 60} hr ${minutes % 60} min"
    }
}

fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> "—"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
}

data class LyricLine(val timeMs: Long, val text: String)

/** Parses an .lrc sidecar file. Lines without timestamps are kept at time 0. */
fun parseLrc(content: String): List<LyricLine> {
    val stamp = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    val out = mutableListOf<LyricLine>()
    for (raw in content.lineSequence()) {
        val matches = stamp.findAll(raw).toList()
        val text = raw.replace(stamp, "").trim()
        if (matches.isEmpty()) {
            if (text.isNotEmpty() && !text.startsWith("[ti:") && !text.startsWith("[ar:")) {
                out += LyricLine(0L, text)
            }
        } else {
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0
                val sec = m.groupValues[2].toLongOrNull() ?: 0
                val fracRaw = m.groupValues[3]
                val frac = when (fracRaw.length) {
                    0 -> 0
                    1 -> (fracRaw.toLongOrNull() ?: 0) * 100
                    2 -> (fracRaw.toLongOrNull() ?: 0) * 10
                    else -> fracRaw.take(3).toLongOrNull() ?: 0
                }
                if (text.isNotEmpty()) out += LyricLine(min * 60_000 + sec * 1000 + frac, text)
            }
        }
    }
    return out.sortedBy { it.timeMs }
}

/** Looks for a same-name .lrc file next to the audio file, if the path is readable. */
fun loadSidecarLyrics(audioPath: String?): List<LyricLine> {
    if (audioPath.isNullOrBlank()) return emptyList()
    val base = audioPath.substringBeforeLast('.', audioPath)
    for (candidate in listOf("$base.lrc", "$base.txt")) {
        val f = File(candidate)
        // Cap the size so a huge or malicious sidecar file cannot exhaust memory.
        if (f.isFile && f.canRead() && f.length() in 1..1_000_000) {
            return runCatching { parseLrc(f.readText(Charsets.UTF_8)) }.getOrDefault(emptyList())
        }
    }
    return emptyList()
}

/**
 * Where a relative seek (e.g. double-tap ±10 seconds) should land:
 * clamped to the start, and to the end when the duration is known.
 */
fun seekTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
    val target = positionMs + deltaMs
    return if (durationMs > 0) target.coerceIn(0L, durationMs) else target.coerceAtLeast(0L)
}

/**
 * The position a song should resume from, or null when it should start over:
 * only genuinely partial plays count (past the first 5 seconds and not
 * within the last 10 seconds, so finished songs restart cleanly).
 */
fun resumablePosition(positionMs: Long, durationMs: Long): Long? =
    if (positionMs >= 5_000 && (durationMs <= 0 || positionMs < durationMs - 10_000)) {
        positionMs
    } else {
        null
    }

/**
 * Playback-start position for a resumed song (1.9.4): 20 seconds
 * before where it was paused, clamped at the beginning, so the
 * listener re-hears the lead-in. Applied ONLY when playback starts;
 * the stored position stays true (savePlaybackPosition stores
 * [resumablePosition] unchanged), otherwise every save would drift
 * the resume point another 20 seconds earlier.
 */
fun resumeStartPosition(positionMs: Long, durationMs: Long): Long =
    (resumablePosition(positionMs, durationMs)?.minus(20_000L) ?: 0L)
        .coerceAtLeast(0L)

/** Running double-tap seek total shown in the bubble (1.9.4). */
fun seekFeedbackTotalSec(currentTotalSec: Int, deltaSec: Int): Int =
    currentTotalSec + deltaSec

/** System volume step -> slider fraction (1.9.4). */
fun volumeFraction(step: Int, maxStep: Int): Float =
    if (maxStep <= 0) 0f else step.coerceIn(0, maxStep).toFloat() / maxStep

/** Slider fraction -> nearest system volume step (1.9.4). */
fun volumeStep(fraction: Float, maxStep: Int): Int =
    if (maxStep <= 0) 0
    else kotlin.math.round(fraction.coerceIn(0f, 1f) * maxStep).toInt()
        .coerceIn(0, maxStep)

/**
 * Box fractions (width, height) fitting a cover of [bitmapWidth] x
 * [bitmapHeight] whole inside a square player slot at its own aspect
 * ratio, no crop (1.9.4 Original). Extreme ratios are clamped to
 * 1:2..2:1 for the box; the image itself is fit inside, never cut.
 */
fun originalArtBoxFractions(bitmapWidth: Int, bitmapHeight: Int): Pair<Float, Float> {
    if (bitmapWidth <= 0 || bitmapHeight <= 0) return 1f to 1f
    val ratio = (bitmapWidth.toFloat() / bitmapHeight).coerceIn(0.5f, 2f)
    return if (ratio >= 1f) 1f to (1f / ratio) else ratio to 1f
}

/**
 * Which colour the dynamic player background should target.
 *
 * Once a cover colour has been extracted it must stick for the whole
 * song: a bitmap reload, a recomposition, or the next song still being
 * extracted must never flash back to the static theme [fallback].
 * [extracted] is the colour for the current cover, [lastExtracted] the
 * most recent one from any cover; [fallback] is used only when there
 * is genuinely no cover art, or nothing has been extracted yet.
 */
fun artColorTarget(
    hasArt: Boolean,
    extracted: Int?,
    lastExtracted: Int?,
    fallback: Int
): Int = when {
    !hasArt -> fallback
    extracted != null -> extracted
    lastExtracted != null -> lastExtracted
    else -> fallback
}

/** Blend ARGB [base] toward ARGB [toward] by [fraction] (clamped 0..1). */
fun blendArgb(base: Int, toward: Int, fraction: Float): Int {
    val f = fraction.coerceIn(0f, 1f)
    fun channel(shift: Int): Int {
        val b = (base ushr shift) and 0xFF
        val t = (toward ushr shift) and 0xFF
        return (b + (t - b) * f).toInt().coerceIn(0, 255)
    }
    return (channel(24) shl 24) or (channel(16) shl 16) or
        (channel(8) shl 8) or channel(0)
}

/**
 * Interpolate two ARGB colours in Oklab space. Plain sRGB lerp
 * (animateColorAsState) passes through muddy, unrelated hues —
 * olive to magenta went via brown, magenta to blue via purple —
 * which read as background flicker on song change, especially after
 * the vivid-stop saturation boost amplified the intermediate hue.
 * Oklab keeps the blend perceptually direct old -> new.
 */
fun oklabLerpArgb(first: Int, second: Int, fraction: Float): Int {
    val f = fraction.coerceIn(0f, 1f)
    if (f <= 0f) return first
    if (f >= 1f) return second
    fun toLab(argb: Int): DoubleArray {
        fun linear(shift: Int): Double {
            val c = ((argb ushr shift) and 0xFF) / 255.0
            return if (c <= 0.04045) c / 12.92
            else Math.pow((c + 0.055) / 1.055, 2.4)
        }
        val r = linear(16); val g = linear(8); val b = linear(0)
        val l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return doubleArrayOf(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        )
    }
    val a = toLab(first); val b = toLab(second)
    val lab = DoubleArray(3) { a[it] + (b[it] - a[it]) * f }
    val l = Math.pow(lab[0] + 0.3963377774 * lab[1] + 0.2158037573 * lab[2], 3.0)
    val m = Math.pow(lab[0] - 0.1055613458 * lab[1] - 0.0638541728 * lab[2], 3.0)
    val s = Math.pow(lab[0] - 0.0894841775 * lab[1] - 1.2914855480 * lab[2], 3.0)
    val linear = doubleArrayOf(
        4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
        -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
        -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s
    )
    fun channel(v: Double): Int {
        val srgb = if (v <= 0.0031308) 12.92 * v
        else 1.055 * Math.pow(v.coerceAtLeast(0.0), 1.0 / 2.4) - 0.055
        return (srgb * 255).toInt().coerceIn(0, 255)
    }
    val alpha = (((first ushr 24) and 0xFF) +
        (((second ushr 24) and 0xFF) - ((first ushr 24) and 0xFF)) * f).toInt()
    return (alpha shl 24) or (channel(linear[0]) shl 16) or
        (channel(linear[1]) shl 8) or channel(linear[2])
}

/** Hue (0..360), saturation and lightness (0..1) of an ARGB colour. */
fun hslOf(argb: Int): FloatArray {
    val r = ((argb ushr 16) and 0xFF) / 255f
    val g = ((argb ushr 8) and 0xFF) / 255f
    val b = (argb and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val lightness = (max + min) / 2f
    if (max == min) return floatArrayOf(0f, 0f, lightness)
    val delta = max - min
    val saturation = if (lightness > 0.5f) delta / (2f - max - min)
    else delta / (max + min)
    var hue = when (max) {
        r -> 60f * (((g - b) / delta) % 6f)
        g -> 60f * ((b - r) / delta + 2f)
        else -> 60f * ((r - g) / delta + 4f)
    }
    if (hue < 0f) hue += 360f
    return floatArrayOf(hue, saturation, lightness)
}

/** ARGB colour from hue (0..360), saturation and lightness (0..1). */
fun argbOfHsl(hue: Float, saturation: Float, lightness: Float): Int {
    val h = ((hue % 360f) + 360f) % 360f / 60f
    val s = saturation.coerceIn(0f, 1f)
    val l = lightness.coerceIn(0f, 1f)
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs(h % 2f - 1f))
    val m = l - c / 2f
    val (r, g, b) = when {
        h < 1f -> Triple(c, x, 0f)
        h < 2f -> Triple(x, c, 0f)
        h < 3f -> Triple(0f, c, x)
        h < 4f -> Triple(0f, x, c)
        h < 5f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    fun channel(v: Float) = ((v + m) * 255f).toInt().coerceIn(0, 255)
    return (0xFF shl 24) or (channel(r) shl 16) or (channel(g) shl 8) or channel(b)
}

/** WCAG relative luminance (0..1) of an ARGB colour. */
fun relativeLuminance(argb: Int): Double {
    fun linear(shift: Int): Double {
        val c = ((argb ushr shift) and 0xFF) / 255.0
        return if (c <= 0.03928) c / 12.92
        else Math.pow((c + 0.055) / 1.055, 2.4)
    }
    return 0.2126 * linear(16) + 0.7152 * linear(8) + 0.0722 * linear(0)
}

/** WCAG contrast ratio (1..21) between two ARGB colours. */
fun contrastRatio(first: Int, second: Int): Double {
    val a = relativeLuminance(first)
    val b = relativeLuminance(second)
    return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
}

/**
 * One shared duration for EVERY dynamic-background blend (1.6.4,
 * Sathi's request): gradient stops, the extracted-colour crossfade
 * and the tint strength all run exactly this long, starting
 * together, so no part of the background (player, lists, tinted
 * surfaces) changes ahead of or behind another — separate durations
 * read as flashing colour blocks. The vivid stops themselves are
 * the 1.6.2 values Sathi preferred; 1.6.3's toned-down saturation
 * is reverted.
 */
const val BACKGROUND_TRANSITION_MS = 1000

/**
 * One vivid stop of the dynamic background, derived from the cover-art
 * colour's hue. In 1.5.2 the art colour was merely blended 20-38% into
 * the theme background, which washed it out to a pale mauve in light
 * appearance and near-black in dark, so the dynamic
 * background was "not working on any screen". YouTube Music style
 * instead: keep the hue, boost saturation so the colour is unmistakable,
 * and place lightness in a band that is clearly coloured yet keeps text
 * readable — deep and rich behind white text in dark appearance,
 * bright and saturated behind black text in light appearance. The
 * lightness is then nudged until the luminance guarantees the contrast
 * (bright hues like yellow go deeper in dark appearance, dark hues
 * like blue go lighter in light appearance).
 */
fun vividArtStop(art: Int, darkBackground: Boolean, stop: Int): Int {
    val (hue, saturation, _) = hslOf(art)
    return if (darkBackground) {
        // 1.9.5 YouTube-Music style: dark, MUTED cover colour,
        // clearly tinted at top, near-black at bottom (white text).
        val s = saturation.coerceIn(0.18f, 0.45f)
        var lightness = when (stop) {
            0 -> 0.17f
            1 -> 0.09f
            else -> 0.04f
        }
        val maxLuminance = when (stop) {
            0 -> 0.035
            1 -> 0.018
            else -> 0.008
        }
        var colour = argbOfHsl(hue, s, lightness)
        while (relativeLuminance(colour) > maxLuminance && lightness > 0.04f) {
            lightness -= 0.01f
            colour = argbOfHsl(hue, s, lightness)
        }
        colour
    } else {
        val s = saturation.coerceIn(0.15f, 0.40f)
        var lightness = when (stop) {
            0 -> 0.78f
            1 -> 0.88f
            else -> 0.95f
        }
        val minLuminance = when (stop) {
            0 -> 0.38
            1 -> 0.55
            else -> 0.75
        }
        var colour = argbOfHsl(hue, s, lightness)
        while (relativeLuminance(colour) < minLuminance && lightness < 0.97f) {
            lightness += 0.01f
            colour = argbOfHsl(hue, s, lightness)
        }
        colour
    }
}

/**
 * The three vertical-gradient stops (top, middle, bottom) for the
 * all-screens dynamic background: vivid cover-art colour at the top,
 * deepening (dark) or softening (light) toward the bottom, still
 * clearly the art's hue at every stop. [strength] (0..1) fades the
 * whole gradient toward the plain theme [base] background, e.g. when a
 * song with no cover art starts; with no art colour, or zero strength,
 * every stop is the plain theme background.
 */
fun dynamicGradientStops(
    base: Int,
    art: Int?,
    darkBackground: Boolean,
    strength: Float = 1f
): List<Int> {
    if (art == null || strength <= 0f) return listOf(base, base, base)
    val s = strength.coerceIn(0f, 1f)
    return (0..2).map { stop ->
        blendArgb(base, vividArtStop(art, darkBackground, stop), s)
    }
}

/**
 * Whether a pull-down gesture on the player screen should minimise it:
 * pulled past [thresholdPx], or flung downward fast enough after a
 * shorter pull. Small pulls snap back instead.
 */
fun shouldMinimisePull(pullPx: Float, velocityYPxPerSec: Float, thresholdPx: Float): Boolean =
    pullPx >= thresholdPx ||
        (pullPx >= thresholdPx * 0.3f && velocityYPxPerSec >= 700f)

/**
 * Whether releasing a pulled-down queue sheet should close it to
 * the player underneath, using the same rule as the player /
 * mini-player pull ([shouldMinimisePull], threshold 72dp at the
 * call sites). A sheet that was never pulled (offset 0) never
 * closes, so a pure scroll fling that merely arrives at the top
 * of the queue list cannot dismiss the sheet.
 */
fun queueSheetShouldClose(
    offsetPx: Float,
    velocityYPxPerSec: Float,
    thresholdPx: Float
): Boolean =
    offsetPx > 0f &&
        shouldMinimisePull(offsetPx, velocityYPxPerSec, thresholdPx)

/** Which axis a drag on the artwork has locked onto. */
enum class GestureAxis { NONE, HORIZONTAL, VERTICAL }

/**
 * Direction lock for the unified artwork drag: once the finger has
 * travelled past [slopPx] on either axis, the dominant axis owns the
 * whole gesture. Horizontal wins ties, so a mostly-sideways swipe
 * with some vertical drift still changes song instead of being
 * stolen by the scrolling player content (which previously consumed
 * the touch before the horizontal detector could start, so the cover
 * never moved at all).
 */
fun gestureAxis(totalDxPx: Float, totalDyPx: Float, slopPx: Float): GestureAxis {
    val dx = kotlin.math.abs(totalDxPx)
    val dy = kotlin.math.abs(totalDyPx)
    // Deterministic dead-zone (2.0.18): neither axis locks on early
    // jitter/diagonal drift. Downward pull wins unless clearly
    // sideways; sideways must be decisively dominant. Once locked,
    // callers never re-evaluate, so ownership cannot flip mid-pull.
    return when {
        // Vertical both ways (2.0.25): down minimises to the mini
        // player, up opens the queue. Diagonal ties still go
        // vertical unless clearly sideways.
        totalDyPx > slopPx && dy >= dx * 0.75f -> GestureAxis.VERTICAL
        // Upward must be clearly vertical, so a diagonal artwork
        // swipe with upward drift still changes song.
        totalDyPx < -slopPx && dy > dx -> GestureAxis.VERTICAL
        dx > slopPx && dx > dy * 1.33f -> GestureAxis.HORIZONTAL
        else -> GestureAxis.NONE
    }
}

/**
 * Finger travel in root coordinates from a delta measured inside a
 * sheet that itself moved [sheetDeltaPx] since the previous event.
 * Local deltas alone cancel out on a slow pull: the sheet follows
 * the finger, so the finger barely moves inside the sheet and the
 * accumulated travel never grows (fast pulls jumped past the
 * threshold in one frame, slow pulls did nothing).
 */
fun rootFingerDelta(localDeltaPx: Float, sheetDeltaPx: Float): Float =
    localDeltaPx + sheetDeltaPx

/** Sheet translation since [previousProgress], in px (down positive). */
fun sheetTravelPx(previousProgress: Float, progress: Float, screenHeightPx: Float): Float =
    (previousProgress - progress) * 0.94f * screenHeightPx

/** Pull progress from the progress captured when the pull began. */
fun pullProgress(baseProgress: Float, fraction: Float): Float =
    (baseProgress - fraction).coerceIn(0f, 1f)

/**
 * How far the player sheet has been pulled toward the mini player,
 * as a fraction of its full travel (0 = fully open). The sheet is
 * translated by 0.94 * screen height at progress 0, so dividing by
 * that makes the sheet follow the finger roughly 1:1.
 */
fun pullTravelFraction(pullPx: Float, screenHeightPx: Float): Float =
    if (screenHeightPx <= 0f) 0f
    else (pullPx / (0.94f * screenHeightPx)).coerceIn(0f, 1f)

/** Whether an upward swipe on the mini player should expand it. */
fun miniSwipeUpOpens(totalDyPx: Float, velocityYPxPerSec: Float, thresholdPx: Float): Boolean =
    totalDyPx <= -thresholdPx ||
        (totalDyPx <= -thresholdPx * 0.3f && velocityYPxPerSec <= -700f)

/**
 * Artwork height (dp) for the Compose player. With the volume
 * slider shown the cover keeps its full square/full-screen size
 * (the screen may scroll on short phones, as before). With the
 * slider hidden in Settings (2.0.25) the cover is capped by the
 * height left after reserving room for a TWO-LINE song title and
 * every control row, so a long title can never push the player
 * into scrolling. [reservedDp] is that non-artwork height.
 */
fun playerArtworkHeightDp(
    desiredDp: Float,
    screenHeightDp: Float,
    reservedDp: Float,
    showVolumeSlider: Boolean
): Float = if (showVolumeSlider) desiredDp
    else minOf(desiredDp, (screenHeightDp - reservedDp).coerceAtLeast(160f))

/**
 * Successor when the currently playing queue entry is deleted
 * from the queue (2.0.25): the player's next entry (shuffle /
 * repeat-all aware, supplied by the caller), else the previous
 * entry, else -1 for the only song. A next/previous equal to the
 * current index (repeat-one) is not a successor.
 */
fun queueRemovalSuccessor(
    queueSize: Int,
    currentIndex: Int,
    nextIndex: Int,
    previousIndex: Int
): Int = when {
    queueSize <= 1 || currentIndex !in 0 until queueSize -> -1
    nextIndex in 0 until queueSize && nextIndex != currentIndex -> nextIndex
    previousIndex in 0 until queueSize && previousIndex != currentIndex ->
        previousIndex
    currentIndex + 1 < queueSize -> currentIndex + 1
    currentIndex - 1 >= 0 -> currentIndex - 1
    else -> -1
}

/** Mini-player release (1.9.5): a small movement is a tap and opens;
 *  an upward swipe opens too. One decision, no competing detectors. */
fun miniReleaseOpens(totalDxPx: Float, totalDyPx: Float, velocityYPxPerSec: Float, slopPx: Float, swipeThresholdPx: Float): Boolean =
    (kotlin.math.abs(totalDxPx) <= slopPx && kotlin.math.abs(totalDyPx) <= slopPx) ||
        miniSwipeUpOpens(totalDyPx, velocityYPxPerSec, swipeThresholdPx)

/** Where a song's cover should come from, in priority order. */
enum class ArtworkSourceKind { EMBEDDED, ALBUM, NONE }

/**
 * Per-song embedded artwork always wins over MediaStore album art.
 * Songs that share an album tag share an ALBUM_ID (and therefore one
 * album-art URI) even when each file embeds a different cover, which
 * is why a whole folder used to show a single cover for every song.
 */
fun artworkSourceKind(hasSongUri: Boolean, hasAlbumArtUri: Boolean): ArtworkSourceKind = when {
    hasSongUri -> ArtworkSourceKind.EMBEDDED
    hasAlbumArtUri -> ArtworkSourceKind.ALBUM
    else -> ArtworkSourceKind.NONE
}

/** Decode-size bucket for artwork, so lists and the player cache separately. */
fun artworkTargetBucket(targetPx: Int): Int = when {
    targetPx <= 256 -> 256
    targetPx <= 512 -> 512
    else -> 1024
}

/**
 * Power-of-two sample size for decoding artwork of [width] x [height]
 * into a [bucket] px target.
 *
 * Normal covers keep the previous quality rule: sample as much as
 * possible while both decoded sides stay at or above [bucket], so a
 * square cover decodes to between bucket and 2*bucket px per side.
 *
 * Extreme aspect ratios additionally cap the longest decoded side at
 * 2*bucket. Without that cap a 100000x1024 embedded image at bucket
 * 1024 sampled by 1 (halving would drop the short side below the
 * bucket) and decoded ~102M pixels. With it, that image samples by
 * 64 to about 1563x16. Each decoded side is therefore at most
 * 2*bucket, so the bitmap is at most (2*bucket)^2 pixels
 * (4M px / ~16 MB ARGB at the 1024 player bucket, less at 256/512).
 *
 * Invalid dimensions or bucket return 1; callers reject non-positive
 * image bounds before decoding.
 */
fun artworkSampleSize(width: Int, height: Int, bucket: Int): Int {
    if (width <= 0 || height <= 0 || bucket <= 0) return 1
    var sample = 1
    // Long arithmetic: sample can reach 2^30 for pathological bounds,
    // where sample * 2 would overflow Int.
    while (width / (sample * 2L) >= bucket &&
        height / (sample * 2L) >= bucket
    ) sample *= 2
    val longest = maxOf(width, height)
    while (longest > 2L * bucket * sample) sample *= 2
    return sample
}

/**
 * Cache identity for one song's artwork. Keyed by the song itself
 * (id + file uri), never by album alone: two songs with the same
 * album tag but different embedded covers must not share an entry.
 * Size/modified time invalidate the entry when the file changes.
 */
fun artworkCacheKey(
    identity: String,
    songUri: String?,
    albumArtUri: String?,
    sizeBytes: Long,
    modifiedSec: Long,
    targetPx: Int
): String = listOf(
    identity,
    songUri.orEmpty(),
    albumArtUri.orEmpty(),
    sizeBytes.toString(),
    modifiedSec.toString(),
    artworkTargetBucket(targetPx).toString()
).joinToString("|")

/** What a horizontal artwork swipe should do. */
enum class SwipeArtAction { NEXT, PREVIOUS, NONE }

/**
 * Swipe left (negative offset) goes to the next song, swipe right to
 * the previous one: past [thresholdPx], or a shorter swipe flung fast
 * enough. Small slow swipes snap back (NONE).
 */
fun swipeArtAction(
    offsetPx: Float,
    velocityXPxPerSec: Float,
    thresholdPx: Float
): SwipeArtAction = when {
    offsetPx <= -thresholdPx ||
        (offsetPx <= -thresholdPx * 0.3f && velocityXPxPerSec <= -700f) ->
        SwipeArtAction.NEXT
    offsetPx >= thresholdPx ||
        (offsetPx >= thresholdPx * 0.3f && velocityXPxPerSec >= 700f) ->
        SwipeArtAction.PREVIOUS
    else -> SwipeArtAction.NONE
}

// ---------------------------------------------------------------------------
// Artwork pager logic (1.5.8, YouTube-Music style). Pure functions so the
// offset / snap / commit rules can be unit-tested without a device.
// ---------------------------------------------------------------------------

/**
 * Strip offset while dragging the artwork pager. With an adjacent
 * cover on that side the strip follows the finger 1:1, clamped to
 * one page so a long drag cannot run past the neighbour. With no
 * neighbour (queue end, repeat-one, swipe setting off) the drag
 * rubber-bands: it moves, but with growing resistance and a hard
 * cap well under a page, then snaps back on release.
 */
fun pagerDragOffset(
    totalDxPx: Float,
    pageWidthPx: Float,
    hasPrevious: Boolean,
    hasNext: Boolean
): Float {
    if (pageWidthPx <= 0f) return 0f
    val hasNeighbour = if (totalDxPx < 0f) hasNext else hasPrevious
    if (hasNeighbour) return totalDxPx.coerceIn(-pageWidthPx, pageWidthPx)
    val cap = pageWidthPx * 0.28f
    val magnitude = kotlin.math.abs(totalDxPx)
    // Smooth resistance: ~1:1 at first, approaching the cap.
    val resisted = cap * (1f - kotlin.math.exp(-magnitude / cap))
    return if (totalDxPx < 0f) -resisted else resisted
}

/**
 * What releasing the pager should do: commit to the neighbour only
 * when the swipe rule fires AND that neighbour exists (a fling at
 * the queue end just snaps back). Direction follows [swipeArtAction].
 */
fun pagerReleaseAction(
    offsetPx: Float,
    velocityXPxPerSec: Float,
    thresholdPx: Float,
    hasPrevious: Boolean,
    hasNext: Boolean
): SwipeArtAction = when (swipeArtAction(offsetPx, velocityXPxPerSec, thresholdPx)) {
    SwipeArtAction.NEXT -> if (hasNext) SwipeArtAction.NEXT else SwipeArtAction.NONE
    SwipeArtAction.PREVIOUS ->
        if (hasPrevious) SwipeArtAction.PREVIOUS else SwipeArtAction.NONE
    SwipeArtAction.NONE -> SwipeArtAction.NONE
}

/** Strip offset a committed page settles at before the anchor swaps. */
fun pagerSnapTarget(action: SwipeArtAction, pageWidthPx: Float): Float =
    when (action) {
        SwipeArtAction.NEXT -> -pageWidthPx
        SwipeArtAction.PREVIOUS -> pageWidthPx
        SwipeArtAction.NONE -> 0f
    }

/**
 * Distance between neighbouring cover slots (the pager pitch).
 * Normally the padded cover width plus the gap. In the Full
 * screen artwork shape the visible cover is the edge-to-edge
 * background layer, wider than the padded slot: the pitch must
 * be that full width, or the incoming cover would peek in at
 * rest (pitch shorter than the cover) and land off-centre at
 * the settle, jumping when the anchor swaps (2.0.32: only the
 * current cover was drawn in that layer, so sliding revealed
 * blank background instead of the next/previous cover).
 * [fullScreenWidthPx] <= 0 means the normal padded shape.
 */
fun pagerPitchPx(
    coverWidthPx: Float,
    gapPx: Float,
    fullScreenWidthPx: Float
): Float = if (fullScreenWidthPx > coverWidthPx) fullScreenWidthPx
    else coverWidthPx + gapPx

/**
 * Queue index shown in pager slot [slot] (-2..2, 0 = current) by
 * queue order, or -1 when there is none. Wraps only with repeat-all
 * and more than one song; the immediate neighbours normally come
 * from the player's own next/previous indices (shuffle-aware), and
 * this fills the outer slots and the anchor-ahead rapid-swipe case.
 */
fun pagerSlotIndex(
    anchorIndex: Int,
    slot: Int,
    queueSize: Int,
    repeatAll: Boolean
): Int {
    if (anchorIndex !in 0 until queueSize || queueSize <= 0) return -1
    val index = anchorIndex + slot
    if (index in 0 until queueSize) return index
    if (!repeatAll || queueSize <= 1) return -1
    return ((index % queueSize) + queueSize) % queueSize
}

/**
 * Left edge of pager cover [slot] relative to the artwork viewport's
 * left edge, for a cover [coverWidthPx] wide, [gapPx] between covers
 * and strip offset [offsetPx] (0 at rest, centre cover filling the
 * viewport). The viewport is the padded player width and the strip
 * is clipped to it (1.5.9): in 1.5.8 the cover was 94% of the
 * viewport and unclipped, so slivers of both neighbours showed in
 * the side padding at rest and the current cover looked clipped by
 * the screen edge. With cover width == viewport width, a neighbour's
 * inner edge sits at viewport + gap — fully outside, entering only
 * while dragging, YouTube-Music style.
 */
fun pagerCoverLeftPx(
    slot: Int,
    coverWidthPx: Float,
    gapPx: Float,
    offsetPx: Float
): Float = slot * (coverWidthPx + gapPx) + offsetPx

/** True when a neighbour cover would peek into the viewport at rest. */
fun pagerNeighbourVisibleAtRest(
    viewportWidthPx: Float,
    coverWidthPx: Float,
    gapPx: Float
): Boolean {
    if (viewportWidthPx <= 0f || coverWidthPx <= 0f) return false
    // Next cover's left edge / previous cover's right edge at rest.
    val nextLeft = pagerCoverLeftPx(1, coverWidthPx, gapPx, 0f)
    val previousRight = pagerCoverLeftPx(-1, coverWidthPx, gapPx, 0f) +
        coverWidthPx
    return nextLeft < viewportWidthPx || previousRight > 0f
}

/**
 * Blend two dynamic-background gradient stop lists directly, stop by
 * stop in Oklab. Blending the extracted art colour first and then
 * deriving vivid stops from the intermediate colour (pre-1.5.9) made
 * the hue swing through unrelated colours — the saturation boost
 * amplified whatever hue the near-grey midpoint happened to have —
 * which read as background flicker (red -> purple -> blue -> olive).
 * Stop-to-stop, every frame is a plain mix of the two real gradients.
 */
fun blendGradientStops(
    from: List<Int>,
    to: List<Int>,
    fraction: Float
): List<Int> {
    if (from.size != to.size || from.isEmpty()) return to
    return from.zip(to).map { (a, b) -> oklabLerpArgb(a, b, fraction) }
}

/**
 * Seek-bar position to display. While the pager anchor is ahead of
 * the player (commit settling, song change in flight) the player's
 * position still belongs to the old song, so show 0 for the incoming
 * song instead of the old position jumping to 0 a moment later.
 * Always clamp into the displayed duration.
 */
fun shownSeekPositionMs(
    anchorIsCurrent: Boolean,
    positionMs: Long,
    durationMs: Long
): Long {
    if (!anchorIsCurrent) return 0L
    return positionMs.coerceIn(0L, durationMs.coerceAtLeast(0L))
}

/**
 * Queue-screen scroll target: the currently playing song's index in
 * the displayed queue order, or -1 when there is none. The list is
 * NOT reordered — the current song is anchored at the top of the
 * viewport, previous songs above (scroll up), next songs below.
 */
fun queueScrollTargetIndex(currentIndex: Int, queueSize: Int): Int =
    if (currentIndex in 0 until queueSize) currentIndex else -1

/**
 * Whether the queue may auto-scroll to the new current song: never
 * while the user is actively scrolling or drag-reordering, so the
 * list never fights the finger.
 */
fun shouldAutoScrollQueue(isScrollInProgress: Boolean, isDragging: Boolean): Boolean =
    !isScrollInProgress && !isDragging

/** [items] with every entry for [deletedId] removed (delete-from-list). */
fun <T> withoutSong(items: List<T>, deletedId: Long, idOf: (T) -> Long): List<T> =
    items.filter { idOf(it) != deletedId }

// ---------------------------------------------------------------------------
// Transition animation logic (1.5.5). Pure functions so the direction and
// progress mapping can be unit-tested without a device.
// ---------------------------------------------------------------------------

/**
 * Which way the artwork should slide when the song changes:
 * +1 = forward (new cover enters from the right, as on Next / swipe
 * left / auto-advance), -1 = backward (enters from the left).
 *
 * A direction the user just asked for ([pendingDirection], set by the
 * swipe or the Next/Previous buttons) wins while it is fresh; a stale
 * one (e.g. Previous restarted the same track, so no song change
 * followed) is ignored. Without a pending direction, only an exact
 * step backward in the queue (including wrap from first to last)
 * counts as backward — auto-advance and shuffle jumps are forward.
 */
fun artTransitionDirection(
    previousIndex: Int,
    newIndex: Int,
    queueSize: Int,
    pendingDirection: Int,
    pendingAgeMs: Long
): Int {
    if (pendingDirection != 0 && pendingAgeMs in 0..1500L) {
        return if (pendingDirection > 0) 1 else -1
    }
    if (previousIndex < 0 || newIndex < 0 || queueSize <= 1) return 1
    if (newIndex == previousIndex - 1) return -1
    if (previousIndex == 0 && newIndex == queueSize - 1) return -1
    return 1
}

/**
 * Player expand progress mapping. Progress is 0 = mini player only,
 * 1 = full player. All functions clamp their input so an overshooting
 * animation or an over-long pull can never produce a wild transform.
 */

/**
 * Android 12 and older (API <= 31) use a plain, immediate player
 * transition (1.9.7). On Sathi's Android 11 phone the morphing
 * sheet's graphics layer could paint black after tapping the mini
 * player until lock/unlock forced a redraw, even though controls
 * worked. Plain mode composes the opaque player at once with no
 * morph alpha, scale, translation or clipping layer.
 */
fun usePlainPlayerTransition(sdkInt: Int): Boolean = sdkInt <= 31

/**
 * Morph mapping is CONTINUOUS all the way to progress=1 (2.0.17).
 * The old settled cutoff at 0.98 made translation jump from 0 to
 * 1.88% of screen height in one frame; a slow pull hovering at
 * that boundary blinked, while a fast pull crossed it unnoticed.
 * Exact no-transform still holds at progress=1, where open/pull
 * release snap the value.
 */
const val PLAYER_SETTLED_PROGRESS = 0.98f

/** Fraction of the screen height the full player is shifted down. */
fun playerTranslationFraction(progress: Float): Float =
    (1f - progress.coerceIn(0f, 1f)) * 0.94f

/** Full-player scale: slightly shrunk while it is still travelling. */
fun playerScale(progress: Float): Float =
    0.92f + 0.08f * progress.coerceIn(0f, 1f)

/**
 * Full-player opacity (2.0.19): the travelling sheet is fully
 * opaque whenever it exists. A semi-transparent sheet let the
 * library show THROUGH the player during a pull-down instead of
 * only in the area the sheet had vacated, and the old full-screen
 * background behind it painted that vacated area black. Opaque
 * sheet + background inside the morph layer = the library screen
 * is revealed above the sheet exactly as it will look once the
 * player collapses. Also keeps the 1.9.6 guarantee: a composed,
 * tappable player is never near-invisible.
 */
fun playerAlpha(progress: Float): Float =
    if (progress <= 0f) 0f else 1f

/** Mini player / bottom bar opacity: mirror of the opening. */
fun miniPlayerAlpha(progress: Float): Float =
    1f - (progress.coerceIn(0f, 1f) / 0.45f).coerceIn(0f, 1f)

/**
 * Top bar opacity during the morph (2.0.19). The sheet top passes
 * below the top bar early in a pull-down (translation is already
 * ~11% of screen height at progress 0.88), so the top bar must
 * reveal with the library behind the sheet, not stay faded out
 * until progress 0.45 like the bottom bar. Fully visible by
 * progress 0.70, fully hidden once the sheet covers it again.
 */
fun topBarAlpha(progress: Float): Float =
    ((0.88f - progress.coerceIn(0f, 1f)) / 0.18f).coerceIn(0f, 1f)

/**
 * Artwork scale inside the player while expanding/minimising: the
 * cover grows from near the mini-player thumbnail toward full size
 * (combined with the whole-player transform).
 */
fun artScaleForExpand(progress: Float): Float =
    0.72f + 0.28f * progress.coerceIn(0f, 1f)

/** Top corner radius (dp) of the player sheet while it travels. */
fun playerCornerDp(progress: Float): Float =
    (1f - progress.coerceIn(0f, 1f)) * 28f

// ---------------------------------------------------------------------------
// 1.6.0 feature logic. Pure functions, unit-tested on the JVM.
// ---------------------------------------------------------------------------

/** Smooth (cosine) 0..1 ramp for a fade progress in 0..1. */
fun fadeCurve(progress: Float): Float {
    val p = progress.coerceIn(0f, 1f)
    return (0.5f - 0.5f * kotlin.math.cos(Math.PI.toFloat() * p))
}

/**
 * Pseudo-crossfade volume factor for one track: fade in over the
 * first [crossfadeMs], fade out over the last [crossfadeMs].
 * Media3 has one ExoPlayer here, so songs do not truly overlap;
 * the end of one song fades down and the start of the next fades
 * up. Short tracks use at most a quarter of their length per side
 * so the middle is never silent. 0 crossfade = always 1.
 */
fun crossfadeVolumeFactor(
    positionMs: Long,
    durationMs: Long,
    crossfadeMs: Long,
    fadeInMs: Long = crossfadeMs
): Float {
    if (crossfadeMs <= 0L || durationMs <= 0L) return 1f
    val window = minOf(crossfadeMs, durationMs / 4).coerceAtLeast(1L)
    val inWindow = minOf(fadeInMs, window).coerceAtLeast(0L)
    val fadeIn = if (inWindow <= 0L || positionMs >= inWindow) 1f
        else fadeCurve(positionMs.toFloat() / inWindow)
    val remaining = durationMs - positionMs
    val fadeOut = if (remaining >= window) 1f
        else fadeCurve((remaining.coerceAtLeast(0L)).toFloat() / window)
    return minOf(fadeIn, fadeOut).coerceIn(0f, 1f)
}

/**
 * Sleep-timer fade factor: full volume until the final fade window
 * (last 60 seconds, or last 10% of a shorter timer), then a smooth
 * ramp to silence at zero remaining.
 */
fun sleepFadeFactor(remainingMs: Long, totalMs: Long): Float {
    if (totalMs <= 0L) return 1f
    if (remainingMs <= 0L) return 0f
    val window = minOf(60_000L, (totalMs * 0.10).toLong()).coerceAtLeast(1L)
    if (remainingMs >= window) return 1f
    return fadeCurve(remainingMs.toFloat() / window)
}

/** Single volume owner: crossfade and sleep fade multiply. */
fun combinedVolumeFactor(crossfade: Float, sleep: Float): Float =
    (crossfade.coerceIn(0f, 1f) * sleep.coerceIn(0f, 1f)).coerceIn(0f, 1f)

data class PlayStatInput(val songId: Long, val playCount: Int, val lastPlayedAt: Long)

/**
 * Effective play count. A row with a last-played time was played at
 * least once even if an older build left playCount at 0 (the
 * 1.9.1 Most-played-empty bug: Recently showed the songs, Most
 * filtered them all out).
 */
fun effectivePlayCount(stat: PlayStatInput): Int =
    if (stat.lastPlayedAt > 0) maxOf(1, stat.playCount) else stat.playCount

/** Most-played song ids: play count, then most recent, top [limit]. */
fun mostPlayedIds(stats: List<PlayStatInput>, limit: Int = 50): List<Long> =
    stats.filter { effectivePlayCount(it) > 0 }
        .sortedWith(compareByDescending<PlayStatInput> { effectivePlayCount(it) }
            .thenByDescending { it.lastPlayedAt })
        .take(limit.coerceAtLeast(0)).map { it.songId }

/**
 * Whether a track transition is a new play to count. A different
 * song always counts; the same song counts again on repeat-one
 * (reason 2 = MEDIA_ITEM_TRANSITION_REASON_REPEAT) instead of
 * being swallowed by the duplicate guard.
 */
fun shouldRecordPlay(lastRecordedId: Long?, newId: Long?, reason: Int): Boolean =
    newId != null && (newId != lastRecordedId || reason == 2)

/** Recently-played song ids: last played first, top [limit]. */
fun recentlyPlayedIds(stats: List<PlayStatInput>, limit: Int = 50): List<Long> =
    stats.filter { it.lastPlayedAt > 0 }
        .sortedByDescending { it.lastPlayedAt }
        .take(limit.coerceAtLeast(0)).map { it.songId }

data class M3uEntry(
    val title: String,
    val artist: String,
    val durationMs: Long,
    val location: String
)

private fun m3uClean(text: String): String =
    text.replace(Regex("[\\r\\n]+"), " ").trim()

/**
 * One-line tag text for the Edit tags fields (2.0.32): existing
 * or pasted CR/LF runs become one space, so a long value can wrap
 * for display without saving a newline into the tag. Other
 * spacing is preserved while the user is editing.
 */
fun cleanTagField(text: String): String =
    text.replace(Regex("[\\r\\n]+"), " ")

/**
 * Extended M3U playlist text (UTF-8 when written). Locations are
 * file paths when known so other players on the phone can resolve
 * them; otherwise the content URI is written as-is.
 */
fun buildM3u(entries: List<M3uEntry>): String {
    val out = StringBuilder("#EXTM3U\n")
    for (entry in entries) {
        val seconds = (entry.durationMs / 1000).coerceAtLeast(0L)
        val label = listOf(m3uClean(entry.artist), m3uClean(entry.title))
            .filter { it.isNotEmpty() }.joinToString(" - ")
        out.append("#EXTINF:").append(seconds).append(',')
            .append(label.ifEmpty { "Unknown" }).append('\n')
        out.append(m3uClean(entry.location)).append('\n')
    }
    return out.toString()
}

// ---- .m3u / .m3u8 import (1.6.2) -------------------------------------------
// Pure parse + match logic, unit-tested in UtilsTest. The UI reads the
// picked file through SAF (no storage permission) and hands the text
// here; matched song ids keep file order, duplicates included.

/** Decode playlist file bytes: UTF-8 (BOM or not), UTF-16 if BOM-marked. */
fun decodeM3uBytes(bytes: ByteArray): String = when {
    bytes.size >= 3 && bytes[0] == 0xEF.toByte() &&
        bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte() ->
        String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
    bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xFE.toByte() ->
        String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
    bytes.size >= 2 && bytes[0] == 0xFE.toByte() && bytes[1] == 0xFF.toByte() ->
        String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
    else -> String(bytes, Charsets.UTF_8)
}

/**
 * Parse extended/plain M3U text. Handles a UTF-8 BOM, CRLF/CR/LF,
 * `#EXTINF:<seconds>,<artist> - <title>` (attributes before the comma
 * are tolerated), other `#` directives (ignored), and bare path/URI
 * lines with no EXTINF. A dangling EXTINF with no location is dropped.
 */
fun parseM3u(content: String): List<M3uEntry> {
    val out = mutableListOf<M3uEntry>()
    var pendingTitle = ""
    var pendingArtist = ""
    var pendingDurationMs = 0L
    var hasPending = false
    for (rawLine in content.removePrefix("\uFEFF").lines()) {
        val line = rawLine.trim().removePrefix("\uFEFF").trim()
        if (line.isEmpty()) continue
        if (line.startsWith("#")) {
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val rest = line.substringAfter(':')
                // First comma outside quotes separates duration/attrs
                // from the label (IPTV-style attributes may hold commas).
                var comma = -1
                var inQuotes = false
                for (i in rest.indices) {
                    when (rest[i]) {
                        '"' -> inQuotes = !inQuotes
                        ',' -> if (!inQuotes) { comma = i; break }
                    }
                }
                val head = if (comma >= 0) rest.substring(0, comma) else rest
                val label = if (comma >= 0) rest.substring(comma + 1).trim() else ""
                val seconds = head.trim().split(Regex("\\s+")).firstOrNull()
                    ?.toDoubleOrNull() ?: 0.0
                pendingDurationMs = if (seconds > 0) (seconds * 1000).toLong() else 0L
                val (artist, title) = splitArtistTitle(label)
                pendingArtist = artist
                pendingTitle = title
                hasPending = true
            }
            // #EXTM3U and every other directive: ignore, keep pending.
            continue
        }
        out += M3uEntry(
            title = if (hasPending) pendingTitle else "",
            artist = if (hasPending) pendingArtist else "",
            durationMs = if (hasPending) pendingDurationMs else 0L,
            location = line
        )
        hasPending = false
        pendingTitle = ""; pendingArtist = ""; pendingDurationMs = 0L
    }
    return out
}

/** "Artist - Title" -> (artist, title); no separator -> ("", whole). */
private fun splitArtistTitle(label: String): Pair<String, String> {
    val separators = listOf(" - ", " – ", " — ")
    var bestIndex = -1
    var bestSeparator = ""
    for (separator in separators) {
        val index = label.indexOf(separator)
        if (index > 0 && (bestIndex < 0 || index < bestIndex)) {
            bestIndex = index
            bestSeparator = separator
        }
    }
    if (bestIndex < 0) return "" to label.trim()
    val artist = label.substring(0, bestIndex).trim()
    val title = label.substring(bestIndex + bestSeparator.length).trim()
    return if (artist.isEmpty() || title.isEmpty()) "" to label.trim()
    else artist to title
}

/** One library song, as far as playlist import matching cares. */
data class M3uLibrarySong(
    val songId: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val path: String?,
    val uri: String?
)

/** One parsed entry and the library song it matched, if any. */
data class M3uMatch(val entry: M3uEntry, val songId: Long?)

/** Human label for an entry (unmatched list in the import report). */
fun m3uEntryLabel(entry: M3uEntry): String {
    val label = listOf(entry.artist, entry.title)
        .filter { it.isNotBlank() }.joinToString(" - ")
    if (label.isNotEmpty()) return label
    val fileName = m3uFileName(entry.location)
    val stem = if ('.' in fileName) fileName.substringBeforeLast('.') else fileName
    return stem.ifEmpty { entry.location }
}

/** Last path segment of a path/URI (both / and \ separators). */
private fun m3uFileName(location: String): String {
    val clean = location.trim().trim('"')
        .substringBefore('?').substringBefore('#')
    return clean.substringAfterLast('/').substringAfterLast('\\').trim()
}

/** Percent-decode a URI path (%20 etc.); '+' stays a literal plus. */
private fun percentDecode(text: String): String {
    if ('%' !in text) return text
    val bytes = java.io.ByteArrayOutputStream(text.length)
    var i = 0
    while (i < text.length) {
        val hex = if (text[i] == '%' && i + 2 < text.length + 1 && i + 2 <= text.lastIndex) {
            text.substring(i + 1, i + 3).toIntOrNull(16)
        } else null
        if (hex != null) {
            bytes.write(hex)
            i += 3
        } else {
            bytes.write(text[i].toString().toByteArray(Charsets.UTF_8))
            i++
        }
    }
    return String(bytes.toByteArray(), Charsets.UTF_8)
}

/**
 * Candidate filesystem paths for an entry location: the raw path, its
 * percent-decoded form, and the decoded path of a file:// URI.
 * content:// and http(s):// locations have no filesystem path.
 */
private fun m3uLocationPaths(location: String): List<String> {
    val clean = location.trim().trim('"')
    return when {
        clean.startsWith("file://", ignoreCase = true) -> {
            var rest = clean.substring("file://".length)
            if (!rest.startsWith("/")) {
                // file://host/path -> /path
                val slash = rest.indexOf('/')
                rest = if (slash >= 0) rest.substring(slash) else "/$rest"
            }
            listOf(percentDecode(rest), rest).distinct()
        }
        clean.contains("://") -> emptyList()
        else -> listOf(clean, percentDecode(clean)).distinct()
    }
}

/** Title/artist guessed from a filename stem ("01 - Artist - Title"). */
private fun titleArtistFromFileName(location: String): Pair<String, String> {
    val name = m3uFileName(percentDecode(location.trim().trim('"')))
    val stem = name.substringBeforeLast('.', name)
        .replace('_', ' ')
        .replace(Regex("^\\d{1,3}[\\s.\\-_]+"), "")
        .trim()
    return splitArtistTitle(stem)
}

/**
 * Match parsed entries against the library, preserving order and
 * duplicates. Per entry, in order: exact file path (or exact content
 * URI), then filename (case-insensitive), then normalised
 * title+artist (title only when the entry names no artist). Within a
 * tier with several candidates, an exact title+artist match wins,
 * then the closest duration, then library order.
 */
fun matchM3uEntries(
    entries: List<M3uEntry>,
    library: List<M3uLibrarySong>
): List<M3uMatch> {
    val byPath = library.filter { !it.path.isNullOrBlank() }
        .groupBy { it.path!!.trim() }
    val byUri = library.filter { !it.uri.isNullOrBlank() }
        .groupBy { it.uri!!.trim() }
    val byFileName = library.filter { !it.path.isNullOrBlank() }
        .groupBy { m3uFileName(it.path!!).lowercase(Locale.ROOT) }
    val byTitleArtist = library.groupBy {
        normalizeForDuplicate(it.title) + "|" + normalizeForDuplicate(it.artist)
    }
    val byTitle = library.groupBy { normalizeForDuplicate(it.title) }

    fun pick(
        candidates: List<M3uLibrarySong>?,
        title: String,
        artist: String,
        durationMs: Long
    ): M3uLibrarySong? {
        if (candidates.isNullOrEmpty()) return null
        if (candidates.size == 1) return candidates[0]
        val wantedTitle = normalizeForDuplicate(title)
        val wantedArtist = normalizeForDuplicate(artist)
        val labelled = candidates.filter {
            normalizeForDuplicate(it.title) == wantedTitle &&
                (wantedArtist.isEmpty() ||
                    normalizeForDuplicate(it.artist) == wantedArtist)
        }
        val pool = labelled.ifEmpty { candidates }
        if (pool.size == 1 || durationMs <= 0) return pool[0]
        return pool.minByOrNull {
            if (it.durationMs > 0) kotlin.math.abs(it.durationMs - durationMs)
            else Long.MAX_VALUE
        }
    }

    return entries.map { entry ->
        val (fileArtist, fileTitle) = titleArtistFromFileName(entry.location)
        val title = entry.title.ifBlank { fileTitle }
        val artist = entry.artist.ifBlank { fileArtist }

        var matched: M3uLibrarySong? = null
        // 1. Exact path / exact URI.
        for (path in m3uLocationPaths(entry.location)) {
            matched = pick(byPath[path], title, artist, entry.durationMs)
            if (matched != null) break
        }
        if (matched == null) {
            matched = pick(
                byUri[entry.location.trim().trim('"')],
                title, artist, entry.durationMs
            )
        }
        // 2. Filename, case-insensitive (needs an extension, so a
        // content:// numeric id can never match this way).
        if (matched == null) {
            val fileName = m3uFileName(percentDecode(entry.location.trim().trim('"')))
            if ('.' in fileName) {
                matched = pick(
                    byFileName[fileName.lowercase(Locale.ROOT)],
                    title, artist, entry.durationMs
                )
            }
        }
        // 3. Normalised title+artist (title only if artist unknown).
        if (matched == null && normalizeForDuplicate(title).isNotEmpty()) {
            matched = if (normalizeForDuplicate(artist).isNotEmpty()) {
                pick(
                    byTitleArtist[
                        normalizeForDuplicate(title) + "|" +
                            normalizeForDuplicate(artist)
                    ],
                    title, artist, entry.durationMs
                )
            } else {
                pick(
                    byTitle[normalizeForDuplicate(title)],
                    title, artist, entry.durationMs
                )
            }
        }
        M3uMatch(entry, matched?.songId)
    }
}

/** Playlist name from an imported file's display name. */
fun playlistNameFromFileName(fileName: String?): String {
    val base = fileName.orEmpty().trim()
        .substringAfterLast('/').substringAfterLast('\\').trim()
    val stem = if ('.' in base) {
        base.substringBeforeLast('.').trim()
    } else base
    return stem.ifBlank { "Imported playlist" }.take(80).trim()
        .ifBlank { "Imported playlist" }
}

/** [base], or "base (2)", "base (3)"… if the name is already taken. */
fun uniquePlaylistName(base: String, existing: Collection<String>): String {
    val clean = base.trim().ifBlank { "Imported playlist" }
    val taken = existing.map { it.trim().lowercase(Locale.ROOT) }.toSet()
    if (clean.lowercase(Locale.ROOT) !in taken) return clean
    var suffix = 2
    while ("$clean ($suffix)".lowercase(Locale.ROOT) in taken) suffix++
    return "$clean ($suffix)"
}

data class DuplicateInput(
    val songId: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val sizeBytes: Long
)

/** Normalised title/artist for duplicate matching. */
fun normalizeForDuplicate(text: String): String =
    text.lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim().replace(Regex("\\s+"), " ")

/**
 * Duplicate groups: same normalised title + artist and duration
 * within the same 2-second bucket. Only groups of 2+ are returned,
 * largest group first; within a group the biggest file first
 * (usually the best copy to keep).
 */
fun duplicateGroups(inputs: List<DuplicateInput>): List<List<DuplicateInput>> =
    inputs.filter { normalizeForDuplicate(it.title).isNotEmpty() }
        .groupBy {
            normalizeForDuplicate(it.title) + "|" +
                normalizeForDuplicate(it.artist) + "|" +
                (it.durationMs / 2000L)
        }
        .values.filter { it.size > 1 }
        .map { group -> group.sortedByDescending { it.sizeBytes } }
        .sortedWith(compareByDescending<List<DuplicateInput>> { it.size }
            .thenBy { normalizeForDuplicate(it.first().title) })

/** True when lyric lines carry real timestamps (synced .lrc). */
fun lyricsAreSynced(lines: List<LyricLine>): Boolean =
    lines.any { it.timeMs > 0L }

/** Index of the lyric line playing at [positionMs], or -1. */
fun currentLyricIndex(lines: List<LyricLine>, positionMs: Long): Int =
    if (!lyricsAreSynced(lines)) -1
    else lines.indexOfLast { it.timeMs <= positionMs }

/** [order] with the entry at [from] moved to [to] (queue reorder). */
fun <T> movedOrder(order: List<T>, from: Int, to: Int): List<T> {
    if (from !in order.indices || to !in order.indices || from == to) return order
    return order.toMutableList().apply { add(to, removeAt(from)) }
}

/**
 * Live queue drag-reorder crossing (1.6.3): given the dragged
 * row's current position and its offset within that slot, returns
 * the new position after crossing neighbours' midpoints and the
 * residual offset within the new slot. The caller moves the item
 * in the list immediately; the residual keeps the row under the
 * finger. Clamped at both ends (residual also clamped to half a
 * row at the ends so the row cannot be dragged off the list).
 */
fun queueDragCrossing(
    currentPos: Int, offsetPx: Float, rowHeightPx: Float, queueSize: Int
): Pair<Int, Float> {
    if (currentPos !in 0 until queueSize || rowHeightPx <= 0f) {
        return currentPos to 0f
    }
    var pos = currentPos
    var offset = offsetPx
    while (offset > rowHeightPx / 2f && pos < queueSize - 1) {
        pos++
        offset -= rowHeightPx
    }
    while (offset < -rowHeightPx / 2f && pos > 0) {
        pos--
        offset += rowHeightPx
    }
    offset = offset.coerceIn(-rowHeightPx / 2f, rowHeightPx / 2f)
    return pos to offset
}

/**
 * Whether a queue row may be swipe-removed: never the currently
 * playing song (removing it would interrupt playback); every other
 * row can go, with Undo to put it back.
 */
fun canSwipeRemoveQueueRow(index: Int, currentIndex: Int, queueSize: Int): Boolean =
    index in 0 until queueSize && index != currentIndex

/**
 * Stable LazyColumn key for a queue row. Must identify the queue
 * ENTRY, never its index: after a swipe-remove, indices shift and
 * an index key hands the dismissed row's SwipeToDismissBox state
 * to the next song, leaving a blank row showing the dismiss
 * background (1.6.0 bug). Legacy entries without an id fall back
 * to song + index.
 */
fun queueEntryKey(entryId: Long, songId: Long, index: Int): String =
    if (entryId != 0L) "q-entry-$entryId" else "q-legacy-$songId-$index"

/**
 * Queue sections (1.6.4, professional queue model like YouTube
 * Music / Spotify): the playing song is pinned in its own
 * "Now playing" section and is never draggable or removable;
 * only "Next up" (the entries after it, in playback order) can be
 * reordered; entries before it are "Played earlier". This removes
 * the whole class of faults from dragging the now-playing row out
 * of its top-anchored slot, which ghosted/jumped in 1.6.0-1.6.3.
 */
fun queueNextUpIndices(queueSize: Int, currentIndex: Int): List<Int> =
    if (currentIndex !in 0 until queueSize) emptyList()
    else (currentIndex + 1 until queueSize).toList()

/** Entries before the playing song ("Played earlier" section). */
fun queueEarlierIndices(queueSize: Int, currentIndex: Int): List<Int> =
    if (currentIndex !in 0 until queueSize) emptyList()
    else (0 until currentIndex).toList()

/**
 * Full queue order after the Next-up section was reordered to
 * [nextOrder] (original indices): earlier entries and the playing
 * song keep their places. Falls back to the identity order if
 * [nextOrder] is not exactly the next-up set, so a stale drag can
 * never drop or duplicate a queue entry.
 */
fun fullQueueOrderAfterNextReorder(
    queueSize: Int, currentIndex: Int, nextOrder: List<Int>
): List<Int> {
    val identity = (0 until queueSize).toList()
    if (currentIndex !in 0 until queueSize) return identity
    val expected = queueNextUpIndices(queueSize, currentIndex)
    if (nextOrder.size != expected.size ||
        nextOrder.toSet() != expected.toSet()
    ) return identity
    return queueEarlierIndices(queueSize, currentIndex) +
        currentIndex + nextOrder
}

/**
 * Target index for "Play next" on the queue entry at [from]:
 * the entry must land immediately after the playing song.
 * Moving an earlier entry to currentIndex does that (the playing
 * song shifts one place earlier); moving a later entry to
 * currentIndex + 1 does. The playing song itself stays put.
 */
fun playNextTargetIndex(from: Int, currentIndex: Int): Int = when {
    from == currentIndex -> currentIndex
    from < currentIndex -> currentIndex
    else -> currentIndex + 1
}

/**
 * Edge auto-scroll speed (px/s, signed) while drag-reordering the
 * queue: 0 away from the edges, ramping to [maxSpeedPxPerSec]
 * as the finger reaches the top/bottom [edgePx] of the viewport.
 * Negative scrolls up (toward earlier next-up songs).
 */
fun queueEdgeScrollSpeedPxPerSec(
    fingerY: Float, viewportHeightPx: Float,
    edgePx: Float, maxSpeedPxPerSec: Float
): Float {
    if (viewportHeightPx <= 0f || edgePx <= 0f) return 0f
    return when {
        fingerY < edgePx ->
            -maxSpeedPxPerSec * (1f - fingerY.coerceAtLeast(0f) / edgePx)
        fingerY > viewportHeightPx - edgePx ->
            maxSpeedPxPerSec *
                (1f - (viewportHeightPx - fingerY).coerceAtLeast(0f) / edgePx)
        else -> 0f
    }
}

/**
 * Native queue gesture decision (2.0.13). The native queue owns
 * its touch stream explicitly: Android suppresses ListView item
 * click / long-click when a row contains a clickable descendant
 * (the row's overflow button), which made both tap-to-play and
 * long-press drag silently do nothing on the Poco. One state
 * machine decides tap vs scroll vs drag from raw coordinates.
 */
enum class NativeQueueGesture { TAP, SCROLL, DRAG, NONE }

fun nativeQueueGestureOutcome(
    downPosition: Int,
    upPosition: Int,
    deltaXPx: Float,
    deltaYPx: Float,
    durationMs: Long,
    touchSlopPx: Float,
    longPressMs: Long,
    dragStarted: Boolean,
    cancelled: Boolean
): NativeQueueGesture = when {
    cancelled -> NativeQueueGesture.NONE
    dragStarted -> NativeQueueGesture.DRAG
    kotlin.math.abs(deltaXPx) > touchSlopPx ||
        kotlin.math.abs(deltaYPx) > touchSlopPx ->
        NativeQueueGesture.SCROLL
    durationMs >= longPressMs -> NativeQueueGesture.NONE
    downPosition < 0 || downPosition != upPosition ->
        NativeQueueGesture.NONE
    else -> NativeQueueGesture.TAP
}

/**
 * Swap the dragged native-queue row at [fromPosition] step by
 * step toward [targetPosition], never crossing into another
 * section ([sections] holds -1 for headers/notes, 0 now-playing,
 * 1 next-up, 2 earlier). Returns the new row order (original
 * queue indices, -1 for non-song rows) and the dragged row's
 * final position. Pure, so the reorder rule is unit-tested
 * without a device.
 */
fun nativeQueueSectionSwap(
    order: List<Int>,
    sections: List<Int>,
    fromPosition: Int,
    targetPosition: Int
): Pair<List<Int>, Int> {
    if (fromPosition !in order.indices ||
        sections.size != order.size
    ) return order to fromPosition
    val section = sections[fromPosition]
    if (section <= 0) return order to fromPosition
    val rows = order.toMutableList()
    var pos = fromPosition
    var guard = 0
    while (pos != targetPosition && guard++ < rows.size + 1) {
        val step = if (targetPosition > pos) 1 else -1
        val next = pos + step
        if (next !in rows.indices || sections[next] != section) break
        val tmp = rows[pos]; rows[pos] = rows[next]; rows[next] = tmp
        pos = next
    }
    return rows to pos
}

/**
 * Moves that turn the identity order [0,1,2,...] into [order]
 * (original queue indices in their new physical order), as
 * (from,to) pairs for Player.moveMediaItem applied in sequence.
 * Empty for identity or a non-permutation. Pure and unit-tested:
 * 2.0.13 seeded the working list with [order] itself, so every
 * index was already "in place", zero moves were issued, and a
 * dragged queue row snapped back on release.
 */
fun queueReorderMoves(order: List<Int>): List<Pair<Int, Int>> {
    if (order.toSet() != order.indices.toSet()) return emptyList()
    val current = order.indices.toMutableList()
    val moves = mutableListOf<Pair<Int, Int>>()
    for (target in order.indices) {
        val from = current.indexOf(order[target])
        if (from != target) {
            moves += from to target
            current.add(target, current.removeAt(from))
        }
    }
    return moves
}

/**
 * Physical queue order to commit for the native queue display,
 * whose rows are shown now-playing (section 0), then Next up
 * (1), then Played earlier (2). The physical queue is earlier +
 * now + next; committing display order directly would rotate
 * the whole queue whenever the current song is not first.
 * [displayIndices] holds original queue indices (-1 for
 * header/note rows). Empty if the inputs do not line up.
 */
fun nativeQueueCommitOrder(
    displayIndices: List<Int>,
    sections: List<Int>
): List<Int> {
    if (displayIndices.size != sections.size) return emptyList()
    fun section(s: Int) = displayIndices.filterIndexed { i, idx ->
        sections[i] == s && idx >= 0
    }
    return section(2) + section(0) + section(1)
}

// ---------------------------------------------------------------------------
// Adding a whole folder / album / artist to a playlist (1.6.5)
// ---------------------------------------------------------------------------

/** Result of planning a bulk add: what to insert, what was skipped. */
data class BulkPlaylistAdd(
    val songIdsToAdd: List<Long>,
    val skippedCount: Int
)

/**
 * Plan adding [candidateIds] (a folder/album/artist, in displayed
 * order) to a playlist that already contains [existingIds]. Songs
 * already in the playlist are skipped, and a song repeated inside
 * the candidate list is added only once. Order is preserved.
 */
fun planBulkPlaylistAdd(
    candidateIds: List<Long>,
    existingIds: Collection<Long>
): BulkPlaylistAdd {
    val seen = existingIds.toMutableSet()
    val toAdd = mutableListOf<Long>()
    for (id in candidateIds) {
        if (seen.add(id)) toAdd.add(id)
    }
    return BulkPlaylistAdd(toAdd, candidateIds.size - toAdd.size)
}

/** User-facing summary, e.g. Added 12 songs to "Road" (3 already there). */
fun bulkPlaylistAddMessage(
    addedCount: Int,
    skippedCount: Int,
    playlistName: String
): String {
    val noun = if (addedCount == 1) "song" else "songs"
    val base = "Added $addedCount $noun to \u201c$playlistName\u201d"
    return if (skippedCount > 0) "$base ($skippedCount already there)" else base
}

// ---------------------------------------------------------------------------
// Batch selection (1.6.5)
// ---------------------------------------------------------------------------

/**
 * Identity of one selectable row. Index + song id, so the same song
 * appearing twice in a playlist can be selected entry by entry.
 * Selection is cleared whenever the list context changes
 * (navigation, tab, search text, sort order).
 */
fun selectionKey(index: Int, songId: Long): String = "$index:$songId"

/** Toggle one row key in [selected]; returns the new set. */
fun toggleSelection(selected: Set<String>, key: String): Set<String> =
    if (key in selected) selected - key else selected + key

/** Every row key of a list, for Select all. */
fun selectAllKeys(songIds: List<Long>): Set<String> =
    songIds.mapIndexed { index, id -> selectionKey(index, id) }.toSet()

/**
 * Indices of the selected rows in displayed order, whatever order
 * they were tapped in. Stale keys (list changed under the
 * selection) are ignored.
 */
fun selectedIndicesInOrder(
    selected: Set<String>,
    songIds: List<Long>
): List<Int> = songIds.indices.filter { index ->
    selectionKey(index, songIds[index]) in selected
}

// ---------------------------------------------------------------------------
// Playlist entry order (1.6.6): Liked / Most played / Recently
// played are no longer pinned above user playlists. Every entry
// in the Playlists list can be moved; the order is persisted.
// ---------------------------------------------------------------------------

/** Stable keys for the built-in playlist entries. */
const val PLAYLIST_KEY_LIKED = "liked"
const val PLAYLIST_KEY_MOST = "most"
const val PLAYLIST_KEY_RECENT = "recent"
const val PLAYLIST_KEY_ADDED = "added"

/** Stable key for a user playlist entry. */
fun userPlaylistKey(id: Long): String = "user:$id"

/** User playlist id from its entry key, or null for built-ins. */
fun userPlaylistIdFromKey(key: String): Long? =
    key.removePrefix("user:").takeIf { it != key }?.toLongOrNull()

/**
 * The Playlists list order: the saved order first (stale keys for
 * deleted playlists dropped, duplicates removed), then anything
 * not yet saved in default order (Liked, Most played, Recently
 * played, then user playlists in their existing order), so a new
 * playlist appends at the end and the default matches the old
 * pinned layout.
 */
fun playlistEntryOrder(
    saved: List<String>,
    userPlaylistIds: List<Long>
): List<String> {
    val defaults = listOf(
        PLAYLIST_KEY_LIKED, PLAYLIST_KEY_MOST, PLAYLIST_KEY_RECENT
    ) + userPlaylistIds.map { userPlaylistKey(it) }
    val valid = defaults.toSet()
    val kept = saved.filter { it in valid }.distinct()
    return kept + defaults.filter { it !in kept }
}

/** Parse the persisted comma-separated entry order. */
fun parsePlaylistEntryOrder(raw: String?): List<String> =
    raw?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
        ?: emptyList()

/** Serialise the entry order for persistence. */
fun serializePlaylistEntryOrder(order: List<String>): String =
    order.joinToString(",")

/** [order] with [key] moved one place by [delta] (-1 up, +1 down). */
fun movePlaylistEntry(
    order: List<String>, key: String, delta: Int
): List<String> {
    val from = order.indexOf(key)
    if (from < 0) return order
    return movedOrder(order, from, from + delta)
}

/**
 * Height (dp) of one Playlists-list card (1.6.7). The fixed
 * 76dp row clipped the first card's title at larger font
 * scales, where title + subtitle need more room. The row now
 * grows with the font scale (capped so drag crossing stays
 * predictable); every row uses the same height, so crossing
 * maths remains exact. Vertical card padding is 4dp top and
 * bottom, so the full row pitch is this + 8dp.
 */
fun playlistRowHeightDp(fontScale: Float): Float =
    88f * fontScale.coerceIn(1f, 1.35f)

/** Album grid columns (1.6.8): fixed 2 portrait, 3 wide. */
fun albumGridColumns(widthDp: Float): Int = if (widthDp >= 600f) 3 else 2

/**
 * Grid drag crossing (1.6.9 playlists grid): given current index
 * and finger offset from its cell, target cell by midpoint
 * crossing in both axes. Returns (newPos, residualX, residualY).
 */
fun playlistGridDragCrossing(
    currentPos: Int, offsetX: Float, offsetY: Float,
    pitchX: Float, pitchY: Float, columns: Int, size: Int
): Triple<Int, Float, Float> {
    if (currentPos !in 0 until size || pitchX <= 0f ||
        pitchY <= 0f || columns <= 0
    ) return Triple(currentPos, 0f, 0f)
    val col = currentPos % columns
    val row = currentPos / columns
    val colDelta = kotlin.math.round(offsetX / pitchX).toInt()
    val rowDelta = kotlin.math.round(offsetY / pitchY).toInt()
    val targetCol = (col + colDelta).coerceIn(0, columns - 1)
    val maxRow = (size - 1) / columns
    val targetRow = (row + rowDelta).coerceIn(0, maxRow)
    var newPos = targetRow * columns + targetCol
    if (newPos >= size) newPos = size - 1
    val resX = (offsetX - (newPos % columns - col) * pitchX)
        .coerceIn(-pitchX / 2f, pitchX / 2f)
    val resY = (offsetY - (newPos / columns - row) * pitchY)
        .coerceIn(-pitchY / 2f, pitchY / 2f)
    return Triple(newPos, resX, resY)
}

/**
 * Tab pager scroll guard (1.7.1): the HorizontalPager holding
 * the six tab roots accepts finger swipes only while no batch
 * selection is active and no playlist card drag-reorder is in
 * progress, so those gestures can never turn the page instead.
 * Programmatic page changes (bottom bar) still work either way.
 */
fun tabPagerScrollEnabled(
    selectionActive: Boolean,
    dragReorderActive: Boolean
): Boolean = !selectionActive && !dragReorderActive

/**
 * Cover-collage keys (1.7.0): up to [max] distinct artwork
 * identity keys, in playlist order, for a playlist card's
 * 2x2 collage. Duplicates (same song, or songs sharing one
 * cover identity) appear once.
 */
fun collageCoverKeys(keys: List<String>, max: Int = 4): List<String> =
    if (max <= 0) emptyList() else keys.distinct().take(max)

/**
 * About version label (1.7.1): formatted from the installed
 * package's actual versionName/versionCode at runtime, never a
 * hardcoded string, so About can never show a stale version.
 */
fun appVersionLabel(versionName: String?, versionCode: Long): String {
    val name = versionName?.trim().orEmpty()
    return if (name.isEmpty()) "Music (build $versionCode)"
    else "Music $name (build $versionCode)"
}

/**
 * Dynamic accent (1.8.0): the SAME hue family as the current
 * song's cover, adjusted lighter/brighter in dark appearance
 * (deeper in light) so progress bars, switches and selected
 * icons stand out on the vivid cover background. Not the
 * complementary colour (that clashes) and not the wallpaper
 * colour (the pre-1.8.0 Dynamic behaviour Sathi reported as
 * always blueish). Near-grey covers get a neutral accent.
 */
fun dynamicAccentArgb(art: Int, darkBackground: Boolean): Int {
    val (hue, saturation, _) = hslOf(art)
    if (saturation < 0.12f) {
        return if (darkBackground) 0xFFF2F2F2.toInt() else 0xFF333333.toInt()
    }
    val s = saturation.coerceIn(0.55f, 0.90f)
    return if (darkBackground) {
        var lightness = 0.74f
        var colour = argbOfHsl(hue, s, lightness)
        // Guarantee clear contrast against the deep background stop.
        while (contrastRatio(colour, vividArtStop(art, true, 1)) < 4.5 &&
            lightness < 0.92f
        ) {
            lightness += 0.02f
            colour = argbOfHsl(hue, s, lightness)
        }
        colour
    } else {
        var lightness = 0.36f
        var colour = argbOfHsl(hue, s, lightness)
        while (contrastRatio(colour, vividArtStop(art, false, 1)) < 4.5 &&
            lightness > 0.12f
        ) {
            lightness -= 0.02f
            colour = argbOfHsl(hue, s, lightness)
        }
        colour
    }
}

/**
 * Full queue order after shuffling ONLY the Next-up section
 * (1.8.0): played-earlier and the current song keep their
 * places, everything after the current song is shuffled.
 */
fun shuffledNextUpOrder(
    queueSize: Int,
    currentIndex: Int,
    seed: Long
): List<Int> {
    if (queueSize <= 0 || currentIndex !in 0 until queueSize) {
        return (0 until queueSize.coerceAtLeast(0)).toList()
    }
    val next = queueNextUpIndices(queueSize, currentIndex)
        .shuffled(kotlin.random.Random(seed))
    return (0..currentIndex).toList() + next
}

/** Minimal song facts Smart continue matching needs. */
data class SmartContinueSong(
    val id: Long,
    val artist: String,
    val album: String,
    val folder: String
)

/**
 * Smart continue candidates (1.8.0, opt-in): when the queue
 * ends, continue with songs by the same artist first, then
 * the same album, then the same folder. Songs already in the
 * queue and the last song itself are excluded; result is
 * capped so one continuation never appends the whole library.
 */
fun smartContinueIds(
    library: List<SmartContinueSong>,
    last: SmartContinueSong?,
    queueIds: Collection<Long>,
    limit: Int = 20
): List<Long> {
    if (last == null || limit <= 0) return emptyList()
    val excluded = queueIds.toSet() + last.id
    fun clean(value: String) = value.trim().lowercase()
    val artist = clean(last.artist)
    val album = clean(last.album)
    val folder = clean(last.folder)
    val pool = library.filter { it.id !in excluded }
    val ranked = pool.sortedBy { song ->
        when {
            artist.isNotEmpty() && clean(song.artist) == artist -> 0
            album.isNotEmpty() && clean(song.album) == album -> 1
            folder.isNotEmpty() && clean(song.folder) == folder -> 2
            else -> 3
        }
    }
    return ranked.filter { song ->
        (artist.isNotEmpty() && clean(song.artist) == artist) ||
            (album.isNotEmpty() && clean(song.album) == album) ||
            (folder.isNotEmpty() && clean(song.folder) == folder)
    }.map { it.id }.distinct().take(limit)
}

/** Whether adding [songId] would duplicate a queue entry (1.8.0). */
fun isAlreadyInQueue(queueIds: Collection<Long>, songId: Long): Boolean =
    songId in queueIds

/** "Playing from" label for the queue header (1.8.0). */
fun queueSourceLabel(type: String, name: String? = null): String {
    val cleanName = name?.trim().orEmpty()
    return if (cleanName.isEmpty()) type else "$type \u2022 $cleanName"
}

// ---------------------------------------------------------------------------
// 1.9.0 logic. Pure functions, unit-tested on the JVM.
// ---------------------------------------------------------------------------

/** Intended playback icon: pause bars only when user intends play. */
fun showPauseIcon(playWhenReady: Boolean, ended: Boolean): Boolean =
    playWhenReady && !ended

val PLAYLIST_IMPORT_MIME_TYPES = arrayOf(
    "audio/x-mpegurl", "application/vnd.apple.mpegurl",
    "audio/mpegurl", "application/x-mpegurl"
)

val BACKUP_IMPORT_MIME_TYPES = arrayOf("application/json")

/** Widget theme writes are accepted only for the current song/theme key. */
fun widgetThemeWriteAccepted(storedKey: String?, incomingKey: String): Boolean =
    storedKey == null || storedKey == incomingKey

/** Apply a tag edit to a song list immediately (1.9.1). */
fun <T> replaceById(items: List<T>, id: Long, idOf: (T) -> Long, replacement: T): List<T> =
    items.map { if (idOf(it) == id) replacement else it }

fun isPlaylistFileName(name: String?): Boolean {
    val lower = name?.trim()?.lowercase(Locale.ROOT).orEmpty()
    return lower.endsWith(".m3u") || lower.endsWith(".m3u8")
}

fun looksLikePlaylistContent(content: String): Boolean {
    val lines = content.lineSequence().map { it.trim() }
        .filter { it.isNotEmpty() }.take(20).toList()
    if (lines.any { it.equals("#EXTM3U", true) || it.startsWith("#EXTINF:", true) }) return true
    return lines.any { line ->
        !line.startsWith("#") && (
            line.contains('/') || line.contains('\\') ||
            Regex("(?i)\\.(mp3|m4a|aac|flac|ogg|opus|wav|wma)$").containsMatchIn(line)
        )
    }
}

data class DatedSong(val id: Long, val dateAddedSec: Long)
fun recentlyAddedIds(songs: List<DatedSong>, nowSec: Long, days: Int): List<Long> {
    if (days <= 0) return emptyList()
    val cutoff = nowSec - days.toLong() * 86_400L
    return songs.filter { it.dateAddedSec >= cutoff }
        .sortedByDescending { it.dateAddedSec }.map { it.id }
}

/** Pinned entries first (saved order within each group). */
fun pinnedPlaylistOrder(order: List<String>, pinned: Set<String>): List<String> =
    order.filter { it in pinned } + order.filter { it !in pinned }

fun parseReplayGainDb(text: String): Float? {
    val match = Regex(
        "(?i)replaygain[_ ]track[_ ]gain[^0-9+\\-.]*([+-]?\\d+(?:\\.\\d+)?)\\s*dB"
    ).find(text) ?: Regex(
        "(?i)REPLAYGAIN_TRACK_GAIN\\s*=\\s*([+-]?\\d+(?:\\.\\d+)?)"
    ).find(text) ?: return null
    return match.groupValues[1].toFloatOrNull()?.coerceIn(-24f, 24f)
}

/** Volume factor for ReplayGain / approximate loudness gain, capped. */
fun normalizationFactor(gainDb: Float?): Float {
    if (gainDb == null) return 1f
    val capped = gainDb.coerceIn(-15f, 6f)
    return Math.pow(10.0, capped / 20.0).toFloat().coerceIn(0.18f, 2f)
}

/** Conservative gain from measured RMS dBFS (approx, not LUFS). */
fun approxLoudnessGainDb(rmsDbfs: Float, peakDbfs: Float): Float {
    if (!rmsDbfs.isFinite() || rmsDbfs <= -90f) return 0f
    var gain = (-18f - rmsDbfs).coerceIn(-12f, 6f)
    if (peakDbfs.isFinite() && peakDbfs + gain > -1f) {
        gain = (-1f - peakDbfs).coerceAtLeast(-12f)
    }
    return gain
}

fun abLoopShouldSeek(positionMs: Long, aMs: Long?, bMs: Long?): Boolean =
    aMs != null && bMs != null && bMs > aMs + 500 && positionMs >= bMs

enum class SleepMode { OFF, MINUTES, END_OF_SONG, END_OF_QUEUE }
fun sleepShouldPause(
    mode: SleepMode, isLastInQueue: Boolean, trackEnded: Boolean
): Boolean = trackEnded && when (mode) {
    SleepMode.END_OF_SONG -> true
    SleepMode.END_OF_QUEUE -> isLastInQueue
    else -> false
}

fun settingsSectionVisible(query: String, keywords: String): Boolean {
    val q = query.trim().lowercase(Locale.ROOT)
    return q.isEmpty() || keywords.lowercase(Locale.ROOT).contains(q) ||
        q.split(Regex("\\s+")).all { keywords.lowercase(Locale.ROOT).contains(it) }
}

fun lyricSnippet(lines: List<LyricLine>, query: String): String? {
    val q = query.trim().lowercase(Locale.ROOT)
    if (q.length < 2) return null
    return lines.firstOrNull { it.text.lowercase(Locale.ROOT).contains(q) }?.text
}

/** Minimal JSON string escape for backup files. */
fun jsonEscape(text: String): String = buildString {
    for (ch in text) when (ch) {
        '"' -> append("\\\"")
        '\\' -> append("\\\\")
        '\n' -> append("\\n")
        '\r' -> append("\\r")
        '\t' -> append("\\t")
        else -> if (ch.code < 0x20) append(String.format("\\u%04x", ch.code)) else append(ch)
    }
}

fun isMusicBackup(text: String): Boolean =
    text.contains("\"app\"") && text.contains("com.localwave.player") &&
        text.contains("\"backupVersion\"")

// ---------------------------------------------------------------------------
// 2.0.30 audit logic (P3/P4/P8). Pure functions, unit-tested on the JVM.
// ---------------------------------------------------------------------------

/** Plain message for a failed library scan (P3). */
fun libraryScanErrorMessage(isSecurityError: Boolean, detail: String?): String =
    if (isSecurityError) {
        "Music could not read your library. Check the music " +
            "permission in Settings, then tap Retry."
    } else {
        "Music could not scan your library" +
            (detail?.takeIf { it.isNotBlank() }?.let { ": $it" } ?: "") +
            ". Your previous library is still shown. Tap Retry to try again."
    }

/** External-file ids are negative; library ids are positive (P6/P8). */
fun isLibrarySongId(songId: Long): Boolean = songId > 0L

data class EditedSongOverride(
    val title: String,
    val artist: String,
    val album: String,
    val dateModifiedSec: Long
)

/**
 * Keep a tag-edit override only while MediaStore is still stale.
 * Once the scanned song shows the edited values, or a newer
 * external change appears, the override is evicted so it cannot
 * mask later edits forever.
 */
fun editedOverrideStillNeeded(
    edited: EditedSongOverride,
    scanned: EditedSongOverride
): Boolean =
    scanned.dateModifiedSec <= edited.dateModifiedSec &&
        (scanned.title != edited.title ||
            scanned.artist != edited.artist ||
            scanned.album != edited.album)

enum class BackupSettingKind { STRING, BOOLEAN, INT, STRING_SET }

data class BackupSettingSpec(
    val kind: BackupSettingKind,
    val allowedStrings: Set<String>? = null,
    val allowedInts: Set<Int>? = null,
    val maxLength: Int = 2_000
)

/**
 * The only settings a backup may restore, with exact types and
 * allowed values (P8). Anything else in a backup file — unknown
 * keys, wrong types, out-of-range values — is skipped, never
 * written to SharedPreferences, so a crafted backup cannot
 * type-poison a setting and crash every launch.
 */
val BACKUP_SETTING_SPECS: Map<String, BackupSettingSpec> = mapOf(
    "sort" to BackupSettingSpec(
        BackupSettingKind.STRING,
        allowedStrings = setOf(
            "TITLE", "ARTIST", "ALBUM", "DATE_ADDED", "DURATION", "YEAR"
        )
    ),
    "theme" to BackupSettingSpec(
        BackupSettingKind.STRING,
        allowedStrings = setOf("SYSTEM", "LIGHT", "DARK")
    ),
    "accent" to BackupSettingSpec(
        BackupSettingKind.STRING,
        allowedStrings = setOf(
            "DYNAMIC", "PURPLE", "TEAL", "SUNSET", "ROSE", "OCEAN",
            "FOREST", "MONO", "WHITE"
        )
    ),
    "art_shape" to BackupSettingSpec(
        BackupSettingKind.STRING,
        allowedStrings = setOf("SQUARE", "ROUND", "ORIGINAL", "FULL_SCREEN")
    ),
    "playlist_entry_order" to BackupSettingSpec(
        BackupSettingKind.STRING, maxLength = 20_000
    ),
    "pinned_playlists" to BackupSettingSpec(BackupSettingKind.STRING_SET),
    "hide_short" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "resume_position" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "next_resume" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "swipe_artwork" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "show_volume_slider" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "player_slide_gestures" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "smart_continue" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "gapless" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "normalization" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "auto_resume_headphones" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "auto_pause_disconnect" to BackupSettingSpec(BackupSettingKind.BOOLEAN),
    "double_tap_seek_sec" to BackupSettingSpec(
        BackupSettingKind.INT, allowedInts = setOf(0, 5, 10, 15, 30)
    ),
    "crossfade_sec" to BackupSettingSpec(
        BackupSettingKind.INT, allowedInts = setOf(0, 2, 4, 6)
    )
)

/**
 * Validate one backup setting value. Returns the normalized
 * value to store (String / Boolean / Int / Set<String>), or
 * null to skip this setting.
 */
fun validatedBackupSetting(key: String, value: Any?): Any? {
    val spec = BACKUP_SETTING_SPECS[key] ?: return null
    return when (spec.kind) {
        BackupSettingKind.STRING -> {
            val text = value as? String ?: return null
            if (text.length > spec.maxLength) return null
            if (spec.allowedStrings != null &&
                text !in spec.allowedStrings
            ) return null
            text
        }
        BackupSettingKind.BOOLEAN -> value as? Boolean
        BackupSettingKind.INT -> {
            val number = when (value) {
                is Int -> value
                is Long -> value.takeIf {
                    it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong()
                }?.toInt() ?: return null
                else -> return null
            }
            if (spec.allowedInts != null &&
                number !in spec.allowedInts
            ) return null
            number
        }
        BackupSettingKind.STRING_SET -> {
            val items = value as? List<*> ?: return null
            if (items.size > 1_000) return null
            val out = LinkedHashSet<String>()
            for (item in items) {
                val text = item as? String ?: return null
                if (text.length > 200) return null
                out += text
            }
            out
        }
    }
}

// ---- Multi-disc track numbers (2.0.31) --------------------------

/** Disc + track decoded from a MediaStore TRACK value. */
data class DiscTrack(val disc: Int, val track: Int)

/**
 * MediaStore encodes a multi-disc track as disc * 1000 + track
 * (Disc 2, Track 1 = 2001). The old scan kept only `raw % 1000`,
 * so Disc 2 Track 1 sorted before Disc 1 Track 2. A plain track
 * number (no disc encoded) is treated as disc 1, so an album
 * mixing plain Disc 1 numbers with 2xxx Disc 2 numbers still
 * orders correctly. Unknown/malformed values (<= 0) decode to
 * disc 0 / track 0 and keep their old first-by-title position.
 */
fun discAndTrack(raw: Int): DiscTrack = when {
    raw <= 0 -> DiscTrack(0, 0)
    raw >= 1000 -> DiscTrack(raw / 1000, raw % 1000)
    else -> DiscTrack(1, raw)
}

/** Track number for display/metadata: disc part stripped. */
fun displayTrackNumber(raw: Int): Int = discAndTrack(raw).track

// ---- Folder identity and labels (2.0.31) ------------------------

/**
 * Stable identity for the folder containing a song. Folders used
 * to be grouped by leaf name only, so "Music" on the phone and
 * "Download/Music" merged into one folder. The absolute parent
 * path wins when MediaStore provides it (it also separates the
 * same relative path on internal storage and an SD card); the
 * relative path is the fallback. Returns "" when neither is
 * known, in which case callers fall back to the leaf name.
 */
fun folderKey(
    relativePath: String?,
    absolutePath: String?,
    volumeName: String? = null
): String {
    val parent = absolutePath?.trim()?.replace('\\', '/')
        ?.substringBeforeLast('/', "")
        ?.trimEnd('/')
        .orEmpty()
    if (parent.isNotEmpty()) {
        // Canonicalise internal storage to its relative form so
        // a song whose row only has RELATIVE_PATH still lands in
        // the same folder as its absolute-path neighbours. Other
        // volumes (SD card) keep their absolute key, so the same
        // relative path there stays a separate folder.
        for (root in listOf("/storage/emulated/0", "/storage/self/primary")) {
            if (parent == root) return ""
            if (parent.startsWith("$root/")) {
                return parent.removePrefix("$root/")
            }
        }
        return parent
    }
    val relative = relativePath?.trim()?.replace('\\', '/')
        ?.trim('/')
        .orEmpty()
    // No absolute path: the volume name still separates an SD
    // card folder from the same relative path on the phone.
    val volume = volumeName?.trim().orEmpty()
    if (volume.isNotEmpty() && volume != "external_primary") {
        return if (relative.isEmpty()) "/storage/$volume"
        else "/storage/$volume/$relative"
    }
    return relative
}

/** Last path segment of a folder key ("" for an empty key). */
fun folderLeaf(key: String): String =
    key.trimEnd('/').substringAfterLast('/')

private fun folderParentLabel(segment: String): String = when {
    segment.isEmpty() -> "Internal storage"
    segment == "0" -> "Phone"
    // SD-card volume ids look like "1234-5678".
    segment.matches(Regex("[0-9A-Fa-f]{4}-[0-9A-Fa-f]{4}")) -> "SD card"
    segment == "emulated" -> "Phone"
    else -> segment
}

/**
 * Display label per folder key. A leaf name that occurs once is
 * shown unchanged ("Music"); clashing leaves gain their parent
 * ("Music (Download)", "Music (Phone)"), and if parents clash
 * too (Download/Music on both phone and SD card) more of the
 * path is prepended until labels differ. Labels are therefore
 * unique for distinct keys, except for keys that differ only by
 * a leading slash, which callers should not produce.
 */
fun folderDisplayLabels(keys: Collection<String>): Map<String, String> {
    val distinct = keys.distinct()
    val byLeaf = distinct.groupBy { folderLeaf(it).lowercase() }
    val labels = mutableMapOf<String, String>()
    for (key in distinct) {
        val leaf = folderLeaf(key).ifEmpty { "Internal storage" }
        if ((byLeaf[leaf.lowercase()]?.size ?: 0) <= 1) {
            labels[key] = leaf
            continue
        }
        val segments = key.trim('/').split('/').filter { it.isNotEmpty() }
        // Parent segment, or "" when the folder sits at a root.
        val parent = if (segments.size >= 2) segments[segments.size - 2] else ""
        labels[key] = "$leaf (${folderParentLabel(parent)})"
    }
    // Second pass: disambiguate any labels that still clash by
    // prepending more path segments (Download/Music on phone
    // and SD card both start as "Music (Download)").
    val clashing = labels.entries.groupBy { it.value.lowercase() }
        .filterValues { it.size > 1 }.keys
    if (clashing.isNotEmpty()) {
        for ((key, label) in labels.entries.toList()) {
            if (label.lowercase() !in clashing) continue
            val segments = key.trim('/').split('/')
                .filter { it.isNotEmpty() }
            val leaf = folderLeaf(key).ifEmpty { "Internal storage" }
            val ancestors = segments.dropLast(1)
                .map { folderParentLabel(it) }
                .filter { it != "storage" }
            val qualifier = ancestors.takeLast(2)
                .joinToString(" / ").ifEmpty { "Internal storage" }
            labels[key] = "$leaf ($qualifier)"
        }
    }
    return labels
}

// ---- Saved-queue restore mapping (2.0.31) -----------------------

/**
 * Index of the saved current entry within the queue after songs
 * that no longer exist are filtered out. [queueSongIds] is the
 * saved queue (duplicates allowed), [availableIds] the ids that
 * still exist, [savedIndex] the saved position in the original
 * queue and [currentSongId] the saved current song. The exact
 * saved entry wins when it survives (so a duplicated song
 * resumes at the right copy); otherwise the first surviving
 * copy of the current song; otherwise the saved position
 * clamped into the filtered queue. Returns -1 when nothing
 * survives.
 */
fun filteredQueueIndex(
    queueSongIds: List<Long>,
    availableIds: Set<Long>,
    savedIndex: Int,
    currentSongId: Long?
): Int {
    val surviving = queueSongIds.withIndex()
        .filter { it.value in availableIds }
    if (surviving.isEmpty()) return -1
    val exact = surviving.indexOfFirst { it.index == savedIndex }
    if (exact >= 0) return exact
    if (currentSongId != null) {
        val bySong = surviving.indexOfFirst { it.value == currentSongId }
        if (bySong >= 0) return bySong
    }
    return savedIndex.coerceIn(surviving.indices)
}
