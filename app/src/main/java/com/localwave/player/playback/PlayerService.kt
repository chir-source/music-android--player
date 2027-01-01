package com.localwave.player.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.content.res.Configuration
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.localwave.player.data.MusicRepository
import com.localwave.player.util.filteredQueueIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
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
    private var lastWidgetThemeKey: String? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null
    // Playback-resumption work (saved-queue lookup) runs here,
    // never on the main thread and never as a raw thread per
    // headset press (2.0.31).
    private val serviceScope =
        CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // One resumption at a time: a double headset press returns
    // the same future instead of rebuilding (and resetting)
    // the queue twice. Main-thread only.
    private var resumptionFuture: SettableFuture<
        MediaSession.MediaItemsWithStartPosition>? = null
    @Volatile private var destroyed = false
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
        // Gapless (1.9.0): ExoPlayer plays consecutive items
        // gaplessly where the format allows; skip-silence trims
        // encoder/silence gaps. Crossfade setting disables trim
        // in PlayerController.setGapless.
        val startPrefs = getSharedPreferences("localwave_settings", MODE_PRIVATE)
        player.setSkipSilenceEnabled(
            runCatching { startPrefs.getBoolean("gapless", true) }
                .getOrDefault(true) &&
                runCatching { startPrefs.getInt("crossfade_sec", 0) }
                    .getOrDefault(0) == 0
        )
        registerAudioDeviceCallback()

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setCallback(sessionCallback)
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
                // Media3 calls prepare()+play() even after an
                // empty/failed resumption; with no items that
                // leaves playWhenReady true on a blank player
                // (pause icon, stale widget). No legitimate flow
                // sets playWhenReady before items exist.
                if (player.mediaItemCount == 0 && player.playWhenReady) {
                    player.pause()
                }
                val item = player.currentMediaItem
                val title = item?.mediaMetadata?.title?.toString().orEmpty()
                val artist = item?.mediaMetadata?.artist?.toString().orEmpty()
                val artwork = item?.let { artworkOf(it) }
                val playing = player.playWhenReady &&
                    player.playbackState != Player.STATE_ENDED
                updateWidgetTheme(artwork)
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
                if (!runCatching { prefs.getBoolean("next_resume", true) }
                    .getOrDefault(true)) return
                val songId = mediaItem?.mediaId?.toLongOrNull() ?: return
                val saved = com.localwave.player.data.AppDatabase
                    .get(this@PlayerService).musicDao()
                    .observePlaybackPositions().value
                    .firstOrNull { it.songId == songId } ?: return
                // 1.9.4: start 20s before the paused position,
                // same as tapping the song; stored position true.
                if (com.localwave.player.util.resumablePosition(
                        saved.positionMs, saved.durationMs
                    ) == null
                ) return
                val target = com.localwave.player.util.resumeStartPosition(
                    saved.positionMs, saved.durationMs
                )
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

    /**
     * Headset/Bluetooth playback resumption (2.0.31): pressing
     * play when the app process is gone asks the session to
     * rebuild the last queue. Without this handler Media3
     * returns a failed future and nothing plays.
     *
     * The queue is rebuilt through the same shared code the UI
     * restore uses ([SessionRestore]), with shuffle, repeat,
     * speed and queue source applied, and only the saved
     * queue's songs are queried — not the whole library. No
     * saved queue, a revoked media permission, or every saved
     * song deleted resolves to an empty result (play does
     * nothing) rather than an exception.
     */
    private val sessionCallback = object : MediaSession.Callback {
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            // Plain MediaSession always passes true here; the
            // false (preload) form is MediaLibrary-only.
            isForPlayback: Boolean
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            // A queue is already loaded: abort rather than hand
            // back a snapshot, which Media3 would setMediaItems
            // again (timeline reset/rebuffer) before playing.
            if (player.mediaItemCount > 0) {
                return Futures.immediateFailedFuture(
                    IllegalStateException("Queue already loaded")
                )
            }
            resumptionFuture?.let { return it }
            val future = SettableFuture.create<
                MediaSession.MediaItemsWithStartPosition>()
            resumptionFuture = future
            serviceScope.launch {
                val result = try {
                    resumedQueue()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // Revoked permission, provider failure, etc.:
                    // resolve empty, never clear the saved
                    // session (granting later must still work).
                    null
                }
                // Player state is main-thread only, and the
                // queue may have been restored by the UI while
                // the lookup ran: abort instead of overwriting
                // or clearing it.
                widgetHandler.post {
                    resumptionFuture = null
                    if (destroyed) {
                        future.setException(
                            IllegalStateException("Service destroyed")
                        )
                    } else if (player.mediaItemCount > 0) {
                        future.setException(
                            IllegalStateException("Queue already loaded")
                        )
                    } else if (result == null) {
                        future.set(emptyResumption())
                    } else {
                        player.shuffleModeEnabled =
                            result.session.shuffle
                        player.repeatMode = result.session.repeatMode
                        player.playbackParameters =
                            PlaybackParameters(result.session.speed)
                        future.set(
                            MediaSession.MediaItemsWithStartPosition(
                                result.items,
                                result.startIndex,
                                result.startPositionMs
                            )
                        )
                    }
                }
            }
            return future
        }
    }

    private class ResumedQueue(
        val session: SavedSession,
        val items: List<androidx.media3.common.MediaItem>,
        val startIndex: Int,
        val startPositionMs: Long
    )

    // Start index -1 is Media3's INDEX_UNSET: an explicit
    // "nothing to resume" without an error log.
    private fun emptyResumption() =
        MediaSession.MediaItemsWithStartPosition(emptyList(), -1, 0L)

    /** Rebuild the saved queue, or null when nothing can resume. */
    private suspend fun resumedQueue(): ResumedQueue? {
        val session = SessionRestore.read(
            SessionRestore.prefs(this)
        ) ?: return null
        // Targeted query for the saved ids only. A revoked
        // media permission throws here and is caught by the
        // caller, resolving to an empty resumption.
        val songs = MusicRepository(applicationContext)
            .loadSongsByIds(session.queueSongIds)
        val byId = songs.associateBy { it.id }
        val queue = session.queueSongIds.mapNotNull { byId[it] }
        if (queue.isEmpty()) return null
        val startIndex = filteredQueueIndex(
            session.queueSongIds, byId.keys,
            session.queueIndex, session.currentSongId
        ).takeIf { it >= 0 } ?: return null
        // Saved position only applies to the saved song itself;
        // a fallback neighbour starts at 0, and a position
        // at/past the end restarts instead of instantly ending.
        val current = queue[startIndex]
        val startPosition = if (current.id == session.currentSongId &&
            (current.durationMs <= 0 ||
                session.positionMs < current.durationMs)
        ) session.positionMs.coerceAtLeast(0L) else 0L
        return ResumedQueue(
            session = session,
            items = queue.map {
                SessionRestore.mediaItem(it, session.queueSource)
            },
            startIndex = startIndex,
            startPositionMs = startPosition
        )
    }

    /**
     * Widget theme from the SERVICE (1.9.0): on every song change,
     * even when the app UI is closed, extract the cover colour,
     * derive Dynamic accent/background (or fixed theme accent),
     * store and redraw widgets. Previously only MainActivity did
     * this, so widgets kept the last opened song's theme.
     */
    fun refreshWidgetTheme() {
        lastWidgetThemeKey = null
        updateWidgetTheme(player.currentMediaItem?.let { artworkOf(it) })
    }

    private fun updateWidgetTheme(
        artwork: com.localwave.player.data.ArtworkSource?
    ) {
        val prefs = getSharedPreferences("localwave_settings", MODE_PRIVATE)
        val accentName = runCatching {
            prefs.getString("accent", "DYNAMIC")
        }.getOrNull() ?: "DYNAMIC"
        val themeName = runCatching {
            prefs.getString("theme", "SYSTEM")
        }.getOrNull() ?: "SYSTEM"
        val dark = when (themeName) {
            "DARK" -> true
            "LIGHT" -> false
            else -> (resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
        val key = "${artwork?.identityKey}|$accentName|$dark"
        if (key == lastWidgetThemeKey) return
        lastWidgetThemeKey = key
        val accentTheme = runCatching {
            com.localwave.player.data.AccentTheme.valueOf(accentName)
        }.getOrDefault(com.localwave.player.data.AccentTheme.DYNAMIC)
        if (accentTheme != com.localwave.player.data.AccentTheme.DYNAMIC ||
            artwork == null) {
            val seed = com.localwave.player.ui.accentSeedArgb(accentTheme)
            LocalWaveWidgets.setThemeColors(this, seed, seed, key)
            return
        }
        fun applyBitmap(bitmap: android.graphics.Bitmap?) {
            if (lastWidgetThemeKey != key) return
            val art = bitmap?.let {
                runCatching {
                    com.localwave.player.ui.extractArtColor(it)
                }.getOrNull()
            }
            if (art == null) {
                val seed = com.localwave.player.ui.accentSeedArgb(accentTheme)
                LocalWaveWidgets.setThemeColors(this, seed, seed, key)
            } else {
                val accent = com.localwave.player.util
                    .dynamicAccentArgb(art, dark)
                val background = com.localwave.player.util
                    .vividArtStop(art, dark, 1)
                LocalWaveWidgets.setThemeColors(this, accent, background, key)
            }
        }
        val cached = com.localwave.player.data.SongArtworkLoader
            .peek(artwork, 256)
        if (cached != null) applyBitmap(cached)
        else com.localwave.player.data.SongArtworkLoader.loadAsync(
            this, artwork, 256
        ) {
            applyBitmap(
                com.localwave.player.data.SongArtworkLoader
                    .peek(artwork, 256)
            )
        }
    }

    /** Optional headphone/Bluetooth auto resume/pause (1.9.0, off default). */
    private fun registerAudioDeviceCallback() {
        val audio = getSystemService(AUDIO_SERVICE) as? AudioManager ?: return
        val callback = object : AudioDeviceCallback() {
            private fun relevant(device: AudioDeviceInfo): Boolean =
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                device.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                device.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                device.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                device.type == AudioDeviceInfo.TYPE_HEARING_AID
            override fun onAudioDevicesAdded(added: Array<out AudioDeviceInfo>) {
                val prefs = getSharedPreferences(
                    "localwave_settings", MODE_PRIVATE
                )
                if (!runCatching {
                        prefs.getBoolean("auto_resume_headphones", false)
                    }.getOrDefault(false)) return
                if (added.none { relevant(it) }) return
                if (player.mediaItemCount > 0 && !player.playWhenReady &&
                    player.playbackState != Player.STATE_ENDED) {
                    player.play()
                }
            }
            override fun onAudioDevicesRemoved(removed: Array<out AudioDeviceInfo>) {
                val prefs = getSharedPreferences(
                    "localwave_settings", MODE_PRIVATE
                )
                if (!runCatching {
                        prefs.getBoolean("auto_pause_disconnect", false)
                    }.getOrDefault(false)) return
                if (removed.none { relevant(it) }) return
                if (player.playWhenReady) player.pause()
            }
        }
        audioDeviceCallback = callback
        runCatching {
            audio.registerAudioDeviceCallback(callback, widgetHandler)
        }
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
        // to play with this app's permissions. Package name alone is
        // not proof of identity, so our own app must also match our uid.
        val allowed = (controllerInfo.packageName == packageName &&
            controllerInfo.uid == Process.myUid()) ||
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
        audioDeviceCallback?.let { callback ->
            runCatching {
                (getSystemService(AUDIO_SERVICE) as? AudioManager)
                    ?.unregisterAudioDeviceCallback(callback)
            }
        }
        destroyed = true
        widgetHandler.removeCallbacksAndMessages(null)
        serviceScope.cancel()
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
