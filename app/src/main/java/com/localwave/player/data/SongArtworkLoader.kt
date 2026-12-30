package com.localwave.player.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import com.localwave.player.util.ArtworkSourceKind
import com.localwave.player.util.artworkSampleSize
import com.localwave.player.util.artworkSourceKind
import com.localwave.player.util.artworkTargetBucket
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Per-song artwork loading: embedded cover first, shared MediaStore
 * album art only as fallback, placeholder (null) last.
 *
 * Why embedded first: songs that share an album tag share an
 * ALBUM_ID, so the MediaStore album-art URI is identical for all of
 * them even when each file embeds a different cover — a whole folder
 * showed one cover for every song. The embedded picture is the
 * song's own, so it wins everywhere (lists, player, notification,
 * widgets, dynamic background colour).
 *
 * Performance: decoded bitmaps are cached in a byte-bounded LRU keyed
 * by song identity + file size/modified time + size bucket (256px
 * lists, 512px cards, 1024px player), songs with no art at all are
 * negative-cached so scrolling never retries extraction, concurrent
 * extraction is capped, and identical in-flight requests are shared.
 * All decoding happens off the main thread; callers only ever peek
 * the cache synchronously.
 */
object SongArtworkLoader {

    // 1.9.9 smaller memory: 12 MB cache (8 MB on Android 11 and
    // older, where the Poco black-screen lived), covers decoded
    // at 512px max (see artTargetPx) in RGB_565 on old Android:
    // a 512px cover is ~0.5 MB instead of ~4 MB at 1024 ARGB.
    private val CACHE_KB =
        if (Build.VERSION.SDK_INT <= 31) 8 * 1024 else 12 * 1024
    private const val MAX_EMBEDDED_BYTES = 12 * 1024 * 1024

    private val cache = object : LruCache<String, Bitmap>(CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

    /** Songs confirmed to have no usable art (this session). */
    private val negative = LruCache<String, Boolean>(512)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val gate = Semaphore(3)
    private val inFlight = HashMap<String, CompletableDeferred<Bitmap?>>()

    /** Cached bitmap for [artwork] at [targetPx], or null if not loaded yet. */
    fun peek(artwork: ArtworkSource?, targetPx: Int): Bitmap? {
        artwork ?: return null
        val bucket = artworkTargetBucket(targetPx)
        cache.get(artwork.cacheKey(bucket))?.let { return it }
        // A larger cached copy can serve a smaller request.
        for (larger in intArrayOf(1024, 512)) {
            if (larger > bucket) {
                cache.get(artwork.cacheKey(larger))?.let { return it }
            }
        }
        return null
    }

    /** True when this song is already known to have no artwork. */
    fun isKnownNoArt(artwork: ArtworkSource?): Boolean {
        artwork ?: return true
        return negative.get(artwork.identityKey) == true
    }

    /**
     * Load [artwork] downscaled to about [targetPx]. Safe to call from
     * many rows at once; the actual extraction runs on IO with capped
     * concurrency and shared in-flight work.
     */
    suspend fun load(context: Context, artwork: ArtworkSource?, targetPx: Int): Bitmap? {
        artwork ?: return null
        peek(artwork, targetPx)?.let { return it }
        if (isKnownNoArt(artwork)) return null
        val key = artwork.cacheKey(targetPx)
        val deferred = synchronized(inFlight) {
            inFlight.getOrPut(key) {
                CompletableDeferred<Bitmap?>().also { created ->
                    scope.launch {
                        val result = runCatching {
                            gate.withPermit {
                                loadUncached(context.applicationContext, artwork, targetPx)
                            }
                        }.getOrNull()
                        if (result != null) {
                            cache.put(key, result)
                        } else {
                            negative.put(artwork.identityKey, true)
                        }
                        synchronized(inFlight) { inFlight.remove(key) }
                        created.complete(result)
                    }
                }
            }
        }
        return deferred.await()
    }

    /** Drop cached art for a song after a tag/cover edit. */
    fun invalidate(artwork: ArtworkSource?) {
        artwork ?: return
        for (bucket in intArrayOf(256, 512, 1024)) {
            cache.remove(artwork.cacheKey(bucket))
        }
        negative.remove(artwork.identityKey)
    }

    /** Fire-and-forget warm-up (widgets); [onDone] runs on IO. */
    fun loadAsync(
        context: Context,
        artwork: ArtworkSource?,
        targetPx: Int,
        onDone: () -> Unit
    ) {
        if (artwork == null || peek(artwork, targetPx) != null ||
            isKnownNoArt(artwork)
        ) return
        scope.launch {
            load(context, artwork, targetPx)
            onDone()
        }
    }

    private fun loadUncached(
        context: Context,
        artwork: ArtworkSource,
        targetPx: Int
    ): Bitmap? {
        val bucket = artworkTargetBucket(targetPx)
        return when (
            artworkSourceKind(artwork.songUri != null, artwork.albumArtUri != null)
        ) {
            ArtworkSourceKind.EMBEDDED ->
                decodeEmbedded(context, artwork.songUri!!, bucket)
                    ?: artwork.albumArtUri?.let { decodeUri(context, it, bucket) }
            ArtworkSourceKind.ALBUM ->
                decodeUri(context, artwork.albumArtUri!!, bucket)
            ArtworkSourceKind.NONE -> null
        }
    }

    /** The song file's own embedded picture, sampled to [bucket] px. */
    private fun decodeEmbedded(context: Context, songUri: Uri, bucket: Int): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, songUri)
            // MediaMetadataRetriever has no size query or streaming
            // read for the embedded picture: it allocates the whole
            // ByteArray before this cap can run, so an oversized
            // picture still costs one transient allocation. The cap
            // does stop it reaching the decoder, and the sampled
            // decode (artworkSampleSize) bounds the bitmap itself.
            val bytes = retriever.embeddedPicture ?: return null
            if (bytes.isEmpty() || bytes.size > MAX_EMBEDDED_BYTES) return null
            decodeBytes(bytes, bucket)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun decodeUri(context: Context, uri: Uri, bucket: Int): Bitmap? =
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val options = BitmapFactory.Options().apply {
                inSampleSize = artworkSampleSize(bounds.outWidth, bounds.outHeight, bucket)
                if (Build.VERSION.SDK_INT <= 31) {
                    inPreferredConfig = Bitmap.Config.RGB_565
                }
            }
            context.contentResolver.openInputStream(uri)?.use { input ->
                BitmapFactory.decodeStream(input, null, options)
            }
        }.getOrNull()

    /** Sampled decode of raw image bytes (embedded picture / metadata). */
    fun decodeBytes(bytes: ByteArray, bucket: Int): Bitmap? = runCatching {
        if (bytes.isEmpty() || bytes.size > MAX_EMBEDDED_BYTES) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val options = BitmapFactory.Options().apply {
            inSampleSize = artworkSampleSize(bounds.outWidth, bounds.outHeight, bucket)
            if (Build.VERSION.SDK_INT <= 31) {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }.getOrNull()

}
