package com.localwave.player.ui

import android.content.Context
import android.media.AudioManager
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.localwave.player.data.Song
import com.localwave.player.playback.PlayerController
import com.localwave.player.playback.QueueItem
import com.localwave.player.playback.PlayerUiState
import com.localwave.player.util.formatDuration
import com.localwave.player.util.loadSidecarLyrics
import com.localwave.player.util.GestureAxis
import com.localwave.player.util.SwipeArtAction
import com.localwave.player.util.gestureAxis
import com.localwave.player.util.miniSwipeUpOpens
import com.localwave.player.util.playerArtworkHeightDp
import com.localwave.player.util.pullTravelFraction
import com.localwave.player.util.rootFingerDelta
import com.localwave.player.util.sheetTravelPx
import com.localwave.player.util.artScaleForExpand
import com.localwave.player.util.artTransitionDirection
import com.localwave.player.util.shouldMinimisePull
import com.localwave.player.util.queueSheetShouldClose
import com.localwave.player.util.swipeArtAction
import com.localwave.player.util.pagerDragOffset
import com.localwave.player.util.pagerReleaseAction
import com.localwave.player.util.pagerSnapTarget
import com.localwave.player.util.pagerPitchPx
import com.localwave.player.util.pagerSlotIndex
import com.localwave.player.util.shownSeekPositionMs
import com.localwave.player.util.canSwipeRemoveQueueRow
import com.localwave.player.util.queueEntryKey
import com.localwave.player.util.currentLyricIndex
import com.localwave.player.util.lyricsAreSynced
import com.localwave.player.util.queueDragCrossing
import com.localwave.player.util.queueNextUpIndices
import com.localwave.player.util.queueEarlierIndices
import com.localwave.player.util.fullQueueOrderAfterNextReorder
import com.localwave.player.util.playNextTargetIndex
import com.localwave.player.util.queueEdgeScrollSpeedPxPerSec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// Mini player
// ---------------------------------------------------------------------------

/** One song as shown in the mini player, for the slide transition. */
private data class MiniSlide(
    val songId: Long?,
    val queueIndex: Int,
    val artwork: com.localwave.player.data.ArtworkSource?,
    val title: String,
    val artist: String
)

@Composable
fun MiniPlayer(
    state: PlayerUiState,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    artShape: com.localwave.player.data.ArtShape =
        com.localwave.player.data.ArtShape.SQUARE
) {
    if (!state.hasTrack) return
    // Previous cover, held while the next extracts (no placeholder).
    val miniArtLoad = rememberSongArtKeyed(state.artwork, 256)
    val miniDensity = LocalDensity.current
    val currentOnOpen by rememberUpdatedState(onOpen)
    Surface(
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        color = dynamicContainerColor(MaterialTheme.colorScheme.surface, 0.45f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            val progress = if (state.durationMs > 0) {
                (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f)
            } else 0f
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Cover + title slide/fade to the next song instead of
                // snapping; direction follows the queue movement.
                AnimatedContent(
                    targetState = MiniSlide(
                        state.currentSongId, state.queueIndex, state.artwork,
                        state.title, state.artist
                    ),
                    transitionSpec = {
                        val direction = artTransitionDirection(
                            initialState.queueIndex, targetState.queueIndex,
                            state.queue.size, 0, 0
                        )
                        (slideInHorizontally(
                            tween(300, easing = FastOutSlowInEasing)
                        ) { direction * it / 3 } +
                            fadeIn(tween(200, delayMillis = 60))) togetherWith
                            (slideOutHorizontally(
                                tween(300, easing = FastOutSlowInEasing)
                            ) { -direction * it / 3 } + fadeOut(tween(140)))
                    },
                    label = "miniPlayerSong",
                    modifier = Modifier.weight(1f)
                        // 1.9.5: ONE gesture decides tap vs swipe-up.
                        // Clickable + vertical-drag detectors competed
                        // and taps were lost on some phones.
                        .pointerInput(Unit) {
                            val slop = viewConfiguration.touchSlop
                            val thresholdPx = with(miniDensity) { 36.dp.toPx() }
                            awaitPointerEventScope {
                                while (true) {
                                    val down = awaitPointerEvent().changes
                                        .firstOrNull { it.changedToDown() } ?: continue
                                    val tracker = VelocityTracker()
                                    tracker.addPosition(down.uptimeMillis, down.position)
                                    var total = androidx.compose.ui.geometry.Offset.Zero
                                    var up = false
                                    while (!up) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes
                                            .firstOrNull { it.id == down.id } ?: break
                                        tracker.addPosition(change.uptimeMillis, change.position)
                                        total = change.position - down.position
                                        if (kotlin.math.abs(total.x) > slop ||
                                            kotlin.math.abs(total.y) > slop) change.consume()
                                        if (!change.pressed) {
                                            up = true
                                            if (
                                                com.localwave.player.util.miniReleaseOpens(
                                                    total.x, total.y,
                                                    tracker.calculateVelocity().y,
                                                    slop, thresholdPx)) currentOnOpen()
                                        }
                                    }
                                }
                            }
                        }
                ) { slide ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AlbumArt(
                            slide.artwork, 48.dp,
                            round = artShape == com.localwave.player.data.ArtShape.ROUND,
                            holdBitmap = miniArtLoad.bitmap
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(slide.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface)
                            Text(slide.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                IconButton(onClick = onToggle) {
                    // Buffering must not flip/blank the icon (flicker).
                    Icon(
                        if (state.showPauseIcon) Icons.Filled.Pause
                        else Icons.Filled.PlayArrow,
                        contentDescription = if (state.showPauseIcon) "Pause" else "Play",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(onClick = onNext) {
                    Icon(Icons.Filled.SkipNext, contentDescription = "Next track",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(30.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Full player
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingScreen(
    state: PlayerUiState,
    currentSong: Song?,
    isFavorite: Boolean,
    controller: PlayerController,
    doubleTapSeekSec: Int = 10,
    onClose: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit,
    onEqualizer: () -> Unit,
    onOpenQueue: () -> Unit,
    artShape: com.localwave.player.data.ArtShape =
        com.localwave.player.data.ArtShape.SQUARE,
    swipeArtwork: Boolean = true,
    showVolumeSlider: Boolean = true,
    playerSlideGestures: Boolean = true,
    // 0 = mini player only, 1 = full player. Owned by the app root,
    // which morphs this screen (travel/scale/fade) with it; the pull
    // gesture below drives it through the callbacks so minimising
    // animates to completion instead of snapping away.
    expandProgress: () -> Float = { 1f },
    // Android 11 and older: no artwork expand scale layer either.
    plainPlayerTransition: Boolean = false,
    onPullDrag: (Float, Float) -> Unit = { _, _ -> },
    onPullRelease: suspend (Boolean) -> Unit = {}
) {
    // No held previous bitmap in the pager (1.6.0): adjacent
    // covers are prefetched, and a lagging extraction shows the
    // plain gradient rather than the previous song's cover.
    var showLyrics by remember { mutableStateOf(false) }
    val artExpanded = artShape == com.localwave.player.data.ArtShape.FULL_SCREEN
    var showSleep by remember { mutableStateOf(false) }
    var showSpeed by remember { mutableStateOf(false) }
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    // Double-tap seek feedback: which side was tapped, plus a counter so
    // repeated taps restart the fade-out.
    var seekForward by remember { mutableStateOf<Boolean?>(null) }
    // Direction of the most recent double-tap. Kept separate from visibility
    // so the fade-out animation does not flip to the backward icon/position
    // when seekForward is cleared to null.
    var lastSeekForward by remember { mutableStateOf(true) }
    var seekTapCount by remember { mutableIntStateOf(0) }
    // Running signed total for the bubble (1.9.4): 3 taps of +10s
    // show +30s; opposite tap nets off; resets when bubble fades.
    var seekTotalSec by remember { mutableIntStateOf(0) }
    LaunchedEffect(seekTapCount) {
        if (seekTapCount > 0) {
            delay(650)
            seekForward = null
            seekTotalSec = 0
        }
    }
    if (plainPlayerTransition) {
        val view = LocalView.current
        val plainBackground = MaterialTheme.colorScheme.background
        androidx.compose.runtime.SideEffect {
            view.setBackgroundColor(plainBackground.toArgb())
        }
        LaunchedEffect(state.currentSongId) {
            repeat(4) {
                view.postInvalidate()
                view.requestLayout()
                delay(16)
            }
        }
    }


    // Pull down anywhere to minimise (YouTube Music style) and swipe
    // the artwork sideways for next/previous. Gesture robustness
    // (1.5.6 fix): the artwork has ONE unified drag detector that
    // locks onto the dominant axis and consumes the touch, so the
    // scrolling content / nested-scroll pull can no longer steal a
    // diagonal swipe before the horizontal detector starts (the
    // cover simply never moved). Pull-down from elsewhere goes
    // through nested scroll while the content is at the top. The
    // sheet follows the finger roughly 1:1 and thresholds are
    // modest, so an ordinary pull/swipe always registers.
    // Interactive children keep their own gestures: sliders consume
    // their drags, buttons and double-tap seek are taps.
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val pullThresholdPx = with(density) { 72.dp.toPx() }
    val artSwipeThresholdPx = with(density) { 56.dp.toPx() }
    // Raw finger travel of the current pull, in px (undamped).
    // Synchronous snapshot state (2.0.17), like pagerOffsetPx:
    // launching a coroutine per move to snapTo() queued stale
    // pull values and blinked during a slow pull.
    val pullOffset = remember { mutableFloatStateOf(0f) }
    val pullScope = rememberCoroutineScope()
    suspend fun animatePullOffsetTo(target: Float, durationMillis: Int) {
        animate(
            initialValue = pullOffset.value,
            targetValue = target,
            animationSpec = tween(durationMillis)
        ) { value, _ -> pullOffset.value = value }
    }
    // Artwork pager (1.5.8, YouTube-Music style): the covers form a
    // horizontal strip — previous, current, next, with a small gap —
    // and the strip offset follows the finger 1:1, so the neighbour
    // is already visible beside the current cover while dragging.
    // The strip is anchored on [anchorSongId], which swaps to the
    // neighbour in the same frame the strip settles on it, so the
    // player state catching up a moment later changes nothing on
    // screen (no jump, no placeholder, no ghost).
    // Strip offset as plain snapshot state, NOT an Animatable:
    // commit swaps the anchor and resets this to 0 in one
    // synchronous block, so both land in the same frame. With
    // Animatable.snapTo (a suspend call) the anchor swap could
    // recompose first and show the new cover shifted one page for
    // a frame — the commit jump/flicker in the 1.5.8 recording.
    // Drag events also set it directly instead of launching a
    // coroutine per move event.
    var pagerOffsetPx by remember { mutableFloatStateOf(0f) }
    var pagerJob by remember { mutableStateOf<Job?>(null) }
    var pagerPagePx by remember { mutableFloatStateOf(0f) }
    var anchorIndex by remember { mutableIntStateOf(state.queueIndex) }
    var anchorSongId by remember { mutableStateOf(state.currentSongId) }
    // Song a pager commit is waiting for the player to confirm.
    var expectedSongId by remember { mutableStateOf<Long?>(null) }
    // Cover shown in the exit slot during a button / auto-advance /
    // notification song change, when the queue neighbour is not the
    // song that was playing (shuffle jump, tapped song).
    var externalOldArtwork by remember {
        mutableStateOf<com.localwave.player.data.ArtworkSource?>(null)
    }
    var externalDirection by remember { mutableIntStateOf(0) }
    // True while the unified artwork drag owns the touch, so the
    // nested-scroll pull does not also act on the same finger.
    var artGestureActive by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    // Latest callbacks without recreating gesture machinery on every
    // recomposition (the position tick recomposes this screen twice
    // a second; recreating the nested-scroll connection that often
    // could interrupt an ongoing pull).
    val currentOnPullDrag by rememberUpdatedState(onPullDrag)
    val currentOnPullRelease by rememberUpdatedState(onPullRelease)
    val currentOnOpenQueue by rememberUpdatedState(onOpenQueue)
    val currentSlideGestures by rememberUpdatedState(playerSlideGestures)
    // One queue opening per slide-up gesture, however many of the
    // artwork / nested-scroll / row detectors see the same finger.
    var queueOpenedAtMs by remember { mutableStateOf(0L) }
    fun openQueueOnce() {
        val now = System.currentTimeMillis()
        if (now - queueOpenedAtMs < 900L) return
        queueOpenedAtMs = now
        currentOnOpenQueue()
    }
    val currentExpandProgress by rememberUpdatedState(expandProgress)
    // Direction the user just asked for (swipe / Next / Previous), so
    // the cover slides the right way even on a shuffle jump. It goes
    // stale quickly (see artTransitionDirection) in case no song
    // change follows, e.g. Previous restarting the track.
    var pendingDirection by remember { mutableIntStateOf(0) }
    var pendingAtMs by remember { mutableStateOf(0L) }
    fun markPending(direction: Int) {
        pendingDirection = direction
        pendingAtMs = System.currentTimeMillis()
    }
    val repeatAll = state.repeatMode == Player.REPEAT_MODE_ALL
    val anchorItem = state.queue.getOrNull(anchorIndex)
        ?.takeIf { it.songId == anchorSongId }
        ?: state.queue.firstOrNull { it.songId == anchorSongId }
    val anchorIsCurrent = anchorSongId != null &&
        anchorSongId == state.currentSongId
    // Immediate neighbours: the player's own next/previous indices
    // while the anchor is the playing song (shuffle- and repeat-
    // aware); queue order while the anchor is one commit ahead of
    // the player during rapid repeated swipes.
    val nextPagerIndex = if (anchorIsCurrent) state.nextQueueIndex
        else pagerSlotIndex(anchorIndex, 1, state.queue.size, repeatAll)
    val previousPagerIndex = if (anchorIsCurrent) state.previousQueueIndex
        else pagerSlotIndex(anchorIndex, -1, state.queue.size, repeatAll)
    val hasNextNeighbour = nextPagerIndex in state.queue.indices &&
        nextPagerIndex != anchorIndex
    val hasPreviousNeighbour = previousPagerIndex in state.queue.indices &&
        previousPagerIndex != anchorIndex
    // Seek display follows the anchor song: its own duration (from
    // the queue item) and 0 while a commit is in flight, so the bar
    // and times never show the old song's position/duration against
    // the new cover, then jump (1.5.8 flicker). The player's real
    // duration is only a fallback when the queue item lacks one.
    val duration = (anchorItem?.durationMs?.takeIf { it > 0L }
        ?: state.durationMs).coerceAtLeast(1L)
    val shownPosition = scrubbing?.let { (it * duration).toLong() }
        ?: shownSeekPositionMs(anchorIsCurrent, state.positionMs, duration)
    // Settle the strip on the neighbour, swap the anchor in the same
    // frame, then change the song through the same route as the
    // Next/Previous buttons (queue/shuffle order, resume settings).
    suspend fun animatePagerTo(
        target: Float,
        durationMillis: Int,
        velocity: Float = 0f
    ) {
        val start = pagerOffsetPx
        if (start == target) return
        animate(
            initialValue = start,
            targetValue = target,
            initialVelocity = velocity,
            animationSpec = tween(
                durationMillis, easing = FastOutSlowInEasing
            )
        ) { value, _ -> pagerOffsetPx = value }
    }
    fun commitPager(action: SwipeArtAction, velocity: Float = 0f) {
        val targetIndex = when (action) {
            SwipeArtAction.NEXT -> nextPagerIndex
            SwipeArtAction.PREVIOUS -> previousPagerIndex
            SwipeArtAction.NONE -> -1
        }
        val target = state.queue.getOrNull(targetIndex)
        pagerJob?.cancel()
        if (action == SwipeArtAction.NONE || target == null ||
            pagerPagePx <= 0f
        ) {
            pagerJob = pullScope.launch {
                animatePagerTo(0f, 220, velocity)
                externalOldArtwork = null
            }
            return
        }
        val direction = if (action == SwipeArtAction.NEXT) 1 else -1
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        markPending(direction)
        pagerJob = pullScope.launch {
            animatePagerTo(
                pagerSnapTarget(action, pagerPagePx), 280, velocity
            )
            // Atomic: anchor swap + offset reset in one synchronous
            // block = one recomposition, neighbour cover stays
            // exactly where the settle left it (now slot 0 at 0).
            expectedSongId = target.songId
            anchorIndex = targetIndex
            anchorSongId = target.songId
            externalOldArtwork = null
            pagerOffsetPx = 0f
            if (action == SwipeArtAction.NEXT) controller.next()
            else controller.previousTrack()
        }
    }
    // Song changes that did not come from the pager (Next/Previous
    // buttons, auto-advance, notification, tapped song): anchor on
    // the new song and slide the strip in from the neighbour slot,
    // with the old cover in the exit slot. A pager commit already
    // swapped the anchor, so its confirmation lands here as a no-op.
    val currentAnchorItem by rememberUpdatedState(anchorItem)
    LaunchedEffect(state.currentSongId, state.queueIndex) {
        val songId = state.currentSongId ?: return@LaunchedEffect
        if (songId == anchorSongId) {
            anchorIndex = state.queueIndex
            if (expectedSongId == songId) expectedSongId = null
            return@LaunchedEffect
        }
        val oldArtwork = currentAnchorItem?.artwork
        val hadAnchor = anchorSongId != null
        val direction = artTransitionDirection(
            anchorIndex, state.queueIndex, state.queue.size,
            pendingDirection, System.currentTimeMillis() - pendingAtMs
        )
        // Atomic: anchor, exit-slot cover and the starting offset
        // all land in one frame. Previously the anchor swapped
        // first and snapTo ran in a launched coroutine, so the new
        // cover flashed centred, jumped to the side, then slid in.
        pagerJob?.cancel()
        if (hadAnchor && pagerPagePx > 0f) {
            externalOldArtwork = oldArtwork
            externalDirection = direction
            pagerOffsetPx = direction * pagerPagePx
        } else {
            pagerOffsetPx = 0f
        }
        anchorIndex = state.queueIndex
        anchorSongId = songId
        expectedSongId = null
        if (hadAnchor && pagerPagePx > 0f) {
            pagerJob = pullScope.launch {
                animatePagerTo(0f, 330)
                externalOldArtwork = null
            }
        }
    }
    // The exit-slot (previous) cover must never linger: the moment
    // the strip is centred, it is cleared — even if its slide
    // animation was interrupted/cancelled before the clear at the
    // end of the animation block could run (1.6.0).
    LaunchedEffect(pagerOffsetPx) {
        if (pagerOffsetPx == 0f && externalOldArtwork != null) {
            externalOldArtwork = null
        }
    }
    val screenHeightDp =
        androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp
    val screenHeightPx = with(density) { screenHeightDp.dp.toPx() }
    // Pull accumulator is reset only by explicit release/open
    // transitions below. (2.0.18: a snapshotFlow reset at
    // progress>=0.999 wiped slow nested pulls mid-gesture, because
    // a small pull keeps progress above 0.999 while artGestureActive
    // is false outside the artwork.)
    var nestedPullBase by remember { mutableFloatStateOf(1f) }
    var nestedQueueSwipePx by remember { mutableFloatStateOf(0f) }
    val pullConnection = remember(scrollState, pullThresholdPx, screenHeightPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (artGestureActive) return Offset.Zero
                // Slide up from any position opens the queue
                // (2.0.25): intercept upward travel before the
                // player content scrolls, unless this same finger
                // is pushing a pull-down back up.
                if (currentSlideGestures && available.y < 0f &&
                    pullOffset.value <= 0f
                ) {
                    nestedQueueSwipePx += -available.y
                    if (nestedQueueSwipePx >= pullThresholdPx) {
                        nestedQueueSwipePx = 0f
                        openQueueOnce()
                    }
                    return Offset(0f, available.y)
                }
                if (available.y > 0f) nestedQueueSwipePx = 0f
                val pullingDown = currentSlideGestures &&
                    available.y > 0f &&
                    (scrollState.value == 0 || pullOffset.value > 0f)
                val pushingBack = available.y < 0f && pullOffset.value > 0f
                if (!pullingDown && !pushingBack) return Offset.Zero
                if (pullOffset.value <= 0f) {
                    nestedPullBase = currentExpandProgress()
                }
                val next = (pullOffset.value + available.y).coerceAtLeast(0f)
                pullOffset.value = next
                currentOnPullDrag(
                    nestedPullBase,
                    pullTravelFraction(next, screenHeightPx)
                )
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (nestedQueueSwipePx > 0f && !artGestureActive) {
                    val swipe = nestedQueueSwipePx
                    nestedQueueSwipePx = 0f
                    if (currentSlideGestures && miniSwipeUpOpens(
                            -swipe, available.y, pullThresholdPx
                        )
                    ) openQueueOnce()
                    return available
                }
                if (pullOffset.value <= 0f || artGestureActive) {
                    return Velocity.Zero
                }
                if (shouldMinimisePull(pullOffset.value, available.y, pullThresholdPx)) {
                    pullOffset.value = 0f
                    currentOnPullRelease(true)
                } else {
                    pullScope.launch {
                        animatePullOffsetTo(0f, 220)
                    }
                    currentOnPullRelease(false)
                }
                return available
            }
        }
    }
    // Player layout fit (2.0.25): with the volume slider hidden,
    // reserve a two-line title plus every control row and cap the
    // artwork by what is left, so the player never scrolls just
    // because a song name wrapped to two lines.
    val playerConfig =
        androidx.compose.ui.platform.LocalConfiguration.current
    val desiredArtHeightDp = run {
        val cover = (playerConfig.screenWidthDp - 48).coerceAtLeast(160)
        if (artExpanded) cover + (playerConfig.screenHeightDp - 432 -
            cover).coerceIn(0, 72) else cover
    }
    val reservedPlayerDp = 84f +
        (if (artExpanded) 6f else 12f) +
        92f * density.fontScale + 10f + 48f +
        18f * density.fontScale + 8f + 92f + 12f +
        (74f + 16f * density.fontScale) + 12f + 12f
    val fittedArtHeightDp = playerArtworkHeightDp(
        desiredArtHeightDp.toFloat(),
        screenHeightDp.toFloat(),
        reservedPlayerDp,
        showVolumeSlider
    ).dp

    // Slide down / up starting on a control row (header, title,
    // transport, tools): taps on the buttons inside still work,
    // a vertical drag past touch slop belongs to the slide.
    // Sliders keep their own gesture; the artwork has its unified
    // detector; empty areas go through nested scroll above.
    fun Modifier.playerSlide(): Modifier =
        if (!playerSlideGestures) this else this.pointerInput(
            pullThresholdPx, screenHeightPx
        ) {
            var totalDy = 0f
            var baseProgress = 1f
            var openedQueue = false
            val tracker = VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = {
                    totalDy = 0f
                    openedQueue = false
                    baseProgress = currentExpandProgress()
                    tracker.resetTracking()
                },
                onVerticalDrag = { change, amount ->
                    change.consume()
                    totalDy += amount
                    tracker.addPosition(
                        change.uptimeMillis, Offset(0f, totalDy)
                    )
                    when {
                        totalDy > 0f -> {
                            pullOffset.value = totalDy
                            currentOnPullDrag(
                                baseProgress,
                                pullTravelFraction(
                                    totalDy, screenHeightPx
                                )
                            )
                        }
                        totalDy <= -pullThresholdPx && !openedQueue -> {
                            openedQueue = true
                            openQueueOnce()
                        }
                    }
                },
                onDragEnd = {
                    val velocityY = tracker.calculateVelocity().y
                    when {
                        openedQueue -> Unit
                        totalDy < 0f && miniSwipeUpOpens(
                            totalDy, velocityY, pullThresholdPx
                        ) -> openQueueOnce()
                        totalDy > 0f -> {
                            val minimise = shouldMinimisePull(
                                pullOffset.value, velocityY,
                                pullThresholdPx
                            )
                            if (!minimise) pullScope.launch {
                                animatePullOffsetTo(0f, 220)
                            } else pullOffset.value = 0f
                            pullScope.launch {
                                currentOnPullRelease(minimise)
                            }
                        }
                    }
                    totalDy = 0f
                },
                onDragCancel = {
                    if (pullOffset.value > 0f) {
                        pullScope.launch {
                            animatePullOffsetTo(0f, 220)
                        }
                        pullScope.launch {
                            currentOnPullRelease(false)
                        }
                    }
                    totalDy = 0f
                }
            )
        }

    // Dynamic background: the shared vivid cover-art gradient used by
    // every screen (extracted once at the app root). With no cover art
    // the strength is zero and this is the plain theme background.
    Box(
        Modifier.fillMaxSize()
            .then(if (plainPlayerTransition)
                Modifier.background(MaterialTheme.colorScheme.background)
            else Modifier.background(dynamicBackgroundBrush())
                .nestedScroll(pullConnection))
    ) {
        // Full-screen artwork shape (2.0.23, Settings artwork
        // shape): a background layer behind
        // the whole column, edge-to-edge (top + both sides, behind
        // the header) down to the bottom of the normal artwork
        // slot, blending into the lower background colour. The
        // column layout never changes, so title/seek/transport/
        // volume/tools stay exactly where they were.
        if (artExpanded) {
            // 2.0.24: use the lower free space — artwork grows
            // taller and everything below is pushed down.
            // 2.0.25: fittedArtHeightDp caps it when the volume
            // slider is hidden so nothing scrolls.
            // 2.0.32: previous / current / next strip, like the
            // normal pager. Drawing only the current cover here
            // meant sliding revealed blank background and the
            // next/previous cover appeared only after commit.
            FullScreenArtworkStrip(
                currentArtwork = anchorItem?.artwork ?: state.artwork,
                previousArtwork = state.queue
                    .getOrNull(previousPagerIndex)?.artwork,
                nextArtwork = state.queue
                    .getOrNull(nextPagerIndex)?.artwork,
                externalOldArtwork = externalOldArtwork,
                externalDirection = externalDirection,
                offsetPx = pagerOffsetPx,
                widthDp = playerConfig.screenWidthDp.dp,
                heightDp = 84.dp + fittedArtHeightDp,
                plain = plainPlayerTransition
            )
        }
        Column(
            Modifier.fillMaxSize()
                .then(if (plainPlayerTransition) Modifier
                    else Modifier.verticalScroll(scrollState))
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Drag handle: hints the whole screen can be pulled down.
            Box(
                Modifier.size(width = 40.dp, height = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                        RoundedCornerShape(2.dp)
                    )
            )
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().playerSlide(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Close player",
                        tint = MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    "NOW PLAYING",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center
                )
                IconButton(onClick = onOpenQueue) {
                    Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Play queue",
                        tint = MaterialTheme.colorScheme.onSurface)
                }
            }

            Spacer(Modifier.height(12.dp))
            PlayerArtworkSection(
                state = state,
                anchorItem = anchorItem,
                anchorIndex = anchorIndex,
                previousPagerIndex = previousPagerIndex,
                nextPagerIndex = nextPagerIndex,
                repeatAll = repeatAll,
                externalOldArtwork = { externalOldArtwork },
                externalDirection = externalDirection,
                fittedArtHeightDp = fittedArtHeightDp,
                artExpanded = artExpanded,
                plainPlayerTransition = plainPlayerTransition,
                artShape = artShape,
                doubleTapSeekSec = doubleTapSeekSec,
                swipeArtwork = swipeArtwork,
                hasNextNeighbour = hasNextNeighbour,
                hasPreviousNeighbour = hasPreviousNeighbour,
                pagerOffsetPx = { pagerOffsetPx },
                pagerPagePx = pagerPagePx,
                seekForward = seekForward,
                lastSeekForward = lastSeekForward,
                seekTotalSec = seekTotalSec,
                artSwipeThresholdPx = artSwipeThresholdPx,
                pullThresholdPx = pullThresholdPx,
                screenHeightPx = screenHeightPx,
                pullOffset = pullOffset,
                pullScope = pullScope,
                onPagerPagePx = { pagerPagePx = it },
                onDoubleTapSeek = { forward ->
                    controller.seekBy(
                        (if (forward) 1L else -1L) *
                            doubleTapSeekSec * 1000L
                    )
                    lastSeekForward = forward
                    seekForward = forward
                    seekTotalSec =
                        com.localwave.player.util.seekFeedbackTotalSec(
                            seekTotalSec,
                            (if (forward) 1 else -1) * doubleTapSeekSec
                        )
                    seekTapCount++
                },
                onArtGestureActive = { artGestureActive = it },
                onCancelPagerJob = { pagerJob?.cancel() },
                onPagerOffset = { pagerOffsetPx = it },
                slideGestures = { currentSlideGestures },
                openQueueOnce = { openQueueOnce() },
                onPullDrag = currentOnPullDrag,
                expandProgress = currentExpandProgress,
                onPullRelease = currentOnPullRelease,
                commitPager = { action, velocity ->
                    commitPager(action, velocity)
                },
                onResetPagerAfterPull = {
                    if (pagerOffsetPx != 0f ||
                        externalOldArtwork != null
                    ) {
                        pagerJob?.cancel()
                        pagerJob = pullScope.launch {
                            animatePagerTo(0f, 220)
                            externalOldArtwork = null
                        }
                    }
                },
                animatePullOffsetTo = { target, duration ->
                    animatePullOffsetTo(target, duration)
                }
            )
            // Full screen: title starts just after the blend.
            // Volume slider hidden: tighter gap, part of the
            // no-scroll fit for a two-line title (2.0.25).
            Spacer(Modifier.height(
                if (artExpanded) 6.dp
                else if (showVolumeSlider) 24.dp else 12.dp
            ))

            PlayerControlsSection(
                state = state,
                anchorItem = anchorItem,
                anchorSongId = anchorSongId,
                plainPlayerTransition = plainPlayerTransition,
                showVolumeSlider = showVolumeSlider,
                isFavorite = isFavorite,
                currentSong = currentSong,
                onToggleFavorite = onToggleFavorite,
                shownPosition = shownPosition,
                duration = duration,
                scrubbing = scrubbing,
                onScrubbing = { scrubbing = it },
                controller = controller,
                hasPreviousNeighbour = hasPreviousNeighbour,
                hasNextNeighbour = hasNextNeighbour,
                commitPager = { action -> commitPager(action) },
                markPending = { markPending(it) },
                onEqualizer = onEqualizer,
                onShare = onShare,
                slideModifier = { Modifier.playerSlide() },
                onShowLyrics = { showLyrics = true },
                onShowSleep = { showSleep = true },
                onShowSpeed = { showSpeed = true }
            )
        }
    }

    PlayerDialogs(
        showSleep = showSleep,
        showSpeed = showSpeed,
        showLyrics = showLyrics,
        state = state,
        currentSong = currentSong,
        controller = controller,
        onDismissSleep = { showSleep = false },
        onDismissSpeed = { showSpeed = false },
        onDismissLyrics = { showLyrics = false }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlayerDialogs(
    showSleep: Boolean,
    showSpeed: Boolean,
    showLyrics: Boolean,
    state: PlayerUiState,
    currentSong: Song?,
    controller: PlayerController,
    onDismissSleep: () -> Unit,
    onDismissSpeed: () -> Unit,
    onDismissLyrics: () -> Unit
) {
    if (showSleep) {
        SleepTimerDialog(
            current = state.sleepRemainingSec,
            mode = state.sleepMode,
            onDismiss = { onDismissSleep() },
            onPick = { minutes -> controller.setSleepTimer(minutes); onDismissSleep() },
            onPickMode = { mode -> controller.setSleepMode(mode); onDismissSleep() }
        )
    }
    if (showSpeed) {
        SpeedDialog(
            current = state.speed,
            onDismiss = { onDismissSpeed() },
            onPick = { controller.setSpeed(it); onDismissSpeed() }
        )
    }
    if (showLyrics) {
        ModalBottomSheet(
            onDismissRequest = { onDismissLyrics() },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            LyricsContent(song = currentSong, positionMs = state.positionMs,
                onSeek = { controller.seekTo(it) })
        }
    }
}


/**
 * Full-screen artwork background strip (2.0.32): previous /
 * current / next covers edge-to-edge behind the player column,
 * translated by the same pager offset as the normal strip, so
 * the incoming cover is visible beside the current one while
 * sliding — not blank background until commit. Slot pitch is
 * the full screen width (see pagerPitchPx), so a neighbour is
 * fully off-screen at rest, enters 1:1 with the finger, and
 * lands exactly centred at the settle; the anchor swap then
 * changes nothing on screen. Only the neighbour being pulled
 * in is composed, centre last/on top, same rules as the normal
 * strip. Each slot carries its own bottom blend, so the
 * incoming cover blends into the lower background too. The
 * exit-slot cover covers button / auto-advance transitions.
 * Extracted so NowPlayingScreen stays under the DEX register
 * limit (2.0.28 lesson).
 */
@Composable
private fun FullScreenArtworkStrip(
    currentArtwork: com.localwave.player.data.ArtworkSource?,
    previousArtwork: com.localwave.player.data.ArtworkSource?,
    nextArtwork: com.localwave.player.data.ArtworkSource?,
    externalOldArtwork: com.localwave.player.data.ArtworkSource?,
    externalDirection: Int,
    offsetPx: Float,
    widthDp: Dp,
    heightDp: Dp,
    plain: Boolean
) {
    // No clipToBounds on the translated strip itself: the
    // neighbour slot sits one screen width out and must be able
    // to slide in; the window edge is the clip. At rest only the
    // centre slot is composed, so nothing peeks.
    Box(
        Modifier.fillMaxWidth().height(heightDp)
            .graphicsLayer { translationX = offsetPx }
    ) {
        val visibleSlots = when {
            offsetPx < 0f -> listOf(1, 0)
            offsetPx > 0f -> listOf(-1, 0)
            else -> listOf(0)
        }
        for (slot in visibleSlots) {
            val artwork = if (
                externalOldArtwork != null &&
                slot == -externalDirection
            ) externalOldArtwork else when (slot) {
                -1 -> previousArtwork
                1 -> nextArtwork
                else -> currentArtwork
            }
            if (slot == 0 || artwork != null) {
                Box(
                    Modifier.size(widthDp, heightDp)
                        .offset(x = widthDp * slot)
                        .zIndex(if (slot == 0) 1f else 0f)
                ) {
                    PagerArtwork(
                        artwork = artwork,
                        size = widthDp,
                        height = heightDp,
                        expanded = true,
                        round = false,
                        original = false,
                        plain = plain
                    )
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                0.62f to Color.Transparent,
                                1f to dynamicBottomColor()
                            )
                        )
                    )
                }
            }
        }
    }
}

// Extracted from NowPlayingScreen (2.0.28): the single huge
// composable exceeded the DEX verifier register limit
// (284 registers, copy-cat from v266) and crashed on open with
// VerifyError on Android 16. Keeping artwork and controls in
// their own composables keeps every method well under 255.
@Composable
private fun PlayerArtworkSection(
    state: PlayerUiState,
    anchorItem: QueueItem?,
    anchorIndex: Int,
    previousPagerIndex: Int,
    nextPagerIndex: Int,
    repeatAll: Boolean,
    externalOldArtwork: () -> com.localwave.player.data.ArtworkSource?,
    externalDirection: Int,
    fittedArtHeightDp: Dp,
    artExpanded: Boolean,
    plainPlayerTransition: Boolean,
    artShape: com.localwave.player.data.ArtShape,
    doubleTapSeekSec: Int,
    swipeArtwork: Boolean,
    hasNextNeighbour: Boolean,
    hasPreviousNeighbour: Boolean,
    pagerOffsetPx: () -> Float,
    pagerPagePx: Float,
    seekForward: Boolean?,
    lastSeekForward: Boolean,
    seekTotalSec: Int,
    artSwipeThresholdPx: Float,
    pullThresholdPx: Float,
    screenHeightPx: Float,
    pullOffset: androidx.compose.runtime.MutableFloatState,
    pullScope: kotlinx.coroutines.CoroutineScope,
    onPagerPagePx: (Float) -> Unit,
    onDoubleTapSeek: (Boolean) -> Unit,
    onArtGestureActive: (Boolean) -> Unit,
    onCancelPagerJob: () -> Unit,
    onPagerOffset: (Float) -> Unit,
    slideGestures: () -> Boolean,
    openQueueOnce: () -> Unit,
    onPullDrag: (Float, Float) -> Unit,
    expandProgress: () -> Float,
    onPullRelease: suspend (Boolean) -> Unit,
    commitPager: (SwipeArtAction, Float) -> Unit,
    onResetPagerAfterPull: () -> Unit,
    animatePullOffsetTo: suspend (Float, Int) -> Unit
) {
    val density = LocalDensity.current
    // Latest pager values for the gesture detector, without
    // recreating it (and losing an ongoing drag) whenever
    // the queue neighbours change.
    val currentHasNext by rememberUpdatedState(
        swipeArtwork && hasNextNeighbour
    )
    val currentHasPrevious by rememberUpdatedState(
        swipeArtwork && hasPreviousNeighbour
    )
    val currentPagerPagePx by rememberUpdatedState(pagerPagePx)
    val currentCommitPager by rememberUpdatedState(
        { action: SwipeArtAction, velocity: Float ->
            commitPager(action, velocity)
        }
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // Cover fills the padded viewport exactly (1.5.9).
        // At 94% with no clipping, both neighbours peeked
        // into the 24dp side padding at rest. Now a
        // neighbour's inner edge is a full gap beyond the
        // viewport and the strip is clipped to the viewport,
        // so at rest only the current cover shows, fully,
        // with side margins — neighbours enter only while
        // dragging, like YouTube Music.
        val coverDp = maxWidth
        val artHeightDp = fittedArtHeightDp
        val gapDp = 16.dp
        // Full screen: the visible cover is the edge-to-edge
        // background strip, one column-padding (24dp x2) wider
        // than this slot, so the pitch is the screen width —
        // neighbour enters from the screen edge 1:1 with the
        // finger and lands centred (2.0.32).
        val pagePx = pagerPitchPx(
            coverWidthPx = with(density) { coverDp.toPx() },
            gapPx = with(density) { gapDp.toPx() },
            fullScreenWidthPx = if (artExpanded)
                with(density) { (coverDp + 48.dp).toPx() } else 0f
        )
        LaunchedEffect(pagePx) { onPagerPagePx(pagePx) }
        Box(
            Modifier.requiredWidth(coverDp).height(artHeightDp)
                .then(if (plainPlayerTransition) Modifier
                    else Modifier.clipToBounds())
                .then(if (plainPlayerTransition) Modifier else Modifier.graphicsLayer {
                    // While the player expands/minimises the
                    // covers grow from / shrink toward the
                    // mini-player thumbnail at the bottom.
                    val artScale =
                        artScaleForExpand(expandProgress())
                    // No alpha here: the Full-screen cover is
                    // the background layer behind the column,
                    // and only the pager strip below is hidden
                    // in that shape. Hiding this whole Box also
                    // hid the double-tap seek bubble, which is
                    // a sibling of the strip inside it.
                    scaleX = artScale
                    scaleY = artScale
                    transformOrigin = TransformOrigin(0.5f, 1f)
                })
                .then(
                    Modifier.pointerInput(doubleTapSeekSec) {
                        detectTapGestures(
                            onDoubleTap = { offset ->
                                if (doubleTapSeekSec <= 0) return@detectTapGestures
                                // YouTube-style: left half goes
                                // back, right half jumps forward.
                                val forward =
                                    offset.x > size.width / 2f
                                onDoubleTapSeek(forward)
                            }
                        )
                    }
                )
                // ONE unified drag detector (1.5.6): locks
                // onto the dominant axis and consumes the
                // touch, so the scrolling content / nested
                // pull cannot steal a diagonal swipe.
                // Horizontal drives the artwork pager strip
                // 1:1 with the finger; vertical down is
                // pull-to-minimise. Always installed; the
                // Settings toggle only gates the song
                // change (the strip rubber-bands instead),
                // so pull-down always works.
                .pointerInput(
                    artSwipeThresholdPx,
                    pullThresholdPx, screenHeightPx
                ) {
                    var axis = GestureAxis.NONE
                    var totalDx = 0f
                    var totalDy = 0f
                    var baseOffset = 0f
                    var baseProgress = 1f
                    var lastProgress = 1f
                    val tracker = VelocityTracker()
                    detectDragGestures(
                        onDragStart = { offset ->
                            axis = GestureAxis.NONE
                            totalDx = 0f
                            totalDy = 0f
                            tracker.resetTracking()
                            baseProgress = expandProgress()
                            lastProgress = baseProgress
                            onArtGestureActive(true)
                            // Interrupt any settle/slide
                            // animation and continue from
                            // wherever the strip is, so
                            // rapid repeated swipes work.
                            onCancelPagerJob()
                            baseOffset = pagerOffsetPx()
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            // Accumulate dragAmount, do NOT
                            // derive travel from local
                            // position (2.0.17): the sheet
                            // itself translates/scales under
                            // the finger, so local position
                            // moves opposite the pull and
                            // fed back into progress,
                            // oscillating/blinking on a slow
                            // pull. Deltas are translation-
                            // invariant.
                            // Root-coordinate travel: add the
                            // sheet's own movement since the
                            // last event. Local deltas cancel
                            // on a slow pull (sheet follows
                            // finger), which froze travel.
                            val progressNow =
                                expandProgress()
                            totalDx += dragAmount.x
                            totalDy += rootFingerDelta(
                                dragAmount.y,
                                sheetTravelPx(
                                    lastProgress, progressNow,
                                    screenHeightPx
                                )
                            )
                            lastProgress = progressNow
                            tracker.addPosition(
                                change.uptimeMillis,
                                Offset(totalDx, totalDy)
                            )
                            if (axis == GestureAxis.NONE) {
                                axis = gestureAxis(
                                    totalDx, totalDy,
                                    viewConfiguration.touchSlop
                                )
                            }
                            when (axis) {
                                GestureAxis.HORIZONTAL ->
                                    // Direct set, no coroutine
                                    // per move event: the strip
                                    // tracks the finger in the
                                    // same frame.
                                    onPagerOffset(pagerDragOffset(
                                        baseOffset + totalDx,
                                        currentPagerPagePx,
                                        currentHasPrevious,
                                        currentHasNext
                                    ))
                                GestureAxis.VERTICAL -> {
                                    if (!slideGestures()) {
                                        // Slide gestures off:
                                        // artwork drag does
                                        // nothing vertically.
                                    } else if (totalDy < 0f) {
                                        // Slide up anywhere:
                                        // open the queue once
                                        // past the threshold.
                                        if (totalDy <=
                                            -pullThresholdPx
                                        ) openQueueOnce()
                                    } else {
                                        val pull =
                                            totalDy.coerceAtLeast(0f)
                                        pullOffset.value = pull
                                        onPullDrag(
                                            baseProgress,
                                            pullTravelFraction(
                                                pull, screenHeightPx
                                            )
                                        )
                                        lastProgress =
                                            expandProgress()
                                    }
                                }
                                GestureAxis.NONE -> Unit
                            }
                        },
                        onDragEnd = {
                            onArtGestureActive(false)
                            val velocity =
                                tracker.calculateVelocity()
                            when (axis) {
                                GestureAxis.HORIZONTAL ->
                                    currentCommitPager(
                                        pagerReleaseAction(
                                            pagerOffsetPx(),
                                            velocity.x,
                                            artSwipeThresholdPx,
                                            currentHasPrevious,
                                            currentHasNext
                                        ),
                                        velocity.x
                                    )
                                GestureAxis.VERTICAL -> {
                                    // A pull-down that interrupted
                                    // a pager slide/settle must
                                    // not leave the strip offset
                                    // with the old cover centred
                                    // when the player reopens.
                                    onResetPagerAfterPull()
                                    if (slideGestures() &&
                                        totalDy < 0f
                                    ) {
                                        if (miniSwipeUpOpens(
                                                totalDy, velocity.y,
                                                pullThresholdPx
                                            )
                                        ) openQueueOnce()
                                    } else if (slideGestures()) {
                                        val minimise =
                                            shouldMinimisePull(
                                                pullOffset.value,
                                                velocity.y,
                                                pullThresholdPx
                                            )
                                        if (!minimise) {
                                            pullScope.launch {
                                                animatePullOffsetTo(0f, 220)
                                            }
                                        } else pullOffset.value = 0f
                                        pullScope.launch {
                                            onPullRelease(minimise)
                                        }
                                    }
                                }
                                GestureAxis.NONE -> Unit
                            }
                            axis = GestureAxis.NONE
                        },
                        onDragCancel = {
                            onArtGestureActive(false)
                            if (axis == GestureAxis.HORIZONTAL) {
                                currentCommitPager(
                                    SwipeArtAction.NONE, 0f
                                )
                            }
                            if (axis == GestureAxis.VERTICAL &&
                                pullOffset.value > 0f
                            ) {
                                pullScope.launch {
                                    animatePullOffsetTo(0f, 220)
                                }
                                pullScope.launch {
                                    onPullRelease(false)
                                }
                            }
                            axis = GestureAxis.NONE
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // The pager strip: previous / current / next
            // covers only (1.6.0: the outer pair is gone —
            // a new neighbour after a commit sits fully
            // outside the clipped viewport, so it cannot
            // pop in visibly, and fewer covers means no
            // stray previous/next art at the edges).
            // Adjacent covers are prefetched, so the
            // incoming cover is ready before commit; if
            // extraction still lags, the slot shows the
            // plain gradient, NEVER the previous song's
            // cover (holdBitmap removed here: it made the
            // previous art linger in the centre slot
            // during button/auto transitions, on top of
            // the exit-slot copy — Sathi's 1.5.9 report).
            // No clipToBounds on the strip itself (1.6.2):
            // the viewport Box above is the one clip
            // window. Clipping the translated strip too
            // put the round cover's edge exactly on a
            // square clip boundary, flattening its
            // anti-aliased rim into a ghost fringe while
            // sliding.
            Box(
                Modifier.size(coverDp, artHeightDp)
                    .then(if (plainPlayerTransition) Modifier
                    else Modifier.graphicsLayer {
                        translationX = pagerOffsetPx()
                        // Full screen: the background layer
                        // shows the cover, so hide only this
                        // strip. The seek bubble sits outside
                        // the strip and stays visible.
                        alpha = if (artExpanded) 0f else 1f
                    })
            ) {
                // Centre cover drawn last, on top: an
                // outgoing/incoming neighbour (or its
                // shadow) must never draw over the centred
                // cover — the double-cover overlap in the
                // 1.5.8 recording.
                // At rest ONLY the centre cover is composed
                // (1.6.0): neighbour slivers at the edges
                // are then impossible regardless of clip/
                // shadow/layer behaviour. While dragging,
                // only the one neighbour being pulled in
                // is composed — never a third cover, never
                // overlap; the 16dp gap is maintained by
                // the slot offsets. Adjacent covers are
                // prefetched, so the entering cover is
                // ready on the first drag frame.
                val visibleSlots = when {
                    plainPlayerTransition -> listOf(0)
                    pagerOffsetPx() < 0f -> listOf(1, 0)
                    pagerOffsetPx() > 0f -> listOf(-1, 0)
                    else -> listOf(0)
                }
                for (slot in visibleSlots) {
                    val slotIndex = when (slot) {
                        -1 -> previousPagerIndex
                        1 -> nextPagerIndex
                        0 -> anchorIndex
                        else -> pagerSlotIndex(
                            anchorIndex, slot,
                            state.queue.size, repeatAll
                        )
                    }
                    val item = state.queue.getOrNull(slotIndex)
                    val artwork = if (
                        externalOldArtwork() != null &&
                        slot == -externalDirection
                    ) externalOldArtwork()
                    else item?.artwork
                        ?: if (slot == 0) state.artwork else null
                    if (slot == 0 || artwork != null) {
                        // Slot box keeps the page pitch;
                        // the cover itself is inset 2dp
                        // per side (1.6.2) so a round
                        // cover's rim never touches the
                        // viewport clip edge, and the
                        // centre slot is explicitly above
                        // the neighbour (z-order, not just
                        // draw order). No shadow on pager
                        // covers (1.6.0): flat, YT style.
                        Box(
                            Modifier.size(coverDp, artHeightDp)
                                .then(if (plainPlayerTransition) Modifier
                                else Modifier.offset(
                                    x = (coverDp + gapDp) * slot
                                ).zIndex(
                                    if (slot == 0) 1f else 0f
                                )),
                            contentAlignment = Alignment.Center
                        ) {
                            PagerArtwork(
                                artwork = artwork,
                                size = coverDp - 4.dp,
                                height = artHeightDp - 4.dp,
                                expanded = false,
                                round = artShape ==
                                    com.localwave.player.data
                                        .ArtShape.ROUND,
                                original = artShape ==
                                    com.localwave.player.data
                                        .ArtShape.ORIGINAL,
                                plain = plainPlayerTransition
                            )
                        }
                    }
                }
            }
            if (plainPlayerTransition) {
                if (seekForward != null) SeekBubble(
                    lastSeekForward, seekTotalSec,
                    Modifier.align(
                        if (lastSeekForward) Alignment.CenterEnd
                        else Alignment.CenterStart
                    ).padding(horizontal = 28.dp)
                )
            } else androidx.compose.animation.AnimatedVisibility(
                visible = seekForward != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(
                    if (lastSeekForward) Alignment.CenterEnd
                    else Alignment.CenterStart
                ).padding(horizontal = 28.dp)
            ) {
                SeekBubble(lastSeekForward, seekTotalSec)
            }
        }
    }
}

@Composable
private fun PlayerControlsSection(
    state: PlayerUiState,
    anchorItem: QueueItem?,
    anchorSongId: Long?,
    plainPlayerTransition: Boolean,
    showVolumeSlider: Boolean,
    isFavorite: Boolean,
    currentSong: Song?,
    onToggleFavorite: () -> Unit,
    shownPosition: Long,
    duration: Long,
    scrubbing: Float?,
    onScrubbing: (Float?) -> Unit,
    controller: PlayerController,
    hasPreviousNeighbour: Boolean,
    hasNextNeighbour: Boolean,
    commitPager: (SwipeArtAction) -> Unit,
    markPending: (Int) -> Unit,
    onEqualizer: () -> Unit,
    onShare: () -> Unit,
    slideModifier: () -> Modifier,
    onShowLyrics: () -> Unit,
    onShowSleep: () -> Unit,
    onShowSpeed: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().then(slideModifier()),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (plainPlayerTransition) {
            PlayerTitle(
                (anchorItem?.title ?: state.title)
                    .ifBlank { "Nothing playing" },
                listOf(
                    anchorItem?.artist ?: state.artist,
                    anchorItem?.album ?: state.album
                ).filter { it.isNotBlank() }
                    .joinToString(" • "),
                Modifier.weight(1f),
                reserveTwoLines = !showVolumeSlider
            )
        } else AnimatedContent(
            targetState = Triple(
                anchorSongId ?: state.currentSongId,
                (anchorItem?.title ?: state.title)
                    .ifBlank { "Nothing playing" },
                listOf(
                    anchorItem?.artist ?: state.artist,
                    anchorItem?.album ?: state.album
                ).filter { it.isNotBlank() }
                    .joinToString(" • ")
            ),
            transitionSpec = {
                // Outgoing title is gone in 120ms before the
                // incoming fades in: no double-text ghost
                // over the new cover (1.5.8 recording).
                (slideInVertically(
                    tween(260, easing = FastOutSlowInEasing)
                ) { it / 5 } +
                    fadeIn(tween(180, delayMillis = 90))) togetherWith
                    (slideOutVertically(
                        tween(200, easing = FastOutSlowInEasing)
                    ) { -it / 5 } + fadeOut(tween(120)))
            },
            label = "playerTitle",
            modifier = Modifier.weight(1f)
        ) { (_, title, subtitle) ->
            PlayerTitle(
                title, subtitle,
                reserveTwoLines = !showVolumeSlider
            )
        }
        IconButton(onClick = onToggleFavorite, enabled = currentSong != null) {
            Icon(
                if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = "Favourite",
                tint = if (isFavorite) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(30.dp)
            )
        }
    }

    Spacer(Modifier.height(10.dp))
    ThinSlider(
        value = (shownPosition.toFloat() / duration).coerceIn(0f, 1f),
        onValueChange = { onScrubbing(it) },
        onValueChangeFinished = {
            scrubbing?.let { controller.seekTo((it * duration).toLong()) }
            onScrubbing(null)
        },
        modifier = Modifier.fillMaxWidth()
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatDuration(shownPosition), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "-" + formatDuration((duration - shownPosition).coerceAtLeast(0)),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Spacer(Modifier.height(8.dp))
    Row(
        Modifier.fillMaxWidth().then(slideModifier())
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                RoundedCornerShape(40.dp)
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = { controller.toggleShuffle() }) {
            Icon(
                Icons.Filled.Shuffle, contentDescription = "Shuffle",
                tint = if (state.shuffle) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        IconButton(onClick = {
            // Same pager slide as a swipe, unless Previous
            // would just restart this track (>3s in) or
            // there is no previous song.
            if (hasPreviousNeighbour &&
                state.positionMs <= 3000
            ) commitPager(SwipeArtAction.PREVIOUS)
            else { markPending(-1); controller.previous() }
        }) {
            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(42.dp))
        }
        FilledIconButton(
            onClick = { controller.togglePlayPause() },
            modifier = Modifier.size(76.dp),
            shape = CircleShape
        ) {
            // Icon never leaves: buffering used to replace it
            // with a spinner, so the button went blank on
            // every song change. Spinner now rings the icon.
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (state.showPauseIcon) Icons.Filled.Pause
                    else Icons.Filled.PlayArrow,
                    contentDescription = if (state.showPauseIcon) "Pause" else "Play",
                    modifier = Modifier.size(42.dp)
                )
                if (state.isBuffering) {
                    CircularProgressIndicator(
                        Modifier.size(64.dp),
                        strokeWidth = 3.dp
                    )
                }
            }
        }
        IconButton(onClick = {
            if (hasNextNeighbour) commitPager(SwipeArtAction.NEXT)
            else { markPending(1); controller.next() }
        }) {
            Icon(Icons.Filled.SkipNext, contentDescription = "Next",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(42.dp))
        }
        IconButton(onClick = { controller.cycleRepeat() }) {
            Icon(
                if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne
                else Icons.Filled.Repeat,
                contentDescription = "Repeat",
                tint = if (state.repeatMode != Player.REPEAT_MODE_OFF)
                    MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showVolumeSlider) {
        Spacer(Modifier.height(18.dp))
        VolumeRow()
        Spacer(Modifier.height(14.dp))
    } else {
        // Slider removed by Settings: the freed height is
        // what lets a two-line title fit with no scrolling.
        Spacer(Modifier.height(12.dp))
    }

    Row(
        Modifier.fillMaxWidth().then(slideModifier())
            .background(
                MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                RoundedCornerShape(28.dp)
            )
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        PlayerTool(
            icon = { Icon(Icons.Filled.Lyrics, null) },
            label = "Lyrics",
            onClick = { onShowLyrics() }
        )
        PlayerTool(
            icon = { Icon(Icons.Filled.Timer, null) },
            label = state.sleepRemainingSec?.let { "${it / 60}:${"%02d".format(it % 60)}" } ?: when (state.sleepMode) { com.localwave.player.util.SleepMode.END_OF_SONG -> "Song end"; com.localwave.player.util.SleepMode.END_OF_QUEUE -> "Queue end"; else -> "Sleep" },
            active = state.sleepRemainingSec != null || state.sleepMode != com.localwave.player.util.SleepMode.OFF,
            onClick = { onShowSleep() }
        )
        PlayerTool(
            icon = { Icon(Icons.Filled.Speed, null) },
            label = "${state.speed}×",
            active = state.speed != 1f,
            onClick = { onShowSpeed() }
        )
        PlayerTool(
            icon = { Icon(Icons.Filled.Equalizer, null) },
            label = "Equalizer",
            onClick = onEqualizer
        )
        PlayerTool(
            icon = { Icon(Icons.Filled.Share, null) },
            label = "Share",
            onClick = onShare
        )
        PlayerTool(
            icon = { Icon(Icons.Filled.Repeat, null) },
            label = when {
                state.abStartMs != null && state.abEndMs != null ->
                    "A-B ${formatDuration(state.abStartMs)}-${formatDuration(state.abEndMs)}"
                state.abStartMs != null -> "A ${formatDuration(state.abStartMs)}"
                else -> "A-B"
            },
            active = state.abStartMs != null,
            onClick = { controller.cycleAbRepeat() }
        )
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun PlayerTool(
    icon: @Composable () -> Unit,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(28.dp)
        ) {
            CompositionLocalProvider(
                LocalContentColor provides
                    if (active) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
            ) { icon() }
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// Thin slider: narrow 3dp track with a round ring thumb (instead of the
// default Material 3 vertical-line thumb), used for seek and volume.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThinSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null
) {
    val primary = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.25f)
    val surface = MaterialTheme.colorScheme.surface
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier,
        thumb = {
            Box(
                Modifier.size(18.dp)
                    .background(surface, CircleShape)
                    .border(3.dp, primary, CircleShape)
            )
        },
        track = { state ->
            val fraction = ((state.value - state.valueRange.start) /
                (state.valueRange.endInclusive - state.valueRange.start))
                .coerceIn(0f, 1f)
            Box(
                Modifier.fillMaxWidth().height(3.dp)
                    .background(inactive, RoundedCornerShape(2.dp))
            ) {
                Box(
                    Modifier.fillMaxWidth(fraction).height(3.dp)
                        .background(primary, RoundedCornerShape(2.dp))
                )
            }
        }
    )
}

@Composable
private fun VolumeRow() {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val max = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volume by remember {
        mutableFloatStateOf(
            com.localwave.player.util.volumeFraction(
                audio.getStreamVolume(AudioManager.STREAM_MUSIC), max
            )
        )
    }
    var dragging by remember { mutableStateOf(false) }
    // Follow hardware volume buttons while player is open (1.9.4):
    // re-read system volume; never fight the finger while dragging.
    LaunchedEffect(Unit) {
        while (true) {
            if (!dragging) {
                val system = com.localwave.player.util.volumeFraction(
                    audio.getStreamVolume(AudioManager.STREAM_MUSIC), max
                )
                if (system != volume) volume = system
            }
            delay(250)
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        ThinSlider(
            value = volume,
            onValueChange = {
                dragging = true
                volume = it
                audio.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    com.localwave.player.util.volumeStep(it, max),
                    0
                )
            },
            onValueChangeFinished = {
                dragging = false
                volume = com.localwave.player.util.volumeFraction(
                    audio.getStreamVolume(AudioManager.STREAM_MUSIC), max
                )
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SleepTimerDialog(
    current: Long?,
    mode: com.localwave.player.util.SleepMode =
        com.localwave.player.util.SleepMode.OFF,
    onDismiss: () -> Unit,
    onPick: (Int?) -> Unit,
    onPickMode: (com.localwave.player.util.SleepMode) -> Unit = {}
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dynamicContainerColor(
            MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        title = { Text("Sleep timer") },
        text = {
            Column {
                Text(
                    "Volume fades out gently in the last minute, " +
                        "then playback pauses. Turning the timer off " +
                        "restores the volume.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                if (current != null) {
                    Text("Playback will pause in ${current / 60} min ${current % 60} sec.")
                    Spacer(Modifier.height(10.dp))
                }
                TextButton(onClick = {
                    onPickMode(com.localwave.player.util.SleepMode.END_OF_SONG)
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("End of this song (with fade)", modifier = Modifier.fillMaxWidth())
                }
                TextButton(onClick = {
                    onPickMode(com.localwave.player.util.SleepMode.END_OF_QUEUE)
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("End of queue (with fade)", modifier = Modifier.fillMaxWidth())
                }
                listOf(5, 10, 15, 30, 45, 60, 90).forEach { minutes ->
                    TextButton(onClick = { onPick(minutes) }, modifier = Modifier.fillMaxWidth()) {
                        Text("$minutes minutes", modifier = Modifier.fillMaxWidth())
                    }
                }
                if (current != null || mode != com.localwave.player.util.SleepMode.OFF) {
                    TextButton(onClick = { onPick(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Turn off timer", modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun SpeedDialog(current: Float, onDismiss: () -> Unit, onPick: (Float) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dynamicContainerColor(
            MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        title = { Text("Playback speed") },
        text = {
            Column {
                listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).forEach { speed ->
                    TextButton(onClick = { onPick(speed) }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            (if (speed == current) "● " else "○ ") + "${speed}×" +
                                if (speed == 1f) "  (normal)" else "",
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun LyricsContent(song: Song?, positionMs: Long, onSeek: (Long) -> Unit = {}) {
    var lines by remember(song?.id) { mutableStateOf<List<com.localwave.player.util.LyricLine>?>(null) }
    LaunchedEffect(song?.id) {
        lines = withContext(Dispatchers.IO) { loadSidecarLyrics(song?.path) }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp)) {
        Text("Lyrics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            song?.title ?: "",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(14.dp))
        when {
            lines == null -> CircularProgressIndicator()
            lines!!.isEmpty() -> Text(
                "No lyrics found for this song.\n\n" +
                    "Put a lyrics file with the same name next to the song — for example " +
                    "“${song?.title ?: "song"}.lrc” beside the audio file — and Music " +
                    "will show it here, highlighting each line as it plays.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> {
                val synced = lyricsAreSynced(lines!!)
                val currentIndex = currentLyricIndex(lines!!, positionMs)
                val listState = rememberLazyListState()
                // Auto-scroll follows the singing line, but never
                // fights the user's own scrolling.
                LaunchedEffect(currentIndex) {
                    if (synced && currentIndex >= 0 &&
                        !listState.isScrollInProgress
                    ) {
                        listState.animateScrollToItem(
                            (currentIndex - 2).coerceAtLeast(0)
                        )
                    }
                }
                if (synced) {
                    Text(
                        "Tap a line to jump to it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                }
                LazyColumn(state = listState, modifier = Modifier.height(420.dp)) {
                    itemsIndexed(lines!!) { index, line ->
                        Text(
                            line.text,
                            style = if (index == currentIndex)
                                MaterialTheme.typography.titleMedium
                            else MaterialTheme.typography.bodyLarge,
                            fontWeight = if (index == currentIndex)
                                FontWeight.Bold else FontWeight.Normal,
                            color = if (index == currentIndex)
                                MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                                .then(
                                    if (synced) Modifier.clickable {
                                        onSeek(line.timeMs)
                                    } else Modifier
                                )
                                .padding(vertical = 5.dp)
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/**
 * Artwork for the player pager only (1.6.2). Separate from the
 * shared AlbumArt because the pager needs guarantees the list
 * thumbnail does not:
 *  - the bitmap is drawn only when its load is tagged with THIS
 *    artwork's identity, so a previous song's cover retained by
 *    produceState can never ghost inside the incoming slot;
 *  - placeholder is a neutral dynamic tint, not the vivid
 *    primary/secondary container gradient, which read as a
 *    coloured ghost circle while extraction lagged;
 *  - clip is a graphicsLayer shape clip with zero shadow, so a
 *    round cover clips cleanly while the strip translates.
 */
@Composable
private fun PagerArtwork(
    artwork: com.localwave.player.data.ArtworkSource?,
    size: Dp,
    round: Boolean,
    original: Boolean = false,
    plain: Boolean = false,
    height: Dp = size,
    expanded: Boolean = false
) {
    val shape = if (expanded) RoundedCornerShape(0.dp)
        else if (round) CircleShape else RoundedCornerShape(32.dp)
    val placeholder = dynamicContainerColor(
        MaterialTheme.colorScheme.surfaceVariant, 0.35f
    )
    val load = rememberSongArtKeyed(artwork, artTargetPx(size))
    val bitmap = load.bitmap
        ?.takeIf { load.key == artwork?.identityKey }
    // Original (1.9.4): whole cover at its own aspect ratio inside
    // the same square slot, no crop. Slot/pager pitch unchanged.
    val (wFrac, hFrac) = if (original && bitmap != null) {
        com.localwave.player.util.originalArtBoxFractions(
            bitmap.width, bitmap.height
        )
    } else 1f to 1f
    Box(
        Modifier.size(size * wFrac, if (expanded) height else height * hFrac)
            .then(if (plain) Modifier else Modifier.graphicsLayer {
                this.shape = shape
                clip = true
                shadowElevation = 0f
            })
            .background(if (plain) MaterialTheme.colorScheme.surfaceVariant
                else placeholder),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
                .copy(alpha = 0.55f),
            modifier = Modifier.size(size * 0.45f)
        )
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = if (original && !expanded) ContentScale.Fit
                    else ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}


@Composable
private fun SeekBubble(forward: Boolean, totalSec: Int, modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.background(Color.Black.copy(alpha = 0.55f), CircleShape)
            .padding(horizontal = 18.dp, vertical = 14.dp)
    ) {
        Icon(
            if (forward) Icons.Filled.FastForward else Icons.Filled.FastRewind,
            contentDescription = null, tint = Color.White,
            modifier = Modifier.size(34.dp)
        )
        Text(
            (if (totalSec >= 0) "+" else "") + totalSec + "s",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun PlayerTitle(
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    reserveTwoLines: Boolean = false
) {
    // Reserve the two-line title height when the volume slider
    // is hidden, so one-line and two-line songs occupy exactly
    // the same layout and nothing shifts or scrolls (2.0.25).
    Column(
        if (reserveTwoLines) modifier.heightIn(min = 92.dp)
        else modifier
    ) {
        Text(title, style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold, maxLines = 2,
            overflow = TextOverflow.Ellipsis)
        Text(subtitle, style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * One queue row's content, rendered once, in place. Icons: drag
 * handle (Next-up rows only) and a ⋮ menu — distinct shapes with
 * full 48dp slots, never the old ✕-next-to-handle double cross.
 * Swipe sideways removes with Undo; the ✕ exists only in the
 * swipe-dismiss background, visible while actually swiping.
 * [menu] entries with a null action are shown disabled (e.g.
 * Move up on the first Next-up song).
 */
@Composable
private fun QueueRowContent(
    item: QueueItem,
    muted: Boolean,
    showDragHandle: Boolean,
    menu: List<Pair<String, (() -> Unit)?>>
) {
    Row(
        Modifier.fillMaxSize().padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArt(item.artwork, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (muted)
                    MaterialTheme.colorScheme.onSurfaceVariant
                else MaterialTheme.colorScheme.onSurface
            )
            Text(
                item.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (showDragHandle) {
            Box(
                Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Filled.DragHandle,
                    contentDescription = "Hold and drag to rearrange",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        var menuOpen by remember { mutableStateOf(false) }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    Icons.Filled.MoreVert,
                    contentDescription = "Queue options for ${item.title}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false }
            ) {
                for ((label, action) in menu) {
                    DropdownMenuItem(
                        text = { Text(label) },
                        enabled = action != null,
                        onClick = {
                            menuOpen = false
                            action?.invoke()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueSectionHeader(title: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.width(8.dp))
        Text(
            "$count ${if (count == 1) "song" else "songs"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ---------------------------------------------------------------------------
// Queue
// ---------------------------------------------------------------------------

/**
 * Queue sheet offset + settle, shared by the header drag and by
 * continue-scrolling the list at its top. Extracted from
 * QueueScreen (which is large; NowPlayingScreen already hit the
 * DEX register limit once) so neither drag adds registers there.
 *
 * The offset is plain snapshot state updated synchronously in
 * [dragBy], NOT an Animatable: nested-scroll callbacks must
 * consume and apply a delta in the same frame, and launching a
 * coroutine per move to snapTo() queued stale offsets. Only the
 * settle / open / close animations run in a coroutine, and a new
 * finger drag cancels whichever is running and continues from
 * the current offset.
 */
private class QueueSheetState(
    private val scope: kotlinx.coroutines.CoroutineScope,
    initialOffsetPx: Float,
    private val heightPx: () -> Float,
    private val thresholdPx: () -> Float,
    private val onClosed: () -> Unit
) {
    var offset by mutableFloatStateOf(initialOffsetPx)
        private set
    private var animationJob: Job? = null
    private var closing = false

    /** Apply a finger delta now; returns the amount consumed. */
    fun dragBy(deltaPx: Float): Float {
        animationJob?.cancel()
        animationJob = null
        closing = false
        val before = offset
        offset = (before + deltaPx)
            .coerceIn(0f, heightPx().coerceAtLeast(0f))
        return offset - before
    }

    /**
     * Release rule, unified with the player / mini-player pull:
     * close past the 72dp threshold, or on a fast downward fling
     * after a shorter pull; otherwise snap back. Header drag and
     * list continue-scroll both settle through here.
     */
    fun settle(velocityYPxPerSec: Float) {
        if (offset <= 0f) return
        if (queueSheetShouldClose(
                offset, velocityYPxPerSec, thresholdPx()
            )
        ) close() else animateTo(0f, 240, closeAfter = false)
    }

    /** A cancelled drag never closes the sheet. */
    fun cancelDrag() {
        if (offset > 0f) animateTo(0f, 240, closeAfter = false)
    }

    fun close() {
        if (closing) return
        animateTo(heightPx(), 280, closeAfter = true)
    }

    fun open() {
        animateTo(0f, 320, closeAfter = false)
    }

    private fun animateTo(
        targetPx: Float,
        durationMs: Int,
        closeAfter: Boolean
    ) {
        animationJob?.cancel()
        closing = closeAfter
        val startPx = offset
        animationJob = scope.launch {
            animate(
                initialValue = startPx,
                targetValue = targetPx,
                animationSpec = tween(
                    durationMs, easing = FastOutSlowInEasing
                )
            ) { value, _ -> offset = value }
            if (closeAfter) onClosed()
        }
    }

    /** Dragging the sheet's upper part (handle / header row). */
    fun headerDragModifier(): Modifier =
        Modifier.pointerInput(this) {
            var totalDy = 0f
            val tracker = VelocityTracker()
            detectVerticalDragGestures(
                onDragStart = {
                    totalDy = 0f
                    tracker.resetTracking()
                },
                onVerticalDrag = { change, amount ->
                    change.consume()
                    totalDy += amount
                    tracker.addPosition(
                        change.uptimeMillis, Offset(0f, totalDy)
                    )
                    dragBy(amount)
                },
                onDragEnd = {
                    settle(tracker.calculateVelocity().y)
                },
                onDragCancel = { cancelDrag() }
            )
        }
}

@Composable
private fun rememberQueueSheetState(
    heightPx: Float,
    thresholdPx: Float,
    onClosed: () -> Unit
): QueueSheetState {
    val scope = rememberCoroutineScope()
    val currentHeightPx by rememberUpdatedState(heightPx)
    val currentThresholdPx by rememberUpdatedState(thresholdPx)
    val currentOnClosed by rememberUpdatedState(onClosed)
    val sheet = remember {
        QueueSheetState(
            scope = scope,
            initialOffsetPx = currentHeightPx,
            heightPx = { currentHeightPx },
            thresholdPx = { currentThresholdPx },
            onClosed = { currentOnClosed() }
        )
    }
    // Slide up over the player on open.
    LaunchedEffect(sheet) { sheet.open() }
    return sheet
}

/**
 * Continue-scroll-at-the-top closes the queue sheet: once the
 * list is at its top, further downward finger travel pulls the
 * sheet down with the finger instead of overscrolling, and
 * pushing back up returns it (any leftover then scrolls the
 * list). Finger drags only: a pure fling that merely arrives at
 * the top (offset still 0) never closes the sheet, and nothing
 * is consumed while a drag-reorder is active. Horizontal
 * swipe-to-delete and taps produce no vertical nested-scroll
 * delta, so they are untouched.
 */
private class QueueSheetNestedScrollConnection(
    private val sheet: QueueSheetState,
    private val reorderActive: () -> Boolean,
    private val listAtTop: () -> Boolean
) : NestedScrollConnection {

    override fun onPreScroll(
        available: Offset,
        source: NestedScrollSource
    ): Offset {
        if (source != NestedScrollSource.UserInput ||
            reorderActive()
        ) return Offset.Zero
        val pullingDownAtTop = available.y > 0f &&
            (sheet.offset > 0f || listAtTop())
        val pushingBackUp = available.y < 0f && sheet.offset > 0f
        if (!pullingDownAtTop && !pushingBackUp) return Offset.Zero
        // Consume only what the sheet actually moved, so pushing
        // back past closed hands the leftover to the list.
        return Offset(0f, sheet.dragBy(available.y))
    }

    override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
    ): Offset {
        if (source != NestedScrollSource.UserInput ||
            reorderActive()
        ) return Offset.Zero
        // Leftover downward travel after the list reached its top
        // mid-gesture: the sheet takes it from here, so one
        // continuous scroll becomes a sheet pull with no stop.
        if (available.y <= 0f ||
            (sheet.offset <= 0f && !listAtTop())
        ) return Offset.Zero
        return Offset(0f, sheet.dragBy(available.y))
    }

    override suspend fun onPreFling(
        available: Velocity
    ): Velocity {
        // Offset 0: the sheet was never pulled, so this is a
        // plain list fling (possibly arriving at the top) and
        // must not close anything; let the list have it.
        if (reorderActive() || sheet.offset <= 0f) {
            return Velocity.Zero
        }
        sheet.settle(available.y)
        // Consume the fling so the list does not also scroll
        // while the sheet settles.
        return available
    }

    // onPostFling is deliberately not overridden: leftover fling
    // velocity at the top is not a pull and never closes.
}

@Composable
private fun rememberQueueSheetNestedScroll(
    sheet: QueueSheetState,
    reorderActive: () -> Boolean,
    listAtTop: () -> Boolean
): NestedScrollConnection {
    val currentReorderActive by rememberUpdatedState(reorderActive)
    val currentListAtTop by rememberUpdatedState(listAtTop)
    return remember(sheet) {
        QueueSheetNestedScrollConnection(
            sheet = sheet,
            reorderActive = { currentReorderActive() },
            listAtTop = { currentListAtTop() }
        )
    }
}

/**
 * Play queue (1.6.4, professional model like YouTube Music /
 * Spotify, after Sathi asked to think professionally about the
 * queue and the now-playing drag kept ghosting/jumping):
 *
 * - "Now playing" is a PINNED card above the list. It is never
 *   draggable or removable, so it can never be dragged out of a
 *   top-anchored slot — the root of the 1.6.0-1.6.3 queue faults.
 *   Tapping it returns to the player.
 * - "Next up" is the reorderable section: hold and drag (haptic
 *   on lift and on each crossing), the dragged row is rendered
 *   once, in place, opaque and elevated, other rows slide aside
 *   via animateItem, the list edge-auto-scrolls near the top /
 *   bottom, and the new order commits once on release. No
 *   overlay copy, no placeholder copy, no transparent rows.
 * - "Played earlier" sits below, muted; tap to play it again.
 * - Every row: tap to play, swipe sideways to remove with Undo,
 *   and a ⋮ menu (Move up / Move down / Play next / Add to
 *   playlist / Edit tags / Delete from queue) so reordering never depends on the drag gesture.
 *   Delete works for every song including the playing one
 *   (2.0.25); it removes only the queue entry, never the file.
 * - Rows are keyed by queue ENTRY identity, never index (the
 *   1.6.0 blank-row bug). Solid theme surface throughout; the
 *   player keeps its vivid dynamic background.
 */
@Composable
fun QueueScreen(
    state: PlayerUiState,
    controller: PlayerController,
    onBack: () -> Unit,
    // Save the whole queue as a playlist (1.8.0).
    onSaveQueueAsPlaylist: (String) -> Unit = {},
    // Per-song queue ⋮ actions (2.0.16): Add to playlist and
    // Edit tags live in the queue on both phones, not on the
    // player screen.
    onAddToPlaylist: (Long) -> Unit = {},
    onEditTags: (Long) -> Unit = {}
) {
    var showSaveQueue by remember { mutableStateOf(false) }
    if (showSaveQueue) {
        NameDialog(
            title = "Save queue as playlist",
            initial = state.queueSource
                ?.substringAfter("\u2022 ")?.trim()
                ?.takeIf { it.isNotBlank() } ?: "My queue",
            confirmLabel = "Save",
            onDismiss = { showSaveQueue = false },
            onConfirm = { name ->
                showSaveQueue = false
                onSaveQueueAsPlaylist(name)
            }
        )
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val queueScope = rememberCoroutineScope()
    val latestQueueState by rememberUpdatedState(state)
    // Delete one queue entry with Undo (2.0.25): any song,
    // including the playing one. Only the queue entry goes;
    // the file, playlists and favourites stay untouched.
    fun deleteWithUndo(item: QueueItem, original: Int) {
        if (!controller.removeQueueEntry(item.entryId, original)) return
        queueScope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Deleted \u201c" + item.title +
                    "\u201d from queue",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                controller.undoRemoveFromQueue()
            }
        }
    }
    // Queue as a sheet over the player (2.0.22): slides up on
    // open; dragging its upper part down follows the finger and
    // smoothly transitions back to the player underneath.
    val queueDensity = LocalDensity.current
    val queueHeightPx = with(queueDensity) {
        androidx.compose.ui.platform.LocalConfiguration.current
            .screenHeightDp.dp.toPx()
    }
    // Synchronous offset + shared settle (header drag and
    // continue-scroll at the list top); 72dp release threshold,
    // the same as the player / mini-player pull.
    val queueSheet = rememberQueueSheetState(
        heightPx = queueHeightPx,
        thresholdPx = with(queueDensity) { 72.dp.toPx() },
        onClosed = onBack
    )
    // Box wrapper so the Undo snackbar stays composed even when
    // deleting the only song empties the queue (2.0.25).
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                translationY = queueSheet.offset
                val corner = if (queueSheet.offset > 0f) 24.dp.toPx() else 0f
                shape = RoundedCornerShape(
                    topStart = corner, topEnd = corner
                )
                clip = corner > 0f
            }
            .background(MaterialTheme.colorScheme.surface)
    ) {
    Column(Modifier.fillMaxSize()) {
        // Drag handle + header: the upper part drags the sheet.
        Box(
            Modifier.fillMaxWidth()
                .then(queueSheet.headerDragModifier())
                .padding(vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier.size(width = 40.dp, height = 4.dp)
                    .background(
                        MaterialTheme.colorScheme.onSurfaceVariant
                            .copy(alpha = 0.55f),
                        RoundedCornerShape(2.dp)
                    )
            )
        }
        Row(
            Modifier.fillMaxWidth()
                .then(queueSheet.headerDragModifier())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { queueSheet.close() }) {
                Icon(
                    Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "Play queue",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    "${state.queue.size} songs" +
                        if (state.shuffle) " \u2022 shuffle on" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!state.queueSource.isNullOrBlank()) {
                    Text(
                        "Playing from: ${state.queueSource}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (state.queue.size > 1) {
                TextButton(
                    onClick = { controller.clearQueueKeepingCurrent() }
                ) {
                    Text("Clear queue")
                }
            }
        }
        val currentItem = state.queue.getOrNull(state.queueIndex)
        if (state.queue.isEmpty() || currentItem == null) {
            EmptyState("Queue is empty", "Play a song and the queue will appear here.")
            return@Column
        }

        // ---- Pinned Now playing card (never draggable) ----
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clickable { onBack() }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlbumArt(currentItem.artwork, 56.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "NOW PLAYING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme
                            .onPrimaryContainer
                    )
                    Text(
                        currentItem.title, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme
                            .onPrimaryContainer
                    )
                    Text(
                        currentItem.artist, maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onPrimaryContainer
                    )
                }
                Icon(
                    if (state.isPlaying) Icons.Filled.Equalizer
                    else Icons.Filled.Pause,
                    contentDescription = if (state.isPlaying)
                        "Playing" else "Paused",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                var nowMenuOpen by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { nowMenuOpen = true }) {
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription =
                                "Queue options for ${currentItem.title}",
                            tint = MaterialTheme.colorScheme
                                .onPrimaryContainer
                        )
                    }
                    DropdownMenu(
                        expanded = nowMenuOpen,
                        onDismissRequest = { nowMenuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Add to playlist") },
                            onClick = {
                                nowMenuOpen = false
                                onAddToPlaylist(currentItem.songId)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Edit tags") },
                            onClick = {
                                nowMenuOpen = false
                                onEditTags(currentItem.songId)
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Delete from queue") },
                            onClick = {
                                nowMenuOpen = false
                                deleteWithUndo(
                                    currentItem, state.queueIndex
                                )
                            }
                        )
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedButton(
                onClick = { showSaveQueue = true },
                enabled = state.queue.isNotEmpty(),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.PlaylistAdd,
                    contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(3.dp))
                Text("Save as playlist", maxLines = 1,
                    style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = { controller.shuffleNextUp() },
                enabled = state.queue.size - state.queueIndex > 2,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(3.dp))
                Text("Shuffle next up", maxLines = 1,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
        Text(
            "Hold a Next-up song and drag to rearrange \u2022 " +
                "swipe sideways to delete \u2022 \u22ee for more",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )

        // Local Next-up order, mutated live while dragging and
        // committed to the player once on release. Keyed by the
        // queue snapshot + current index: a committed change
        // refreshes the queue, which rebuilds the same order.
        val nextOrder = remember(state.queue, state.queueIndex) {
            mutableStateListOf<Int>().apply {
                addAll(queueNextUpIndices(state.queue.size, state.queueIndex))
            }
        }
        val earlier = queueEarlierIndices(state.queue.size, state.queueIndex)
        var draggingOriginal by remember { mutableStateOf<Int?>(null) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        var dragFingerY by remember { mutableFloatStateOf(0f) }
        var settling by remember { mutableStateOf(false) }
        val rowHeightPx = with(LocalDensity.current) { 72.dp.toPx() }
        val edgePx = with(LocalDensity.current) { 72.dp.toPx() }
        val maxScrollSpeedPx = with(LocalDensity.current) { 800.dp.toPx() }
        val haptics = LocalHapticFeedback.current
        val listState = rememberLazyListState()

        // A new song started: Next up is a new list, show it from
        // the top. Keyed by the playing ENTRY so removing an
        // earlier song (index shift, same song) does not jump.
        val currentEntryId = currentItem.entryId
        var firstComposition by remember { mutableStateOf(true) }
        LaunchedEffect(currentEntryId) {
            if (firstComposition) {
                firstComposition = false
            } else if (draggingOriginal == null) {
                listState.scrollToItem(0)
            }
        }

        fun applyDragDelta(original: Int, deltaY: Float) {
            val currentPos = nextOrder.indexOf(original)
            if (currentPos < 0) return
            val (newPos, residual) = queueDragCrossing(
                currentPos, dragOffsetY + deltaY,
                rowHeightPx, nextOrder.size
            )
            if (newPos != currentPos) {
                nextOrder.removeAt(currentPos)
                nextOrder.add(newPos, original)
                haptics.performHapticFeedback(
                    HapticFeedbackType.TextHandleMove
                )
            }
            dragOffsetY = residual
        }

        // Edge auto-scroll while dragging: finger near the top /
        // bottom of the list scrolls it, and the dragged row's
        // offset is compensated by the consumed scroll so the row
        // stays under the finger and keeps crossing neighbours.
        LaunchedEffect(draggingOriginal) {
            val original = draggingOriginal ?: return@LaunchedEffect
            while (draggingOriginal == original) {
                val viewport = listState.layoutInfo.viewportSize.height
                val speed = queueEdgeScrollSpeedPxPerSec(
                    dragFingerY, viewport.toFloat(),
                    edgePx, maxScrollSpeedPx
                )
                if (speed != 0f) {
                    val consumed = listState.scrollBy(speed / 60f)
                    if (consumed != 0f) applyDragDelta(original, consumed)
                }
                delay(16)
            }
        }

        fun removeWithUndo(item: QueueItem, original: Int) {
            // Swipe path: never the playing row (pinned card has
            // Delete in its menu instead).
            val live = latestQueueState
            val liveIndex = if (item.entryId != 0L)
                live.queue.indexOfFirst { it.entryId == item.entryId }
            else original
            if (!canSwipeRemoveQueueRow(
                    liveIndex, live.queueIndex, live.queue.size
                )
            ) return
            deleteWithUndo(item, liveIndex)
        }

        // Continue-scrolling at the top pulls the sheet closed
        // (same settle as the header drag); gated while a
        // drag-reorder is active, whose edge auto-scroll is
        // programmatic and never reaches this connection as
        // user input.
        val queueSheetScroll = rememberQueueSheetNestedScroll(
            sheet = queueSheet,
            reorderActive = { draggingOriginal != null },
            listAtTop = {
                listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
            }
        )
        Box(Modifier.fillMaxSize()) {
            LazyColumn(
                Modifier.fillMaxSize().nestedScroll(queueSheetScroll),
                state = listState,
                // Scroll locked while dragging (edge auto-scroll
                // above is programmatic) so the list can never
                // run away under the finger.
                userScrollEnabled = draggingOriginal == null
            ) {
                item(key = "queue-next-header") {
                    QueueSectionHeader("Next up", nextOrder.size)
                }
                if (nextOrder.isEmpty()) {
                    item(key = "queue-next-empty") {
                        Text(
                            if (state.repeatMode ==
                                Player.REPEAT_MODE_ALL
                            ) "Nothing after this song. Repeat is on, " +
                                "so the queue will start again " +
                                "from the top."
                            else "Nothing after this song.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant,
                            modifier = Modifier.padding(
                                horizontal = 16.dp, vertical = 8.dp
                            )
                        )
                    }
                }
                itemsIndexed(
                    nextOrder,
                    // Key by queue ENTRY identity, never index
                    // (1.6.0 blank-row bug).
                    key = { _, original ->
                        val q = state.queue.getOrNull(original)
                        queueEntryKey(
                            q?.entryId ?: 0L, q?.songId ?: -1L, original
                        )
                    }
                ) { pos, original ->
                    val item = state.queue[original]
                    val isDragging = draggingOriginal == original
                    QueueSwipeRow(
                        item = item,
                        original = original,
                        canRemove = draggingOriginal == null,
                        onRemove = { removeWithUndo(item, original) },
                        modifier = if (isDragging) {
                            Modifier.zIndex(1f).graphicsLayer {
                                translationY = dragOffsetY
                                shadowElevation = 12f
                            }
                        } else {
                            // Other rows slide aside when the
                            // live order changes under them.
                            Modifier.animateItem()
                        }
                    ) {
                        Surface(
                            tonalElevation = if (isDragging) 6.dp else 0.dp,
                            shadowElevation = if (isDragging) 8.dp else 0.dp,
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth()
                                .height(72.dp)
                                .pointerInput(original, nextOrder) {
                                    var ownsDrag = false
                                    var startOrder: List<Int> = emptyList()
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { offset ->
                                            if (settling ||
                                                draggingOriginal != null
                                            ) {
                                                ownsDrag = false
                                                return@detectDragGesturesAfterLongPress
                                            }
                                            ownsDrag = true
                                            startOrder = nextOrder.toList()
                                            draggingOriginal = original
                                            dragOffsetY = 0f
                                            val info = listState.layoutInfo
                                                .visibleItemsInfo
                                                .firstOrNull {
                                                    it.key == queueEntryKey(
                                                        item.entryId,
                                                        item.songId,
                                                        original
                                                    )
                                                }
                                            dragFingerY =
                                                (info?.offset ?: 0) + offset.y
                                            haptics.performHapticFeedback(
                                                HapticFeedbackType.LongPress
                                            )
                                        },
                                        onDrag = { change, dragAmount ->
                                            if (!ownsDrag) {
                                                return@detectDragGesturesAfterLongPress
                                            }
                                            change.consume()
                                            dragFingerY += dragAmount.y
                                            applyDragDelta(
                                                original, dragAmount.y
                                            )
                                        },
                                        onDragEnd = {
                                            if (!ownsDrag) {
                                                return@detectDragGesturesAfterLongPress
                                            }
                                            ownsDrag = false
                                            settling = true
                                            val finalOrder =
                                                nextOrder.toList()
                                            queueScope.launch {
                                                animate(
                                                    initialValue = dragOffsetY,
                                                    targetValue = 0f,
                                                    animationSpec = tween(
                                                        150,
                                                        easing =
                                                            FastOutSlowInEasing
                                                    )
                                                ) { value, _ ->
                                                    dragOffsetY = value
                                                }
                                                if (finalOrder != startOrder) {
                                                    controller.reorderQueue(
                                                        fullQueueOrderAfterNextReorder(
                                                            state.queue.size,
                                                            state.queueIndex,
                                                            finalOrder
                                                        )
                                                    )
                                                }
                                                draggingOriginal = null
                                                dragOffsetY = 0f
                                                settling = false
                                            }
                                        },
                                        onDragCancel = {
                                            if (!ownsDrag) {
                                                return@detectDragGesturesAfterLongPress
                                            }
                                            ownsDrag = false
                                            // Restore the pre-drag
                                            // order; animateItem
                                            // slides rows back.
                                            nextOrder.clear()
                                            nextOrder.addAll(startOrder)
                                            draggingOriginal = null
                                            dragOffsetY = 0f
                                        }
                                    )
                                }
                                .clickable(
                                    enabled = draggingOriginal == null
                                ) {
                                    controller.playQueueIndex(original)
                                }
                        ) {
                            QueueRowContent(
                                item = item,
                                muted = false,
                                showDragHandle = true,
                                menu = listOf(
                                    "Move up" to if (pos > 0) {
                                        { controller.moveInQueue(original, original - 1) }
                                    } else null,
                                    "Move down" to
                                        if (pos < nextOrder.size - 1) {
                                            { controller.moveInQueue(original, original + 1) }
                                        } else null,
                                    "Play next" to if (pos > 0) {
                                        {
                                            controller.moveInQueue(
                                                original,
                                                playNextTargetIndex(
                                                    original,
                                                    state.queueIndex
                                                )
                                            )
                                        }
                                    } else null,
                                    "Add to playlist" to {
                                        onAddToPlaylist(item.songId)
                                    },
                                    "Edit tags" to {
                                        onEditTags(item.songId)
                                    },
                                    "Delete from queue" to {
                                        removeWithUndo(item, original)
                                    }
                                )
                            )
                        }
                    }
                }
                if (earlier.isNotEmpty()) {
                    item(key = "queue-earlier-header") {
                        QueueSectionHeader("Played earlier", earlier.size)
                    }
                    itemsIndexed(
                        earlier,
                        key = { _, original ->
                            val q = state.queue.getOrNull(original)
                            queueEntryKey(
                                q?.entryId ?: 0L, q?.songId ?: -1L,
                                original
                            )
                        }
                    ) { _, original ->
                        val item = state.queue[original]
                        QueueSwipeRow(
                            item = item,
                            original = original,
                            canRemove = draggingOriginal == null,
                            onRemove = { removeWithUndo(item, original) },
                            modifier = Modifier.animateItem()
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                                    .height(72.dp)
                                    .clickable(
                                        enabled = draggingOriginal == null
                                    ) {
                                        controller.playQueueIndex(original)
                                    }
                            ) {
                                QueueRowContent(
                                    item = item,
                                    muted = true,
                                    showDragHandle = false,
                                    menu = listOf(
                                        "Move up" to if (original > 0) {
                                            { controller.moveInQueue(original, original - 1) }
                                        } else null,
                                        "Move down" to
                                            if (original <
                                                state.queueIndex - 1
                                            ) {
                                                { controller.moveInQueue(original, original + 1) }
                                            } else null,
                                        "Play next" to {
                                            controller.moveInQueue(
                                                original,
                                                playNextTargetIndex(
                                                    original,
                                                    state.queueIndex
                                                )
                                            )
                                        },
                                        "Add to playlist" to {
                                            onAddToPlaylist(item.songId)
                                        },
                                        "Edit tags" to {
                                            onEditTags(item.songId)
                                        },
                                        "Delete from queue" to {
                                            removeWithUndo(item, original)
                                        }
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.align(Alignment.BottomCenter)
            .padding(16.dp)
    )
    }
}

/**
 * Swipe-sideways-to-remove wrapper shared by both queue sections.
 * The dismiss background (error container + ✕) sits behind the
 * opaque row surface, so it is invisible at rest and revealed
 * only while actually swiping. Removal is confirmed by the
 * caller, which resolves the live index by entry identity.
 */
@Composable
private fun QueueSwipeRow(
    item: QueueItem,
    original: Int,
    canRemove: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else false
        }
    )
    SwipeToDismissBox(
        modifier = modifier,
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = canRemove,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize()
                    .background(
                        MaterialTheme.colorScheme.errorContainer
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Delete from queue",
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) {
        content()
    }
}
