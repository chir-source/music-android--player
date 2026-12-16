package com.localwave.player.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import com.localwave.player.util.artColorTarget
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

@Composable
fun rememberArtColor(uri: Uri?, fallback: Color): Color {
    val key = uri?.toString()
    // The bitmap is tagged with the cover it belongs to, so a previous
    // song's art still showing while the next cover loads can never be
    // mistaken for the current cover.
    val (bitmapKey, bitmap) = rememberAlbumArtKeyed(uri)

    // Stable colour state, keyed by cover uri — NOT by bitmap instance.
    // In 1.5.0 this was a produceState keyed by (uri, bitmap) with a
    // null initial value: whenever the bitmap instance changed (art
    // reload/cache refill, mini player <-> full player, metadata
    // refresh), the producer restarted from null, the background
    // animated to the art colour and then fell back to the static
    // theme colour and stayed there. Now an extracted colour is kept
    // in remembered state and is never reset to null for the same
    // cover; while the next song extracts, the previous colour is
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

    val target = Color(
        artColorTarget(
            hasArt = key != null,
            extracted = colourForKey?.takeIf { it.first == key }?.second
                ?: key?.let { ArtColorCache.cache.get(it) },
            lastExtracted = lastColour,
            fallback = fallback.toArgb()
        )
    )
    val animated by animateColorAsState(target, tween(durationMillis = 600), label = "artColor")
    return animated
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
        // Favour colours that cover a good area and are clearly coloured,
        // while avoiding near-black and near-white buckets.
        val lightnessFit = 1.0 - kotlin.math.abs(value - 0.55f)
        val score = count * (0.25 + saturation) * max(0.15, lightnessFit.toDouble())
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
