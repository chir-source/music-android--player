package com.localwave.player.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.localwave.player.data.ArtworkSource
import com.localwave.player.data.Song
import com.localwave.player.util.combinedVolumeFactor
import com.localwave.player.util.crossfadeVolumeFactor
import com.localwave.player.util.seekTarget
import com.localwave.player.util.sleepFadeFactor
import com.localwave.player.util.queueReorderMoves
import com.localwave.player.util.queueRemovalSuccessor
import com.localwave.player.util.shuffledNextUpOrder
import com.localwave.player.util.SleepMode
import com.localwave.player.util.abLoopShouldSeek
import com.localwave.player.util.normalizationFactor
import com.localwave.player.util.showPauseIcon
import com.localwave.player.util.sleepShouldPause
import com.localwave.player.util.shouldRecordPlay
import com.localwave.player.widget.LocalWaveWidgets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicLong

data class QueueItem(
    // Unique per queue ENTRY (not per song): the same song can be
    // queued twice, and rows must keep their identity when an
    // earlier entry is removed. Keying queue rows by index made
    // the next song inherit a dismissed row's state (blank row
    // with a trash icon, 1.6.0 screenshot).
    val entryId: Long = 0L,
    val songId: Long,
    val title: String,
    val artist: String,
    val artwork: ArtworkSource?,
    val album: String = "",
    // Library duration, so the player can show the incoming song's
    // duration immediately instead of the old song's / 0 while the
    // player catches up (seek-bar flicker, 1.5.9).
    val durationMs: Long = 0L
)

data class PlayerUiState(
    val connected: Boolean = false,
    val currentSongId: Long? = null,
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val artwork: ArtworkSource? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val queue: List<QueueItem> = emptyList(),
    val queueIndex: Int = -1,
    // The player's own next/previous indices: these already respect
    // shuffle order and repeat mode, unlike queueIndex +/- 1. -1 at
    // the queue ends (or repeat-one, where next is the same song).
    val nextQueueIndex: Int = -1,
    val previousQueueIndex: Int = -1,
    val speed: Float = 1f,
    val sleepRemainingSec: Long? = null,
    val sleepMode: SleepMode = SleepMode.OFF,
    val showPauseIcon: Boolean = false,
    val abStartMs: Long? = null,
    val abEndMs: Long? = null,
    // Where this queue came from (1.8.0), e.g. "Playlist \u2022 Hindi Hits".
    val queueSource: String? = null
) {
    val hasTrack: Boolean get() = currentSongId != null || title.isNotEmpty()
}

/** The last queue/song/position, persisted so reopening the app resumes it. */
data class SavedSession(
    val queueSongIds: List<Long>,
    val currentSongId: Long?,
    val queueIndex: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: Int,
    val speed: Float,
    val queueSource: String? = null
)

/**
 * UI-side handle on the [PlayerService]. Connects through a MediaController,
 * so the same controls work whether playback started in the app, from the
 * notification, or from a headset button.
 */
class PlayerController(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var sleepJob: Job? = null
    private var volumeJob: Job? = null
    private var positionJob: Job? = null
    // Last volume target applyVolume() settled on (-1 = unknown,
    // e.g. just connected). Lets applyVolume() fast-path return
    // without touching the controller when nothing can change it.
    @Volatile private var lastAppliedTarget: Float = -1f

    // ---- Volume automation (1.6.0): ONE owner for player volume.
    // Crossfade (pseudo: fade out end / fade in start on the single
    // ExoPlayer) and sleep-timer fade multiply into controller.volume.
    // Nothing else may set volume, or the two would fight.
    @Volatile private var crossfadeMs: Long = 0L
    @Volatile private var fadeInMs: Long = 0L
    @Volatile private var sleepTotalMs: Long = 0L
    @Volatile private var sleepDeadlineMs: Long = 0L
    private var queueSource: String? = null
    @Volatile var normalizationEnabled: Boolean = false
    @Volatile private var normalizationGainDb: Float? = null
    var normalizationProvider: ((Long?) -> Float?)? = null
    @Volatile var gaplessEnabled: Boolean = true
    private var sleepMode: SleepMode = SleepMode.OFF
    private var abStartMs: Long? = null
    private var abEndMs: Long? = null
    private var abSongId: Long? = null
    // Smart continue (1.8.0, opt-in, default off): when the queue
    // ends with repeat off, the ViewModel supplies similar songs
    // (same artist/album/folder) to append and keep playing.
    @Volatile var smartContinueEnabled: Boolean = false
    var smartContinueProvider: ((lastSongId: Long?, queueIds: List<Long>) -> List<Song>)? = null
    private var smartContinuedForEntry: Long = -1L
    // Undo stash for delete-from-queue (2.0.25): the exact entry,
    // where it was, whether it was playing, and the queue
    // generation it belonged to, so Undo never inserts an old
    // entry into a different queue.
    private data class RemovedQueueEntry(
        val item: MediaItem,
        val index: Int,
        val wasCurrent: Boolean,
        val positionMs: Long,
        val playWhenReady: Boolean,
        val generation: Long
    )
    private var lastRemoved: RemovedQueueEntry? = null
    private var queueGeneration: Long = 0L

    companion object {
        private val nextQueueEntryId = AtomicLong(0L)
        @Volatile private var sharedInstance: PlayerController? = null

        /**
         * One controller for the whole process (1.9.9). The library
         * activity and the separate Android 11 player activity must
         * share it: two controllers would double the position
         * ticker, volume automation and play recording.
         */
        fun shared(context: Context): PlayerController =
            sharedInstance ?: synchronized(this) {
                sharedInstance ?: PlayerController(
                    context.applicationContext
                ).also { sharedInstance = it }
            }
    }

    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    /** Called when a new track starts; used to record recently/most played. */
    var onTrackStarted: ((Long) -> Unit)? = null

    /** Called periodically and on pause with (songId, positionMs, durationMs). */
    var onPositionChanged: ((Long, Long, Long) -> Unit)? = null

    private var lastRecordedSongId: Long? = null
    private var lastWidgetKey: String? = null
    private var restoring = false
    private var lastSessionSaveAt = 0L
    private val sessionPrefs =
        context.getSharedPreferences("localwave_session", Context.MODE_PRIVATE)

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refresh(player)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val c = controller ?: return
            if (playbackState != Player.STATE_ENDED) return
            if (!smartContinueEnabled || c.repeatMode != Player.REPEAT_MODE_OFF) return
            if (c.mediaItemCount == 0) return
            val entryId = c.currentMediaItem?.mediaMetadata?.extras
                ?.getLong("queueEntryId") ?: -1L
            if (entryId == smartContinuedForEntry) return
            val queueIds = (0 until c.mediaItemCount).mapNotNull {
                c.getMediaItemAt(it).mediaId.toLongOrNull()
            }
            val more = smartContinueProvider?.invoke(
                c.currentMediaItem?.mediaId?.toLongOrNull(), queueIds
            ).orEmpty()
            if (more.isEmpty()) return
            smartContinuedForEntry = entryId
            val firstNew = c.mediaItemCount
            c.addMediaItems(more.map { it.toMediaItem() })
            queueSource = "Smart continue"
            c.seekTo(firstNew, 0L)
            c.prepare()
            c.play()
            refresh(c)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // Auto-advance gets the full fade-in; a manual skip gets a
            // short one so it still feels responsive; repeat-one and
            // playlist changes do not fade.
            fadeInMs = when (reason) {
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> crossfadeMs
                Player.MEDIA_ITEM_TRANSITION_REASON_SEEK ->
                    minOf(crossfadeMs, 1_000L)
                else -> 0L
            }
            val id = mediaItem?.mediaId?.toLongOrNull()
            // Sleep end-of-song/queue and A-B are per-track.
            val c = controller
            if (c != null && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                val wasLast = c.currentMediaItemIndex >= c.mediaItemCount - 1
                if (sleepShouldPause(sleepMode, wasLast, true) &&
                    sleepMode == SleepMode.END_OF_SONG) {
                    // Auto-advance already happened; pause on new track start
                    // is wrong, so END_OF_SONG is handled in ticker before end.
                }
            }
            if (id != abSongId) { abStartMs = null; abEndMs = null; abSongId = id }
            normalizationGainDb = if (normalizationEnabled)
                normalizationProvider?.invoke(id) else null
            // Apply the new track's fade-in / normalization gain
            // now, not on the volume loop's next tick, and restart
            // the loop so the fade-in ramp ticks every 100ms from
            // the start instead of after a 1s idle delay.
            applyVolume()
            if (crossfadeMs > 0L && controller != null) {
                volumeJob?.cancel(); volumeJob = null
                startVolumeAutomation()
            }
            if (restoring) {
                // Restoring the previous session is not a new play.
                lastRecordedSongId = id
                restoring = false
                return
            }
            // Repeat-one replays count too (1.9.2); the old
            // same-id guard swallowed every repeat.
            if (shouldRecordPlay(lastRecordedSongId, id, reason)) {
                lastRecordedSongId = id
                onTrackStarted?.invoke(id!!)
            }
        }
    }

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(
            context,
            ComponentName(context, PlayerService::class.java)
        )
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching { future.get() }.onSuccess { c ->
                controller = c
                // The service player may still carry a faded volume
                // from before; force one full applyVolume() pass.
                lastAppliedTarget = -1f
                c.addListener(listener)
                refresh(c)
                startPositionTicker()
                startVolumeAutomation()
            }.onFailure {
                // Allow a later connect() to retry.
                if (controllerFuture === future) controllerFuture = null
            }
        }, MoreExecutors.directExecutor())
    }

    fun release() {
        // Cancel AND null every job, so a later connect() can
        // start them again (the start functions guard on null).
        sleepJob?.cancel(); sleepJob = null
        volumeJob?.cancel(); volumeJob = null
        positionJob?.cancel(); positionJob = null
        // The sleep countdown is gone with its job; clear its
        // state too, or a reconnect would fade volume towards a
        // deadline nothing will ever act on.
        sleepDeadlineMs = 0L
        sleepTotalMs = 0L
        sleepMode = SleepMode.OFF
        fadeInMs = 0L
        _state.value = _state.value.copy(
            sleepRemainingSec = null, sleepMode = SleepMode.OFF
        )
        val reset = runCatching {
            controller?.volume = 1f
            controller != null
        }.getOrDefault(false)
        lastAppliedTarget = if (reset) 1f else -1f
        controller?.removeListener(listener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }

    /**
     * Crossfade length in seconds (0 = off), from Settings.
     * Pseudo-crossfade only: there is a single ExoPlayer, so
     * tracks never overlap — the end of one fades down and the
     * start of the next fades up (see applyVolume()).
     */
    fun setCrossfadeSeconds(seconds: Int) {
        crossfadeMs = seconds.coerceIn(0, 12) * 1000L
        if (crossfadeMs == 0L) fadeInMs = 0L
        // Skip-silence (gapless) is disabled while crossfade is
        // on, so re-apply it whenever crossfade toggles.
        setGapless(gaplessEnabled)
        applyVolume()
    }

    private fun startVolumeAutomation() {
        if (volumeJob != null) return
        volumeJob = scope.launch {
            while (true) {
                // 100ms ticks only while a volume effect is active
                // or about to enter its window; 1s otherwise. The
                // setters and refresh() call applyVolume() directly,
                // so enabling an effect or pausing/seeking/changing
                // track still takes effect immediately, and this
                // loop picks up the 100ms cadence within a second.
                delay(if (volumeEffectActiveOrNear()) 100L else 1_000L)
                applyVolume()
            }
        }
    }

    /** True when volume can change soon enough to need 100ms ticks. */
    private fun volumeEffectActiveOrNear(): Boolean {
        if (normalizationEnabled) return true
        if (sleepDeadlineMs > 0L) {
            val remaining = sleepDeadlineMs - System.currentTimeMillis()
            val window = minOf(60_000L, (sleepTotalMs * 0.10).toLong())
                .coerceAtLeast(1L)
            // +1s margin so the cadence speeds up before the
            // fade window starts, not after.
            if (remaining <= window + 1_000L) return true
        }
        val endMode = sleepMode == SleepMode.END_OF_SONG ||
            sleepMode == SleepMode.END_OF_QUEUE
        if (crossfadeMs == 0L && !endMode) return false
        val c = controller ?: return false
        if (!c.playWhenReady) return false
        val duration = c.duration
        val position = c.currentPosition.coerceAtLeast(0)
        if (crossfadeMs > 0L && c.repeatMode != Player.REPEAT_MODE_ONE) {
            if (fadeInMs > 0L && position < fadeInMs) return true
            if (duration > 0 && duration - position <= crossfadeMs + 1_000L)
                return true
        }
        if (endMode && duration > 0) {
            val isLast = c.currentMediaItemIndex >= c.mediaItemCount - 1
            if (sleepMode == SleepMode.END_OF_SONG || isLast) {
                val total = minOf(duration, 600_000L)
                val window = minOf(60_000L, (total * 0.10).toLong())
                    .coerceAtLeast(1L)
                if (duration - position <= window + 1_000L) return true
            }
        }
        return false
    }

    /**
     * The single place player volume is set. Repeat-one never
     * crossfades (the same song loops); paused playback is left at
     * full volume so pressing play is never silent.
     */
    private fun applyVolume() {
        // Fast path: no crossfade, no sleep deadline or end mode,
        // no normalization, and volume already settled at full —
        // nothing can change it, so don't touch the controller.
        // Toggling any of those features calls applyVolume() from
        // its setter, and a faded lastAppliedTarget (!= 1f) also
        // defeats this path until volume is restored.
        if (crossfadeMs == 0L && sleepDeadlineMs == 0L &&
            sleepMode != SleepMode.END_OF_SONG &&
            sleepMode != SleepMode.END_OF_QUEUE &&
            !normalizationEnabled && lastAppliedTarget == 1f
        ) return
        val c = controller ?: return
        // Once the fade-in window has completed, clear it so
        // seeking back to the start does not fade in again. The
        // effective window matches crossfadeVolumeFactor():
        // at most a quarter of a short track.
        if (fadeInMs > 0L) {
            val position = c.currentPosition.coerceAtLeast(0)
            val duration = c.duration
            val effectiveFadeInMs = if (duration > 0) {
                minOf(fadeInMs, crossfadeMs, duration / 4)
                    .coerceAtLeast(0L)
            } else fadeInMs
            if (position >= effectiveFadeInMs) fadeInMs = 0L
        }
        val sleepFactor = if (sleepDeadlineMs > 0L) {
            sleepFadeFactor(
                (sleepDeadlineMs - System.currentTimeMillis()).coerceAtLeast(0L),
                sleepTotalMs
            )
        } else 1f
        val crossFactor = if (crossfadeMs > 0L && c.playWhenReady &&
            c.repeatMode != Player.REPEAT_MODE_ONE
        ) {
            crossfadeVolumeFactor(
                c.currentPosition.coerceAtLeast(0),
                c.duration.takeIf { it > 0 } ?: 0L,
                crossfadeMs,
                fadeInMs
            )
        } else 1f
        var endFactor = 1f
        if ((sleepMode == SleepMode.END_OF_SONG ||
                (sleepMode == SleepMode.END_OF_QUEUE &&
                    c.currentMediaItemIndex >= c.mediaItemCount - 1)) &&
            c.duration > 0 && c.playWhenReady) {
            endFactor = sleepFadeFactor(
                (c.duration - c.currentPosition).coerceAtLeast(0L),
                minOf(c.duration, 600_000L)
            )
        }
        val normFactor = if (normalizationEnabled)
            normalizationFactor(normalizationGainDb) else 1f
        val target = (combinedVolumeFactor(crossFactor, sleepFactor) *
            endFactor * normFactor).coerceIn(0f, 1f)
        if (kotlin.math.abs(c.volume - target) > 0.005f) {
            c.volume = target
        }
        lastAppliedTarget = target
    }

    private fun startPositionTicker() {
        if (positionJob != null) return
        positionJob = scope.launch {
            var ticks = 0
            while (true) {
                delay(500)
                ticks++
                controller?.let { c ->
                    if (c.isPlaying) {
                        if (abLoopShouldSeek(c.currentPosition, abStartMs, abEndMs)) {
                            c.seekTo(abStartMs ?: 0L)
                        }
                        // Pause just before auto-advance for sleep modes.
                        if (c.duration > 0 && c.duration - c.currentPosition in 1..600 &&
                            c.repeatMode == Player.REPEAT_MODE_OFF) {
                            val last = c.currentMediaItemIndex >= c.mediaItemCount - 1
                            if (sleepShouldPause(sleepMode, last, true)) {
                                c.pause(); clearSleepMode()
                            }
                        }
                        _state.value = _state.value.copy(
                            positionMs = c.currentPosition.coerceAtLeast(0),
                            durationMs = c.duration.takeIf { it > 0 } ?: _state.value.durationMs
                        )
                        // Persist every ~2 seconds so killing the app loses
                        // almost nothing.
                        if (ticks % 4 == 0) {
                            saveSession(c)
                            reportPosition(c)
                        }
                    }
                }
            }
        }
    }

    private fun reportPosition(player: Player) {
        val id = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        onPositionChanged?.invoke(
            id,
            player.currentPosition.coerceAtLeast(0),
            player.duration.takeIf { it > 0 } ?: 0L
        )
    }

    /** Persist queue, current song and position for the next app launch. */
    private fun clearSavedSession() {
        sessionPrefs.edit().remove("queue_ids")
            .remove("current_song_id").remove("queue_index")
            .remove("position_ms").apply()
    }

    private fun saveSession(player: Player, force: Boolean = false) {
        if (player.mediaItemCount == 0) return
        // Files opened from outside the library carry negative
        // ids and cannot be restored from the library; never let
        // one overwrite the previous library session.
        val currentId = player.currentMediaItem?.mediaId
            ?.toLongOrNull()?.takeIf { it > 0 } ?: return
        val now = System.currentTimeMillis()
        if (!force && now - lastSessionSaveAt < 1_500) return
        lastSessionSaveAt = now
        // Keep only library ids, remembering where the current
        // entry lands in the filtered queue.
        val indexedIds = (0 until player.mediaItemCount).mapNotNull { i ->
            player.getMediaItemAt(i).mediaId.toLongOrNull()
                ?.takeIf { it > 0 }?.let { i to it }
        }
        if (indexedIds.isEmpty()) return
        val queueIndex = indexedIds.indexOfFirst {
            it.first == player.currentMediaItemIndex
        }
        if (queueIndex < 0) return
        sessionPrefs.edit()
            .putString(
                "queue_ids",
                indexedIds.joinToString(",") { it.second.toString() }
            )
            .putLong("current_song_id", currentId)
            .putInt("queue_index", queueIndex)
            .putLong("position_ms", player.currentPosition.coerceAtLeast(0))
            .putBoolean("shuffle", player.shuffleModeEnabled)
            .putInt("repeat_mode", player.repeatMode)
            .putFloat("speed", player.playbackParameters.speed)
            .putString("queue_source", queueSource)
            .apply()
    }

    fun savedSession(): SavedSession? {
        // Filter out any negative external-file ids an older
        // build may have saved; they are not in the library.
        val ids = sessionPrefs.getString("queue_ids", null)
            ?.split(",")?.mapNotNull { it.toLongOrNull()?.takeIf { id -> id > 0 } }
            .orEmpty()
        if (ids.isEmpty()) return null
        return SavedSession(
            queueSongIds = ids,
            currentSongId = sessionPrefs.getLong("current_song_id", -1L).takeIf { it > 0 },
            queueIndex = sessionPrefs.getInt("queue_index", 0)
                .coerceIn(ids.indices),
            positionMs = sessionPrefs.getLong("position_ms", 0L),
            shuffle = sessionPrefs.getBoolean("shuffle", false),
            repeatMode = sessionPrefs.getInt("repeat_mode", Player.REPEAT_MODE_OFF),
            speed = sessionPrefs.getFloat("speed", 1f),
            queueSource = sessionPrefs.getString("queue_source", null)
        )
    }

    /**
     * Restore the previous session paused at the saved position, so the mini
     * player shows the last song and pressing play resumes exactly there.
     * Returns false when the controller is not connected yet.
     */
    fun restoreSession(songs: List<Song>, session: SavedSession): Boolean {
        val c = controller ?: return false
        if (songs.isEmpty() || c.mediaItemCount > 0) return false
        val index = songs.indexOfFirst { it.id == session.currentSongId }
            .takeIf { it >= 0 }
            ?: session.queueIndex.coerceIn(songs.indices)
        restoring = true
        queueGeneration++
        lastRemoved = null
        queueSource = session.queueSource
        lastRecordedSongId = songs[index].id
        c.shuffleModeEnabled = session.shuffle
        c.repeatMode = session.repeatMode
        c.playbackParameters = PlaybackParameters(session.speed.coerceIn(0.5f, 2f))
        c.setMediaItems(songs.map { it.toMediaItem() }, index, session.positionMs)
        c.prepare()
        c.pause()
        refresh(c)
        return true
    }

    private fun refresh(player: Player) {
        val item = player.currentMediaItem
        val meta = item?.mediaMetadata
        val queue = (0 until player.mediaItemCount).map { i ->
            val mi = player.getMediaItemAt(i)
            QueueItem(
                entryId = mi.mediaMetadata.extras
                    ?.getLong("queueEntryId") ?: 0L,
                songId = mi.mediaId.toLongOrNull() ?: -1L,
                title = mi.mediaMetadata.title?.toString() ?: "Unknown title",
                artist = mi.mediaMetadata.artist?.toString() ?: "Unknown artist",
                artwork = artworkOf(mi),
                album = mi.mediaMetadata.albumTitle?.toString() ?: "",
                durationMs = mi.mediaMetadata.extras
                    ?.getLong("songDurationMs") ?: 0L
            )
        }
        _state.value = _state.value.copy(
            connected = true,
            currentSongId = item?.mediaId?.toLongOrNull(),
            title = meta?.title?.toString() ?: "",
            artist = meta?.artist?.toString() ?: "",
            album = meta?.albumTitle?.toString() ?: "",
            artwork = item?.let { artworkOf(it) },
            isPlaying = player.isPlaying,
            showPauseIcon = showPauseIcon(
                player.playWhenReady,
                player.playbackState == Player.STATE_ENDED
            ),
            sleepMode = sleepMode,
            abStartMs = abStartMs,
            abEndMs = abEndMs,
            isBuffering = player.playbackState == Player.STATE_BUFFERING,
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = player.duration.takeIf { it > 0 } ?: 0L,
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode,
            queue = queue,
            queueIndex = player.currentMediaItemIndex,
            nextQueueIndex = player.nextMediaItemIndex
                .takeIf { it != player.currentMediaItemIndex } ?: -1,
            previousQueueIndex = player.previousMediaItemIndex
                .takeIf { it != player.currentMediaItemIndex } ?: -1,
            speed = player.playbackParameters.speed,
            queueSource = queueSource
        )
        // Keep the home-screen widgets in step, but only redraw them when
        // something they display actually changed.
        val title = _state.value.title
        val artist = _state.value.artist
        val artwork = _state.value.artwork
        // playWhenReady, not isPlaying: during buffering isPlaying is false
        // even though the user pressed play, which made the widget icon lag
        // or show the wrong sign.
        val playing = showPauseIcon(
            player.playWhenReady,
            player.playbackState == Player.STATE_ENDED
        )
        val key = "$title|$artist|${artwork?.identityKey}|$playing"
        if (key != lastWidgetKey) {
            lastWidgetKey = key
            LocalWaveWidgets.update(
                context, title, artist, artwork, playing,
                songId = _state.value.currentSongId ?: -1L
            )
        }
        if (player.mediaItemCount > 0) {
            saveSession(player, force = !player.isPlaying)
            // Only record the position when genuinely paused or ended.
            // Reporting during buffering (position briefly 0 after tapping
            // a song) used to erase that song's saved resume position.
            if (player.playbackState == Player.STATE_ENDED ||
                (player.playbackState == Player.STATE_READY && !player.playWhenReady)
            ) {
                reportPosition(player)
            }
        }
        // Pause/seek/track-change/repeat changes land here via
        // onEvents: restore or re-apply volume promptly instead
        // of waiting for the volume loop's next tick. A volume
        // write re-enters refresh() through onEvents, but the
        // second pass computes the same target and writes
        // nothing, so it cannot loop.
        applyVolume()
    }

    /** Per-song artwork identity carried by a media item. */
    private fun artworkOf(item: MediaItem): ArtworkSource {
        val extras = item.mediaMetadata.extras
        return ArtworkSource(
            identity = "song:${item.mediaId}",
            songUri = extras?.getString("songUri")?.let { Uri.parse(it) }
                ?: item.localConfiguration?.uri,
            albumArtUri = item.mediaMetadata.artworkUri,
            sizeBytes = extras?.getLong("songSize") ?: 0L,
            modifiedSec = extras?.getLong("songModified") ?: 0L
        )
    }

    private fun Song.toMediaItem(): MediaItem {
        val extras = Bundle().apply {
            putLong("songId", id)
            // Per-song artwork identity for notification/widgets: the
            // embedded cover in this file wins over the shared album
            // art in artworkUri (same album tag, different covers).
            putString("songUri", uri.toString())
            putLong("songSize", sizeBytes)
            putLong("songModified", dateModifiedSec)
            putLong("songDurationMs", durationMs)
            putLong("queueEntryId", nextQueueEntryId.incrementAndGet())
        }
        return MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist)
                    .setAlbumTitle(album)
                    .setArtworkUri(albumArtUri)
                    .setTrackNumber(if (track > 0) track else null)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    /** Play [songs] as the new queue, starting at [startIndex]. */
    fun playSongs(
        songs: List<Song>,
        startIndex: Int = 0,
        shuffle: Boolean = false,
        startPositionMs: Long = 0L,
        source: String? = null
    ) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        // Save the outgoing song's exact position before switching, so it
        // resumes there later even if it drops out of Continue listening.
        if (c.mediaItemCount > 0) reportPosition(c)
        val items = songs.map { it.toMediaItem() }
        val start = if (shuffle) songs.indices.random() else startIndex.coerceIn(songs.indices)
        lastRecordedSongId = null
        queueGeneration++
        lastRemoved = null
        queueSource = source ?: if (songs.size == 1) "Single song" else "Library"
        smartContinuedForEntry = -1L
        c.shuffleModeEnabled = shuffle
        c.setMediaItems(items, start, if (shuffle) 0L else startPositionMs.coerceAtLeast(0))
        c.prepare()
        c.play()
        refresh(c)
    }

    /** Tag edit (1.9.1): update queue/player/notification metadata
     *  immediately, preserving entry ids and playback position. */
    fun updateSongMetadata(song: Song) {
        val c = controller ?: return
        for (i in 0 until c.mediaItemCount) {
            val old = c.getMediaItemAt(i)
            if (old.mediaId.toLongOrNull() != song.id) continue
            val extras = Bundle(old.mediaMetadata.extras ?: Bundle()).apply {
                putLong("songSize", song.sizeBytes)
                putLong("songModified", song.dateModifiedSec)
            }
            val updated = old.buildUpon().setMediaMetadata(
                old.mediaMetadata.buildUpon()
                    .setTitle(song.title).setArtist(song.artist)
                    .setAlbumTitle(song.album).setExtras(extras).build()
            ).build()
            runCatching { c.replaceMediaItem(i, updated) }
        }
        lastWidgetKey = null
        refresh(c)
        if (_state.value.currentSongId == song.id) {
            LocalWaveWidgets.update(
                context, song.title, song.artist, song.artwork,
                _state.value.showPauseIcon, songId = song.id
            )
            com.localwave.player.playback.PlayerService.instance
                ?.refreshWidgetTheme()
        }
    }

    fun playQueueIndex(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            // Replaying the current queue entry is a new play.
            if (index == c.currentMediaItemIndex) lastRecordedSongId = null
            c.seekTo(index, 0L)
            c.play()
        }
    }

    /** Insert right after the current track. */
    fun playNext(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playSongs(listOf(song)); return
        }
        c.addMediaItem((c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount), song.toMediaItem())
        refresh(c)
    }

    fun addToQueue(song: Song) {
        val c = controller ?: return
        if (c.mediaItemCount == 0) {
            playSongs(listOf(song)); return
        }
        c.addMediaItem(song.toMediaItem())
        refresh(c)
    }

    /** Insert [songs] right after the current track, in order. */
    fun playNextSongs(songs: List<Song>) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        if (c.mediaItemCount == 0) {
            playSongs(songs); return
        }
        c.addMediaItems(
            (c.currentMediaItemIndex + 1).coerceAtMost(c.mediaItemCount),
            songs.map { it.toMediaItem() }
        )
        refresh(c)
    }

    /** Append [songs] to the end of the queue, in order. */
    fun addSongsToQueue(songs: List<Song>) {
        val c = controller ?: return
        if (songs.isEmpty()) return
        if (c.mediaItemCount == 0) {
            playSongs(songs); return
        }
        c.addMediaItems(songs.map { it.toMediaItem() })
        refresh(c)
    }

    /**
     * Delete ONE queue entry (2.0.25), including the song that is
     * playing. The file, playlists and favourites are untouched;
     * only this queue entry goes. Returns false when the entry is
     * already gone, so the UI never shows a false Undo message.
     * Deleting the playing song moves to the next song (previous
     * if none, paused; empty queue if it was the only song).
     */
    fun removeQueueEntry(entryId: Long, fallbackIndex: Int = -1): Boolean {
        val c = controller ?: return false
        val index = if (entryId != 0L) {
            (0 until c.mediaItemCount).firstOrNull {
                c.getMediaItemAt(it).mediaMetadata.extras
                    ?.getLong("queueEntryId") == entryId
            } ?: return false
        } else {
            fallbackIndex.takeIf { it in 0 until c.mediaItemCount }
                ?: return false
        }
        val current = c.currentMediaItemIndex
        val wasCurrent = index == current
        val removed = RemovedQueueEntry(
            item = c.getMediaItemAt(index),
            index = index,
            wasCurrent = wasCurrent,
            positionMs = if (wasCurrent)
                c.currentPosition.coerceAtLeast(0) else 0L,
            playWhenReady = c.playWhenReady,
            generation = queueGeneration
        )
        if (!wasCurrent) {
            lastRemoved = removed
            c.removeMediaItem(index)
            refresh(c)
            return true
        }
        reportPosition(c)
        val successor = queueRemovalSuccessor(
            c.mediaItemCount, current,
            c.nextMediaItemIndex, c.previousMediaItemIndex
        )
        lastRemoved = removed
        when {
            successor < 0 -> {
                c.pause()
                c.clearMediaItems()
                clearSavedSession()
                lastRecordedSongId = null
            }
            successor > current -> {
                // Next song keeps the play/pause state.
                c.seekTo(successor, 0L)
                c.removeMediaItem(index)
            }
            else -> {
                // Only an earlier song remains: land on it paused,
                // like the device-delete fallback.
                c.pause()
                c.seekTo(successor, 0L)
                c.removeMediaItem(index)
            }
        }
        refresh(c)
        return true
    }

    fun removeFromQueue(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            val entryId = c.getMediaItemAt(index).mediaMetadata.extras
                ?.getLong("queueEntryId") ?: 0L
            removeQueueEntry(entryId, index)
        }
    }

    /** Put back the last deleted queue entry at its old place. */
    fun undoRemoveFromQueue() {
        val c = controller ?: return
        val removed = lastRemoved ?: return
        lastRemoved = null
        if (removed.generation != queueGeneration) return
        val index = removed.index.coerceIn(0, c.mediaItemCount)
        if (c.mediaItemCount == 0) {
            c.setMediaItems(
                listOf(removed.item), 0, removed.positionMs
            )
            c.prepare()
            if (removed.playWhenReady) c.play() else c.pause()
            refresh(c)
            return
        }
        c.addMediaItem(index, removed.item)
        if (removed.wasCurrent) {
            c.seekTo(index, removed.positionMs)
            if (removed.playWhenReady) c.play() else c.pause()
        }
        refresh(c)
    }

    fun moveInQueue(from: Int, to: Int) {
        val c = controller ?: return
        if (from in 0 until c.mediaItemCount && to in 0 until c.mediaItemCount) {
            c.moveMediaItem(from, to)
            refresh(c)
        }
    }

    /** Apply a drag-reorder: [order] lists original indices in new order. */
    fun reorderQueue(order: List<Int>) {
        val c = controller ?: return
        if (order.size != c.mediaItemCount) return
        // queueReorderMoves starts from the identity order; the
        // old code started from [order] itself and issued no
        // moves at all, so drags snapped back (2.0.14 fix).
        for ((from, to) in queueReorderMoves(order)) {
            c.moveMediaItem(from, to)
        }
        refresh(c)
    }

    /** Shuffle only Next up (1.8.0); current and earlier stay put. */
    fun shuffleNextUp() {
        val c = controller ?: return
        if (c.mediaItemCount - c.currentMediaItemIndex < 3) return
        // Physical order becomes the playback order, so the
        // shuffle-mode random order is switched off; otherwise
        // Next would not follow the shuffled list shown.
        c.shuffleModeEnabled = false
        reorderQueue(
            shuffledNextUpOrder(
                c.mediaItemCount, c.currentMediaItemIndex,
                System.nanoTime()
            )
        )
    }

    fun clearQueueKeepingCurrent() {
        val c = controller ?: return
        lastRemoved = null
        val current = c.currentMediaItemIndex
        queueSource = "Single song"
        // Remove everything after, then everything before the current track.
        if (c.mediaItemCount > current + 1) c.removeMediaItems(current + 1, c.mediaItemCount)
        if (current > 0) c.removeMediaItems(0, current)
        refresh(c)
    }

    fun togglePlayPause() {
        val c = controller ?: return
        if (showPauseIcon(c.playWhenReady,
                c.playbackState == Player.STATE_ENDED)) c.pause() else {
            if (c.playbackState == Player.STATE_ENDED) c.seekTo(0L)
            c.play()
        }
        refresh(c)
    }

    fun next() {
        controller?.let {
            if (it.mediaItemCount > 0) reportPosition(it)
            it.seekToNextMediaItem()
        }
    }
    fun previous() {
        controller?.let {
            if (it.mediaItemCount > 0) reportPosition(it)
            // Standard behaviour: restart the track if we are well into it.
            if (it.currentPosition > 3000 || !it.hasPreviousMediaItem()) it.seekTo(0L)
            else it.seekToPreviousMediaItem()
        }
    }

    /**
     * Remove every queue entry for a song deleted from the device.
     * If it is playing, move to the next song first (keeping the
     * play/pause state); if it is the only song, stop and clear.
     */
    fun removeSongFromQueue(songId: Long) {
        val c = controller ?: return
        lastRemoved = null
        val indices = (0 until c.mediaItemCount).filter {
            c.getMediaItemAt(it).mediaId.toLongOrNull() == songId
        }
        if (indices.isEmpty()) return
        val current = c.currentMediaItemIndex
        if (current in indices) {
            val nextIndex = (current + 1 until c.mediaItemCount)
                .firstOrNull { it !in indices }
            val prevIndex = (current - 1 downTo 0)
                .firstOrNull { it !in indices }
            when {
                nextIndex != null -> c.seekTo(nextIndex, 0L)
                prevIndex != null -> {
                    c.pause()
                    c.seekTo(prevIndex, 0L)
                }
                else -> {
                    c.pause()
                    c.clearMediaItems()
                    clearSavedSession()
                    refresh(c)
                    return
                }
            }
        }
        indices.sortedDescending().forEach { c.removeMediaItem(it) }
        refresh(c)
    }

    /** Previous song (artwork swipe), even past the restart point. */
    fun previousTrack() {
        val c = controller ?: return
        if (c.mediaItemCount > 0) reportPosition(c)
        if (c.hasPreviousMediaItem()) c.seekToPreviousMediaItem()
        else c.seekTo(0L)
    }

    fun seekTo(positionMs: Long) {
        controller?.seekTo(positionMs.coerceAtLeast(0))
        _state.value = _state.value.copy(positionMs = positionMs.coerceAtLeast(0))
    }

    /** Jump forward/backward by [deltaMs] (double-tap seek), clamped to the track. */
    fun seekBy(deltaMs: Long) {
        val c = controller ?: return
        val target = seekTarget(c.currentPosition, deltaMs, c.duration)
        c.seekTo(target)
        _state.value = _state.value.copy(positionMs = target)
    }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
        refresh(c)
    }

    fun cycleRepeat() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        refresh(c)
    }

    fun setSpeed(speed: Float) {
        val c = controller ?: return
        c.playbackParameters = PlaybackParameters(speed.coerceIn(0.5f, 2f))
        refresh(c)
    }

    /**
     * Pause playback after [minutes]; null cancels. Volume fades
     * out over the final minute (or last 10% of a short timer)
     * through the shared volume owner; cancelling restores it.
     */
    fun setSleepTimer(minutes: Int?) {
        sleepMode = if (minutes == null) SleepMode.OFF else SleepMode.MINUTES
        sleepJob?.cancel()
        sleepJob = null
        sleepDeadlineMs = 0L
        sleepTotalMs = 0L
        if (minutes == null) {
            _state.value = _state.value.copy(sleepRemainingSec = null)
            applyVolume()
            return
        }
        val totalSec = minutes * 60L
        sleepTotalMs = totalSec * 1000L
        sleepDeadlineMs = System.currentTimeMillis() + sleepTotalMs
        _state.value = _state.value.copy(sleepRemainingSec = totalSec)
        applyVolume()
        sleepJob = scope.launch {
            var remaining = totalSec
            while (remaining > 0) {
                delay(1000)
                remaining--
                _state.value = _state.value.copy(sleepRemainingSec = remaining)
            }
            controller?.pause()
            sleepMode = SleepMode.OFF
            sleepDeadlineMs = 0L
            sleepTotalMs = 0L
            _state.value = _state.value.copy(sleepRemainingSec = null)
            applyVolume()
        }
    }

    fun setSleepMode(mode: SleepMode) {
        if (mode == SleepMode.MINUTES) return
        sleepJob?.cancel(); sleepJob = null
        sleepDeadlineMs = 0L; sleepTotalMs = 0L
        sleepMode = mode
        _state.value = _state.value.copy(
            sleepRemainingSec = null, sleepMode = mode
        )
        applyVolume()
    }
    private fun clearSleepMode() {
        sleepMode = SleepMode.OFF
        _state.value = _state.value.copy(sleepMode = SleepMode.OFF)
        applyVolume()
    }
    /** Cycle A-B: set A, set B, clear. Returns label state. */
    fun cycleAbRepeat() {
        val c = controller ?: return
        when {
            abStartMs == null -> {
                abStartMs = c.currentPosition.coerceAtLeast(0)
                abEndMs = null; abSongId = c.currentMediaItem?.mediaId?.toLongOrNull()
            }
            abEndMs == null -> {
                val pos = c.currentPosition.coerceAtLeast(0)
                if (pos > (abStartMs ?: 0L) + 500) abEndMs = pos
                else { abStartMs = pos }
            }
            else -> { abStartMs = null; abEndMs = null }
        }
        refresh(c)
    }
    fun setNormalization(enabled: Boolean) {
        normalizationEnabled = enabled
        normalizationGainDb = if (enabled) normalizationProvider?.invoke(
            controller?.currentMediaItem?.mediaId?.toLongOrNull()
        ) else null
        applyVolume()
    }
    fun refreshNormalization() {
        if (normalizationEnabled) {
            normalizationGainDb = normalizationProvider?.invoke(
                controller?.currentMediaItem?.mediaId?.toLongOrNull()
            )
            applyVolume()
        }
    }
    fun setGapless(enabled: Boolean) {
        gaplessEnabled = enabled
        // Same-process service player: skip-silence trims encoder/
        // silence gaps. Crossfade, when on, takes precedence in UI copy.
        runCatching {
            PlayerService.instance?.player?.setSkipSilenceEnabled(
                enabled && crossfadeMs == 0L
            )
        }
    }
}
