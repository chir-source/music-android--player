package com.localwave.player.playback

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.media3.common.MediaMetadata
import androidx.media3.common.util.BitmapLoader
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.localwave.player.data.ArtworkSource
import com.localwave.player.data.SongArtworkLoader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Notification / lock-screen artwork: each song's own embedded cover
 * first, shared MediaStore album art only as fallback. Without this,
 * Media3 would load the metadata artworkUri (album art), so every
 * song sharing an album tag would show the same cover in the
 * notification even when the files embed different covers.
 *
 * The per-song identity travels in the metadata extras set when the
 * media item is built (see PlayerController.toMediaItem).
 */
class SongBitmapLoader(context: Context) : BitmapLoader {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun supportsMimeType(mimeType: String): Boolean =
        mimeType.startsWith("image/")

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        val bitmap = SongArtworkLoader.decodeBytes(data, 512)
        if (bitmap != null) future.set(bitmap)
        else future.setException(IllegalArgumentException("Undecodable artwork"))
        return future
    }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> =
        load(
            ArtworkSource(
                identity = "uri:$uri",
                songUri = null,
                albumArtUri = uri
            )
        )

    override fun loadBitmapFromMetadata(
        metadata: MediaMetadata
    ): ListenableFuture<Bitmap> {
        metadata.artworkData?.let { return decodeBitmap(it) }
        val extras = metadata.extras
        val songUri = extras?.getString("songUri")?.let { Uri.parse(it) }
        val songId = extras?.getLong("songId") ?: -1L
        return load(
            ArtworkSource(
                identity = if (songId >= 0) "song:$songId" else "uri:$songUri",
                songUri = songUri,
                albumArtUri = metadata.artworkUri,
                sizeBytes = extras?.getLong("songSize") ?: 0L,
                modifiedSec = extras?.getLong("songModified") ?: 0L
            )
        )
    }

    private fun load(artwork: ArtworkSource): ListenableFuture<Bitmap> {
        val future = SettableFuture.create<Bitmap>()
        SongArtworkLoader.peek(artwork, 512)?.let {
            future.set(it)
            return future
        }
        scope.launch {
            val bitmap = SongArtworkLoader.load(appContext, artwork, 512)
            if (bitmap != null) future.set(bitmap)
            else future.setException(
                IllegalArgumentException("No artwork for this song")
            )
        }
        return future
    }
}
