package com.localwave.player.playback

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import com.localwave.player.data.Song
import java.util.concurrent.atomic.AtomicLong

/**
 * Shared saved-session storage and queue-item building (2.0.31).
 *
 * Both the UI ([PlayerController.restoreSession]) and the
 * service's headset/Bluetooth playback resumption
 * ([PlayerService] onPlaybackResumption) must rebuild exactly
 * the same queue: same media ids, same per-entry ids, same
 * shuffle/repeat/speed/source. Keeping one implementation here
 * stops the two paths drifting apart — the reviewed resumption
 * code duplicated the restore logic in the service, dropped
 * shuffle/repeat/speed/source, and used negative entry ids that
 * collide with Smart Continue's -1 sentinel.
 */
object SessionRestore {

    const val PREFS_NAME = "localwave_session"

    /**
     * Per-queue-entry ids, unique within the process and always
     * positive. One counter for UI-built and service-built
     * queues, so entries never collide when the UI connects to
     * a queue the service resumed (or the reverse).
     */
    private val nextEntryId = AtomicLong(0L)
    fun nextQueueEntryId(): Long = nextEntryId.incrementAndGet()

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Read the saved session, or null when there is none. */
    fun read(prefs: SharedPreferences): SavedSession? {
        // Filter out any negative external-file ids an older
        // build may have saved; they are not in the library.
        val ids = runCatching {
            prefs.getString("queue_ids", null)
        }.getOrNull()
            ?.split(",")
            ?.mapNotNull { it.toLongOrNull()?.takeIf { id -> id > 0 } }
            .orEmpty()
        if (ids.isEmpty()) return null
        return SavedSession(
            queueSongIds = ids,
            currentSongId = runCatching {
                prefs.getLong("current_song_id", -1L)
            }.getOrDefault(-1L).takeIf { it > 0 },
            queueIndex = runCatching {
                prefs.getInt("queue_index", 0)
            }.getOrDefault(0).coerceIn(ids.indices),
            positionMs = runCatching {
                prefs.getLong("position_ms", 0L)
            }.getOrDefault(0L).coerceAtLeast(0L),
            shuffle = runCatching {
                prefs.getBoolean("shuffle", false)
            }.getOrDefault(false),
            repeatMode = runCatching {
                prefs.getInt("repeat_mode", Player.REPEAT_MODE_OFF)
            }.getOrDefault(Player.REPEAT_MODE_OFF)
                .takeIf {
                    it == Player.REPEAT_MODE_OFF ||
                        it == Player.REPEAT_MODE_ONE ||
                        it == Player.REPEAT_MODE_ALL
                } ?: Player.REPEAT_MODE_OFF,
            // NaN survives coerceIn and PlaybackParameters(NaN)
            // throws, so non-finite speeds fall back to 1x.
            speed = runCatching {
                prefs.getFloat("speed", 1f)
            }.getOrDefault(1f)
                .takeIf { it.isFinite() }
                ?.coerceIn(0.5f, 2f) ?: 1f,
            queueSource = runCatching {
                prefs.getString("queue_source", null)
            }.getOrNull()
        )
    }

    /**
     * Build the queue media item for one song. [queueSource] is
     * carried in the extras when known (service resumption), so
     * the UI can adopt it when it connects later instead of
     * overwriting the saved source with null.
     */
    fun mediaItem(song: Song, queueSource: String? = null): MediaItem {
        val extras = Bundle().apply {
            putLong("songId", song.id)
            // Per-song artwork identity for notification/widgets:
            // the embedded cover in this file wins over the
            // shared album art in artworkUri (same album tag,
            // different covers).
            putString("songUri", song.uri.toString())
            putLong("songSize", song.sizeBytes)
            putLong("songModified", song.dateModifiedSec)
            putLong("songDurationMs", song.durationMs)
            putLong("queueEntryId", nextQueueEntryId())
            if (queueSource != null) putString("queueSource", queueSource)
        }
        return MediaItem.Builder()
            .setMediaId(song.id.toString())
            .setUri(song.uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(song.title)
                    .setArtist(song.artist)
                    .setAlbumTitle(song.album)
                    .setDiscNumber(song.disc.takeIf { it > 0 })
                    .setTrackNumber(song.track.takeIf { it > 0 })
                    .setArtworkUri(song.albumArtUri)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }
}
