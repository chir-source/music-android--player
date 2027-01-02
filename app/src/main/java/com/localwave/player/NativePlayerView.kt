package com.localwave.player

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.PopupMenu
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.Player
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.VectorGroup
import androidx.compose.ui.graphics.vector.VectorNode
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.graphics.vector.toPath
import com.localwave.player.data.AppDatabase
import com.localwave.player.data.ArtShape
import com.localwave.player.data.FavoriteEntity
import com.localwave.player.data.Song
import com.localwave.player.util.discAndTrack
import com.localwave.player.util.folderKey
import com.localwave.player.data.SongArtworkLoader
import com.localwave.player.playback.PlayerController
import com.localwave.player.playback.PlayerService
import com.localwave.player.playback.PlayerUiState
import com.localwave.player.playback.QueueItem
import com.localwave.player.ui.extractArtColor
import com.localwave.player.util.LyricLine
import com.localwave.player.util.SleepMode
import com.localwave.player.util.currentLyricIndex
import com.localwave.player.util.formatDuration
import com.localwave.player.util.loadSidecarLyrics
import com.localwave.player.util.lyricsAreSynced
import com.localwave.player.util.NativeQueueGesture
import com.localwave.player.util.nativeQueueGestureOutcome
import com.localwave.player.util.nativeQueueCommitOrder
import com.localwave.player.util.nativeQueueSectionSwap
import com.localwave.player.util.pagerPitchPx
import com.localwave.player.util.pagerSlotIndex
import com.localwave.player.util.queueSheetShouldClose
import com.localwave.player.util.vividArtStop
import com.localwave.player.util.dynamicAccentArgb
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Full player for Android 12 and older, SDK <= 31: plain native Views
 * attached directly to MainActivity's content frame (the route proven
 * on Sathi's Poco M2 Pro, SDK 31, where Compose player trees and a
 * second window painted black). 2.0.8 beautifies it to match the
 * Compose player: dark muted cover-colour gradient, rounded artwork,
 * drawn icons instead of text buttons, swipe artwork for next /
 * previous, double-tap artwork to seek, pull down to close.
 */
/** Settings + library actions supplied by MainActivity. */
data class NativePlayerActions(
    val artShape: ArtShape = ArtShape.SQUARE,
    val swipeArtwork: Boolean = true,
    val playerSlideGestures: Boolean = true,
    val doubleTapSeekSec: Int = 10,
    val onAddToPlaylist: (Long?) -> Unit = {},
    val onEditTags: (Long?) -> Unit = {},
    val onSaveQueueAsPlaylist: (String) -> Unit = {}
)

class NativePlayerView(
    context: Context,
    private val controller: PlayerController,
    private val actionsProvider: () -> NativePlayerActions? = { null },
    private val onClose: () -> Unit
) : FrameLayout(context) {

    private val actions: NativePlayerActions
        get() = actionsProvider() ?: NativePlayerActions()

    private var scope: CoroutineScope? = null
    private var stateJob: Job? = null
    private var favJob: Job? = null
    private var favoriteIds: Set<Long> = emptySet()
    private var currentSong: Song? = null
    private var shownSongId: Long? = null
    private var scrubbing = false

    // Sheet holding gradient + player content (2.0.19): pull-down
    // translates the whole sheet over a transparent root, so the
    // library screen behind is revealed above it. Previously only
    // the content moved over an opaque full-screen background, so
    // the revealed area stayed black/gradient.
    private lateinit var sheet: FrameLayout
    private lateinit var content: LinearLayout
    private lateinit var artFrame: FrameLayout
    private lateinit var artView: RoundedImageView
    private lateinit var prevArtView: RoundedImageView
    private lateinit var nextArtView: RoundedImageView
    private var artSizePx = 0
    private var pagePx = 0f
    private var pagerDragging = false
    private var pagerAnimator: android.animation.ValueAnimator? = null
    private var velocityTracker: VelocityTracker? = null
    private lateinit var bgView: View
    private lateinit var seekBubble: TextView
    private lateinit var titleView: TextView
    private lateinit var artistView: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var posView: TextView
    private lateinit var remainView: TextView
    private lateinit var durView: TextView
    private lateinit var playIcon: IconView
    private lateinit var bufferingView: ProgressBar
    private lateinit var shuffleIcon: IconView
    private lateinit var repeatIcon: IconView
    private var accentColor: Int = ACCENT
    private val accentIcons = mutableListOf<IconView>()
    private lateinit var favIcon: IconView
    private lateinit var sleepIcon: IconView
    private lateinit var sleepLabel: TextView
    private lateinit var speedIcon: IconView
    private lateinit var speedLabel: TextView
    private lateinit var abIcon: IconView
    private lateinit var abLabel: TextView
    private lateinit var toolsRow: LinearLayout
    private lateinit var expandedArtView: ImageView
    private lateinit var expandedPrevArtView: ImageView
    private lateinit var expandedNextArtView: ImageView
    private lateinit var expandedBlendView: View
    private var bgBottomColor: Int = 0xFF0A0A0A.toInt()
    private val artExpanded: Boolean
        get() = actions.artShape == ArtShape.FULL_SCREEN
    private var normalArtSizePx = 0
    private var normalArtRadius = 0f
    private var lyricsDialog: AlertDialog? = null
    private var lyricsList: ListView? = null
    private var lyricsAdapter: LyricsAdapter? = null
    private var lyricsLines: List<LyricLine> = emptyList()
    // Queue is a full-screen overlay inside this same window
    // (2.0.13), never a dialog: no second window, no dialog
    // touch interception, and the gesture state machine in
    // QueueListView owns tap vs scroll vs long-press drag.
    private var queueOverlay: LinearLayout? = null
    private var queueListView: QueueListView? = null
    private var queueAdapter: QueueAdapter? = null
    private var queueUndoBar: LinearLayout? = null
    private var lastQueueSignature: String? = null
    private var queueDragging = false
    private var dragEntryId = 0L
    private var dragSection = -1
    private var dragPosition = -1
    private var dragMoved = false
    private var lastDragY = 0f
    private var queueAutoScrollActive = false
    // After a drag commit the MediaController state still shows
    // the pre-move order until the session replies; rebuilding
    // the queue from that stale state snapped the dragged row
    // back. Hold the dragged rows until state matches the
    // committed order (or a short timeout, if a move is lost).
    private var pendingQueueKeys: List<Pair<Long, Long>>? = null
    private var pendingQueueSinceMs = 0L

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    /**
     * Feed a velocity tracker with raw screen coordinates. The
     * queue sheet follows the finger while it is pulled, so
     * coordinates local to the sheet barely move and would report
     * near-zero velocity however fast the release fling was.
     */
    private fun addRawMovement(
        tracker: VelocityTracker,
        event: MotionEvent
    ) {
        val copy = MotionEvent.obtain(event)
        copy.setLocation(event.rawX, event.rawY)
        tracker.addMovement(copy)
        copy.recycle()
    }

    /**
     * Neighbour shown / reached by artwork swipe on this route.
     * Same rule as the Compose player on the newer phone: the
     * player's own next/previous index first (shuffle- and
     * repeat-aware, so forward swipe still works at the physical
     * end of the queue while shuffle/repeat has a next song),
     * falling back to the physical queue neighbour when the
     * player reports none (repeat-one, shuffle order exhausted)
     * so a swipe can still move through the displayed queue.
     */
    private fun neighbourIndex(state: PlayerUiState, delta: Int): Int {
        val playerIndex = if (delta > 0) state.nextQueueIndex
            else state.previousQueueIndex
        if (playerIndex in state.queue.indices &&
            playerIndex != state.queueIndex
        ) return playerIndex
        return pagerSlotIndex(
            state.queueIndex, delta, state.queue.size,
            state.repeatMode == Player.REPEAT_MODE_ALL
        )
    }

    init {
        isClickable = true
        isFocusable = true
        setLayerType(LAYER_TYPE_NONE, null)
        // Transparent root: the library stays visible wherever the
        // sheet is not covering it (pull-down reveal, 2.0.19). The
        // opaque gradient lives inside the sheet, so at rest the
        // player still covers the whole screen.
        setBackgroundColor(Color.TRANSPARENT)
        sheet = FrameLayout(context)
        addView(sheet, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        // Gradient lives on its own hardware layer: moving the
        // artwork strip then composites over a cached texture
        // instead of repainting the full-screen gradient each frame.
        bgView = View(context).apply {
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }
        sheet.addView(bgView, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        applyBackground(null)
        buildPlayer()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = s
        val dao = AppDatabase.get(context).musicDao()
        favJob = s.launch {
            dao.observeFavorites()
                .map { favs -> favs.map { it.songId }.toSet() }
                .collect { ids ->
                    favoriteIds = ids
                    renderFav(controller.state.value)
                }
        }
        stateJob = s.launch { controller.state.collect { render(it) } }
    }

    override fun onDetachedFromWindow() {
        lyricsDialog?.dismiss(); lyricsDialog = null
        closeQueue()
        stateJob?.cancel()
        favJob?.cancel()
        scope?.cancel()
        scope = null
        super.onDetachedFromWindow()
    }

    /** Back closes the queue overlay first, then the player. */
    fun handleBack(): Boolean {
        if (queueOverlay == null) return false
        closeQueue()
        return true
    }

    // Slide down anywhere to the mini player / slide up anywhere
    // to open the queue (2.0.25). The parent intercepts only a
    // clearly vertical drag past touch slop, so taps, the seek
    // bar and horizontal artwork swipes keep their own gestures.
    // Never while the queue overlay is open (its list owns touch).
    private var slideDownX = 0f
    private var slideDownY = 0f
    private var slideDownTime = 0L
    private var slideOpenedQueue = false

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!actions.playerSlideGestures || queueOverlay != null) {
            return super.onInterceptTouchEvent(ev)
        }
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                slideDownX = ev.rawX
                slideDownY = ev.rawY
                slideDownTime = ev.eventTime
                slideOpenedQueue = false
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - slideDownX
                val dy = ev.rawY - slideDownY
                val slop = ViewConfiguration.get(context)
                    .scaledTouchSlop
                if (abs(dy) > slop && abs(dy) >= abs(dx) * 0.75f) {
                    parent?.requestDisallowInterceptTouchEvent(true)
                    return true
                }
            }
        }
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!actions.playerSlideGestures || queueOverlay != null &&
            !slideOpenedQueue
        ) return super.onTouchEvent(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                val dy = event.rawY - slideDownY
                if (dy > 0f) {
                    sheet.translationY = dy * 0.9f
                } else if (dy < -dp(72) && !slideOpenedQueue) {
                    slideOpenedQueue = true
                    sheet.translationY = 0f
                    showQueue()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val dy = event.rawY - slideDownY
                val elapsed = (event.eventTime - slideDownTime)
                    .coerceAtLeast(1L)
                val velocityY = dy * 1000f / elapsed
                val cancelled =
                    event.actionMasked == MotionEvent.ACTION_CANCEL
                when {
                    slideOpenedQueue -> sheet.translationY = 0f
                    !cancelled && dy > dp(72) -> {
                        sheet.animate()
                            .translationY(height.toFloat())
                            .setDuration(200)
                            .withEndAction {
                                sheet.translationY = 0f
                                onClose()
                            }.start()
                    }
                    !cancelled && (dy < -dp(72) ||
                        dy < -dp(24) && velocityY < -700f) -> {
                        sheet.translationY = 0f
                        showQueue()
                    }
                    else -> sheet.animate().translationY(0f)
                        .setDuration(160).start()
                }
                slideOpenedQueue = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /** Dark muted cover-colour gradient, near-black at the bottom. */
    private fun applyBackground(artColor: Int?) {
        val stops = if (artColor == null) {
            intArrayOf(0xFF2B2B2B.toInt(), 0xFF171717.toInt(), 0xFF0A0A0A.toInt())
        } else {
            intArrayOf(
                vividArtStop(artColor, true, 0),
                vividArtStop(artColor, true, 1),
                vividArtStop(artColor, true, 2)
            )
        }
        bgView.background = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, stops
        )
        bgBottomColor = stops[2]
        if (::expandedBlendView.isInitialized) {
            expandedBlendView.background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00000000, bgBottomColor)
            ).apply {
                // Blend only in the lower part, into the colour
                // below the artwork.
                setGradientCenter(0.5f, 0.62f)
                gradientType = GradientDrawable.LINEAR_GRADIENT
            }
        }
        // Same dynamic accent as the Compose player: derived
        // from the cover, used for the play circle, seek ring /
        // progress and active icons (pink in Sathi's screenshot).
        accentColor = artColor?.let { dynamicAccentArgb(it, true) }
            ?: ACCENT
        applyAccent()
    }

    private fun applyAccent() {
        if (!::playIcon.isInitialized) return
        (playIcon.background as? GradientDrawable)?.setColor(accentColor)
        bufferingView.indeterminateTintList =
            ColorStateList.valueOf(Color.BLACK)
        val seekProgress = seekBar.progress
        seekBar.progressDrawable = seekTrackDrawable()
        seekBar.progress = seekProgress
        seekBar.thumb = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xFF171423.toInt())
            setStroke(dp(3), accentColor)
            setSize(dp(18), dp(18))
        }
        seekBar.thumbOffset = dp(9)
        accentIcons.forEach { it.accentColor = accentColor }
    }

    private fun label(sizeSp: Float, color: Int, bold: Boolean = false) =
        TextView(context).apply {
            textSize = sizeSp
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun iconButton(
        kind: IconKind, sizeDp: Int, desc: String,
        glyphDp: Int = 24, onClick: () -> Unit
    ): IconView = IconView(context, kind).apply {
        glyphFraction = glyphDp.toFloat() / sizeDp
        accentIcons += this
        contentDescription = desc
        isClickable = true
        isFocusable = true
        background = ripplelessCircle()
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
    }

    private fun ripplelessCircle(): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0x00000000)
        }

    private fun pill(): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(999).toFloat()
        setColor(0x24FFFFFF)
    }

    /** 3dp rounded track: 25% white behind, accent progress. */
    private fun seekTrackDrawable() =
        android.graphics.drawable.LayerDrawable(
            arrayOf(
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(2).toFloat()
                    setColor(0x40FFFFFF)
                    setSize(0, dp(3))
                },
                android.graphics.drawable.ClipDrawable(
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(2).toFloat()
                        setColor(accentColor)
                        setSize(0, dp(3))
                    },
                    Gravity.START,
                    android.graphics.drawable.ClipDrawable.HORIZONTAL
                )
            )
        ).apply {
            setId(0, android.R.id.background)
            setId(1, android.R.id.progress)
        }

    private fun buildPlayer() {
        val dao = AppDatabase.get(context).musicDao()
        content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(16))
            // Hardware layer (2.0.17): pull-down only translates
            // the cached texture instead of redrawing the whole
            // player tree every move frame (slow-pull blink).
            setLayerType(LAYER_TYPE_HARDWARE, null)
        }
        // Drag handle, like the Compose player.
        content.addView(View(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(2).toFloat()
                setColor(0x88FFFFFF.toInt())
            }
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(8)
            }
        })

        // Header: pull-down chevron, title, queue.
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(iconButton(IconKind.CHEVRON_DOWN, 44, "Close player") {
            onClose()
        })
        header.addView(
            label(13f, MUTED, bold = true).apply {
                text = "NOW PLAYING"
                gravity = Gravity.CENTER
                letterSpacing = 0.12f
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(iconButton(IconKind.QUEUE, 44, "Play queue") {
            showQueue()
        })
        content.addView(header, matchWrap())

        // Artwork pager strip: previous / current / next covers,
        // neighbours fully off-frame at rest, entering while
        // dragging (YouTube-Music style, like Compose). Shape
        // follows the Artwork setting: Square / Round / Original.
        artFrame = FrameLayout(context).apply { clipChildren = true; clipToPadding = true }
        val radius = when (actions.artShape) {
            ArtShape.ROUND -> dp(999).toFloat()
            else -> dp(32).toFloat()
        }
        fun coverView(): RoundedImageView =
            RoundedImageView(context, radius).apply {
                // Hardware layer: rounded clip + bitmap scale are
                // rendered once into a texture; swipe frames only
                // translate that texture on the GPU.
                setLayerType(LAYER_TYPE_HARDWARE, null)
                setBackgroundColor(0x33FFFFFF)
                scaleType = if (actions.artShape == ArtShape.ORIGINAL)
                    ImageView.ScaleType.FIT_CENTER
                else ImageView.ScaleType.CENTER_CROP
            }
        normalArtRadius = radius
        prevArtView = coverView()
        nextArtView = coverView()
        artView = coverView().apply {
            contentDescription = "Album cover. Swipe for next or previous song, double-tap to seek."
        }
        val coverParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
        if (artExpanded) {
            val coverAlpha = 0f
            artView.alpha = coverAlpha
            prevArtView.alpha = coverAlpha
            nextArtView.alpha = coverAlpha
        }
        artFrame.addView(prevArtView, FrameLayout.LayoutParams(coverParams))
        artFrame.addView(nextArtView, FrameLayout.LayoutParams(coverParams))
        artFrame.addView(artView, coverParams)
        seekBubble = label(17f, Color.WHITE, bold = true).apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0x66000000)
            }
            visibility = View.INVISIBLE
        }
        artFrame.addView(
            seekBubble,
            FrameLayout.LayoutParams(dp(92), dp(92), Gravity.CENTER)
        )
        // Fit the whole player on one screen, no scrolling, and
        // use the space freed by removing the volume row and the
        // bottom pills (2.0.15): artwork is capped by the height
        // left after the fixed rows (header/title/seek/transport/
        // tools), not only by width, so the cover grows to fill
        // the blank space instead of leaving it empty below.
        val dm = resources.displayMetrics
        val widthDp = dm.widthPixels / dm.density
        val heightDp = dm.heightPixels / dm.density
        val artDp = minOf(widthDp - 40f, heightDp - 448f)
            .coerceIn(180f, 440f)
        val artSize = dp(artDp.toInt())
        // 2.0.24 fullscreen: grow into lower free space, pushing
        // title/controls down (width unchanged).
        val expandedExtra = if (artExpanded)
            dp((heightDp - 448f - artDp).toInt().coerceIn(0, 72))
            else 0
        artSizePx = artSize
        normalArtSizePx = artSize
        // Full screen: the visible cover is the edge-to-edge
        // background layer, so the pitch is the screen width —
        // the incoming cover enters from the screen edge 1:1
        // with the finger and lands centred (2.0.32).
        pagePx = pagerPitchPx(
            coverWidthPx = artSize.toFloat(),
            gapPx = dp(16).toFloat(),
            fullScreenWidthPx = if (artExpanded)
                dm.widthPixels.toFloat() else 0f
        )
        // Neighbour offsets are fixed once; only the strip offset
        // changes per frame. Neighbours stay VISIBLE and are
        // clipped by artFrame at rest (no visibility toggles,
        // which forced relayout/invalidate on every move).
        prevArtView.translationX = -pagePx
        nextArtView.translationX = pagePx
        layoutNeighbourCovers(0f)
        content.addView(
            artFrame,
            LinearLayout.LayoutParams(artSize, artSize + expandedExtra).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
            }
        )
        installArtworkGestures()
        // Full-screen artwork shape layer (2.0.23): behind content
        // (added to the sheet before the ScrollView below), edge
        // to edge at the top/sides behind the header, down to the
        // bottom of the normal artwork slot, blending into the
        // lower background. Layout never changes, so no control
        // moves and every option stays visible.
        // Previous / next covers in the same layer (2.0.32):
        // drawing only the current cover meant sliding revealed
        // blank background and the neighbour appeared only
        // after commit. Neighbours sit one screen width out,
        // fully off-frame at rest, entering while dragging;
        // the blend below stays static (it is a vertical
        // gradient, so it blends whichever cover is under it).
        fun expandedCoverView(): ImageView =
            ImageView(context).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                setLayerType(LAYER_TYPE_HARDWARE, null)
                visibility = if (artExpanded) View.VISIBLE
                    else View.GONE
            }
        expandedPrevArtView = expandedCoverView()
        expandedNextArtView = expandedCoverView()
        expandedArtView = expandedCoverView()
        val expandedParams = LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(70) + artSize + expandedExtra
        )
        sheet.addView(
            expandedPrevArtView, LayoutParams(expandedParams)
        )
        sheet.addView(
            expandedNextArtView, LayoutParams(expandedParams)
        )
        sheet.addView(expandedArtView, expandedParams)
        layoutNeighbourCovers(0f)
        expandedBlendView = View(context).apply {
            visibility = if (artExpanded) View.VISIBLE else View.GONE
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(0x00000000, bgBottomColor)
            )
        }
        sheet.addView(
            expandedBlendView,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(70) + artSize + expandedExtra
            )
        )

        val titleRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        titleView = label(24f, Color.WHITE, bold = true).apply {
            // Reserve two lines always (2.0.25): a two-line song
            // name occupies the same layout as a one-line name,
            // so the player cannot start scrolling. This route
            // has no volume slider (removed in 2.0.15).
            minLines = 2
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            text = "Nothing playing"
        }
        titleCol.addView(titleView, matchWrap())
        artistView = label(16f, MUTED).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        titleCol.addView(artistView, matchWrap().apply { topMargin = dp(3) })
        titleRow.addView(
            titleCol,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        favIcon = iconButton(IconKind.HEART, 52, "Favourite", glyphDp = 30) {
            val id = controller.state.value.currentSongId
                ?: return@iconButton
            val wasLiked = id in favoriteIds
            scope?.launch {
                if (wasLiked) dao.removeFavorite(id)
                else dao.addFavorite(FavoriteEntity(id))
            }
            toast(
                if (wasLiked) "Removed from Liked songs"
                else "Added to Liked songs — find it in Playlists"
            )
        }
        titleRow.addView(favIcon)
        content.addView(titleRow, matchWrap().apply {
            // Full screen: title just after the blend.
            topMargin = if (artExpanded) dp(4) else dp(14)
        })

        seekBar = SeekBar(context).apply {
            max = 1000
            // ThinSlider look from the Compose player: 3dp
            // accent progress, 25% white track, hollow ring
            // thumb (surface fill, 3dp accent border, 18dp).
            progressTintList = ColorStateList.valueOf(accentColor)
            progressBackgroundTintList =
                ColorStateList.valueOf(0x40FFFFFF)
            progressDrawable = seekTrackDrawable()
            thumb = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF171423.toInt())
                setStroke(dp(3), accentColor)
                setSize(dp(18), dp(18))
            }
            thumbOffset = dp(9)
            splitTrack = false
            setOnSeekBarChangeListener(object :
                SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    bar: SeekBar?, progress: Int, fromUser: Boolean
                ) {
                    if (fromUser) {
                        val d = controller.state.value.durationMs
                        posView.text = formatDuration(d * progress / 1000)
                    }
                }

                override fun onStartTrackingTouch(bar: SeekBar?) {
                    scrubbing = true
                }

                override fun onStopTrackingTouch(bar: SeekBar?) {
                    scrubbing = false
                    val d = controller.state.value.durationMs
                    if (d > 0) {
                        controller.seekTo(d * (bar?.progress ?: 0) / 1000)
                    }
                }
            })
        }
        content.addView(seekBar, matchWrap().apply { topMargin = dp(6) })
        val times = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        posView = label(12f, MUTED).apply { text = "0:00" }
        remainView = label(12f, MUTED).apply {
            gravity = Gravity.CENTER
            text = "-0:00"
        }
        durView = label(12f, MUTED).apply {
            gravity = Gravity.END
            text = "0:00"
        }
        times.addView(
            posView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        times.addView(
            remainView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        times.addView(
            durView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        content.addView(times, matchWrap())

        // Transport exactly like the Compose player on the
        // newer phone (2.0.16): Material filled icons in a dark
        // rounded pill, accent-filled play circle. Add to
        // playlist / Edit tags are NOT on the player screen;
        // they live in the queue row menu. Shuffle is tap-only,
        // Repeat is back beside Next.
        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(40).toFloat()
                setColor(0x8C171423.toInt())
            }
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        shuffleIcon = iconButton(
            IconKind.SHUFFLE, 48, "Shuffle"
        ) {
            controller.toggleShuffle()
        }
        val prevIcon = iconButton(
            IconKind.PREVIOUS, 56, "Previous song", glyphDp = 42
        ) {
            val state = controller.state.value
            val target = neighbourIndex(state, -1)
            if (target >= 0 && state.positionMs <= 3000) {
                animatePagerCommit(1) {
                    controller.playQueueIndex(target)
                }
            } else {
                controller.previous()
            }
        }
        playIcon = IconView(context, IconKind.PAUSE).apply {
            contentDescription = "Play or pause"
            isClickable = true
            isFocusable = true
            filledCircle = true
            glyphFraction = 42f / 76f
            elevation = dp(6).toFloat()
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(accentColor)
            }
            setOnClickListener { controller.togglePlayPause() }
        }
        val nextIcon = iconButton(
            IconKind.NEXT, 56, "Next song", glyphDp = 42
        ) {
            val target = neighbourIndex(controller.state.value, 1)
            if (target >= 0) {
                animatePagerCommit(-1) {
                    controller.playQueueIndex(target)
                }
            } else {
                controller.next()
            }
        }
        repeatIcon = iconButton(
            IconKind.REPEAT, 48, "Repeat"
        ) { controller.cycleRepeat() }
        val playFrame = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(76), dp(76)).apply {
                marginStart = dp(8); marginEnd = dp(8)
            }
        }
        playIcon.layoutParams = FrameLayout.LayoutParams(dp(76), dp(76))
        playFrame.addView(playIcon)
        bufferingView = ProgressBar(context).apply {
            isIndeterminate = true
            visibility = View.GONE
            indeterminateTintList = ColorStateList.valueOf(ACCENT)
        }
        playFrame.addView(
            bufferingView,
            FrameLayout.LayoutParams(dp(72), dp(72), Gravity.CENTER)
        )
        controls.addView(shuffleIcon)
        controls.addView(prevIcon)
        controls.addView(playFrame)
        controls.addView(nextIcon)
        controls.addView(repeatIcon)
        content.addView(controls, matchWrap().apply { topMargin = dp(10) })

        // Tools bar, same six tools as the Compose player.
        val tools = LinearLayout(context).apply { toolsRow = this
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(28).toFloat()
                setColor(0x8C171423.toInt())
            }
            setPadding(dp(4), dp(10), dp(4), dp(10))
        }
        sleepIcon = IconView(context, IconKind.SLEEP)
        sleepLabel = label(11f, MUTED).apply {
            text = "Sleep"; gravity = Gravity.CENTER; maxLines = 1
        }
        speedIcon = IconView(context, IconKind.SPEED)
        speedLabel = label(11f, MUTED).apply {
            text = "1.0\u00d7"; gravity = Gravity.CENTER; maxLines = 1
        }
        abIcon = IconView(context, IconKind.AB_REPEAT)
        abLabel = label(11f, MUTED).apply {
            text = "A-B"; gravity = Gravity.CENTER; maxLines = 1
        }
        tools.addView(toolCell(
            IconView(context, IconKind.LYRICS),
            label(11f, MUTED).apply {
                text = "Lyrics"; gravity = Gravity.CENTER
            }
        ) { showLyrics() })
        tools.addView(toolCell(sleepIcon, sleepLabel) { showSleep() })
        tools.addView(toolCell(speedIcon, speedLabel) { showSpeed() })
        tools.addView(toolCell(
            IconView(context, IconKind.EQUALIZER),
            label(11f, MUTED).apply {
                text = "Equalizer"; gravity = Gravity.CENTER; maxLines = 1
            }
        ) { equalizer() })
        tools.addView(toolCell(
            IconView(context, IconKind.SHARE),
            label(11f, MUTED).apply {
                text = "Share"; gravity = Gravity.CENTER
            }
        ) { share() })
        tools.addView(toolCell(abIcon, abLabel) {
            controller.cycleAbRepeat()
        })
        content.addView(tools, matchWrap().apply { topMargin = dp(10) })

        // Sized to fit the screen height (artwork capped above),
        // so there is no scroll overflow; the ScrollView remains
        // only as a safety net on very short screens.
        val scroll = ScrollView(context).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        scroll.addView(
            content,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        sheet.addView(
            scroll,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        render(controller.state.value)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun toolCell(
        icon: IconView, text: TextView, onClick: () -> Unit
    ): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        isClickable = true
        isFocusable = true
        setPadding(dp(2), dp(6), dp(2), dp(6))
        icon.glyphFraction = 24f / 28f
        accentIcons += icon
        icon.layoutParams = LinearLayout.LayoutParams(dp(28), dp(28))
        addView(icon)
        text.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { topMargin = dp(3) }
        addView(text)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
        )
    }

    /**
     * Pager strip offset. Hot path (every touch move / animation
     * frame): three translationX writes on hardware-layered covers.
     * No layout, no visibility change, no dp() maths, no redraw of
     * the gradient or the rest of the player.
     */
    private fun layoutNeighbourCovers(offsetPx: Float) {
        if (::expandedArtView.isInitialized) {
            // Full-screen strip (2.0.32): neighbours one pitch
            // out, entering while sliding. The blend view does
            // not translate: it is a vertical gradient over the
            // whole width, so it blends the incoming cover too.
            expandedArtView.translationX = offsetPx
            expandedPrevArtView.translationX = offsetPx - pagePx
            expandedNextArtView.translationX = offsetPx + pagePx
        }
        artView.translationX = offsetPx
        prevArtView.translationX = offsetPx - pagePx
        nextArtView.translationX = offsetPx + pagePx
    }

    // ---- Gestures: one direction-locked owner on the artwork ----
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var gestureAxis = 0 // 0 undecided, 1 horizontal, 2 vertical
    private var pullLockDy = 0f // dy when vertical lock engaged
    private var lastTapTime = 0L
    private var lastTapX = 0f
    private var seekTotalSec = 0
    private var seekBubbleUntil = 0L

    private fun installArtworkGestures() {
        val slop = ViewConfiguration.get(context).scaledTouchSlop
        artFrame.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // Raw coordinates: immune to the artwork /
                    // content moving under the finger mid-gesture.
                    downX = event.rawX; downY = event.rawY
                    downTime = event.eventTime
                    gestureAxis = 0
                    pullLockDy = 0f
                    pagerAnimator?.cancel()
                    velocityTracker?.recycle()
                    velocityTracker = VelocityTracker.obtain()
                        .also { it.addMovement(event) }
                    artView.animate().cancel()
                    sheet.animate().cancel()
                    parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    velocityTracker?.addMovement(event)
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (gestureAxis == 0 &&
                        (abs(dx) > slop || abs(dy) > slop)
                    ) {
                        // Horizontal bias: a forward swipe is
                        // rarely perfectly level, and locking it
                        // vertical (pull-down) ate the swipe.
                        gestureAxis = when {
                            dy > slop && abs(dy) >= abs(dx) * 0.75f -> 2
                            abs(dx) > slop &&
                                abs(dx) > abs(dy) * 1.33f -> 1
                            else -> 0
                        }
                        // Pull travel starts at the lock point,
                        // so content does not jump by the slop
                        // distance in the first locked frame.
                        if (gestureAxis == 2) pullLockDy = dy
                    }
                    when (gestureAxis) {
                        1 -> {
                            pagerDragging = true
                            val state = controller.state.value
                            val canPrev = actions.swipeArtwork &&
                                neighbourIndex(state, -1) >= 0
                            val canNext = actions.swipeArtwork &&
                                neighbourIndex(state, 1) >= 0
                            val offset = when {
                                dx > 0 && !canPrev -> dx * 0.25f
                                dx < 0 && !canNext -> dx * 0.25f
                                else -> dx.coerceIn(-pagePx, pagePx)
                            }
                            layoutNeighbourCovers(offset)
                        }
                        2 -> sheet.translationY =
                            (dy.coerceAtLeast(0f)) * 0.9f
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    velocityTracker?.addMovement(event)
                    velocityTracker?.computeCurrentVelocity(1000)
                    val velocityX = velocityTracker?.xVelocity ?: 0f
                    velocityTracker?.recycle()
                    velocityTracker = null
                    pagerDragging = false
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    val cancelled =
                        event.actionMasked == MotionEvent.ACTION_CANCEL
                    // Commit on distance OR a fast fling in the
                    // drag direction (short quick flicks count).
                    // A clear long swipe commits even on CANCEL:
                    // MIUI can cancel the stream mid-swipe, which
                    // previously snapped forward swipes back.
                    val fling = abs(velocityX) > 450f &&
                        abs(dx) > dp(16) &&
                        (velocityX > 0) == (dx > 0)
                    when {
                        gestureAxis == 1 &&
                            ((abs(dx) > dp(40) || fling) &&
                                !cancelled ||
                                abs(dx) > dp(72)) &&
                            actions.swipeArtwork -> {
                            // Swipe left = next, right = previous.
                            // Settle the strip on the neighbour,
                            // then change song; render() resets
                            // the strip when the new song lands.
                            val state = controller.state.value
                            val target = neighbourIndex(
                                state, if (dx < 0) 1 else -1
                            )
                            if (target < 0) {
                                // No neighbour that way: snap
                                // back instead of settling on an
                                // empty slot with no song change.
                                animatePagerTo(0f, velocityX) {}
                            } else if (dx < 0) {
                                animatePagerCommit(-1, velocityX) {
                                    controller.playQueueIndex(target)
                                }
                            } else {
                                animatePagerCommit(1, velocityX) {
                                    controller.playQueueIndex(target)
                                }
                            }
                        }
                        !cancelled && gestureAxis == 2 &&
                            dy > dp(72) -> {
                            sheet.animate()
                                .translationY(height.toFloat())
                                .setDuration(200)
                                .withEndAction {
                                    sheet.translationY = 0f
                                    onClose()
                                }.start()
                        }
                        gestureAxis == 0 && !cancelled -> {
                            layoutNeighbourCovers(0f)
                            sheet.translationY = 0f
                            handleArtworkTap(event)
                        }
                        else -> {
                            animatePagerTo(0f, velocityX) {}
                            sheet.animate().translationY(0f)
                                .setDuration(160).start()
                        }
                    }
                    true
                }
                else -> false
            }
        }
    }

    /** Double-tap artwork: seek by the Settings step, accumulating. */
    private fun handleArtworkTap(event: MotionEvent) {
        val now = event.eventTime
        val doubleTapWindow =
            ViewConfiguration.getDoubleTapTimeout().toLong()
        if (actions.doubleTapSeekSec > 0 &&
            now - lastTapTime <= doubleTapWindow &&
            abs(event.x - lastTapX) < dp(80)
        ) {
            val forward = event.x >= artFrame.width / 2f
            val stepSec = actions.doubleTapSeekSec
            val step = if (forward) stepSec else -stepSec
            if (now > seekBubbleUntil) seekTotalSec = 0
            seekTotalSec += step
            if (seekTotalSec == 0) seekTotalSec = step
            controller.seekBy(step * 1000L)
            seekBubble.text =
                (if (seekTotalSec > 0) "+" else "") + "${seekTotalSec}s"
            val params = seekBubble.layoutParams as FrameLayout.LayoutParams
            params.gravity = Gravity.CENTER_VERTICAL or
                if (forward) Gravity.END else Gravity.START
            params.marginStart = dp(28)
            params.marginEnd = dp(28)
            seekBubble.layoutParams = params
            seekBubble.visibility = View.VISIBLE
            seekBubbleUntil = now + 800
            seekBubble.postDelayed({
                if (System.currentTimeMillis() >= seekBubbleUntil - 50) {
                    seekBubble.visibility = View.INVISIBLE
                    seekTotalSec = 0
                }
            }, 850)
            lastTapTime = 0L
        } else {
            // Single tap does nothing (2.0.23): full-screen
            // artwork is an artwork-shape setting, not a tap.
            lastTapTime = now
            lastTapX = event.x
        }
    }

    /**
     * Slide the pager strip one page (direction -1 = next cover
     * enters from the right, +1 = previous from the left), then
     * change song. render() resets the strip when the new song
     * lands, so the neighbour cover stays exactly in place.
     */
    private fun animatePagerCommit(
        direction: Int,
        velocityXPxPerSec: Float = 0f,
        action: () -> Unit
    ) {
        animatePagerTo(direction * pagePx, velocityXPxPerSec, action)
    }

    /**
     * Settle the strip to [target]. Duration follows the release
     * velocity (fast fling = quick settle, slow drag = gentle),
     * clamped 150-320 ms. ValueAnimator is vsync-paced, and only
     * translationX changes per frame.
     */
    private fun animatePagerTo(
        target: Float,
        velocityXPxPerSec: Float,
        action: () -> Unit
    ) {
        val start = artView.translationX
        if (start == target) {
            action()
            return
        }
        pagerAnimator?.cancel()
        val distance = abs(target - start)
        val speed = abs(velocityXPxPerSec)
        val durationMs = if (speed > 400f) {
            (distance / speed * 1000f).toLong().coerceIn(150L, 320L)
        } else {
            (180f + 140f * distance / pagePx.coerceAtLeast(1f))
                .toLong().coerceIn(180L, 320L)
        }
        pagerDragging = true
        var actionDone = false
        fun finish() {
            if (actionDone) return
            actionDone = true
            pagerDragging = false
            layoutNeighbourCovers(target)
            action()
        }
        val animator = android.animation.ValueAnimator
            .ofFloat(start, target)
        animator.duration = durationMs
        animator.interpolator =
            android.view.animation.DecelerateInterpolator(1.6f)
        animator.addUpdateListener {
            layoutNeighbourCovers(it.animatedValue as Float)
        }
        animator.addListener(object :
            android.animation.AnimatorListenerAdapter() {
            // Cancel still commits: a new touch (or a stalled
            // frame on the Poco) must not swallow the song
            // change the swipe already asked for.
            override fun onAnimationCancel(
                animation: android.animation.Animator
            ) { finish() }
            override fun onAnimationEnd(
                animation: android.animation.Animator
            ) { finish() }
        })
        pagerAnimator = animator
        animator.start()
        // Watchdog: if the animator never ends, commit anyway.
        artFrame.postDelayed({ finish() }, durationMs + 250L)
    }

    private fun toast(msg: String) =
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    private fun render(state: PlayerUiState) {
        // Position ticker fires every 500 ms; only touch views
        // whose value actually changed, and skip queue/lyrics
        // refresh while the artwork pager is moving so swipe
        // frames never compete with list relayout.
        val newTitle = state.title.ifBlank { "Nothing playing" }
        if (titleView.text.toString() != newTitle) {
            titleView.text = newTitle
        }
        val newArtist = listOf(state.artist, state.album)
            .filter { it.isNotBlank() }.joinToString(" • ")
        if (artistView.text.toString() != newArtist) {
            artistView.text = newArtist
        }
        playIcon.kind =
            if (state.showPauseIcon) IconKind.PAUSE else IconKind.PLAY
        playIcon.contentDescription =
            if (state.showPauseIcon) "Pause" else "Play"
        shuffleIcon.active = state.shuffle
        repeatIcon.active =
            state.repeatMode != Player.REPEAT_MODE_OFF
        repeatIcon.badgeOne =
            state.repeatMode == Player.REPEAT_MODE_ONE
        if (!scrubbing) {
            val d = state.durationMs.coerceAtLeast(0)
            seekBar.progress =
                if (d > 0) (state.positionMs * 1000 / d).toInt()
                    .coerceIn(0, 1000) else 0
            posView.text = formatDuration(state.positionMs)
            remainView.text = "-" + formatDuration(
                (d - state.positionMs).coerceAtLeast(0)
            )
            durView.text = formatDuration(d)
        }
        bufferingView.visibility =
            if (state.isBuffering) View.VISIBLE else View.GONE
        // Tool labels/active states, same wording as Compose.
        val sleepActive = state.sleepRemainingSec != null ||
            state.sleepMode != SleepMode.OFF
        sleepIcon.active = sleepActive
        sleepLabel.text = state.sleepRemainingSec?.let {
            "${it / 60}:${"%02d".format(it % 60)}"
        } ?: when (state.sleepMode) {
            SleepMode.END_OF_SONG -> "Song end"
            SleepMode.END_OF_QUEUE -> "Queue end"
            else -> "Sleep"
        }
        sleepLabel.setTextColor(if (sleepActive) accentColor else MUTED)
        speedIcon.active = state.speed != 1f
        speedLabel.text = "${state.speed}\u00d7"
        speedLabel.setTextColor(
            if (state.speed != 1f) accentColor else MUTED
        )
        abIcon.active = state.abStartMs != null
        abLabel.text = when {
            state.abStartMs != null && state.abEndMs != null ->
                "A-B ${formatDuration(state.abStartMs)}-" +
                    formatDuration(state.abEndMs)
            state.abStartMs != null ->
                "A ${formatDuration(state.abStartMs)}"
            else -> "A-B"
        }
        abLabel.setTextColor(
            if (state.abStartMs != null) accentColor else MUTED
        )
        renderFav(state)
        if (!pagerDragging) {
            updateLyricsHighlight(state)
            // Refresh the queue only when something it shows
            // actually changed. Notifying on every 500 ms position
            // tick rebuilt the rows under the finger and ate row
            // taps, so tapping a queue song did not play it.
            val signature = buildString {
                append(state.queueIndex).append('|')
                append(state.shuffle).append('|')
                append(state.repeatMode).append('|')
                append(state.isPlaying).append('|')
                append(state.queueSource).append('|')
                state.queue.forEach {
                    append(it.entryId).append(':')
                        .append(it.songId).append(',')
                }
            }
            val pending = pendingQueueKeys
            if (pending != null) {
                val keys = state.queue.map { it.entryId to it.songId }
                if (keys == pending ||
                    System.currentTimeMillis() - pendingQueueSinceMs >
                    3000L
                ) {
                    pendingQueueKeys = null
                    lastQueueSignature = null
                }
            }
            if (pendingQueueKeys == null &&
                signature != lastQueueSignature && !queueDragging
            ) {
                lastQueueSignature = signature
                queueAdapter?.notifyDataSetChanged()
            }
        }
        if (state.currentSongId != shownSongId) {
            layoutNeighbourCovers(0f)
            shownSongId = state.currentSongId
            val artwork = state.artwork
            val id = state.currentSongId
            // Instant paint from cache (neighbour was predecoded
            // during the previous song, so a swipe commit lands
            // with the cover already on screen).
            SongArtworkLoader.peek(artwork, 512)?.let {
                artView.setImageBitmap(it)
                expandedArtView.setImageBitmap(it)
            }
            // Neighbours from cache instantly, or cleared: a
            // stale neighbour from the previous song must never
            // slide in if the user swipes again before the
            // async decode below lands (2.0.32).
            val prevArtworkNow = state.queue.getOrNull(
                neighbourIndex(state, -1)
            )?.artwork
            val nextArtworkNow = state.queue.getOrNull(
                neighbourIndex(state, 1)
            )?.artwork
            val prevCached = prevArtworkNow?.let {
                SongArtworkLoader.peek(it, 512)
            }
            val nextCached = nextArtworkNow?.let {
                SongArtworkLoader.peek(it, 512)
            }
            prevArtView.setImageBitmap(prevCached)
            expandedPrevArtView.setImageBitmap(prevCached)
            nextArtView.setImageBitmap(nextCached)
            expandedNextArtView.setImageBitmap(nextCached)
            scope?.launch {
                currentSong = if (id == null) null else withContext(
                    Dispatchers.IO
                ) { lookupSong(id) }
                val prevItem = state.queue.getOrNull(
                    neighbourIndex(state, -1)
                )
                val nextItem = state.queue.getOrNull(
                    neighbourIndex(state, 1)
                )
                // Current + neighbours decode in parallel (512px,
                // RGB_565 on this route), not one after another.
                val bmpDeferred = async {
                    SongArtworkLoader.load(context, artwork, 512)
                }
                val prevDeferred = async {
                    prevItem?.let {
                        SongArtworkLoader.load(context, it.artwork, 512)
                    }
                }
                val nextDeferred = async {
                    nextItem?.let {
                        SongArtworkLoader.load(context, it.artwork, 512)
                    }
                }
                val bmp = bmpDeferred.await()
                if (shownSongId == id) {
                    artView.setImageBitmap(bmp)
                    expandedArtView.setImageBitmap(bmp)
                    applyBackground(
                        bmp?.let {
                            withContext(Dispatchers.Default) {
                                runCatching { extractArtColor(it) }
                                    .getOrNull()
                            }
                        }
                    )
                }
                val prevBmp = prevDeferred.await()
                val nextBmp = nextDeferred.await()
                if (shownSongId == id) {
                    prevArtView.setImageBitmap(prevBmp)
                    expandedPrevArtView.setImageBitmap(prevBmp)
                    nextArtView.setImageBitmap(nextBmp)
                    expandedNextArtView.setImageBitmap(nextBmp)
                }
                // Warm +-2 so rapid repeated swipes never wait on
                // a decode mid-gesture.
                for (idx in intArrayOf(
                    state.queueIndex - 2, state.queueIndex + 2
                )) {
                    state.queue.getOrNull(idx)?.let { item ->
                        launch {
                            SongArtworkLoader.load(
                                context, item.artwork, 512
                            )
                        }
                    }
                }
            } ?: run { shownSongId = null }
        }
    }

    private fun renderFav(state: PlayerUiState) {
        val liked = state.currentSongId != null &&
            state.currentSongId in favoriteIds
        favIcon.active = liked
        favIcon.filledHeart = liked
    }

    private fun showSleep() {
        val state = controller.state.value
        val labels = mutableListOf<String>()
        val actions = mutableListOf<() -> Unit>()
        labels += "End of this song (with fade)"
        actions += { controller.setSleepMode(SleepMode.END_OF_SONG) }
        labels += "End of queue (with fade)"
        actions += { controller.setSleepMode(SleepMode.END_OF_QUEUE) }
        for (minutes in listOf(5, 10, 15, 30, 45, 60, 90)) {
            labels += "$minutes minutes"
            actions += { controller.setSleepTimer(minutes) }
        }
        if (state.sleepRemainingSec != null ||
            state.sleepMode != SleepMode.OFF
        ) {
            labels += "Turn off timer"
            actions += { controller.setSleepTimer(null) }
        }
        val message = state.sleepRemainingSec?.let {
            "Playback will pause in ${it / 60} min ${it % 60} sec. " +
                "Volume fades out gently in the last minute."
        } ?: "Volume fades out gently in the last minute, " +
            "then playback pauses."
        AlertDialog.Builder(context)
            .setTitle("Sleep timer")
            .setMessage(message)
            .setItems(labels.toTypedArray()) { _, which ->
                actions[which]()
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showSpeed() {
        val speeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
        val current = controller.state.value.speed
        val labels = speeds.map { speed ->
            (if (speed == current) "\u25cf " else "\u25cb ") +
                "${speed}\u00d7" +
                if (speed == 1f) "  (normal)" else ""
        }.toTypedArray()
        AlertDialog.Builder(context)
            .setTitle("Playback speed")
            .setItems(labels) { _, which ->
                controller.setSpeed(speeds[which])
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showLyrics() {
        val song = currentSong
        scope?.launch {
            val lines = withContext(Dispatchers.IO) {
                loadSidecarLyrics(song?.path)
            }
            lyricsLines = lines
            if (lines.isEmpty()) {
                AlertDialog.Builder(context)
                    .setTitle("Lyrics")
                    .setMessage(
                        "No lyrics found for this song.\n\n" +
                            "Put a lyrics file with the same name " +
                            "next to the song \u2014 for example " +
                            "\u201c${song?.title ?: "song"}.lrc\u201d " +
                            "beside the audio file \u2014 and Music " +
                            "will show it here, highlighting each " +
                            "line as it plays."
                    )
                    .setPositiveButton("Close", null)
                    .show()
                return@launch
            }
            val synced = lyricsAreSynced(lines)
            val adapter = LyricsAdapter(lines)
            lyricsAdapter = adapter
            val list = ListView(context).apply {
                this.adapter = adapter
                divider = null
                setPadding(dp(20), dp(8), dp(20), dp(16))
                if (synced) {
                    setOnItemClickListener { _, _, position, _ ->
                        controller.seekTo(lines[position].timeMs)
                    }
                }
            }
            lyricsList = list
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(24), dp(18), dp(24), dp(4))
                addView(label(20f, Color.WHITE, bold = true).apply {
                    text = "Lyrics"
                })
                addView(label(14f, MUTED).apply {
                    text = song?.title ?: ""
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                })
                if (synced) addView(label(12f, MUTED).apply {
                    text = "Tap a line to jump to it."
                })
            }
            val body = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                addView(header, matchWrap())
                addView(
                    list,
                    LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(440)
                    )
                )
            }
            val dialog = AlertDialog.Builder(context)
                .setView(body)
                .setPositiveButton("Close", null)
                .create()
            dialog.setOnDismissListener {
                if (lyricsDialog === dialog) {
                    lyricsDialog = null
                    lyricsList = null
                    lyricsAdapter = null
                }
            }
            lyricsDialog = dialog
            dialog.show()
            updateLyricsHighlight(controller.state.value, force = true)
        }
    }

    private fun updateLyricsHighlight(
        state: PlayerUiState,
        force: Boolean = false
    ) {
        val adapter = lyricsAdapter ?: return
        if (lyricsLines.isEmpty()) return
        val index = currentLyricIndex(lyricsLines, state.positionMs)
        if (adapter.currentIndex != index || force) {
            adapter.currentIndex = index
            adapter.notifyDataSetChanged()
            val list = lyricsList ?: return
            if (lyricsAreSynced(lyricsLines) && index >= 0 &&
                list.firstVisiblePosition >= 0
            ) {
                val target = (index - 2).coerceAtLeast(0)
                if (target < list.firstVisiblePosition ||
                    target > list.lastVisiblePosition - 2
                ) {
                    list.smoothScrollToPosition(target)
                }
            }
        }
    }

    private inner class LyricsAdapter(
        private val lines: List<LyricLine>
    ) : BaseAdapter() {
        var currentIndex: Int = -1
        override fun getCount(): Int = lines.size
        override fun getItem(position: Int): LyricLine = lines[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getView(
            position: Int, convertView: View?, parent: ViewGroup?
        ): View {
            val view = (convertView as? TextView) ?: label(17f, MUTED)
            val current = position == currentIndex
            view.text = lines[position].text
            view.textSize = if (current) 19f else 17f
            view.setTypeface(
                view.typeface,
                if (current) Typeface.BOLD else Typeface.NORMAL
            )
            view.setTextColor(if (current) ACCENT else MUTED)
            view.setPadding(0, dp(6), 0, dp(6))
            return view
        }
    }

    // ---- Queue, mirroring the Compose QueueScreen ----
    private sealed class QueueRow {
        data class Header(val title: String, val count: Int) : QueueRow()
        data class SongRow(
            val item: QueueItem,
            val index: Int,
            val section: Int // 0 now, 1 next, 2 earlier
        ) : QueueRow()
        data class Note(val text: String) : QueueRow()
    }

    private fun queueRows(state: PlayerUiState): List<QueueRow> {
        val rows = mutableListOf<QueueRow>()
        val current = state.queue.getOrNull(state.queueIndex)
            ?: return rows
        rows += QueueRow.SongRow(current, state.queueIndex, 0)
        val nextIndices = (state.queueIndex + 1 until state.queue.size)
            .toList()
        rows += QueueRow.Header("Next up", nextIndices.size)
        if (nextIndices.isEmpty()) {
            rows += QueueRow.Note(
                if (state.repeatMode == Player.REPEAT_MODE_ALL)
                    "Nothing after this song. Repeat is on, so the " +
                        "queue will start again from the top."
                else "Nothing after this song."
            )
        }
        for (i in nextIndices) {
            rows += QueueRow.SongRow(state.queue[i], i, 1)
        }
        val earlier = (0 until state.queueIndex).toList()
        if (earlier.isNotEmpty()) {
            rows += QueueRow.Header("Played earlier", earlier.size)
            for (i in earlier) {
                rows += QueueRow.SongRow(state.queue[i], i, 2)
            }
        }
        return rows
    }

    /** Live queue index for a row, resolved by entry identity. */
    private fun liveQueueIndex(row: QueueRow.SongRow): Int {
        // While a committed reorder is still in flight, row
        // indices were already remapped to the new physical
        // positions; resolving against stale state would point
        // at the pre-move song.
        if (pendingQueueKeys != null &&
            row.index in (pendingQueueKeys?.indices ?: IntRange.EMPTY)
        ) return row.index
        val state = controller.state.value
        if (row.item.entryId != 0L) {
            val byEntry = state.queue.indexOfFirst {
                it.entryId == row.item.entryId
            }
            if (byEntry >= 0) return byEntry
        }
        // Legacy entry without an id: trust the index only while
        // it still holds the same song, else find that song.
        if (state.queue.getOrNull(row.index)?.songId ==
            row.item.songId
        ) return row.index
        return state.queue.indexOfFirst {
            it.songId == row.item.songId
        }
    }

    /**
     * Tap a queue row: play it and stay on the queue screen.
     * Tapping the playing song restarts it (a tap must never
     * silently do nothing).
     */
    private fun playQueueRow(row: QueueRow.SongRow) {
        if (queueDragging) return
        val liveIndex = liveQueueIndex(row)
        if (liveIndex !in controller.state.value.queue.indices) {
            toast("That song is no longer in the queue")
            lastQueueSignature = null
            queueAdapter?.notifyDataSetChanged()
            return
        }
        controller.playQueueIndex(liveIndex)
        lastQueueSignature = null
    }

    private fun closeQueue() {
        val list = queueListView
        val adapter = queueAdapter
        if (queueDragging && list != null && adapter != null) {
            endQueueDrag(list, adapter, commit = false)
        }
        queueOverlay?.let { removeView(it) }
        queueOverlay = null
        queueListView = null
        queueAdapter = null
        queueUndoBar = null
        lastQueueSignature = null
    }

    private fun showQueue() {
        if (queueOverlay != null) return
        val state = controller.state.value
        if (state.queue.isEmpty() ||
            state.queue.getOrNull(state.queueIndex) == null
        ) {
            toast("Queue is empty")
            return
        }
        val adapter = QueueAdapter()
        queueAdapter = adapter
        val list = QueueListView(context).apply {
            this.adapter = adapter
            divider = null
            selector = android.graphics.drawable.ColorDrawable(
                Color.TRANSPARENT
            )
            setPadding(dp(8), dp(4), dp(8), dp(12))
            clipToPadding = false
            isLongClickable = false
            choiceMode = ListView.CHOICE_MODE_NONE
            itemsCanFocus = false
            onTapPosition = { position ->
                val row = adapter.rows.getOrNull(position)
                if (row is QueueRow.SongRow) playQueueRow(row)
            }
            onDragStart = { position ->
                startQueueDrag(this, adapter, position)
            }
            onDragMove = { y -> moveQueueDrag(this, adapter, y) }
            onDragEnd = { commit ->
                endQueueDrag(this, adapter, commit)
            }
            // Accessibility / keyboard fallback only; touch is
            // owned by QueueListView's state machine because a
            // clickable row descendant suppresses these callbacks.
            setOnItemClickListener { _, _, position, _ ->
                val row = adapter.rows.getOrNull(position)
                if (row is QueueRow.SongRow) playQueueRow(row)
            }
            setOnItemLongClickListener { _, _, position, _ ->
                startQueueDrag(this, adapter, position)
            }
        }
        queueListView = list
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(6))
            // Drag handle: upper part drags queue down to player.
            addView(View(context).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(2).toFloat()
                    setColor(0x88FFFFFF.toInt())
                }
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(4)).apply {
                    gravity = Gravity.CENTER_HORIZONTAL
                    bottomMargin = dp(10)
                }
            })
            val titleRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            titleRow.addView(
                label(22f, Color.WHITE, bold = true).apply {
                    text = "Play queue"
                },
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                )
            )
            titleRow.addView(
                label(15f, ACCENT, bold = true).apply {
                    text = "Close"
                    isClickable = true
                    isFocusable = false
                    background = pill()
                    setPadding(dp(16), dp(8), dp(16), dp(8))
                    setOnClickListener {
                        val overlay = queueOverlay
                        if (overlay != null) {
                            overlay.animate()
                                .translationY(height.toFloat())
                                .setDuration(280)
                                .withEndAction { closeQueue() }
                                .start()
                        } else closeQueue()
                    }
                }
            )
            addView(titleRow, matchWrap())
            addView(label(13f, MUTED).apply {
                tag = "queue-subtitle"
            })
            addView(label(13f, ACCENT, bold = true).apply {
                tag = "queue-source"
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            })
            val actionsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            actionsRow.addView(queueActionButton("Save as playlist") {
                if (!queueDragging) showSaveQueueDialog()
            }, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            actionsRow.addView(queueActionButton("Shuffle next up") {
                if (!queueDragging) controller.shuffleNextUp()
            }, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            actionsRow.addView(queueActionButton("Clear queue") {
                if (!queueDragging) {
                    controller.clearQueueKeepingCurrent()
                }
            }, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            addView(actionsRow, matchWrap().apply { topMargin = dp(8) })
            addView(label(12f, MUTED).apply {
                text = "Tap to play \u2022 hold and drag to " +
                    "reorder \u2022 \u22ee to delete or for more"
            }, matchWrap().apply { topMargin = dp(6) })
        }
        fun refreshHeader() {
            val s = controller.state.value
            (header.findViewWithTag<TextView>("queue-subtitle")).text =
                "${s.queue.size} songs" +
                    if (s.shuffle) " \u2022 shuffle on" else ""
            val source = header.findViewWithTag<TextView>("queue-source")
            source.text = s.queueSource?.let { "Playing from: $it" } ?: ""
            source.visibility =
                if (s.queueSource.isNullOrBlank()) View.GONE
                else View.VISIBLE
        }
        refreshHeader()
        adapter.onRowsChanged = { refreshHeader() }
        val undoBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            visibility = View.GONE
            setPadding(dp(16), dp(10), dp(8), dp(10))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(14).toFloat()
                setColor(0xFF2A2A2A.toInt())
            }
            addView(label(14f, Color.WHITE).apply {
                tag = "queue-undo-text"
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            addView(label(15f, ACCENT, bold = true).apply {
                text = "Undo"
                isClickable = true
                isFocusable = false
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener {
                    controller.undoRemoveFromQueue()
                    visibility = View.GONE
                }
            })
        }
        queueUndoBar = undoBar
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            elevation = dp(24).toFloat()
            setBackgroundColor(0xFF141414.toInt())
            addView(header, matchWrap())
            addView(
                list,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                )
            )
            addView(undoBar, matchWrap().apply {
                marginStart = dp(12); marginEnd = dp(12)
                bottomMargin = dp(12)
            })
        }
        queueOverlay = body
        // One sheet drag + settle shared by the header drag and
        // by continue-scrolling the list at its top (phase 4 in
        // QueueListView). Release rule unified with the player /
        // mini-player pull: close past 72dp, or on a fast
        // downward fling after a shorter pull; a cancelled drag
        // always snaps back and never closes.
        fun dragQueueSheetBy(deltaY: Float): Float {
            body.animate().cancel()
            val before = body.translationY
            body.translationY = (before + deltaY).coerceIn(
                0f, height.toFloat().coerceAtLeast(0f)
            )
            return body.translationY - before
        }
        fun settleQueueSheet(velocityY: Float, cancelled: Boolean) {
            if (!cancelled && queueSheetShouldClose(
                    body.translationY, velocityY, dp(72).toFloat()
                )
            ) {
                body.animate().translationY(height.toFloat())
                    .setDuration(280)
                    .withEndAction { closeQueue() }
                    .start()
            } else {
                body.animate().translationY(0f)
                    .setDuration(240).start()
            }
        }
        list.onSheetDrag = { deltaY -> dragQueueSheetBy(deltaY) }
        list.onSheetRelease = { velocityY, cancelled ->
            settleQueueSheet(velocityY, cancelled)
        }
        // Drag upper part (header) down: sheet follows finger,
        // release settles through the shared rule above.
        var queueSheetDownY = 0f
        var queueSheetLastY = 0f
        var queueSheetDragged = false
        var queueSheetMoved = false
        var queueSheetTracker: VelocityTracker? = null
        val queueSheetSlop = ViewConfiguration.get(context)
            .scaledTouchSlop.toFloat()
        header.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    queueSheetDownY = event.rawY
                    queueSheetLastY = event.rawY
                    queueSheetDragged = false
                    queueSheetMoved = false
                    queueSheetTracker?.recycle()
                    queueSheetTracker = VelocityTracker.obtain()
                        .also { addRawMovement(it, event) }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    queueSheetTracker?.let {
                        addRawMovement(it, event)
                    }
                    val deltaY = event.rawY - queueSheetLastY
                    queueSheetLastY = event.rawY
                    if (abs(event.rawY - queueSheetDownY) >
                        queueSheetSlop
                    ) queueSheetDragged = true
                    if (deltaY != 0f) queueSheetMoved = true
                    dragQueueSheetBy(deltaY)
                    true
                }
                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    val cancelled = event.actionMasked ==
                        MotionEvent.ACTION_CANCEL
                    val tracker = queueSheetTracker
                    queueSheetTracker = null
                    when {
                        queueSheetDragged -> {
                            var velocityY = 0f
                            if (tracker != null) {
                                addRawMovement(tracker, event)
                                tracker.computeCurrentVelocity(1000)
                                velocityY = tracker.yVelocity
                            }
                            settleQueueSheet(velocityY, cancelled)
                        }
                        // A tap / jitter that disturbed the
                        // sheet (e.g. during its entry slide)
                        // must not close it: snap back. A tap
                        // that never moved it leaves any running
                        // animation alone.
                        queueSheetMoved ->
                            settleQueueSheet(0f, cancelled = true)
                    }
                    tracker?.recycle()
                    true
                }
                else -> false
            }
        }
        addView(body, LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        ))
        body.bringToFront()
        body.requestLayout()
        body.invalidate()
        // Slide up smoothly over the player on open.
        body.translationY = resources.displayMetrics.heightPixels.toFloat()
        body.animate().translationY(0f).setDuration(320).start()
    }

    /**
     * The queue list with ONE explicit touch owner (2.0.13).
     *
     * Why not OnItemClickListener / OnItemLongClickListener:
     * Android suppresses both when a row contains a clickable
     * descendant — every queue row has a clickable overflow
     * button, so tap-to-play and long-press drag silently did
     * nothing on the Poco through 2.0.12, however the listeners
     * were rearranged. This view therefore decides from raw
     * coordinates: short still press = tap, movement past touch
     * slop = scroll (handed to ListView), still press past the
     * long-press timeout on a draggable row = drag reorder.
     * The overflow button keeps its own taps because it consumes
     * its touch before this view's onTouchEvent runs.
     *
     * Continue-scrolling at the top pulls the queue sheet closed
     * (phase 4): downward finger travel once the list is at its
     * top — including reaching the top mid-gesture — drags the
     * sheet with the finger via [onSheetDrag], pushing back up
     * returns it and any leftover resumes list scrolling, and
     * release settles via [onSheetRelease] (the same settle as
     * the header drag). Finger drags only: a pure fling that
     * merely arrives at the top never enters phase 4, and phase 4
     * is never entered from the reorder phase (3).
     */
    private inner class QueueListView(context: Context) :
        ListView(context) {

        var onTapPosition: ((Int) -> Unit)? = null
        var onDragStart: ((Int) -> Boolean)? = null
        var onDragMove: ((Float) -> Unit)? = null
        var onDragEnd: ((Boolean) -> Unit)? = null
        // Sheet pull delta; returns the amount actually consumed
        // (clamped at closed / fully open), so push-back leftover
        // can resume scrolling the list.
        var onSheetDrag: ((Float) -> Float)? = null
        // Release velocity (px/s, raw coordinates) + cancelled.
        var onSheetRelease: ((Float, Boolean) -> Unit)? = null

        // Touch phases: 0 idle, 1 pressed, 2 scrolling,
        // 3 drag-reorder, 4 sheet-drag at the top.
        private var phase = 0
        private var activePointerId = MotionEvent.INVALID_POINTER_ID
        private var downX = 0f
        private var downY = 0f
        private var downRawY = 0f
        private var lastRawY = 0f
        private var downTime = 0L
        private var downPosition = -1
        private var sheetTracker: VelocityTracker? = null
        // Phase 4 pushed back past closed and handed the gesture
        // back to ListView scrolling; its UP must go to ListView
        // (fling), never to the tap outcome.
        private var resumedScroll = false
        private val slop =
            ViewConfiguration.get(context).scaledTouchSlop.toFloat()
        private val longPressMs = 350L
        private val longPressRunnable = Runnable {
            if (phase == 1 && downPosition >= 0 &&
                onDragStart?.invoke(downPosition) == true
            ) {
                phase = 3
                parent?.requestDisallowInterceptTouchEvent(true)
                // Reset ListView's internal touch mode so it does
                // not also scroll/fling from this gesture.
                cancelSuperTouch()
            }
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
            // Never steal from row children (overflow button);
            // non-consuming children fall through to onTouchEvent.
            return false
        }

        private fun cancelSuperTouch() {
            val cancel = MotionEvent.obtain(
                downTime, System.currentTimeMillis(),
                MotionEvent.ACTION_CANCEL, downX, downY, 0
            )
            super.onTouchEvent(cancel)
            cancel.recycle()
        }

        private fun reset() {
            removeCallbacks(longPressRunnable)
            phase = 0
            activePointerId = MotionEvent.INVALID_POINTER_ID
            downPosition = -1
            resumedScroll = false
            sheetTracker?.recycle()
            sheetTracker = null
            parent?.requestDisallowInterceptTouchEvent(false)
        }

        private fun isAtTop(): Boolean {
            if (firstVisiblePosition != 0) return false
            val first = getChildAt(0) ?: return true
            return first.top >= paddingTop
        }

        /** Pixels the list can still scroll up to its top. */
        private fun topScrollRemainingPx(): Float {
            val first = getChildAt(0) ?: return 0f
            return (paddingTop - first.top)
                .coerceAtLeast(0).toFloat()
        }

        private fun enterSheetDrag(initialDeltaY: Float) {
            removeCallbacks(longPressRunnable)
            phase = 4
            resumedScroll = false
            parent?.requestDisallowInterceptTouchEvent(true)
            // Reset ListView's internal touch mode so it does
            // not also scroll/fling from this gesture.
            cancelSuperTouch()
            if (initialDeltaY != 0f) {
                onSheetDrag?.invoke(initialDeltaY)
            }
        }

        /**
         * Pushed back past closed: give the gesture back to
         * ListView scrolling with a synthetic DOWN at the
         * finger, so continuing upward scrolls the list in the
         * same gesture (after ListView's own touch slop).
         */
        private fun resumeListScroll(
            event: MotionEvent,
            x: Float,
            y: Float
        ) {
            phase = 2
            resumedScroll = true
            val down = MotionEvent.obtain(
                event.eventTime, event.eventTime,
                MotionEvent.ACTION_DOWN, x, y, 0
            )
            super.onTouchEvent(down)
            down.recycle()
        }

        private fun sheetReleaseVelocityY(
            event: MotionEvent
        ): Float {
            val tracker = sheetTracker ?: return 0f
            addRawMovement(tracker, event)
            tracker.computeCurrentVelocity(1000)
            return tracker.yVelocity
        }

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (phase == 3 || phase == 4) return true
                    activePointerId = event.getPointerId(0)
                    downX = event.x; downY = event.y
                    downRawY = event.rawY
                    lastRawY = event.rawY
                    downTime = event.eventTime
                    downPosition = pointToPosition(
                        event.x.toInt(), event.y.toInt()
                    )
                    resumedScroll = false
                    sheetTracker?.recycle()
                    sheetTracker = VelocityTracker.obtain()
                        .also { addRawMovement(it, event) }
                    phase = 1
                    super.onTouchEvent(event)
                    postDelayed(longPressRunnable, longPressMs)
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    val idx = event.findPointerIndex(activePointerId)
                    if (idx < 0) return phase == 3 || phase == 4
                    val x = event.getX(idx); val y = event.getY(idx)
                    // Raw delta: once the sheet follows the
                    // finger, local Y barely moves.
                    val rawDeltaY = event.rawY - lastRawY
                    lastRawY = event.rawY
                    sheetTracker?.let { addRawMovement(it, event) }
                    when (phase) {
                        3 -> {
                            // Drag-reorder owns the gesture; the
                            // sheet is never pulled from here.
                            onDragMove?.invoke(y)
                            return true
                        }
                        4 -> {
                            val consumed = onSheetDrag
                                ?.invoke(rawDeltaY) ?: 0f
                            if (rawDeltaY - consumed < 0f) {
                                // Pushed back past closed.
                                resumeListScroll(event, x, y)
                            }
                            return true
                        }
                        1 -> {
                            val totalDx = x - downX
                            val totalDy = event.rawY - downRawY
                            if (abs(totalDx) > slop ||
                                abs(totalDy) > slop
                            ) {
                                removeCallbacks(
                                    longPressRunnable
                                )
                                if (!queueDragging &&
                                    totalDy > slop &&
                                    totalDy >= abs(totalDx) &&
                                    isAtTop()
                                ) {
                                    // Downward at the top:
                                    // pull the sheet instead
                                    // of overscrolling. The
                                    // slop itself is not
                                    // applied, so no jump.
                                    enterSheetDrag(totalDy - slop)
                                    return true
                                }
                                phase = 2
                            }
                            return super.onTouchEvent(event)
                        }
                        2 -> {
                            if (!queueDragging &&
                                rawDeltaY > 0f &&
                                firstVisiblePosition == 0
                            ) {
                                val remaining =
                                    topScrollRemainingPx()
                                if (rawDeltaY > remaining) {
                                    // Reaching the top
                                    // mid-gesture: ListView
                                    // consumes the rest of
                                    // its scroll, the sheet
                                    // takes the overshoot, so
                                    // one continuous scroll
                                    // becomes a sheet pull.
                                    super.onTouchEvent(event)
                                    enterSheetDrag(
                                        rawDeltaY - remaining
                                    )
                                    return true
                                }
                            }
                            return super.onTouchEvent(event)
                        }
                        else -> return super.onTouchEvent(event)
                    }
                }
                MotionEvent.ACTION_UP -> {
                    val idx = event.findPointerIndex(activePointerId)
                    val x = if (idx >= 0) event.getX(idx) else downX
                    val y = if (idx >= 0) event.getY(idx) else downY
                    val wasPhase = phase
                    if (wasPhase == 4) {
                        val velocityY =
                            sheetReleaseVelocityY(event)
                        reset()
                        onSheetRelease?.invoke(velocityY, false)
                        return true
                    }
                    if (resumedScroll) {
                        // Pushed back to closed, then scrolled:
                        // ListView gets the UP and its fling.
                        reset()
                        return super.onTouchEvent(event)
                    }
                    val outcome = nativeQueueGestureOutcome(
                        downPosition = downPosition,
                        upPosition = pointToPosition(
                            x.toInt(), y.toInt()
                        ),
                        deltaXPx = x - downX,
                        deltaYPx = y - downY,
                        durationMs = event.eventTime - downTime,
                        touchSlopPx = slop,
                        longPressMs = longPressMs,
                        dragStarted = wasPhase == 3,
                        cancelled = false
                    )
                    val tapPosition = downPosition
                    reset()
                    return when (outcome) {
                        NativeQueueGesture.DRAG -> {
                            onDragEnd?.invoke(true)
                            true
                        }
                        NativeQueueGesture.TAP -> {
                            cancelSuperTouch()
                            if (tapPosition >= 0) {
                                onTapPosition?.invoke(tapPosition)
                            }
                            true
                        }
                        NativeQueueGesture.SCROLL ->
                            super.onTouchEvent(event)
                        NativeQueueGesture.NONE -> {
                            cancelSuperTouch()
                            true
                        }
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    val wasDragging = phase == 3
                    val wasSheetDrag = phase == 4
                    reset()
                    if (wasDragging) onDragEnd?.invoke(false)
                    if (wasSheetDrag) {
                        // Cancelled: snap back, never close.
                        onSheetRelease?.invoke(0f, true)
                        return true
                    }
                    return super.onTouchEvent(event)
                }
                MotionEvent.ACTION_POINTER_UP -> {
                    if (event.getPointerId(event.actionIndex) ==
                        activePointerId
                    ) {
                        val wasDragging = phase == 3
                        val wasSheetDrag = phase == 4
                        val velocityY = if (wasSheetDrag) {
                            sheetReleaseVelocityY(event)
                        } else 0f
                        reset()
                        if (wasDragging) onDragEnd?.invoke(true)
                        if (wasSheetDrag) {
                            onSheetRelease?.invoke(velocityY, false)
                        }
                        cancelSuperTouch()
                        return true
                    }
                    return phase == 3 || phase == 4
                }
                else -> return phase == 3 || phase == 4 ||
                    super.onTouchEvent(event)
            }
        }

        override fun onDetachedFromWindow() {
            removeCallbacks(longPressRunnable)
            if (phase == 3) onDragEnd?.invoke(false)
            if (phase == 4) onSheetRelease?.invoke(0f, true)
            sheetTracker?.recycle()
            sheetTracker = null
            phase = 0
            super.onDetachedFromWindow()
        }
    }

    private fun queueRowAt(
        adapter: QueueAdapter, position: Int
    ): QueueRow.SongRow? =
        adapter.rows.getOrNull(position) as? QueueRow.SongRow

    private fun startQueueDrag(
        list: ListView, adapter: QueueAdapter, position: Int
    ): Boolean {
        if (queueDragging) return true
        val row = queueRowAt(adapter, position) ?: return false
        if (row.section == 0) return false
        queueDragging = true
        dragMoved = false
        dragEntryId = row.item.entryId
        dragSection = row.section
        dragPosition = position
        list.performHapticFeedback(
            android.view.HapticFeedbackConstants.LONG_PRESS
        )
        paintQueueDragged(list, adapter)
        return true
    }

    private fun paintQueueDragged(
        list: ListView, adapter: QueueAdapter
    ) {
        for (i in 0 until list.childCount) {
            val child = list.getChildAt(i)
            val pos = list.firstVisiblePosition + i
            val row = queueRowAt(adapter, pos)
            val isDragged = queueDragging && row != null &&
                pos == dragPosition
            child.elevation = if (isDragged) dp(8).toFloat() else 0f
            child.alpha = if (isDragged) 0.94f else 1f
            if (!isDragged) child.translationY = 0f
            child.setBackgroundColor(
                if (isDragged) 0xFF263238.toInt()
                else Color.TRANSPARENT
            )
        }
    }

    private fun moveQueueDrag(
        list: ListView, adapter: QueueAdapter, listY: Float
    ) {
        if (!queueDragging) return
        lastDragY = listY
        val target = list.pointToPosition(list.width / 2, listY.toInt())
        if (target >= 0 && target != dragPosition) {
            val order = adapter.rows.map {
                (it as? QueueRow.SongRow)?.index ?: -1
            }
            val sections = adapter.rows.map {
                (it as? QueueRow.SongRow)?.section ?: -1
            }
            val (newOrder, newPos) = nativeQueueSectionSwap(
                order, sections, dragPosition, target
            )
            if (newPos != dragPosition) {
                val byIndex = adapter.rows
                    .filterIsInstance<QueueRow.SongRow>()
                    .associateBy { it.index }
                adapter.rows = adapter.rows.mapIndexed { pos, row ->
                    if (row is QueueRow.SongRow) {
                        byIndex[newOrder[pos]] ?: row
                    } else row
                }
                dragPosition = newPos
                dragMoved = true
                adapter.refreshOnly()
            }
        }
        list.post {
            if (!queueDragging) return@post
            paintQueueDragged(list, adapter)
            val idx = dragPosition - list.firstVisiblePosition
            if (idx in 0 until list.childCount) {
                val child = list.getChildAt(idx)
                val centre = child.top + child.height / 2f
                child.translationY = (lastDragY - centre).coerceIn(
                    -child.height / 2f, child.height / 2f
                )
            }
        }
        startQueueAutoScroll(list, adapter)
    }

    private fun startQueueAutoScroll(
        list: ListView, adapter: QueueAdapter
    ) {
        if (queueAutoScrollActive || !queueDragging) return
        val edge = dp(72)
        if (lastDragY >= edge && lastDragY <= list.height - edge) {
            return
        }
        queueAutoScrollActive = true
        fun step() {
            if (!queueDragging) {
                queueAutoScrollActive = false
                return
            }
            val speed = when {
                lastDragY < edge -> -dp(16)
                lastDragY > list.height - edge -> dp(16)
                else -> 0
            }
            if (speed == 0) {
                queueAutoScrollActive = false
                return
            }
            list.scrollListBy(speed)
            moveQueueDrag(list, adapter, lastDragY)
            list.postDelayed({ step() }, 50)
        }
        list.postDelayed({ step() }, 50)
    }

    private fun endQueueDrag(
        list: ListView, adapter: QueueAdapter, commit: Boolean
    ) {
        if (!queueDragging) return
        queueDragging = false
        queueAutoScrollActive = false
        for (i in 0 until list.childCount) {
            list.getChildAt(i).apply {
                translationY = 0f; elevation = 0f; alpha = 1f
                setBackgroundColor(Color.TRANSPARENT)
            }
        }
        var committed = false
        if (commit && dragMoved) {
            // Display order is now/next/earlier; the physical
            // queue order is earlier/now/next. Committing the
            // display order would rotate the queue.
            val order = nativeQueueCommitOrder(
                adapter.rows.map {
                    (it as? QueueRow.SongRow)?.index ?: -1
                },
                adapter.rows.map {
                    (it as? QueueRow.SongRow)?.section ?: -1
                }
            )
            val before = controller.state.value
            val queueSize = before.queue.size
            if (order.size == queueSize &&
                order.toSet() == (0 until queueSize).toSet()
            ) {
                pendingQueueKeys = order.map { original ->
                    before.queue[original].let {
                        it.entryId to it.songId
                    }
                }
                pendingQueueSinceMs = System.currentTimeMillis()
                controller.reorderQueue(order)
                // Keep the dragged rows on screen, remapped to
                // their new physical indices, until controller
                // state catches up (see pendingQueueKeys).
                val newPosition = order.withIndex()
                    .associate { it.value to it.index }
                adapter.rows = adapter.rows.map { row ->
                    if (row is QueueRow.SongRow) {
                        row.copy(
                            index = newPosition[row.index] ?: row.index
                        )
                    } else row
                }
                committed = true
            }
        }
        dragMoved = false
        dragEntryId = 0L
        dragSection = -1
        dragPosition = -1
        if (committed) {
            adapter.refreshOnly()
        } else {
            lastQueueSignature = null
            // Cancelled/no-op drag: rebuild original order.
            adapter.notifyDataSetChanged()
        }
    }

    private fun queueActionButton(
        text: String,
        onClick: () -> Unit
    ): TextView = label(13f, ACCENT, bold = true).apply {
        this.text = text
        gravity = Gravity.CENTER
        maxLines = 1
        isClickable = true
        isFocusable = false
        background = pill()
        setPadding(dp(6), dp(9), dp(6), dp(9))
        layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply { marginStart = dp(3); marginEnd = dp(3) }
        setOnClickListener { onClick() }
    }

    private fun showSaveQueueDialog() {
        val state = controller.state.value
        val input = EditText(context).apply {
            setText(
                state.queueSource?.substringAfter("\u2022 ")?.trim()
                    ?.takeIf { it.isNotBlank() } ?: "My queue"
            )
            setSelection(text.length)
            hint = "Playlist name"
        }
        AlertDialog.Builder(context)
            .setTitle("Save queue as playlist")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val name = input.text.toString().trim()
                if (name.isNotEmpty()) {
                    actions.onSaveQueueAsPlaylist(name)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private var queueUndoToken = 0

    private fun removeQueueRow(row: QueueRow.SongRow) {
        // Delete any queue entry, including the playing song
        // (2.0.25). Only the queue entry goes, never the file.
        val liveIndex = liveQueueIndex(row)
        if (liveIndex < 0) return
        if (!controller.removeQueueEntry(row.item.entryId, liveIndex)) {
            return
        }
        // Undo bar inside the queue overlay, not a dialog over
        // it: no extra window to intercept the next tap/drag.
        queueUndoBar?.let { bar ->
            val token = ++queueUndoToken
            bar.findViewWithTag<TextView>("queue-undo-text").text =
                "Deleted \u201c${row.item.title}\u201d from queue"
            bar.visibility = View.VISIBLE
            bar.postDelayed({
                if (token == queueUndoToken) {
                    bar.visibility = View.GONE
                }
            }, 6000)
        }
    }

    private fun queueRowMenu(anchor: View, row: QueueRow.SongRow) {
        // Resolve everything live at menu-open and again inside
        // each action: the row's captured index goes stale the
        // moment the queue changes under it.
        val state = controller.state.value
        val index = liveQueueIndex(row)
        if (index < 0) return
        val section = when {
            index == state.queueIndex -> 0
            index > state.queueIndex -> 1
            else -> 2
        }
        fun move(to: Int) {
            val live = liveQueueIndex(row)
            if (live >= 0) controller.moveInQueue(live, to)
        }
        val menu = PopupMenu(context, anchor)
        if (section == 1) {
            menu.menu.add("Move up").apply {
                isEnabled = index > state.queueIndex + 1
                setOnMenuItemClickListener {
                    move(liveQueueIndex(row) - 1); true
                }
            }
            menu.menu.add("Move down").apply {
                isEnabled = index < state.queue.size - 1
                setOnMenuItemClickListener {
                    move(liveQueueIndex(row) + 1); true
                }
            }
            menu.menu.add("Play next").apply {
                isEnabled = index > state.queueIndex + 1
                setOnMenuItemClickListener {
                    move(controller.state.value.queueIndex + 1); true
                }
            }
        } else if (section == 2) {
            menu.menu.add("Move up").apply {
                isEnabled = index > 0
                setOnMenuItemClickListener {
                    move(liveQueueIndex(row) - 1); true
                }
            }
            menu.menu.add("Move down").apply {
                isEnabled = index < state.queueIndex - 1
                setOnMenuItemClickListener {
                    move(liveQueueIndex(row) + 1); true
                }
            }
            menu.menu.add("Play next").setOnMenuItemClickListener {
                move(controller.state.value.queueIndex + 1); true
            }
        }
        // Add to playlist / Edit tags live here in the queue
        // (2.0.16), not on the player screen, for this row's song.
        menu.menu.add("Add to playlist").setOnMenuItemClickListener {
            actions.onAddToPlaylist(row.item.songId); true
        }
        menu.menu.add("Edit tags").setOnMenuItemClickListener {
            actions.onEditTags(row.item.songId); true
        }
        menu.menu.add("Delete from queue")
            .setOnMenuItemClickListener {
                removeQueueRow(row); true
            }
        menu.show()
    }

    private inner class QueueAdapter : BaseAdapter() {
        var rows: List<QueueRow> = queueRows(controller.state.value)
        var onRowsChanged: (() -> Unit)? = null
        // Bounded artwork cache (was unbounded by queue size):
        // 64 tiny 96px bitmaps max, eldest evicted.
        private val artCache =
            object : LinkedHashMap<Long, Bitmap?>(64, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: MutableMap.MutableEntry<Long, Bitmap?>?
                ): Boolean = size > 64
            }
        private val artLoading = mutableSetOf<Long>()

        override fun getCount(): Int = rows.size
        override fun getItem(position: Int): QueueRow = rows[position]
        override fun hasStableIds(): Boolean = true
        override fun getItemId(position: Int): Long =
            when (val row = rows[position]) {
                is QueueRow.SongRow ->
                    if (row.item.entryId != 0L) row.item.entryId
                    else -(row.item.songId * 100000L + row.index + 1)
                is QueueRow.Header -> -1000L - row.title.hashCode()
                is QueueRow.Note -> -2000L
            }
        override fun getViewTypeCount(): Int = 3
        override fun getItemViewType(position: Int): Int =
            when (rows[position]) {
                is QueueRow.Header -> 0
                is QueueRow.Note -> 1
                is QueueRow.SongRow -> 2
            }
        override fun isEnabled(position: Int): Boolean =
            rows[position] is QueueRow.SongRow
        override fun areAllItemsEnabled(): Boolean = false

        override fun notifyDataSetChanged() {
            rows = queueRows(controller.state.value)
            onRowsChanged?.invoke()
            super.notifyDataSetChanged()
        }

        /** Redraw current rows as-is (live drag swaps). */
        fun refreshOnly() {
            super.notifyDataSetChanged()
        }

        private inner class SongHolder(
            val root: LinearLayout,
            val art: RoundedImageView,
            val nowLabel: TextView,
            val title: TextView,
            val artist: TextView,
            val stateIcon: IconView,
            val dragHandle: IconView,
            val menuButton: IconView
        )

        override fun getView(
            position: Int, convertView: View?, parent: ViewGroup?
        ): View {
            return when (val row = rows[position]) {
                is QueueRow.Header -> {
                    val view = (convertView as? LinearLayout)
                        ?: LinearLayout(context).apply {
                            orientation = LinearLayout.HORIZONTAL
                            setPadding(dp(12), dp(12), dp(12), dp(6))
                            addView(label(15f, Color.WHITE, true))
                            addView(label(13f, MUTED))
                        }
                    (view.getChildAt(0) as TextView).text = row.title
                    (view.getChildAt(1) as TextView).text =
                        "  ${row.count} " +
                            if (row.count == 1) "song" else "songs"
                    view
                }
                is QueueRow.Note -> {
                    val view = (convertView as? TextView)
                        ?: label(14f, MUTED).apply {
                            setPadding(dp(16), dp(8), dp(16), dp(8))
                        }
                    view.text = row.text
                    view
                }
                is QueueRow.SongRow -> queueSongRow(row, convertView)
            }
        }

        private fun newSongHolder(): SongHolder {
            val root = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                // Row itself consumes nothing: QueueListView owns
                // tap/scroll/drag. Only the overflow button is
                // clickable (and not focusable, so it cannot
                // suppress list gestures or steal focus).
                isClickable = false
                isFocusable = false
                isLongClickable = false
                setPadding(dp(10), dp(8), dp(4), dp(8))
            }
            val art = RoundedImageView(context, dp(8).toFloat()).apply {
                setBackgroundColor(0x33FFFFFF)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }
            root.addView(art, LinearLayout.LayoutParams(dp(52), dp(52)))
            val texts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, dp(4), 0)
            }
            val nowLabel = label(11f, ACCENT, bold = true).apply {
                text = "NOW PLAYING"
                letterSpacing = 0.1f
            }
            val title = label(16f, Color.WHITE).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            val artist = label(14f, MUTED).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }
            texts.addView(nowLabel)
            texts.addView(title)
            texts.addView(artist)
            root.addView(texts, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))
            val stateIcon = IconView(context, IconKind.EQUALIZER)
            root.addView(stateIcon, LinearLayout.LayoutParams(dp(28), dp(28)))
            val dragHandle = IconView(context, IconKind.DRAG_HANDLE)
            root.addView(dragHandle, LinearLayout.LayoutParams(dp(36), dp(48)))
            val menuButton = iconButton(
                IconKind.MORE_VERT, 48, "Queue options"
            ) { }
            menuButton.isFocusable = false
            root.addView(menuButton)
            val holder = SongHolder(
                root, art, nowLabel, title, artist,
                stateIcon, dragHandle, menuButton
            )
            root.tag = holder
            return holder
        }

        private fun queueSongRow(
            row: QueueRow.SongRow, convertView: View?
        ): View {
            val holder = (convertView?.tag as? SongHolder)
                ?: newSongHolder()
            val item = row.item
            val now = row.section == 0
            val muted = row.section == 2
            val root = holder.root
            root.contentDescription =
                "${item.title}, ${item.artist}" +
                    if (now) ", now playing" else ""
            root.background = if (now) {
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(16).toFloat()
                    setColor(0x334A6FA5)
                }
            } else null
            root.alpha = 1f
            root.elevation = 0f
            root.translationY = 0f
            // Artwork keyed by song (duplicates share one decode),
            // painted directly into this row when it lands; a
            // recycled row is identity-checked by tag first.
            val key = item.songId
            holder.art.tag = key
            if (artCache.containsKey(key)) {
                holder.art.setImageBitmap(artCache[key])
            } else {
                holder.art.setImageBitmap(null)
                if (key !in artLoading) {
                    artLoading += key
                    scope?.launch {
                        val bmp = SongArtworkLoader.load(
                            context, item.artwork, 96
                        )
                        artCache[key] = bmp
                        artLoading -= key
                        if (holder.art.tag == key) {
                            holder.art.setImageBitmap(bmp)
                        }
                    }
                }
            }
            holder.nowLabel.visibility =
                if (now) View.VISIBLE else View.GONE
            holder.title.text = item.title
            holder.title.setTextColor(
                if (muted) MUTED else Color.WHITE
            )
            holder.title.setTypeface(
                holder.title.typeface,
                if (now) Typeface.BOLD else Typeface.NORMAL
            )
            holder.artist.text = item.artist
            holder.stateIcon.visibility =
                if (now) View.VISIBLE else View.GONE
            holder.stateIcon.kind =
                if (controller.state.value.isPlaying)
                    IconKind.EQUALIZER else IconKind.PAUSE
            holder.dragHandle.visibility =
                if (now) View.GONE else View.VISIBLE
            // Menu on every row including Now playing (2.0.25),
            // so the playing song can be deleted from the queue.
            holder.menuButton.visibility = View.VISIBLE
            holder.menuButton.contentDescription =
                "Queue options for ${item.title}"
            holder.menuButton.setOnClickListener { anchor ->
                if (!queueDragging) queueRowMenu(anchor, row)
            }
            return root
        }
    }

    private fun share() {
        val song = currentSong
        if (song == null) {
            toast("Play a song from your library to share it")
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = song.mimeType ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, song.uri)
            putExtra(Intent.EXTRA_TITLE, "${song.title} — ${song.artist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share song"))
        }.onFailure { toast("No app available to share with") }
    }

    private fun equalizer() {
        val sessionId = PlayerService.instance?.player?.audioSessionId ?: 0
        val intent = Intent(
            AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL
        ).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            putExtra(
                AudioEffect.EXTRA_CONTENT_TYPE,
                AudioEffect.CONTENT_TYPE_MUSIC
            )
        }
        runCatching { context.startActivity(intent) }
            .onFailure { toast("No equalizer app found on this phone") }
    }

    /** Single-song lookup by MediaStore id; null if it is gone. */
    private fun lookupSong(id: Long): Song? {
        val uri = Uri.withAppendedPath(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString()
        )
        val projection = arrayOf(
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.TRACK
        )
        return runCatching {
            context.contentResolver.query(uri, projection, null, null, null)
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    fun str(col: String): String? {
                        val i = cursor.getColumnIndex(col)
                        return if (i >= 0 && !cursor.isNull(i)) {
                            cursor.getString(i)
                        } else null
                    }
                    fun lng(col: String): Long {
                        val i = cursor.getColumnIndex(col)
                        return if (i >= 0 && !cursor.isNull(i)) {
                            cursor.getLong(i)
                        } else 0L
                    }
                    val discTrack = discAndTrack(
                        lng(MediaStore.Audio.Media.TRACK).toInt()
                    )
                    Song(
                        id = id,
                        title = str(MediaStore.Audio.Media.TITLE)
                            ?: "Unknown title",
                        artist = str(MediaStore.Audio.Media.ARTIST)
                            ?: "Unknown artist",
                        album = str(MediaStore.Audio.Media.ALBUM)
                            ?: "Unknown album",
                        albumId = lng(MediaStore.Audio.Media.ALBUM_ID),
                        durationMs = lng(MediaStore.Audio.Media.DURATION),
                        uri = uri,
                        folder = "",
                        path = str(MediaStore.Audio.Media.DATA),
                        dateAddedSec = 0,
                        sizeBytes = lng(MediaStore.Audio.Media.SIZE),
                        track = discTrack.track,
                        year = 0,
                        genre = null,
                        mimeType = str(MediaStore.Audio.Media.MIME_TYPE),
                        dateModifiedSec =
                            lng(MediaStore.Audio.Media.DATE_MODIFIED),
                        disc = discTrack.disc,
                        folderPath = folderKey(
                            null, str(MediaStore.Audio.Media.DATA)
                        )
                    )
                }
        }.getOrNull()
    }

    companion object {
        private val MUTED = 0xFFC9C9C9.toInt()
        private val ACCENT = 0xFF8AB4F8.toInt()
    }
}

enum class IconKind {
    PLAY, PAUSE, NEXT, PREVIOUS, SHUFFLE, REPEAT, HEART,
    LYRICS, SHARE, EQUALIZER, QUEUE, CHEVRON_DOWN,
    VOLUME, SLEEP, SPEED, AB_REPEAT, PLAYLIST_ADD, EDIT,
    DRAG_HANDLE, MORE_VERT
}

/** ImageView clipped to rounded corners in onDraw (no outline layer). */
class RoundedImageView(context: Context, radius: Float) :

    ImageView(context) {
    var radius: Float = radius
        set(value) { field = value; clipW = -1; invalidate() }
    private val clip = Path()
    private val bounds = RectF()
    private var clipW = -1
    private var clipH = -1

    override fun onDraw(canvas: Canvas) {
        if (width != clipW || height != clipH) {
            clipW = width; clipH = height
            bounds.set(0f, 0f, width.toFloat(), height.toFloat())
            clip.reset()
            clip.addRoundRect(
                bounds, radius, radius, Path.Direction.CW
            )
        }
        canvas.save()
        canvas.clipPath(clip)
        super.onDraw(canvas)
        canvas.restore()
    }
}

/**
 * Transport/action icons: the exact Material filled vectors the
 * Compose player uses on the newer phone (Shuffle, SkipPrevious,
 * PlayArrow/Pause, SkipNext, Repeat/RepeatOne, Lyrics, Timer,
 * Speed, Equalizer, Share, QueueMusic, KeyboardArrowDown,
 * Favorite/FavoriteBorder), drawn natively from their PathNodes
 * so the Poco player matches without a Compose tree.
 * White on dark, dynamic accent when active, black on the
 * accent play circle.
 */
class IconView(context: Context, kind: IconKind) : View(context) {
    var kind: IconKind = kind
        set(value) { field = value; invalidate() }
    var active: Boolean = false
        set(value) { field = value; invalidate() }
    var badgeOne: Boolean = false
        set(value) { field = value; invalidate() }
    var filledHeart: Boolean = false
        set(value) { field = value; invalidate() }
    /** Black icon on the accent play circle. */
    var filledCircle: Boolean = false
    /** Glyph size as a fraction of this view (Compose sizes). */
    var glyphFraction: Float = 0.72f
    var accentColor: Int = ACCENT
        set(value) { field = value; invalidate() }

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private fun vector(): ImageVector = when (kind) {
        IconKind.PLAY -> Icons.Filled.PlayArrow
        IconKind.PAUSE -> Icons.Filled.Pause
        IconKind.NEXT -> Icons.Filled.SkipNext
        IconKind.PREVIOUS -> Icons.Filled.SkipPrevious
        IconKind.SHUFFLE -> Icons.Filled.Shuffle
        IconKind.REPEAT ->
            if (badgeOne) Icons.Filled.RepeatOne
            else Icons.Filled.Repeat
        IconKind.HEART ->
            if (filledHeart) Icons.Filled.Favorite
            else Icons.Filled.FavoriteBorder
        IconKind.LYRICS -> Icons.Filled.Lyrics
        IconKind.SHARE -> Icons.Filled.Share
        IconKind.EQUALIZER -> Icons.Filled.Equalizer
        IconKind.QUEUE -> Icons.AutoMirrored.Filled.QueueMusic
        IconKind.CHEVRON_DOWN -> Icons.Filled.KeyboardArrowDown
        IconKind.VOLUME -> Icons.AutoMirrored.Filled.VolumeUp
        IconKind.SLEEP -> Icons.Filled.Timer
        IconKind.SPEED -> Icons.Filled.Speed
        IconKind.AB_REPEAT -> Icons.Filled.Repeat
        IconKind.PLAYLIST_ADD ->
            Icons.AutoMirrored.Filled.PlaylistAdd
        IconKind.EDIT -> Icons.Filled.Edit
        IconKind.DRAG_HANDLE -> Icons.Filled.DragHandle
        IconKind.MORE_VERT -> Icons.Filled.MoreVert
    }

    override fun onDraw(canvas: Canvas) {
        val image = vector()
        val glyph = minOf(width, height) * glyphFraction
        if (glyph <= 0f) return
        paint.color = when {
            filledCircle -> Color.BLACK
            active -> accentColor
            else -> Color.WHITE
        }
        canvas.save()
        canvas.translate(
            (width - glyph) / 2f, (height - glyph) / 2f
        )
        canvas.scale(
            glyph / image.viewportWidth,
            glyph / image.viewportHeight
        )
        for (path in pathsFor(image)) canvas.drawPath(path, paint)
        canvas.restore()
        // Active dot under shuffle/repeat, as before.
        if (active && (kind == IconKind.SHUFFLE ||
                kind == IconKind.REPEAT)
        ) {
            paint.color = accentColor
            val s = minOf(width, height).toFloat()
            canvas.drawCircle(
                width / 2f, height - s * 0.07f, s * 0.045f, paint
            )
        }
    }

    private fun pathsFor(image: ImageVector): List<Path> =
        pathCache.getOrPut(image.name) {
            val out = mutableListOf<Path>()
            fun walk(node: VectorNode) {
                when (node) {
                    is VectorGroup -> node.forEach { walk(it) }
                    is VectorPath -> {
                        val path = node.pathData.toPath(
                            androidx.compose.ui.graphics.Path()
                        ).asAndroidPath()
                        path.fillType =
                            if (node.pathFillType ==
                                PathFillType.EvenOdd
                            ) Path.FillType.EVEN_ODD
                            else Path.FillType.WINDING
                        out += path
                    }
                }
            }
            walk(image.root)
            out
        }

    companion object {
        private val ACCENT = 0xFF8AB4F8.toInt()
        // Material paths are converted once per icon kind, not
        // on every frame: cache the built android Paths.
        private val pathCache = mutableMapOf<String, List<Path>>()
    }
}
