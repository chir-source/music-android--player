package com.localwave.player.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import com.localwave.player.data.ArtworkSource
import android.util.LruCache
import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.localwave.player.data.SongArtworkLoader
import com.localwave.player.util.BACKGROUND_TRANSITION_MS
import com.localwave.player.util.artColorTarget
import com.localwave.player.util.blendGradientStops
import com.localwave.player.util.blendArgb
import com.localwave.player.util.oklabLerpArgb
import com.localwave.player.util.dynamicGradientStops
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * Dynamic background colour taken from the current song's cover art.
 *
 * No palette library is bundled, so the colour is extracted here: the
 * cover is downscaled, its colours are bucketed, and the bucket with the
 * best mix of coverage and saturation wins (a vibrant colour when the
 * art has one, otherwise the dominant muted tone). Extraction runs off
 * the main thread and is cached per cover, and the result is animated
 * so the background glides from one song's colour to the next.
 */
private object ArtColorCache {
    val cache = LruCache<String, Int>(64)
}

/**
 * The one shared dynamic colour for the whole app, provided at the app
 * root from a single [rememberArtColor] call. Every screen reads this
 * instead of extracting its own colour, so navigating between screens
 * can never restart extraction or flash back to the theme colour (the
 * 1.5.0 bug class). [strength] fades the tint out when the current
 * song has no cover art, leaving the plain theme background.
 */
data class DynamicArt(
    val color: Color,
    val strength: Float,
    // Animated gradient stops, blended stop-to-stop at the app root
    // (1.5.9). Empty = derive from [color] (fallback / previews).
    val stops: List<Int> = emptyList()
)

val LocalDynamicArt = compositionLocalOf { DynamicArt(Color.Transparent, 0f) }

/**
 * Background gradient for every screen, YouTube Music style: rich,
 * clearly saturated cover-art colour (deep behind white text in dark
 * appearance, bright behind black text in light), strongest at the top
 * and deepening/softening toward the bottom. The vivid stops are
 * computed in [dynamicGradientStops]; in 1.5.2 this was only a 20-38%
 * blend into the theme background and looked washed out / near-black.
 */
@Composable
fun dynamicBackgroundBrush(): Brush {
    val art = LocalDynamicArt.current
    val base = MaterialTheme.colorScheme.background
    val stops = art.stops.takeIf { it.size == 3 }
        ?: dynamicGradientStops(
            base = base.toArgb(),
            art = art.color.toArgb(),
            darkBackground = base.luminance() < 0.5f,
            strength = art.strength
        )
    return Brush.verticalGradient(stops.map { Color(it) })
}

/** Bottom stop of the dynamic background: the colour the
 * full-screen artwork blends into at its lower edge. */
@Composable
fun dynamicBottomColor(): Color {
    val art = LocalDynamicArt.current
    val base = MaterialTheme.colorScheme.background
    val stops = art.stops.takeIf { it.size == 3 }
        ?: dynamicGradientStops(
            base = base.toArgb(),
            art = art.color.toArgb(),
            darkBackground = base.luminance() < 0.5f,
            strength = art.strength
        )
    return Color(stops[2])
}

/** A surface/dialog colour tinted toward the vivid cover-art colour. */
@Composable
fun dynamicContainerColor(base: Color, fraction: Float = 0.30f): Color {
    val art = LocalDynamicArt.current
    if (art.strength <= 0f) return base
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    // Align with the animated background's middle stop (1.6.3) so
    // tinted surfaces and the background change together instead of
    // at different rates/hues, which read as flashing blocks.
    val target = art.stops.getOrNull(1)
        ?: com.localwave.player.util.vividArtStop(art.color.toArgb(), dark, 1)
    return Color(
        blendArgb(base.toArgb(), target, fraction * art.strength)
    )
}

/**
 * Dynamic colour for the current song, plus whether it has artwork:
 * true = colour from its own embedded cover (or album fallback),
 * false = genuinely no art, null = still loading (keep previous).
 *
 * Keyed by song identity, not album: songs sharing an album tag can
 * embed different covers, and the background must follow each song.
 */
data class ArtColour(
    /** Oklab-blended colour for tinted surfaces. */
    val animated: Color,
    /** The current song's colour, unblended: gradient stops are
     * derived from this and blended stop-to-stop (see MainActivity). */
    val target: Color,
    /** true = has art, false = genuinely none, null = loading. */
    val hasArt: Boolean?
)

@Composable
fun rememberArtColor(
    artwork: ArtworkSource?,
    fallback: Color
): ArtColour {
    val key = artwork?.identityKey
    // The bitmap is tagged with the song it belongs to, so a previous
    // song's art still showing while the next cover loads can never be
    // mistaken for the current song's.
    val load = rememberSongArtKeyed(artwork, 256)
    val bitmapKey = load.key
    val bitmap = load.bitmap

    // Stable colour state, keyed by song identity — NOT by bitmap
    // instance. In 1.5.0 this was a produceState keyed by (uri, bitmap)
    // with a null initial value: whenever the bitmap instance changed
    // (art reload/cache refill, mini player <-> full player, metadata
    // refresh), the producer restarted from null, the background
    // animated to the art colour and then fell back to the static
    // theme colour and stayed there. Now an extracted colour is kept
    // in remembered state and is never reset to null for the same
    // song; while the next song extracts, the previous colour is
    // retained instead of flashing to the theme colour.
    var colourForKey by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var lastColour by remember { mutableStateOf<Int?>(null) }

    LaunchedEffect(key, bitmapKey, bitmap) {
        if (key == null) return@LaunchedEffect
        val cached = ArtColorCache.cache.get(key)
        when {
            cached != null -> {
                colourForKey = key to cached
                lastColour = cached
            }
            bitmap != null && bitmapKey == key -> {
                val extracted = withContext(Dispatchers.Default) {
                    runCatching { extractArtColor(bitmap) }.getOrNull()
                }
                if (extracted != null) {
                    ArtColorCache.cache.put(key, extracted)
                    colourForKey = key to extracted
                    lastColour = extracted
                }
                // Extraction failure keeps the previous colour/fallback;
                // it must not clear a colour that was already showing.
            }
        }
    }

    val hasArt: Boolean? = when {
        artwork == null -> false
        bitmap != null && bitmapKey == key -> true
        load.finished && bitmapKey == key -> false
        else -> null
    }
    val target = Color(
        artColorTarget(
            hasArt = hasArt != false,
            extracted = colourForKey?.takeIf { it.first == key }?.second
                ?: key?.let { ArtColorCache.cache.get(it) },
            lastExtracted = lastColour,
            fallback = fallback.toArgb()
        )
    )
    // Crossfade directly old -> new in Oklab over
    // BACKGROUND_TRANSITION_MS (1s, unified with the gradient stops
    // and tint strength in 1.6.4). The previous
    // animateColorAsState lerped in sRGB for 600ms, passing through
    // muddy unrelated hues (olive->brown->magenta) that the vivid
    // gradient then amplified — the background flicker in Sathi's
    // 1.5.6 recording. The previous colour is held until the new
    // song's colour is extracted (artColorTarget), so the blend only
    // ever runs between two real cover colours.
    var startColour by remember { mutableStateOf(target.toArgb()) }
    var shownColour by remember { mutableStateOf(target.toArgb()) }
    val fraction = remember { Animatable(1f) }
    LaunchedEffect(target) {
        if (target.toArgb() == shownColour) return@LaunchedEffect
        startColour = shownColour
        fraction.snapTo(0f)
        fraction.animateTo(
            1f,
            tween(durationMillis = BACKGROUND_TRANSITION_MS, easing = FastOutSlowInEasing)
        )
        shownColour = target.toArgb()
    }
    val animated = Color(
        oklabLerpArgb(startColour, target.toArgb(), fraction.value)
    )
    // Keep the snapshot current so an interrupted blend restarts
    // from what is actually on screen, not a stale colour.
    LaunchedEffect(animated) { shownColour = animated.toArgb() }
    return ArtColour(animated, target, hasArt)
}

/**
 * Animate dynamic-background gradient stops directly old -> new
 * (1.5.9). Previously the extracted colour was blended and vivid
 * stops derived from each intermediate colour: near the grey
 * midpoint of e.g. red->blue the hue is unstable and the saturation
 * boost amplified it, so the background jumped red -> purple ->
 * blue -> olive instead of gliding. Stop-to-stop every frame is a
 * plain mix of the two real gradients. A target that changes
 * mid-blend (extraction landing late) restarts from the stops
 * actually on screen, never from a stale colour.
 */
@Composable
fun rememberAnimatedGradientStops(targetStops: List<Int>): List<Int> {
    var startStops by remember { mutableStateOf(targetStops) }
    var shownStops by remember { mutableStateOf(targetStops) }
    val fraction = remember { Animatable(1f) }
    LaunchedEffect(targetStops) {
        if (targetStops == shownStops) return@LaunchedEffect
        startStops = shownStops
        fraction.snapTo(0f)
        fraction.animateTo(
            1f,
            tween(durationMillis = BACKGROUND_TRANSITION_MS, easing = FastOutSlowInEasing)
        )
        shownStops = targetStops
    }
    val animated = blendGradientStops(startStops, targetStops, fraction.value)
    LaunchedEffect(animated) { shownStops = animated }
    return animated
}

/**
 * Warm the colour cache for an adjacent queue song so a swipe lands
 * with its background colour already extracted (no hold-then-jump).
 */
suspend fun prefetchArtColor(context: Context, artwork: ArtworkSource?) {
    artwork ?: return
    val key = artwork.identityKey
    if (ArtColorCache.cache.get(key) != null) return
    val bitmap = SongArtworkLoader.load(context, artwork, 256) ?: return
    val extracted = withContext(Dispatchers.Default) {
        runCatching { extractArtColor(bitmap) }.getOrNull()
    }
    if (extracted != null) ArtColorCache.cache.put(key, extracted)
}

/** Returns an ARGB colour, or null if the bitmap has no usable pixels. */
internal fun extractArtColor(bitmap: Bitmap): Int? {
    val small = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
    val pixels = IntArray(48 * 48)
    small.getPixels(pixels, 0, 48, 0, 0, 48, 48)
    if (small !== bitmap) small.recycle()

    // Bucket colours by their top 4 bits per channel.
    val counts = HashMap<Int, Int>()
    val sums = HashMap<Int, LongArray>()
    for (pixel in pixels) {
        if (AndroidColor.alpha(pixel) < 128) continue
        val r = AndroidColor.red(pixel)
        val g = AndroidColor.green(pixel)
        val b = AndroidColor.blue(pixel)
        val bucket = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
        counts[bucket] = (counts[bucket] ?: 0) + 1
        val sum = sums.getOrPut(bucket) { LongArray(3) }
        sum[0] += r; sum[1] += g; sum[2] += b
    }
    if (counts.isEmpty()) return null

    var best: Int? = null
    var bestScore = -1.0
    for ((bucket, count) in counts) {
        val sum = sums.getValue(bucket)
        val r = (sum[0] / count).toInt()
        val g = (sum[1] / count).toInt()
        val b = (sum[2] / count).toInt()
        val hsv = FloatArray(3)
        AndroidColor.RGBToHSV(r, g, b, hsv)
        val saturation = hsv[1]
        val value = hsv[2]
        // Favour clearly coloured buckets much more strongly than raw
        // coverage: cover art is often mostly dark/muted (faces, shadow)
        // with a vivid accent colour, and picking the muted majority is
        // what made the 1.5.2 background look static near-black/maroon.
        // Saturation is squared so a smaller vivid area beats a large
        // dull one; near-black and near-white buckets stay penalised.
        val lightnessFit = 1.0 - kotlin.math.abs(value - 0.55f)
        val score = count * (0.08 + saturation * saturation * 2.2) *
            max(0.10, lightnessFit.toDouble())
        if (score > bestScore) {
            bestScore = score
            best = AndroidColor.rgb(r, g, b)
        }
    }
    return best
}

/** Blend [color] toward [toward] by [fraction] (0 = color, 1 = toward). */
internal fun Color.blendToward(toward: Color, fraction: Float): Color =
    lerp(this, toward, fraction.coerceIn(0f, 1f))

internal fun Color.withLightnessBounds(minL: Float, maxL: Float): Color {
    val hsv = FloatArray(3)
    AndroidColor.RGBToHSV(
        (red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt(), hsv
    )
    hsv[2] = min(max(hsv[2], minL), maxL)
    return Color(AndroidColor.HSVToColor(hsv))
}
