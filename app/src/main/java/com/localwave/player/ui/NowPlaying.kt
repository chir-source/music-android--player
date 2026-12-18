package com.localwave.player.ui

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateIntOffsetAsState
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.key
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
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
import com.localwave.player.util.pullTravelFraction
import com.localwave.player.util.artScaleForExpand
import com.localwave.player.util.artTransitionDirection
import com.localwave.player.util.shouldMinimisePull
import com.localwave.player.util.swipeArtAction
import com.localwave.player.util.pagerDragOffset
import com.localwave.player.util.pagerReleaseAction
import com.localwave.player.util.pagerSnapTarget
import com.localwave.player.util.pagerSlotIndex
import com.localwave.player.util.shownSeekPositionMs
import com.localwave.player.util.queueScrollTargetIndex
import com.localwave.player.util.canSwipeRemoveQueueRow
import com.localwave.player.util.queueEntryKey
import com.localwave.player.util.currentLyricIndex
import com.localwave.player.util.lyricsAreSynced
import com.localwave.player.util.shouldAutoScrollQueue
import com.localwave.player.util.movedOrder
import com.localwave.player.util.queueDragTargetPos
import com.localwave.player.util.queueRowShiftPx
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
            .clickable { currentOnOpen() }
            // Swipe up on the mini player also expands it (tap still
            // works: a drag consumes the moves, cancelling the click).
            .pointerInput(Unit) {
                val thresholdPx = with(miniDensity) { 36.dp.toPx() }
                var totalDy = 0f
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { totalDy = 0f; tracker.resetTracking() },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        totalDy += dragAmount
                        tracker.addPosition(change.uptimeMillis, change.position)
                    },
                    onDragEnd = {
                        val velocityY = tracker.calculateVelocity().y
                        if (miniSwipeUpOpens(totalDy, velocityY, thresholdPx)) {
                            currentOnOpen()
                        }
                    },
                    onDragCancel = { totalDy = 0f }
                )
            }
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
                        if (state.isPlaying || state.isBuffering) Icons.Filled.Pause
                        else Icons.Filled.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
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
    // 0 = mini player only, 1 = full player. Owned by the app root,
    // which morphs this screen (travel/scale/fade) with it; the pull
    // gesture below drives it through the callbacks so minimising
    // animates to completion instead of snapping away.
    expandProgress: () -> Float = { 1f },
    onPullDrag: (Float) -> Unit = {},
    onPullRelease: suspend (Boolean) -> Unit = {}
) {
    // No held previous bitmap in the pager (1.6.0): adjacent
    // covers are prefetched, and a lagging extraction shows the
    // plain gradient rather than the previous song's cover.
    var showLyrics by remember { mutableStateOf(false) }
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
    LaunchedEffect(seekTapCount) {
        if (seekTapCount > 0) {
            delay(650)
            seekForward = null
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
    val pullOffset = remember { Animatable(0f) }
    val pullScope = rememberCoroutineScope()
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
    // Fully open again (snap-back finished, or a cancelled minimise):
    // the pull accumulator must not leak into the next pull.
    LaunchedEffect(Unit) {
        androidx.compose.runtime.snapshotFlow { currentExpandProgress() }
            .collect { progress ->
                if (progress >= 0.999f && pullOffset.value > 0f &&
                    !artGestureActive
                ) {
                    pullOffset.snapTo(0f)
                }
            }
    }
    val pullConnection = remember(scrollState, pullThresholdPx, screenHeightPx) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                if (artGestureActive) return Offset.Zero
                val pullingDown = available.y > 0f &&
                    (scrollState.value == 0 || pullOffset.value > 0f)
                val pushingBack = available.y < 0f && pullOffset.value > 0f
                if (!pullingDown && !pushingBack) return Offset.Zero
                val next = (pullOffset.value + available.y).coerceAtLeast(0f)
                pullScope.launch { pullOffset.snapTo(next) }
                // The app root morphs the player with the finger:
                // progress drops as the pull grows.
                currentOnPullDrag(pullTravelFraction(next, screenHeightPx))
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullOffset.value <= 0f || artGestureActive) {
                    return Velocity.Zero
                }
                if (shouldMinimisePull(pullOffset.value, available.y, pullThresholdPx)) {
                    // Animate the rest of the way down to the mini
                    // player from wherever the finger left it.
                    currentOnPullRelease(true)
                } else {
                    pullScope.launch {
                        pullOffset.animateTo(0f, tween(durationMillis = 220))
                    }
                    currentOnPullRelease(false)
                }
                return available
            }
        }
    }
    // Dynamic background: the shared vivid cover-art gradient used by
    // every screen (extracted once at the app root). With no cover art
    // the strength is zero and this is the plain theme background.
    Box(
        Modifier.fillMaxSize()
            .background(dynamicBackgroundBrush())
            .nestedScroll(pullConnection)
    ) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scrollState)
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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
                val gapDp = 16.dp
                val pagePx = with(density) { (coverDp + gapDp).toPx() }
                LaunchedEffect(pagePx) { pagerPagePx = pagePx }
                Box(
                    Modifier.fillMaxWidth().height(coverDp)
                        .clipToBounds()
                        .graphicsLayer {
                            // While the player expands/minimises the
                            // covers grow from / shrink toward the
                            // mini-player thumbnail at the bottom.
                            val artScale =
                                artScaleForExpand(currentExpandProgress())
                            scaleX = artScale
                            scaleY = artScale
                            transformOrigin = TransformOrigin(0.5f, 1f)
                        }
                        .then(
                            if (doubleTapSeekSec <= 0) Modifier
                            else Modifier.pointerInput(doubleTapSeekSec) {
                                detectTapGestures(
                                    onDoubleTap = { offset ->
                                        // YouTube-style: left half goes
                                        // back, right half jumps forward.
                                        val forward =
                                            offset.x > size.width / 2f
                                        controller.seekBy(
                                            (if (forward) 1L else -1L) *
                                                doubleTapSeekSec * 1000L
                                        )
                                        lastSeekForward = forward
                                        seekForward = forward
                                        seekTapCount++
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
                            var start = Offset.Zero
                            var totalDx = 0f
                            var totalDy = 0f
                            var baseOffset = 0f
                            val tracker = VelocityTracker()
                            detectDragGestures(
                                onDragStart = { offset ->
                                    axis = GestureAxis.NONE
                                    start = offset
                                    totalDx = 0f
                                    totalDy = 0f
                                    tracker.resetTracking()
                                    artGestureActive = true
                                    // Interrupt any settle/slide
                                    // animation and continue from
                                    // wherever the strip is, so
                                    // rapid repeated swipes work.
                                    pagerJob?.cancel()
                                    baseOffset = pagerOffsetPx
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    totalDx = change.position.x - start.x
                                    totalDy = change.position.y - start.y
                                    tracker.addPosition(
                                        change.uptimeMillis, change.position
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
                                            pagerOffsetPx = pagerDragOffset(
                                                baseOffset + totalDx,
                                                currentPagerPagePx,
                                                currentHasPrevious,
                                                currentHasNext
                                            )
                                        GestureAxis.VERTICAL -> {
                                            val pull =
                                                totalDy.coerceAtLeast(0f)
                                            pullScope.launch {
                                                pullOffset.snapTo(pull)
                                            }
                                            currentOnPullDrag(
                                                pullTravelFraction(
                                                    pull, screenHeightPx
                                                )
                                            )
                                        }
                                        GestureAxis.NONE -> Unit
                                    }
                                },
                                onDragEnd = {
                                    artGestureActive = false
                                    val velocity =
                                        tracker.calculateVelocity()
                                    when (axis) {
                                        GestureAxis.HORIZONTAL ->
                                            currentCommitPager(
                                                pagerReleaseAction(
                                                    pagerOffsetPx,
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
                                            if (pagerOffsetPx != 0f ||
                                                externalOldArtwork != null
                                            ) {
                                                pagerJob?.cancel()
                                                pagerJob = pullScope.launch {
                                                    animatePagerTo(0f, 220)
                                                    externalOldArtwork = null
                                                }
                                            }
                                            val minimise =
                                                shouldMinimisePull(
                                                    pullOffset.value,
                                                    velocity.y,
                                                    pullThresholdPx
                                                )
                                            if (!minimise) {
                                                pullScope.launch {
                                                    pullOffset.animateTo(
                                                        0f,
                                                        tween(
                                                            durationMillis = 220
                                                        )
                                                    )
                                                }
                                            }
                                            pullScope.launch {
                                                currentOnPullRelease(minimise)
                                            }
                                        }
                                        GestureAxis.NONE -> Unit
                                    }
                                    axis = GestureAxis.NONE
                                },
                                onDragCancel = {
                                    artGestureActive = false
                                    if (axis == GestureAxis.HORIZONTAL) {
                                        currentCommitPager(
                                            SwipeArtAction.NONE, 0f
                                        )
                                    }
                                    if (axis == GestureAxis.VERTICAL &&
                                        pullOffset.value > 0f
                                    ) {
                                        pullScope.launch {
                                            pullOffset.animateTo(
                                                0f,
                                                tween(durationMillis = 220)
                                            )
                                        }
                                        pullScope.launch {
                                            currentOnPullRelease(false)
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
                        Modifier.size(coverDp)
                            .graphicsLayer {
                                translationX = pagerOffsetPx
                            }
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
                            pagerOffsetPx < 0f -> listOf(1, 0)
                            pagerOffsetPx > 0f -> listOf(-1, 0)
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
                                externalOldArtwork != null &&
                                slot == -externalDirection
                            ) externalOldArtwork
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
                                    Modifier.size(coverDp)
                                        .offset(
                                            x = (coverDp + gapDp) * slot
                                        )
                                        .zIndex(
                                            if (slot == 0) 1f else 0f
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    PagerArtwork(
                                        artwork = artwork,
                                        size = coverDp - 4.dp,
                                        round = artShape ==
                                            com.localwave.player.data
                                                .ArtShape.ROUND
                                    )
                                }
                            }
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = seekForward != null,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier.align(
                            if (lastSeekForward) Alignment.CenterEnd
                            else Alignment.CenterStart
                        ).padding(horizontal = 28.dp)
                    ) {
                        Column(
                            horizontalAlignment =
                                Alignment.CenterHorizontally,
                            modifier = Modifier
                                .background(
                                    Color.Black.copy(alpha = 0.55f),
                                    CircleShape
                                )
                                .padding(
                                    horizontal = 18.dp, vertical = 14.dp
                                )
                        ) {
                            Icon(
                                if (lastSeekForward) Icons.Filled.FastForward
                                else Icons.Filled.FastRewind,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                (if (lastSeekForward) "+" else "-") +
                                    doubleTapSeekSec + "s",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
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
                    Column {
                        Text(title,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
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
                onValueChange = { scrubbing = it },
                onValueChangeFinished = {
                    scrubbing?.let { controller.seekTo((it * duration).toLong()) }
                    scrubbing = null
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
                Modifier.fillMaxWidth()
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
                            if (state.isPlaying || state.isBuffering) Icons.Filled.Pause
                            else Icons.Filled.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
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

            Spacer(Modifier.height(18.dp))
            VolumeRow()
            Spacer(Modifier.height(14.dp))

            Row(
                Modifier.fillMaxWidth()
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
                    onClick = { showLyrics = true }
                )
                PlayerTool(
                    icon = { Icon(Icons.Filled.Timer, null) },
                    label = state.sleepRemainingSec?.let { "${it / 60}:${"%02d".format(it % 60)}" } ?: "Sleep",
                    active = state.sleepRemainingSec != null,
                    onClick = { showSleep = true }
                )
                PlayerTool(
                    icon = { Icon(Icons.Filled.Speed, null) },
                    label = "${state.speed}×",
                    active = state.speed != 1f,
                    onClick = { showSpeed = true }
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
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showSleep) {
        SleepTimerDialog(
            current = state.sleepRemainingSec,
            onDismiss = { showSleep = false },
            onPick = { minutes -> controller.setSleepTimer(minutes); showSleep = false }
        )
    }
    if (showSpeed) {
        SpeedDialog(
            current = state.speed,
            onDismiss = { showSpeed = false },
            onPick = { controller.setSpeed(it); showSpeed = false }
        )
    }
    if (showLyrics) {
        ModalBottomSheet(
            onDismissRequest = { showLyrics = false },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            LyricsContent(song = currentSong, positionMs = state.positionMs,
                onSeek = { controller.seekTo(it) })
        }
    }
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
        mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant)
        ThinSlider(
            value = volume,
            onValueChange = {
                volume = it
                audio.setStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    (it * max).toInt().coerceIn(0, max),
                    0
                )
            },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SleepTimerDialog(
    current: Long?,
    onDismiss: () -> Unit,
    onPick: (Int?) -> Unit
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
                listOf(5, 10, 15, 30, 45, 60, 90).forEach { minutes ->
                    TextButton(onClick = { onPick(minutes) }, modifier = Modifier.fillMaxWidth()) {
                        Text("$minutes minutes", modifier = Modifier.fillMaxWidth())
                    }
                }
                if (current != null) {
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
    round: Boolean
) {
    val shape = if (round) CircleShape else RoundedCornerShape(32.dp)
    val placeholder = dynamicContainerColor(
        MaterialTheme.colorScheme.surfaceVariant, 0.35f
    )
    Box(
        Modifier.size(size)
            .graphicsLayer {
                this.shape = shape
                clip = true
                shadowElevation = 0f
            }
            .background(placeholder),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
                .copy(alpha = 0.55f),
            modifier = Modifier.size(size * 0.45f)
        )
        val load = rememberSongArtKeyed(artwork, artTargetPx(size))
        val bitmap = load.bitmap
            ?.takeIf { load.key == artwork?.identityKey }
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Queue drag geometry (pure, unit-testable)
// ---------------------------------------------------------------------------

/** Drag offset clamped so the dragged row cannot pass the first or
 *  last slot (the target slot was already clamped; the row itself
 *  could overshoot past the ends and leave its placeholder). */
internal fun queueDragOffsetClampedPx(
    fromPos: Int,
    dragOffsetYPx: Float,
    rowHeightPx: Float,
    queueSize: Int
): Float {
    if (fromPos !in 0 until queueSize || rowHeightPx <= 0f) return 0f
    return dragOffsetYPx.coerceIn(
        -fromPos * rowHeightPx,
        (queueSize - 1 - fromPos) * rowHeightPx
    )
}

/** Top of the dragged-row overlay in list-viewport coordinates. */
internal fun queueDragOverlayTopPx(
    startTopPx: Int,
    dragOffsetYPx: Float
): Int = startTopPx + dragOffsetYPx.roundToInt()

/** Top of the landing placeholder for target slot [targetPos]. */
internal fun queuePlaceholderTopPx(
    startTopPx: Int,
    fromPos: Int,
    targetPos: Int,
    rowHeightPx: Float
): Int = startTopPx + ((targetPos - fromPos) * rowHeightPx).roundToInt()

/** Drag offset at which the dragged row exactly fills [targetPos];
 *  the release settle animates to this before committing. */
internal fun queueDragSettleOffsetPx(
    fromPos: Int,
    targetPos: Int,
    rowHeightPx: Float
): Float = (targetPos - fromPos) * rowHeightPx

/** One queue row's content, shared by the list row and the dragged
 *  overlay so the two can never diverge. No ✕ button (1.6.2,
 *  Sathi's request): swipe sideways removes with Undo, and the row
 *  carries only the drag handle — the old ✕ next to the handle,
 *  plus the swipe background's ✕ showing through, read as double
 *  crosses / overlapping icons. The single ✕ now exists only in
 *  the swipe-dismiss background, visible while actually swiping. */
@Composable
private fun QueueRowContent(
    item: QueueItem,
    isCurrent: Boolean
) {
    Row(
        Modifier.fillMaxSize().padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AlbumArt(item.artwork, 48.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.title, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isCurrent) FontWeight.Bold
                else FontWeight.Normal,
                // onSurface in both states (1.6.2): the old
                // primary-colour title clashed with the dynamic
                // gradient hue and could lose contrast on it.
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                if (isCurrent) "Now playing \u2022 " + item.artist
                else item.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        // Sole row icon, in a full 48dp slot so it never crowds or
        // overlaps the title; the now-playing row shows this only.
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
}

// ---------------------------------------------------------------------------
// Queue
// ---------------------------------------------------------------------------

@Composable
fun QueueScreen(
    state: PlayerUiState,
    controller: PlayerController,
    onBack: () -> Unit
) {
    // One consistent background (1.6.2): header and list both sit
    // directly on the app-root dynamic gradient — the same brush
    // the player paints — and rows are transparent over it. The
    // bright-yellow-header / pink-list split in Sathi's video was
    // NOT two backgrounds: every row's SwipeToDismissBox
    // backgroundContent (errorContainer pink + ✕) showed through
    // the transparent row surface at rest. That background is now
    // alpha-gated to actual swipe offset (see below), so the whole
    // queue is one gradient, header through list, matching the
    // player with no hue block at the transition.
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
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
                        if (state.shuffle) " • shuffle on" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.queue.size > 1) {
                TextButton(
                    onClick = { controller.clearQueueKeepingCurrent() },
                    // onSurface, not primary: primary on the vivid
                    // gradient top stop clashed / lost contrast.
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text("Clear queue")
                }
            }
        }
        if (state.queue.isEmpty()) {
            EmptyState("Queue is empty", "Play a song and the queue will appear here.")
        } else {
            Text(
                "Hold the drag handle to rearrange \u2022 swipe a " +
                    "song sideways to remove it from the queue " +
                    "(the playing song cannot be removed)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )
            // Local order while dragging; committed to the player on release.
            val order = remember(state.queue) {
                mutableStateListOf<Int>().apply { addAll(state.queue.indices) }
            }
            // Drag-reorder model (1.6.2, root fix): the dragged row
            // is rendered ONCE, as an opaque elevated overlay above
            // the list, following the finger. Its list slot stays
            // composed but fully transparent (alpha 0, dismiss
            // background included) purely to keep the long-press
            // gesture and the placeholder height; the other rows
            // animate aside once per target change to open the
            // landing gap, marked by a placeholder outline. The
            // list itself is never mutated and never scrolls during
            // the drag; on release the overlay settles into the
            // placeholder, then order + player commit atomically.
            //
            // The 1.6.1 model offset only the inner Surface inside
            // each SwipeToDismissBox: the dismiss background (pink
            // + ✕) stayed in the unshifted slot while titles moved,
            // producing the duplicate/ghost rows, double titles and
            // stray ✕ icons in Sathi's video — worst for the
            // now-playing row dragged from the top anchor, where
            // every row below shifted over its own unshifted
            // background. animateItem toggling on/off with the drag
            // added placement-animation jumps on top; it is gone
            // from queue rows entirely (removals now snap).
            var draggingPos by remember { mutableStateOf<Int?>(null) }
            var dragTargetPos by remember { mutableStateOf<Int?>(null) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }
            // Dragged row's top in list-viewport px, captured at
            // drag start; scroll is locked during the drag, so the
            // overlay/placeholder math stays anchored whether the
            // row started at the top anchor or after scrolling.
            var dragStartTopPx by remember { mutableIntStateOf(0) }
            // Bumped per drag so each row's shift animation state
            // is recreated at zero for the new drag.
            var dragSession by remember { mutableIntStateOf(0) }
            // True while the overlay settles into its slot after
            // release/cancel; a new drag cannot start until the
            // commit lands.
            var settling by remember { mutableStateOf(false) }
            // After a drag-reorder (especially dragging the
            // now-playing row down from the top), the queue index
            // changes and the auto-scroll-to-top would yank the
            // list back. Suppress it briefly after every commit.
            var reorderSuppressUntil by remember { mutableStateOf(0L) }
            val rowHeightPx = with(LocalDensity.current) { 72.dp.toPx() }
            val haptics = LocalHapticFeedback.current
            // Current song anchored at the TOP of the viewport on
            // open (full queue order preserved: scroll up for
            // previous songs, down for next). When the song changes
            // while the queue is open, glide the new current song
            // to the top — unless the user is actively scrolling
            // or drag-reordering, so the list never fights them.
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = queueScrollTargetIndex(
                    state.queueIndex, state.queue.size
                ).coerceAtLeast(0)
            )
            LaunchedEffect(state.currentSongId, state.queueIndex) {
                val target = order.indexOf(state.queueIndex)
                if (target >= 0 &&
                    System.currentTimeMillis() > reorderSuppressUntil &&
                    shouldAutoScrollQueue(
                        listState.isScrollInProgress, draggingPos != null
                    ) &&
                    listState.firstVisibleItemIndex != target
                ) {
                    listState.animateScrollToItem(target)
                }
            }
            val snackbarHostState = remember { SnackbarHostState() }
            // Latest queue for dismiss/X handlers: indices shift
            // after removals, so resolve the entry's CURRENT index
            // at action time instead of trusting a captured one.
            val latestQueueState by rememberUpdatedState(state)
            val queueScope = rememberCoroutineScope()
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    // Scroll locked for the whole drag + settle.
                    userScrollEnabled = draggingPos == null
                ) {
                    itemsIndexed(
                        order,
                        // Key by queue ENTRY identity, never index:
                        // indices shift after a removal, and an
                        // index key gave the next song the dismissed
                        // row's state (blank trash-icon rows, 1.6.0).
                        key = { _, original ->
                            val q = state.queue.getOrNull(original)
                            queueEntryKey(
                                q?.entryId ?: 0L, q?.songId ?: -1L, original
                            )
                        }
                    ) { pos, original ->
                        val item = state.queue[original]
                        val isCurrent = original == state.queueIndex
                        val isDragging = draggingPos == pos
                        val canRemove = canSwipeRemoveQueueRow(
                            original, state.queueIndex, state.queue.size
                        )
                        // Rows between origin and target animate
                        // aside once per target change. The offset
                        // is applied to the WHOLE SwipeToDismissBox
                        // (content + dismiss background move
                        // together), and only while a drag is
                        // active: at commit the order mutation and
                        // offset removal land in the same frame, so
                        // rows are already exactly where the new
                        // layout puts them — no snap, no replay.
                        val shiftTarget = if (
                            draggingPos == null || isDragging
                        ) IntOffset.Zero else IntOffset(
                            0,
                            queueRowShiftPx(
                                pos,
                                draggingPos ?: pos,
                                dragTargetPos ?: pos,
                                rowHeightPx
                            )
                        )
                        val shift by key(dragSession) {
                            animateIntOffsetAsState(
                                targetValue = shiftTarget,
                                animationSpec = tween(
                                    170, easing = FastOutSlowInEasing
                                ),
                                label = "queueRowShift"
                            )
                        }
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                val live = latestQueueState
                                val liveIndex = if (item.entryId != 0L)
                                    live.queue.indexOfFirst {
                                        it.entryId == item.entryId
                                    } else original
                                if (value == SwipeToDismissBoxValue.EndToStart &&
                                    canSwipeRemoveQueueRow(
                                        liveIndex, live.queueIndex,
                                        live.queue.size
                                    )
                                ) {
                                    controller.removeFromQueue(liveIndex)
                                    queueScope.launch {
                                        // Replace any previous Undo
                                        // message; Short duration so it
                                        // auto-dismisses (with an
                                        // action label the default is
                                        // Indefinite — it stayed
                                        // forever in 1.6.0).
                                        snackbarHostState
                                            .currentSnackbarData?.dismiss()
                                        val result =
                                            snackbarHostState.showSnackbar(
                                                message = "Removed \u201c" +
                                                    item.title +
                                                    "\u201d from queue",
                                                actionLabel = "Undo",
                                                duration =
                                                    SnackbarDuration.Short
                                            )
                                        if (result ==
                                            SnackbarResult.ActionPerformed
                                        ) {
                                            controller.undoRemoveFromQueue()
                                        }
                                    }
                                    true
                                } else false
                            }
                        )
                        SwipeToDismissBox(
                            modifier = Modifier
                                .offset {
                                    if (draggingPos == null) IntOffset.Zero
                                    else shift
                                }
                                // The dragged row's slot is an
                                // invisible placeholder: content
                                // and dismiss background hidden;
                                // the overlay copy is the
                                // only visible dragged row.
                                .graphicsLayer {
                                    alpha = if (isDragging) 0f else 1f
                                },
                            state = dismissState,
                            enableDismissFromStartToEnd = false,
                            // No swipe-remove on any row mid-reorder.
                            enableDismissFromEndToStart =
                                canRemove && draggingPos == null,
                            backgroundContent = {
                                Box(
                                    Modifier.fillMaxSize()
                                        // Visible only while actually
                                        // swiped (1.6.2): at rest this
                                        // errorContainer showed through
                                        // the transparent row as the
                                        // pink list background. Offset
                                        // is read in the layer phase,
                                        // so reveal tracks the swipe
                                        // without recomposing rows.
                                        // requireOffset throws before
                                        // anchors are laid out; treat
                                        // that as at-rest (hidden).
                                        .graphicsLayer {
                                            alpha = runCatching {
                                                if (dismissState
                                                        .requireOffset() == 0f
                                                ) 0f else 1f
                                            }.getOrDefault(0f)
                                        }
                                        .background(
                                            MaterialTheme.colorScheme
                                                .errorContainer
                                        )
                                        .padding(horizontal = 20.dp),
                                    contentAlignment = Alignment.CenterEnd
                                ) {
                                    Icon(
                                        Icons.Filled.Close,
                                        contentDescription =
                                            "Remove from queue",
                                        tint = MaterialTheme.colorScheme
                                            .onErrorContainer
                                    )
                                }
                            }
                        ) {
                            Surface(
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                // Transparent over the one dynamic
                                // gradient; the now-playing row gets
                                // a neutral translucent wash (same
                                // hue family as the gradient in
                                // light and dark, readable text),
                                // not a saturated container block.
                                color = if (isCurrent)
                                    MaterialTheme.colorScheme.onSurface
                                        .copy(alpha = 0.10f)
                                else Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(72.dp)
                                    .pointerInput(original) {
                                        // Only the gesture that started
                                        // the drag may drive it; a
                                        // long-press during the settle
                                        // animation must not hijack it.
                                        var ownsDrag = false
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = {
                                                if (settling ||
                                                    draggingPos != null
                                                ) {
                                                    ownsDrag = false
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                ownsDrag = true
                                                val start =
                                                    order.indexOf(original)
                                                dragSession++
                                                draggingPos = start
                                                dragTargetPos = start
                                                dragOffsetY = 0f
                                                dragStartTopPx = listState
                                                    .layoutInfo
                                                    .visibleItemsInfo
                                                    .firstOrNull {
                                                        it.index == start
                                                    }?.offset ?: 0
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.LongPress
                                                )
                                            },
                                            onDrag = { change, dragAmount ->
                                                if (!ownsDrag) {
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                change.consume()
                                                val from = draggingPos
                                                    ?: return@detectDragGesturesAfterLongPress
                                                dragOffsetY =
                                                    queueDragOffsetClampedPx(
                                                        from,
                                                        dragOffsetY +
                                                            dragAmount.y,
                                                        rowHeightPx,
                                                        order.size
                                                    )
                                                dragTargetPos =
                                                    queueDragTargetPos(
                                                        from, dragOffsetY,
                                                        rowHeightPx,
                                                        order.size
                                                    )
                                            },
                                            onDragEnd = {
                                                if (!ownsDrag) {
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                ownsDrag = false
                                                val from = draggingPos
                                                val to = dragTargetPos
                                                if (from == null ||
                                                    to == null
                                                ) {
                                                    draggingPos = null
                                                    dragTargetPos = null
                                                    dragOffsetY = 0f
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                // Settle the overlay
                                                // into the placeholder,
                                                // then commit order +
                                                // player and clear drag
                                                // state in one block:
                                                // the row's new layout
                                                // position is exactly
                                                // where the overlay
                                                // landed, so nothing
                                                // jumps or duplicates.
                                                settling = true
                                                queueScope.launch {
                                                    animate(
                                                        initialValue =
                                                            dragOffsetY,
                                                        targetValue =
                                                            queueDragSettleOffsetPx(
                                                                from, to,
                                                                rowHeightPx
                                                            ),
                                                        animationSpec = tween(
                                                            160,
                                                            easing =
                                                                FastOutSlowInEasing
                                                        )
                                                    ) { value, _ ->
                                                        dragOffsetY = value
                                                    }
                                                    reorderSuppressUntil =
                                                        System.currentTimeMillis() +
                                                            2_000L
                                                    if (from != to) {
                                                        val newOrder =
                                                            movedOrder(
                                                                order.toList(),
                                                                from, to
                                                            )
                                                        order.clear()
                                                        order.addAll(newOrder)
                                                        controller
                                                            .reorderQueue(
                                                                newOrder
                                                            )
                                                    }
                                                    draggingPos = null
                                                    dragTargetPos = null
                                                    dragOffsetY = 0f
                                                    settling = false
                                                }
                                            },
                                            onDragCancel = {
                                                if (!ownsDrag) {
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                ownsDrag = false
                                                if (draggingPos == null) {
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                // Glide back to the
                                                // origin slot, no commit.
                                                settling = true
                                                queueScope.launch {
                                                    animate(
                                                        initialValue =
                                                            dragOffsetY,
                                                        targetValue = 0f,
                                                        animationSpec = tween(
                                                            160,
                                                            easing =
                                                                FastOutSlowInEasing
                                                        )
                                                    ) { value, _ ->
                                                        dragOffsetY = value
                                                    }
                                                    draggingPos = null
                                                    dragTargetPos = null
                                                    dragOffsetY = 0f
                                                    settling = false
                                                }
                                            }
                                        )
                                    }
                                    .clickable(
                                        enabled = draggingPos == null
                                    ) {
                                        controller.playQueueIndex(original)
                                    }
                            ) {
                                QueueRowContent(
                                    item = item,
                                    isCurrent = isCurrent
                                )
                            }
                        }
                    }
                }
                // Landing placeholder + dragged-row overlay, above
                // the list (and above shifted rows) in list-viewport
                // coordinates. Only one visible copy of the dragged
                // row exists: the overlay; its slot is alpha 0.
                val dragFrom = draggingPos
                val dragTo = dragTargetPos
                if (dragFrom != null && dragTo != null) {
                    val dragOriginal = order.getOrNull(dragFrom)
                    val dragItem = dragOriginal?.let {
                        state.queue.getOrNull(it)
                    }
                    if (dragItem != null) {
                        val placeholderOffset by animateIntOffsetAsState(
                            targetValue = IntOffset(
                                0,
                                queuePlaceholderTopPx(
                                    dragStartTopPx, dragFrom, dragTo,
                                    rowHeightPx
                                )
                            ),
                            animationSpec = tween(
                                170, easing = FastOutSlowInEasing
                            ),
                            label = "queuePlaceholder"
                        )
                        Box(
                            Modifier.fillMaxWidth()
                                .height(72.dp)
                                .offset { placeholderOffset }
                                .padding(horizontal = 8.dp)
                                .background(
                                    MaterialTheme.colorScheme.onSurface
                                        .copy(alpha = 0.08f),
                                    RoundedCornerShape(16.dp)
                                )
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.onSurface
                                        .copy(alpha = 0.22f),
                                    RoundedCornerShape(16.dp)
                                )
                                .zIndex(1f)
                        )
                        Surface(
                            tonalElevation = 6.dp,
                            shadowElevation = 10.dp,
                            // Opaque (1.6.2): a dynamic-tinted
                            // surface, never translucent, so rows
                            // underneath cannot ghost through.
                            color = dynamicContainerColor(
                                MaterialTheme.colorScheme
                                    .surfaceContainerHigh,
                                0.35f
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                                .height(72.dp)
                                .offset {
                                    IntOffset(
                                        0,
                                        queueDragOverlayTopPx(
                                            dragStartTopPx, dragOffsetY
                                        )
                                    )
                                }
                                .padding(horizontal = 8.dp)
                                .zIndex(2f)
                        ) {
                            QueueRowContent(
                                item = dragItem,
                                isCurrent =
                                    dragOriginal == state.queueIndex
                            )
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
    }
}
