package com.localwave.player.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.localwave.player.MainActivity
import com.localwave.player.R
import com.localwave.player.widget.LocalWaveWidgets

/**
 * Background playback service.
 *
 * Gives the app: lock-screen / notification controls, headset and Bluetooth
 * media buttons, audio-focus handling (pauses for calls, ducks for
 * navigation prompts) and pause-on-headphone-unplug — all through Media3.
 */
class PlayerService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var lastWidgetKey: String? = null
    lateinit var player: ExoPlayer
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(true)   // pause when headphones are unplugged
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(openApp)
            // Notification/lock-screen art: per-song embedded cover
            // first, shared album art fallback (see SongBitmapLoader).
            .setBitmapLoader(SongBitmapLoader(this))
            .build()

        // Keep widgets in step from the service itself. Previously only
        // the UI process updated them, so after the app was swiped away
        // the widget icon/title went stale and taps looked unresponsive.
        player.addListener(object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                val item = player.currentMediaItem
                val title = item?.mediaMetadata?.title?.toString().orEmpty()
                val artist = item?.mediaMetadata?.artist?.toString().orEmpty()
                val artwork = item?.let { artworkOf(it) }
                val playing = player.playWhenReady &&
                    player.playbackState != Player.STATE_ENDED
                val key = "$title|$artist|${artwork?.identityKey}|$playing|" +
                    "${player.shuffleModeEnabled}|${player.repeatMode}"
                if (key != lastWidgetKey) {
                    lastWidgetKey = key
                    val songId = item?.mediaId?.toLongOrNull() ?: -1L
                    val liked = songId > 0 && com.localwave.player.data
                        .AppDatabase.get(this@PlayerService).musicDao()
                        .isFavorite(songId)
                    LocalWaveWidgets.update(
                        this@PlayerService, title, artist, artwork, playing,
                        positionMs = player.currentPosition.coerceAtLeast(0),
                        durationMs = player.duration.takeIf { it > 0 } ?: 0L,
                        songId = songId,
                        liked = liked,
                        shuffle = player.shuffleModeEnabled,
                        repeatMode = player.repeatMode
                    )
                }
                scheduleWidgetTicker()
            }

            override fun onMediaItemTransition(
                mediaItem: androidx.media3.common.MediaItem?,
                reason: Int
            ) {
                // Next/Previous (reason SEEK) into a half-played song:
                // resume where it stopped, if the setting allows.
                if (reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) return
                val prefs = getSharedPreferences(
                    "localwave_settings", MODE_PRIVATE
                )
                if (!prefs.getBoolean("next_resume", true)) return
                val songId = mediaItem?.mediaId?.toLongOrNull() ?: return
                val saved = com.localwave.player.data.AppDatabase
                    .get(this@PlayerService).musicDao()
                    .observePlaybackPositions().value
                    .firstOrNull { it.songId == songId } ?: return
                val target = com.localwave.player.util.resumablePosition(
                    saved.positionMs, saved.durationMs
                ) ?: return
                if (target > 0 && player.currentPosition < target - 2_000) {
                    player.seekTo(target)
                }
            }
        })

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this).build().apply {
                setSmallIcon(R.drawable.ic_notification)
            }
        )
    }

    /** Per-song artwork identity carried by a media item. */
    private fun artworkOf(
        item: androidx.media3.common.MediaItem
    ): com.localwave.player.data.ArtworkSource {
        val extras = item.mediaMetadata.extras
        return com.localwave.player.data.ArtworkSource(
            identity = "song:${item.mediaId}",
            songUri = extras?.getString("songUri")
                ?.let { android.net.Uri.parse(it) }
                ?: item.localConfiguration?.uri,
            albumArtUri = item.mediaMetadata.artworkUri,
            sizeBytes = extras?.getLong("songSize") ?: 0L,
            modifiedSec = extras?.getLong("songModified") ?: 0L
        )
    }

    private val widgetHandler = Handler(Looper.getMainLooper())
    private var widgetTickerRunning = false

    /** Move the widget progress bar once a second while playing. */
    private fun scheduleWidgetTicker() {
        if (widgetTickerRunning) return
        if (!player.isPlaying) return
        widgetTickerRunning = true
        widgetHandler.postDelayed(object : Runnable {
            override fun run() {
                if (player.isPlaying) {
                    LocalWaveWidgets.updateProgress(
                        this@PlayerService,
                        player.currentPosition.coerceAtLeast(0),
                        player.duration.takeIf { it > 0 } ?: 0L
                    )
                    widgetHandler.postDelayed(this, 1_000L)
                } else {
                    widgetTickerRunning = false
                }
            }
        }, 1_000L)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        // Only our own app and trusted system controllers (notification,
        // Bluetooth/headset buttons, Android Auto) may connect. Without
        // this, any installed app could connect to the exported session,
        // see what is playing, control playback, or queue its own media
        // to play with this app's permissions.
        val allowed = controllerInfo.packageName == packageName ||
            controllerInfo.isTrusted
        return if (allowed) mediaSession else null
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Keep playing in the background when the app is swiped away,
        // unless playback is already paused/finished.
        val p = mediaSession?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0 ||
            p.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        widgetHandler.removeCallbacksAndMessages(null)
        LocalWaveWidgets.setPlaying(this, false)
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        if (instance === this) instance = null
        super.onDestroy()
    }

    companion object {
        /** Used by the UI to reach the audio session id for the equalizer panel. */
        @Volatile var instance: PlayerService? = null
            private set
    }
}
