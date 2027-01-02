package com.localwave.player

import android.Manifest
import android.app.RecoverableSecurityException
import android.content.Intent
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.saveable.rememberSaveable
import com.localwave.player.data.AlbumSortOrder
import com.localwave.player.data.ArtistSortOrder
import com.localwave.player.data.FolderSortOrder
import com.localwave.player.data.PlaylistSortOrder
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.app.Activity
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.localwave.player.data.Album
import com.localwave.player.data.Artist
import com.localwave.player.data.Folder
import com.localwave.player.data.Song
import com.localwave.player.playback.PlayerService
import com.localwave.player.ui.AlbumArt
import com.localwave.player.ui.PlaylistDetailScreen
import com.localwave.player.ui.DynamicArt
import com.localwave.player.ui.LocalDynamicArt
import com.localwave.player.ui.dynamicBackgroundBrush
import com.localwave.player.ui.dynamicContainerColor
import com.localwave.player.data.SongArtworkLoader
import com.localwave.player.ui.prefetchArtColor
import com.localwave.player.ui.rememberArtColor
import com.localwave.player.ui.rememberAnimatedGradientStops
import com.localwave.player.ui.AlbumsScreen
import com.localwave.player.ui.ArtistsScreen
import com.localwave.player.ui.FoldersScreen
import com.localwave.player.ui.HomeScreen
import com.localwave.player.ui.LocalWaveTheme
import com.localwave.player.ui.ArtColour
import com.localwave.player.ui.accentSeedArgb
import com.localwave.player.data.AccentTheme
import com.localwave.player.data.ThemeMode
import com.localwave.player.util.dynamicAccentArgb
import com.localwave.player.util.vividArtStop
import com.localwave.player.util.isAlreadyInQueue
import com.localwave.player.util.cleanTagField
import com.localwave.player.widget.LocalWaveWidgets
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import com.localwave.player.ui.MiniPlayer
import com.localwave.player.ui.MusicViewModel
import com.localwave.player.ui.NameDialog
import com.localwave.player.ui.NowPlayingScreen
import com.localwave.player.ui.PlaylistUi
import com.localwave.player.ui.PlaylistsScreen
import com.localwave.player.ui.QueueScreen
import com.localwave.player.ui.SearchScreen
import com.localwave.player.ui.SelectionActionBar
import com.localwave.player.ui.SongSelection
import com.localwave.player.ui.SettingsScreen
import com.localwave.player.ui.SongListDetailScreen
import com.localwave.player.ui.DuplicatesScreen
import com.localwave.player.ui.SongsScreen
import com.localwave.player.util.M3uEntry
import com.localwave.player.util.buildM3u
import com.localwave.player.util.bulkPlaylistAddMessage
import com.localwave.player.util.selectAllKeys
import com.localwave.player.util.selectedIndicesInOrder
import com.localwave.player.util.selectionKey
import com.localwave.player.util.toggleSelection
import com.localwave.player.util.formatDuration
import com.localwave.player.util.formatSize
import com.localwave.player.util.miniPlayerAlpha
import com.localwave.player.util.topBarAlpha
import com.localwave.player.util.playerAlpha
import com.localwave.player.util.playerCornerDp
import com.localwave.player.util.playerScale
import com.localwave.player.util.playerTranslationFraction
import com.localwave.player.util.tabPagerScrollEnabled
import com.localwave.player.util.usePlainPlayerTransition
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : ComponentActivity() {

    companion object {
        const val EXTRA_CLEAR_SAVED_STATE = "clear_saved_state"
    }

    private var pendingExternalUri: Uri? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        // After a crash, show the plain native crash-log screen
        // first (2.0.27): it opens even if this screen crashes on
        // every launch, so the log can always be sent.
        val clearSavedState =
            intent?.getBooleanExtra(EXTRA_CLEAR_SAVED_STATE, false) == true
        if (!clearSavedState && CrashLog.hasPendingCrash(this)) {
            super.onCreate(null)
            startActivity(Intent(this, CrashReportActivity::class.java))
            finish()
            return
        }
        // "Delete log and open Music" also drops any saved UI state
        // restored from an older version, a suspected crash cause.
        super.onCreate(if (clearSavedState) null else savedInstanceState)
        CrashLog.breadcrumb(this, "main activity created")
        recoverInterruptedTagEdit()
        // MIUI/Android 11 (Poco M2 Pro): edge-to-edge transparent
        // bars were part of the black-player redraw failure.
        if (Build.VERSION.SDK_INT > 31) enableEdgeToEdge()
        if (intent?.action == Intent.ACTION_VIEW && intent.data?.scheme == "content") {
            pendingExternalUri = intent.data
        }
        CrashLog.breadcrumb(this, "before setContent")
        setContent {
            LaunchedEffect(Unit) {
                CrashLog.breadcrumb(
                    this@MainActivity, "first screen composed"
                )
            }
            val vm: MusicViewModel = viewModel()
            val themeMode by vm.themeMode.collectAsState()
            val accentTheme by vm.accentTheme.collectAsState()
            val playerState by vm.player.state.collectAsState()
            // Cover colour is extracted ABOVE the theme (1.8.0)
            // so Dynamic accent can be derived from the current
            // song's cover, same hue lighter/brighter.
            val artColour = rememberArtColor(
                playerState.artwork, Color(0xFF5B3DF0)
            )
            val dark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val dynamicArt = if (artColour.hasArt == true)
                artColour.animated.toArgb() else null
            // Widget colours are written ONLY by PlayerService,
            // keyed by song/theme (1.9.1). The activity used to
            // write its animated intermediate colour on every
            // frame; when it paused mid-transition it overwrote
            // the service's new colour and the widget reverted.
            // Here we only ask the service to re-derive on a
            // theme setting change.
            LaunchedEffect(accentTheme, themeMode) {
                com.localwave.player.playback.PlayerService.instance
                    ?.refreshWidgetTheme()
            }
            LocalWaveTheme(themeMode, accentTheme, dynamicArt) {
                LocalWaveApp(vm, pendingExternalUri, artColour) {
                    pendingExternalUri = null
                }
            }
        }
    }

    /**
     * If a tag save was interrupted by the app being killed
     * (2.0.32), restore the original song in the background and
     * tell the user plainly. Nothing is deleted silently.
     */
    private fun recoverInterruptedTagEdit() {
        Thread {
            val messages = runCatching {
                com.localwave.player.data.TagEditor.recoverPending(this)
            }.getOrDefault(emptyList())
            if (messages.isNotEmpty()) {
                runOnUiThread {
                    messages.forEach {
                        Toast.makeText(this, it, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }.start()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_VIEW && intent.data?.scheme == "content") {
            pendingExternalUri = intent.data
            // Recreate content so the new file is picked up.
            recreate()
        }
    }
}

private enum class Tab(val label: String) {
    HOME("Home"), SONGS("Songs"), ALBUMS("Albums"), ARTISTS("Artists"),
    FOLDERS("Folders"), PLAYLISTS("Playlists")
}

/**
 * Bottom-nav label size for six tabs (1.6.2). All labels stay
 * visible on one line; the longest ("Playlists", 9 chars) must fit
 * one sixth of the width: ~60dp on a 360dp phone, ~53dp at 320dp.
 * 11sp only when there is room, 10sp on ordinary phones, 9sp on
 * narrow screens, instead of dropping to icon-only.
 */
internal fun navLabelFontSp(widthDp: Float): Float = when {
    widthDp >= 420f -> 11f
    widthDp >= 340f -> 10f
    else -> 9f
}

/**
 * Stable id for a file opened from outside the library. MediaStore
 * ids are positive and -1 is the "no album" sentinel, so external
 * songs live in negative space well away from both: 64-bit FNV-1a
 * over the URI string, masked to 62 bits, offset by 2, negated.
 * The result is always <= -2, never 0 or -1, and the same URI
 * always maps to the same id (the old 32-bit hashCode collided
 * far too easily and could produce -1 itself).
 */
internal fun externalSongId(uriString: String): Long {
    var hash = 0xcbf29ce484222325uL.toLong() // FNV offset basis
    for (byte in uriString.toByteArray(Charsets.UTF_8)) {
        hash = hash xor (byte.toLong() and 0xFFL)
        hash *= 0x100000001b3L // FNV prime
    }
    return -((hash and ((1L shl 62) - 1L)) + 2L)
}

/**
 * Read at most [maxBytes] from [input], stopping as soon as the
 * limit is exceeded instead of loading the whole stream first
 * (a picked "cover" or "backup" could be gigabytes). Throws
 * [IllegalArgumentException] with [tooLargeMessage] when over.
 */
private fun readBoundedBytes(
    input: java.io.InputStream,
    maxBytes: Int,
    tooLargeMessage: String
): ByteArray {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        require(total <= maxBytes) { tooLargeMessage }
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

/** PNG or JPEG magic bytes; anything else is rejected as a cover. */
private fun isPngOrJpeg(bytes: ByteArray): Boolean {
    val png = bytes.size >= 8 &&
        bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
        bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte() &&
        bytes[4] == 0x0D.toByte() && bytes[5] == 0x0A.toByte() &&
        bytes[6] == 0x1A.toByte() && bytes[7] == 0x0A.toByte()
    val jpeg = bytes.size >= 3 &&
        bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() &&
        bytes[2] == 0xFF.toByte()
    return png || jpeg
}

/**
 * Read a picked cover image: bounded to 2 MB while streaming and
 * checked to really be PNG/JPEG before it is used. Throws with a
 * plain message the caller can show as-is.
 */
private fun readCoverImage(
    context: android.content.Context,
    uri: Uri
): ByteArray {
    val bytes = context.contentResolver.openInputStream(uri)?.use {
        readBoundedBytes(it, 2_000_000, "Cover image is too large (max 2 MB)")
    } ?: error("Could not read that cover image")
    require(isPngOrJpeg(bytes)) {
        "That image is not a PNG or JPEG. Please choose another cover."
    }
    return bytes
}

private sealed interface Detail {
    // Keys, not snapshots: detail lists are re-derived from the live
    // library, so a deleted song disappears at once. A captured
    // Album/Artist/Folder object kept showing it until manual refresh.
    data class AlbumDetail(val albumId: Long, val albumName: String) : Detail
    data class ArtistDetail(val artistName: String) : Detail
    // Keyed by folder path identity, not label: same-name
    // folders must open separately (2.0.31).
    data class FolderDetail(val folderKey: String) : Detail
    data class PlaylistDetail(val playlistId: Long) : Detail
    data object Folders : Detail
    data object Favorites : Detail
    data object MostPlayed : Detail
    data object RecentlyPlayed : Detail
    data object RecentlyAdded : Detail
    data object Duplicates : Detail
    data object Search : Detail
    data object Settings : Detail
}

/**
 * App root: owns the single shared cover-art colour for every screen.
 * Extraction happens once here (keyed by cover, retained across song
 * changes by [rememberArtColor]); screens only read [LocalDynamicArt],
 * so navigation never re-extracts, resets, or flashes the background.
 * When the current song has no cover art the tint strength fades to
 * zero and every screen shows the plain theme background.
 */
@Composable
private fun LocalWaveApp(
    vm: MusicViewModel,
    externalUri: Uri?,
    artColour: ArtColour,
    onExternalConsumed: () -> Unit
) {
    val playerState by vm.player.state.collectAsState()
    // Per-song artwork colour arrives from above the theme
    // (1.8.0) so Dynamic accent and background share it.
    val artColor = artColour.animated
    val artKnown = artColour.hasArt
    var lastHasArt by remember { mutableStateOf(false) }
    LaunchedEffect(artKnown) { if (artKnown != null) lastHasArt = artKnown }
    val hasArt = artKnown ?: lastHasArt
    // Keep the last art colour while the tint fades out for a no-art
    // song, instead of shifting hue toward the theme colour mid-fade.
    var lastArtColor by remember { mutableStateOf(artColor) }
    LaunchedEffect(artColor, hasArt) { if (hasArt) lastArtColor = artColor }
    val strength by animateFloatAsState(
        targetValue = if (hasArt) 1f else 0f,
        animationSpec = tween(
            durationMillis = com.localwave.player.util.BACKGROUND_TRANSITION_MS
        ),
        label = "dynamicArtStrength"
    )
    // Prefetch adjacent queue covers (player + list buckets) and
    // their background colours, so a swipe lands with art and colour
    // already ready instead of placeholder-then-pop / colour jump.
    val prefetchContext = LocalContext.current
    LaunchedEffect(
        playerState.currentSongId, playerState.queueIndex,
        playerState.nextQueueIndex, playerState.previousQueueIndex,
        playerState.queue.size
    ) {
        val queue = playerState.queue
        // The player's own next/previous indices (shuffle/repeat
        // aware), so the pager neighbours are the songs a swipe
        // will actually land on.
        val adjacentIndices = listOf(
            playerState.nextQueueIndex, playerState.previousQueueIndex
        ).filter { it in queue.indices }.distinct()
        // 1.9.9: no neighbour prefetch on Android 11 and older
        // (memory/texture pressure on the Poco), 512px elsewhere.
        if (Build.VERSION.SDK_INT > 31 && queue.size > 1 &&
            adjacentIndices.isNotEmpty()
        ) {
            for (adjacent in adjacentIndices.map { queue[it] }) {
                SongArtworkLoader.loadAsync(prefetchContext, adjacent.artwork, 512) {}
                SongArtworkLoader.loadAsync(prefetchContext, adjacent.artwork, 256) {}
                prefetchArtColor(prefetchContext, adjacent.artwork)
            }
        }
    }
    // Gradient stops from the TARGET colour, blended stop-to-stop
    // (1.5.9): deriving vivid stops from a blended intermediate
    // colour swung the hue through unrelated colours (flicker).
    // Strength is folded into the target stops; the stop blend
    // itself is the fade for no-art songs.
    val baseBackground = MaterialTheme.colorScheme.background
    val targetStops = com.localwave.player.util.dynamicGradientStops(
        base = baseBackground.toArgb(),
        art = artColour.target.toArgb(),
        darkBackground = baseBackground.luminance() < 0.5f,
        strength = if (hasArt) 1f else 0f
    )
    val animatedStops = rememberAnimatedGradientStops(targetStops)
    CompositionLocalProvider(
        LocalDynamicArt provides DynamicArt(
            color = if (hasArt) artColor else lastArtColor,
            strength = strength,
            stops = animatedStops
        )
    ) {
        LocalWaveAppContent(vm, externalUri, onExternalConsumed)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun LocalWaveAppContent(
    vm: MusicViewModel,
    externalUri: Uri?,
    onExternalConsumed: () -> Unit
) {
    val context = LocalContext.current
    val songs by vm.songs.collectAsState()
    val loading by vm.loading.collectAsState()
    val loadedOnce by vm.loadedOnce.collectAsState()
    val libraryError by vm.libraryError.collectAsState()
    val favorites by vm.favoriteSongs.collectAsState()
    val favoriteIds by vm.favoriteIds.collectAsState()
    val recentlyPlayed by vm.recentlyPlayed.collectAsState()
    val mostPlayed by vm.mostPlayed.collectAsState()
    val playlists by vm.playlists.collectAsState()
    val playlistEntryOrder by vm.playlistEntryOrder.collectAsState()
    val sortOrder by vm.sortOrder.collectAsState()
    val themeMode by vm.themeMode.collectAsState()
    val accentTheme by vm.accentTheme.collectAsState()
    val artShape by vm.artShape.collectAsState()
    val hideShort by vm.hideShort.collectAsState()
    val doubleTapSeekSec by vm.doubleTapSeekSec.collectAsState()
    val resumePosition by vm.resumePosition.collectAsState()
    val nextResume by vm.nextResume.collectAsState()
    val swipeArtwork by vm.swipeArtwork.collectAsState()
    val showVolumeSlider by vm.showVolumeSlider.collectAsState()
    val playerSlideGestures by vm.playerSlideGestures.collectAsState()
    val crossfadeSec by vm.crossfadeSec.collectAsState()
    val smartContinue by vm.smartContinue.collectAsState()
    val gapless by vm.gapless.collectAsState()
    val normalization by vm.normalization.collectAsState()
    val autoResume by vm.autoResume.collectAsState()
    val autoPause by vm.autoPause.collectAsState()
    val pinnedPlaylists by vm.pinnedPlaylists.collectAsState()
    val lyricSnippets by vm.lyricSnippets.collectAsState()
    var recentlyAddedDays by remember { mutableStateOf(30) }
    val recentlyAdded = remember(songs, recentlyAddedDays) {
        vm.recentlyAdded(recentlyAddedDays)
    }
    val recentlyAdded30 = remember(songs) { vm.recentlyAdded(30) }
    val continueListening by vm.continueListening.collectAsState()
    val playerState by vm.player.state.collectAsState()

    // Tab pager (1.7.1): the six tab roots live in a real
    // HorizontalPager, so a swipe follows the finger and the
    // bottom bar stays in sync with the settled/current page.
    // The 1.7.0 hand-rolled detector only observed touches in
    // the main pass, so the scrolling list on each tab consumed
    // the swipe first and it never fired on the phone.
    val pagerState = rememberPagerState(initialPage = 0) {
        Tab.entries.size
    }
    val tab = Tab.entries[
        pagerState.currentPage.coerceIn(0, Tab.entries.lastIndex)
    ]
    val pagerScope = rememberCoroutineScope()
    var playlistDragActive by remember { mutableStateOf(false) }
    val tabHaptics = LocalHapticFeedback.current
    var lastSettledPage by remember { mutableStateOf(0) }
    LaunchedEffect(pagerState.settledPage) {
        if (pagerState.settledPage != lastSettledPage) {
            lastSettledPage = pagerState.settledPage
            tabHaptics.performHapticFeedback(
                HapticFeedbackType.TextHandleMove
            )
        }
    }
    var detail by remember { mutableStateOf<Detail?>(null) }
    // Scroll restoration (2.0.20): opening an album/artist/
    // folder/playlist replaces the tab pager with the detail
    // screen, disposing the list; its default lazy state then
    // restarted at the top on Back. These states live at the
    // root, which stays composed under detail, so Back returns
    // to the exact position. Sort/grid choices are hoisted too,
    // so the restored index is the same item. Same Compose
    // library on both phones (native route is player-only).
    val albumsGridState = rememberLazyGridState()
    val albumsListState = rememberLazyListState()
    val albumsGridView = rememberSaveable(key = "albums_grid_view") { mutableStateOf(true) }
    val albumsSort = rememberSaveable(key = "albums_sort") { mutableStateOf(AlbumSortOrder.NAME) }
    val artistsListState = rememberLazyListState()
    val artistsSort = rememberSaveable(key = "artists_sort") { mutableStateOf(ArtistSortOrder.NAME) }
    val foldersListState = rememberLazyListState()
    val foldersSort = rememberSaveable(key = "folders_sort") { mutableStateOf(FolderSortOrder.NAME) }
    val playlistsGridState = rememberLazyGridState()
    val playlistsSort = rememberSaveable(key = "playlists_sort") { mutableStateOf(PlaylistSortOrder.CUSTOM) }
    var showNowPlaying by remember { mutableStateOf(false) }
    // SDK <= 31: native player overlay attached synchronously
    // in the tap handler, directly to the activity content
    // frame. The yellow diagnostic overlay proved this route
    // presents on the Poco (SDK 31) where every Compose player
    // tree and second window painted black.
    var nativeOverlay by remember { mutableStateOf<android.view.View?>(null) }
    val closePlayerRef = remember { arrayOf<() -> Unit>({}) }
    // Latest settings + library actions for the native player,
    // refreshed every recomposition (openPlayer itself is remembered).
    val nativeActionsRef = remember {
        arrayOf<NativePlayerActions?>(null)
    }
    // Android 12 and older (SDK <= 31): no player morph layer.
    // The Poco M2 Pro reports SDK 31, so the earlier <=30 plain
    // fixes never ran on it. Plain mode opens/closes the opaque
    // native player immediately.
    val plainPlayer = usePlainPlayerTransition(Build.VERSION.SDK_INT)
    // Player expand morph: 0 = mini player only, 1 = full player.
    // Tapping the mini player animates it up, pull-down / down arrow /
    // back animate it back down, and the pull gesture drives it with
    // the finger (see NowPlayingScreen callbacks).
    // Synchronous snapshot state, NOT Animatable (2.0.17): a pull
    // writes progress directly in the move event. Launching a
    // coroutine per move to snapTo() queued stale values behind
    // newer ones, so a slow pull blinked/jittered.
    val playerProgress = remember { mutableFloatStateOf(0f) }
    val playerScope = rememberCoroutineScope()
    suspend fun animatePlayerProgress(target: Float, durationMillis: Int) {
        animate(
            initialValue = playerProgress.value,
            targetValue = target,
            animationSpec = tween(durationMillis, easing = FastOutSlowInEasing)
        ) { value, _ -> playerProgress.value = value }
    }
    // One morph job at a time: a new open/close/pull cancels the
    // previous animation instead of fighting it, and the callbacks
    // below are stable instances so gesture machinery in the player
    // screen is never recreated mid-gesture by recomposition (the
    // playback position tick recomposes this root twice a second).
    var playerJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // Generation guards the watchdog below: only the latest
    // open/close/pull may settle the sheet.
    var playerGeneration by remember { mutableIntStateOf(0) }
    val openPlayer: () -> Unit = remember {
        {
          if (plainPlayer) {
            playerGeneration++
            playerJob?.cancel()
            if (nativeOverlay == null) {
                val activity = context as? Activity
                val content = activity?.findViewById<FrameLayout>(
                    android.R.id.content
                )
                if (content != null) {
                    val view = NativePlayerView(
                        context, vm.player,
                        actionsProvider = { nativeActionsRef[0] }
                    ) { closePlayerRef[0]() }
                    view.layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    view.alpha = 1f
                    view.visibility = android.view.View.VISIBLE
                    content.addView(view)
                    view.bringToFront()
                    view.requestLayout()
                    view.invalidate()
                    content.invalidate()
                    nativeOverlay = view
                }
            }
            showNowPlaying = true
          } else {
            val generation = ++playerGeneration
            playerJob?.cancel()
            showNowPlaying = true
            playerJob = playerScope.launch {
                animatePlayerProgress(1f, 340)
                if (generation == playerGeneration && showNowPlaying) {
                    playerProgress.value = 1f
                }
            }
            // Watchdog (1.9.6): if the morph animation is cancelled
            // or stalls on some phone, never leave a composed,
            // tappable but invisible player. Snap fully open.
            playerScope.launch {
                delay(700)
                if (generation == playerGeneration && showNowPlaying &&
                    playerProgress.value < 0.999f
                ) {
                    playerJob?.cancel()
                    playerProgress.value = 1f
                }
            }
          }
        }
    }
    val closePlayer: () -> Unit = remember {
        {
            val generation = ++playerGeneration
            playerJob?.cancel()
            if (plainPlayer) {
                nativeOverlay?.let { view ->
                    (view.parent as? ViewGroup)?.removeView(view)
                }
                nativeOverlay = null
                showNowPlaying = false
                playerJob = playerScope.launch { playerProgress.value = 0f }
            } else playerJob = playerScope.launch {
                animatePlayerProgress(0f, 300)
                if (generation == playerGeneration) {
                    playerProgress.value = 0f
                    showNowPlaying = false
                }
            }
            playerScope.launch {
                delay(650)
                if (generation == playerGeneration && showNowPlaying &&
                    playerProgress.value > 0.001f
                ) {
                    playerJob?.cancel()
                    playerProgress.value = 0f
                    showNowPlaying = false
                }
            }
        }
    }
    closePlayerRef[0] = closePlayer
    val onPlayerPullDrag: (Float, Float) -> Unit = remember {
        { baseProgress, fraction ->
            if (!plainPlayer) {
                playerGeneration++
                playerJob?.cancel()
                playerProgress.value =
                    com.localwave.player.util.pullProgress(
                        baseProgress, fraction
                    )
            }
        }
    }
    val onPlayerPullRelease: suspend (Boolean) -> Unit = remember {
        { minimise ->
            if (plainPlayer) {
                playerGeneration++
                playerJob?.cancel()
                if (minimise) {
                    nativeOverlay?.let { view ->
                        (view.parent as? ViewGroup)?.removeView(view)
                    }
                    nativeOverlay = null
                    showNowPlaying = false
                    playerProgress.value = 0f
                } else {
                    showNowPlaying = true
                    playerProgress.value = 1f
                }
            } else {
            val generation = ++playerGeneration
            if (minimise) {
                animatePlayerProgress(0f, 300)
                if (generation == playerGeneration) {
                    playerProgress.value = 0f
                    showNowPlaying = false
                }
            } else {
                animatePlayerProgress(1f, 220)
                if (generation == playerGeneration && showNowPlaying) {
                    playerProgress.value = 1f
                }
            }
            }
        }
    }
    // Bars stay composed at every progress (2.0.17): removing them
    // at 0.98 changed Scaffold padding mid-pull and blinked the
    // library behind the sheet. They fade/slide out via their
    // graphics layers and sit under the opaque player at rest.
    val barsVisible = true
    var showQueue by remember { mutableStateOf(false) }
    var menuSong by remember { mutableStateOf<Song?>(null) }
    // Duplicate-in-queue warning (1.8.0): message + action to
    // run only if the user taps "Add anyway".
    var pendingDuplicate by remember {
        mutableStateOf<Pair<String, () -> Unit>?>(null)
    }
    var addToPlaylistSong by remember { mutableStateOf<Song?>(null) }
    // Songs waiting for a playlist choice (whole folder/album/
    // artist, or a batch selection): heading line, suggested name
    // for a new playlist, songs in displayed order.
    var addAllToPlaylist by remember {
        mutableStateOf<Triple<String, String, List<Song>>?>(null)
    }
    var newPlaylistSongs by remember {
        mutableStateOf<Pair<String, List<Song>>?>(null)
    }
    // Batch selection (1.6.5): long-press a song in Songs, Folder,
    // Album, Artist, Search or Playlist detail.
    var selectionActive by remember { mutableStateOf(false) }
    var selectedKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var pendingBatchDelete by remember {
        mutableStateOf<List<Song>?>(null)
    }
    var newPlaylistSong by remember { mutableStateOf<Song?>(null) }
    var detailsSong by remember { mutableStateOf<Song?>(null) }
    var tagSong by remember { mutableStateOf<Song?>(null) }
    var searchQuery by remember { mutableStateOf("") }

    fun toast(message: String) =
        Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    nativeActionsRef[0] = NativePlayerActions(
        artShape = artShape,
        swipeArtwork = swipeArtwork,
        playerSlideGestures = playerSlideGestures,
        doubleTapSeekSec = doubleTapSeekSec,
        onAddToPlaylist = { songId ->
            val song = vm.songById(songId ?: playerState.currentSongId)
            if (song != null) addToPlaylistSong = song
            else toast("Play a song from your library first")
        },
        onEditTags = { songId ->
            val song = vm.songById(songId ?: playerState.currentSongId)
            if (song != null) tagSong = song
            else toast("Play a song from your library first")
        },
        onSaveQueueAsPlaylist = { name ->
            val byId = songs.associateBy { it.id }
            val queueSongs = playerState.queue
                .mapNotNull { byId[it.songId] }
            if (queueSongs.isEmpty()) {
                toast("Nothing in the queue to save")
            } else {
                vm.importPlaylist(name, queueSongs)
                toast(
                    "Saved ${queueSongs.size} songs to \u201c$name\u201d"
                )
            }
        }
    )

    // Open the playlist chooser for a whole folder/album/artist.
    fun requestAddAllToPlaylist(sourceName: String, songs: List<Song>) {
        if (songs.isEmpty()) {
            toast("No songs to add")
        } else {
            addAllToPlaylist = Triple(
                "${songs.size} songs from \u201c$sourceName\u201d",
                sourceName,
                songs
            )
        }
    }

    fun exitSelection() {
        selectionActive = false
        selectedKeys = emptySet()
    }

    // Selection belongs to one list: leaving the screen, switching
    // tab, changing the search text or the sort order clears it, so
    // row keys can never point at a different list.
    LaunchedEffect(detail, tab, searchQuery, sortOrder) {
        if (selectionActive) exitSelection()
    }

    // The selection handed to every selectable list screen. The bar
    // receives the displayed songs, so actions always run on the
    // selected songs in displayed order.
    val songSelection = SongSelection(
        active = selectionActive,
        selectedKeys = selectedKeys,
        onToggle = { index, song ->
            selectedKeys = toggleSelection(
                selectedKeys, selectionKey(index, song.id)
            )
        },
        onLongPress = { index, song ->
            if (!selectionActive) {
                selectionActive = true
                selectedKeys = setOf(selectionKey(index, song.id))
            } else {
                selectedKeys = toggleSelection(
                    selectedKeys, selectionKey(index, song.id)
                )
            }
        },
        bar = { displayed ->
            val indices = selectedIndicesInOrder(
                selectedKeys, displayed.map { it.id }
            )
            val chosen = indices.map { displayed[it] }
            val currentDetail = detail
            val inUserPlaylist = currentDetail is Detail.PlaylistDetail
            SelectionActionBar(
                selectedCount = indices.size,
                totalCount = displayed.size,
                onSelectAll = {
                    selectedKeys = selectAllKeys(displayed.map { it.id })
                },
                onClear = { selectedKeys = emptySet() },
                onClose = { exitSelection() },
                onAddToPlaylist = {
                    addAllToPlaylist = Triple(
                        "${chosen.size} selected songs",
                        "",
                        chosen
                    )
                    exitSelection()
                },
                onAddToQueue = {
                    val queueIds = playerState.queue.map { it.songId }
                    val dupes = chosen.count {
                        isAlreadyInQueue(queueIds, it.id)
                    }
                    val action = {
                        vm.player.addSongsToQueue(chosen)
                        toast("Added ${chosen.size} songs to queue")
                        exitSelection()
                    }
                    if (dupes > 0 && queueIds.isNotEmpty()) {
                        pendingDuplicate =
                            "$dupes of these songs are already in " +
                                "the queue. Add them again?" to action
                    } else action()
                },
                onPlayNext = {
                    val queueIds = playerState.queue.map { it.songId }
                    val dupes = chosen.count {
                        isAlreadyInQueue(queueIds, it.id)
                    }
                    val action = {
                        vm.player.playNextSongs(chosen)
                        toast("Playing ${chosen.size} songs next")
                        exitSelection()
                    }
                    if (dupes > 0 && queueIds.isNotEmpty()) {
                        pendingDuplicate =
                            "$dupes of these songs are already in " +
                                "the queue. Add them again?" to action
                    } else action()
                },
                onFavorite = {
                    vm.addFavorites(chosen)
                    toast("Added ${chosen.size} songs to favourites")
                    exitSelection()
                },
                onRemoveFromPlaylist = if (inUserPlaylist) {
                    {
                        val playlist = playlists.firstOrNull {
                            it.id == currentDetail.playlistId
                        }
                        val entryIds = indices.mapNotNull { index ->
                            playlist?.entryIds?.getOrNull(index)
                        }
                        if (playlist != null && entryIds.isNotEmpty()) {
                            vm.removeFromPlaylistEntries(entryIds)
                            toast(
                                "Removed ${entryIds.size} songs from " +
                                    "\u201c${playlist.name}\u201d"
                            )
                        }
                        exitSelection()
                    }
                } else null,
                onDelete = {
                    pendingBatchDelete =
                        chosen.distinctBy { it.id }
                }
            )
        }
    )

    // ---- Permissions -------------------------------------------------------
    val audioPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        hasPermission = result[audioPermission] == true ||
            ContextCompat.checkSelfPermission(context, audioPermission) ==
            PackageManager.PERMISSION_GRANTED
        if (hasPermission) vm.refreshLibrary()
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission && !loadedOnce) vm.refreshLibrary()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // ---- File opened from a file manager -----------------------------------
    LaunchedEffect(externalUri) {
        val uri = externalUri ?: return@LaunchedEffect
        val name = runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull() ?: uri.lastPathSegment ?: "Audio file"
        val song = Song(
            id = externalSongId(uri.toString()),
            title = name.substringBeforeLast('.'),
            artist = "Unknown artist",
            album = "Unknown album",
            albumId = -1,
            durationMs = 0,
            uri = uri,
            folder = "",
            path = null,
            dateAddedSec = 0,
            sizeBytes = 0,
            track = 0,
            year = 0,
            genre = null,
            mimeType = context.contentResolver.getType(uri)
        )
        // Wait for the media controller to actually connect
        // (playSongs silently does nothing before that) instead
        // of guessing with one fixed delay; ~3 s at most, then
        // try anyway so a slow connect never eats the open.
        var waitedMs = 0
        while (!vm.player.state.value.connected && waitedMs < 3_000) {
            kotlinx.coroutines.delay(50)
            waitedMs += 50
        }
        vm.player.playSongs(listOf(song), source = "Opened file")
        openPlayer()
        onExternalConsumed()
    }

    // ---- Delete from device --------------------------------------------------
    // The songs awaiting the system delete-consent dialog (Android
    // 11+; one request can cover many files for batch select).
    // The result must be checked: only RESULT_OK means the files
    // are gone. Previously the callback just refreshed the library
    // either way, and detail screens held snapshots, so a deleted
    // song stayed visible in the list until a manual refresh.
    var pendingDelete by remember { mutableStateOf<List<Song>?>(null) }
    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val deleting = pendingDelete
        pendingDelete = null
        if (!deleting.isNullOrEmpty()) {
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                vm.onSongsDeleted(deleting.map { it.id })
                toast(
                    if (deleting.size == 1) {
                        "Deleted \u201c${deleting.first().title}\u201d"
                    } else {
                        "Deleted ${deleting.size} songs"
                    }
                )
                // Reconcile with MediaStore in the background; the
                // rows are already gone and cannot reappear
                // (tombstones).
                vm.refreshLibrary()
            } else {
                toast("Delete cancelled")
            }
        }
    }

    fun deleteSongs(toDelete: List<Song>) {
        val distinct = toDelete.distinctBy { it.id }
        if (distinct.isEmpty()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val request = MediaStore.createDeleteRequest(
                    context.contentResolver, distinct.map { it.uri }
                )
                pendingDelete = distinct
                deleteLauncher.launch(
                    IntentSenderRequest.Builder(request.intentSender).build()
                )
            } else {
                val deleted = distinct.filter { song ->
                    runCatching {
                        context.contentResolver.delete(song.uri, null, null) > 0
                    }.getOrDefault(false)
                }
                if (deleted.isNotEmpty()) {
                    vm.onSongsDeleted(deleted.map { it.id })
                    toast(
                        if (deleted.size == 1) {
                            "Deleted \u201c${deleted.first().title}\u201d"
                        } else {
                            "Deleted ${deleted.size} songs"
                        }
                    )
                    vm.refreshLibrary()
                } else toast("Could not delete these files")
            }
        }.onFailure { error ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                error is RecoverableSecurityException &&
                distinct.size == 1
            ) {
                runCatching {
                    pendingDelete = distinct
                    deleteLauncher.launch(
                        IntentSenderRequest.Builder(
                            error.userAction.actionIntent.intentSender
                        ).build()
                    )
                }.onFailure {
                    pendingDelete = null
                    toast("Could not delete this file")
                }
            } else {
                pendingDelete = null
                toast("Could not delete these files")
            }
        }
    }

    fun deleteSong(song: Song) = deleteSongs(listOf(song))

    fun shareSong(song: Song) {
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

    // ---- Export playlist as .m3u (SAF save, UTF-8) -------------------------
    var pendingExport by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("audio/x-mpegurl")
    ) { uri ->
        val content = pendingExport
        pendingExport = null
        if (uri != null && content != null) {
            val written = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
            }.isSuccess
            toast(
                if (written) "Playlist exported as .m3u"
                else "Could not write the .m3u file"
            )
        }
    }
    fun exportM3u(name: String, songs: List<Song>) {
        if (songs.isEmpty()) {
            toast("Nothing to export yet")
            return
        }
        pendingExport = buildM3u(songs.map { song ->
            M3uEntry(
                title = song.title,
                artist = song.artist,
                durationMs = song.durationMs,
                location = song.path?.takeIf { it.isNotBlank() }
                    ?: song.uri.toString()
            )
        })
        val safeName = name.replace(Regex("[\\/:*?\"<>|]"), "_")
            .ifBlank { "playlist" }
        runCatching { exportLauncher.launch("$safeName.m3u") }
            .onFailure {
                pendingExport = null
                toast("No app available to save the file")
            }
    }

    // ---- Backup / restore (1.9.0, SAF one file) --------------------------
    var pendingBackup by remember { mutableStateOf<String?>(null) }
    val backupExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val content = pendingBackup; pendingBackup = null
        if (uri != null && content != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(content.toByteArray(Charsets.UTF_8))
                } ?: error("no stream")
            }.isSuccess
            toast(if (ok) "Backup saved" else "Could not save backup")
        }
    }
    val backupImportLauncher = rememberLauncherForActivityResult(
        com.localwave.player.ui.MimeOpenDocument()
    ) { uri ->
        if (uri != null) {
            playerScope.launch {
                val result = runCatching {
                    val text = kotlinx.coroutines.withContext(
                        kotlinx.coroutines.Dispatchers.IO
                    ) {
                        context.contentResolver.openInputStream(uri)?.use {
                            // Bounded while streaming: an oversized
                            // pick is rejected without loading it all.
                            val bytes = readBoundedBytes(
                                it, 20_000_000, "Backup file is too large"
                            )
                            String(bytes, Charsets.UTF_8)
                        } ?: error("Could not open backup")
                    }
                    vm.restoreBackupJson(text)
                }
                toast(
                    result.getOrElse {
                        it.message ?: "Could not restore backup"
                    }
                )
            }
        }
    }

    fun openEqualizer() {
        val sessionId = PlayerService.instance?.player?.audioSessionId ?: 0
        val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { toast("No equalizer app found on this phone") }
    }

    BackHandler(enabled = showQueue || showNowPlaying || detail != null) {
        when {
            showQueue -> showQueue = false
            showNowPlaying -> {
                // Native queue overlay closes before the player.
                val native = nativeOverlay as? NativePlayerView
                if (native?.handleBack() != true) closePlayer()
            }
            else -> detail = null
        }
    }
    // Back exits batch selection before leaving the screen.
    BackHandler(enabled = selectionActive && !showNowPlaying) {
        exitSelection()
    }

    if (!hasPermission) {
        PermissionScreen(
            onGrant = {
                val wanted = mutableListOf(audioPermission)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    wanted += Manifest.permission.POST_NOTIFICATIONS
                }
                permissionLauncher.launch(wanted.toTypedArray())
            }
        )
        return
    }

    // Library scan failure (P3, 2.0.30): visible, retryable,
    // previous library stays behind the dialog.
    libraryError?.let { message ->
        LibraryErrorDialog(
            message = message,
            onRetry = {
                vm.dismissLibraryError()
                vm.refreshLibrary()
            },
            onDismiss = { vm.dismissLibraryError() }
        )
    }

    val play: (List<Song>, Int, Boolean, String) -> Unit =
        { list, index, shuffle, source ->
            vm.playSongs(list, index, shuffle, source = source)
        }

    // One dynamic gradient behind the whole app: every tab, detail,
    // search, queue and settings screen shows it because the Scaffold
    // and its bars are transparent and screens paint no opaque
    // background of their own. Now Playing paints its stronger
    // gradient over this; the mini player keeps its own tint.
    // Tab swipe (1.7.1) is the HorizontalPager below: finger-
    // following, direction-locked against the vertical lists
    // inside each page by nested scrolling, and locked while
    // batch selection or playlist drag-reorder is active.
    // Detail, queue, player, search and settings stay outside
    // the pager, so their own swipes are untouched. Home's
    // horizontal rows scroll first and hand over to the pager
    // at their edge (standard nested-scroll behaviour).
    Box(Modifier.fillMaxSize().then(
        if (plainPlayer) Modifier.background(dynamicBackgroundBrush())
        else Modifier.background(dynamicBackgroundBrush())
    )) {
    // Library Scaffold stays composed under the native player
    // overlay; tearing down pager/scaffold on open is avoided.
    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            // Bars stay composed (fading/sliding) while the player
            // morphs over them, and leave only once it fully covers
            // them, so the content padding never jumps mid-animation.
            if (!showQueue && detail == null && barsVisible) {
                TopAppBar(
                    modifier = if (plainPlayer) Modifier else Modifier.graphicsLayer {
                        // Reveal with the library as the sheet
                        // vacates the top of the screen (2.0.19);
                        // the bottom bar keeps miniPlayerAlpha.
                        alpha = topBarAlpha(playerProgress.value)
                        translationY = -size.height *
                            (1f - topBarAlpha(playerProgress.value)) * 0.6f
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    ),
                    title = {
                        Column {
                            Text("Music", fontWeight = FontWeight.Bold)
                            Text(
                                tab.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    actions = {
                        if (loading) {
                            CircularProgressIndicator(Modifier.size(22.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        IconButton(onClick = { detail = Detail.Search }) {
                            Icon(Icons.Filled.Search, contentDescription = "Search")
                        }
                        IconButton(onClick = { vm.refreshLibrary() }) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Rescan library")
                        }
                        IconButton(onClick = { detail = Detail.Settings }) {
                            Icon(Icons.Filled.Settings, contentDescription = "Settings")
                        }
                    }
                )
            }
        },
        bottomBar = {
            if (!showQueue && barsVisible) {
                Column(
                    if (plainPlayer) Modifier else Modifier.graphicsLayer {
                        alpha = miniPlayerAlpha(playerProgress.value)
                        translationY = size.height * playerProgress.value * 0.7f
                    }
                ) {
                    MiniPlayer(
                        state = playerState,
                        onOpen = openPlayer,
                        onToggle = { vm.player.togglePlayPause() },
                        onNext = { vm.player.next() },
                        artShape = artShape
                    )
                    // Six tabs incl. Folders (1.6.2). Labels all
                    // shown, single line, sized by width so
                    // "Playlists" fits small screens; selected
                    // state is a neutral onSurface pill + bold
                    // label, readable on the dynamic gradient in
                    // light and dark (the default secondaryContainer
                    // indicator clashed with the art hue).
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val labelSp = navLabelFontSp(maxWidth.value)
                        NavigationBar(containerColor = Color.Transparent) {
                            val tabs = listOf(
                                Tab.HOME to Icons.Filled.Home,
                                Tab.SONGS to Icons.Filled.LibraryMusic,
                                Tab.ALBUMS to Icons.Filled.Album,
                                Tab.ARTISTS to Icons.Filled.Person,
                                Tab.FOLDERS to Icons.Filled.Folder,
                                Tab.PLAYLISTS to
                                    Icons.AutoMirrored.Filled.QueueMusic
                            )
                            for ((tabItem, icon) in tabs) {
                                val selected = if (tabItem == Tab.FOLDERS) {
                                    // Also lit when the folders list
                                    // was opened via the Home banner
                                    // route (Detail.Folders).
                                    (tab == Tab.FOLDERS && detail == null) ||
                                        detail == Detail.Folders
                                } else {
                                    tab == tabItem && detail == null
                                }
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        detail = null
                                        pagerScope.launch {
                                            pagerState
                                                .animateScrollToPage(
                                                    tabItem.ordinal
                                                )
                                        }
                                    },
                                    icon = { Icon(icon, null) },
                                    label = {
                                        Text(
                                            tabItem.label,
                                            fontSize = labelSp.sp,
                                            fontWeight = if (selected)
                                                FontWeight.Bold
                                            else FontWeight.Normal,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Clip
                                        )
                                    },
                                    alwaysShowLabel = true,
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme
                                            .colorScheme.onSurface,
                                        selectedTextColor = MaterialTheme
                                            .colorScheme.onSurface,
                                        indicatorColor = MaterialTheme
                                            .colorScheme.onSurface
                                            .copy(alpha = 0.16f),
                                        unselectedIconColor = MaterialTheme
                                            .colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme
                                            .colorScheme.onSurfaceVariant
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                detail != null -> when (val d = detail!!) {
                    is Detail.AlbumDetail -> {
                        val album = vm.albums(songs).firstOrNull {
                            it.id == d.albumId && it.name == d.albumName
                        }
                        if (album == null) {
                            LaunchedEffect(Unit) { detail = null }
                        } else {
                            SongListDetailScreen(
                                title = album.name,
                                subtitle = "${album.artist} • ${album.songs.size} songs",
                                songs = album.songs,
                                artwork = album.artwork,
                                currentSongId = playerState.currentSongId,
                                favoriteIds = favoriteIds,
                                onBack = { detail = null },
                                onPlay = play,
                                onMenu = { menuSong = it },
                                selection = songSelection,
                                onAddAllToPlaylist = {
                                    requestAddAllToPlaylist(
                                        album.name, album.songs
                                    )
                                },
                                sourceLabel = "Album \u2022 ${album.name}"
                            )
                        }
                    }
                    is Detail.ArtistDetail -> {
                        val artist = vm.artists(songs)
                            .firstOrNull { it.name == d.artistName }
                        if (artist == null) {
                            LaunchedEffect(Unit) { detail = null }
                        } else {
                            SongListDetailScreen(
                                title = artist.name,
                                subtitle = "${artist.songs.size} songs • ${artist.albumCount} albums",
                                songs = artist.songs,
                                artwork = artist.artwork,
                                currentSongId = playerState.currentSongId,
                                favoriteIds = favoriteIds,
                                onBack = { detail = null },
                                onPlay = play,
                                onMenu = { menuSong = it },
                                selection = songSelection,
                                onAddAllToPlaylist = {
                                    requestAddAllToPlaylist(
                                        artist.name, artist.songs
                                    )
                                },
                                sourceLabel = "Artist \u2022 ${artist.name}"
                            )
                        }
                    }
                    is Detail.FolderDetail -> {
                        val folder = vm.folders(songs)
                            .firstOrNull { it.identity == d.folderKey }
                        if (folder == null) {
                            LaunchedEffect(Unit) { detail = null }
                        } else {
                            SongListDetailScreen(
                                title = folder.name,
                                subtitle = "${folder.songs.size} songs",
                                songs = folder.songs,
                                artwork = folder.songs.firstOrNull()?.artwork,
                                currentSongId = playerState.currentSongId,
                                favoriteIds = favoriteIds,
                                onBack = { detail = null },
                                onPlay = play,
                                onMenu = { menuSong = it },
                                selection = songSelection,
                                onAddAllToPlaylist = {
                                    requestAddAllToPlaylist(
                                        folder.name, folder.songs
                                    )
                                },
                                sourceLabel = "Folder \u2022 ${folder.name}"
                            )
                        }
                    }
                    is Detail.PlaylistDetail -> {
                        val playlist = playlists.firstOrNull { it.id == d.playlistId }
                        if (playlist == null) {
                            LaunchedEffect(Unit) { detail = null }
                        } else {
                            // Dedicated playlist detail (1.6.6):
                            // no batch selection here; swipe
                            // left removes with Undo, swipe
                            // right deletes from device behind
                            // confirmation, hold-drag reorders.
                            PlaylistDetailScreen(
                                playlist = playlist,
                                currentSongId = playerState.currentSongId,
                                favoriteIds = favoriteIds,
                                onBack = { detail = null },
                                onPlay = play,
                                onMenu = { menuSong = it },
                                onRemoveAt = { index, _ ->
                                    playlist.entryIds.getOrNull(index)
                                        ?.let { entryId ->
                                            vm.removeFromPlaylistEntry(
                                                entryId
                                            )
                                        }
                                },
                                onRestoreAt = { index, song ->
                                    vm.restoreToPlaylist(
                                        playlist.id, song.id, index
                                    )
                                },
                                onDeleteFromDevice = { song ->
                                    pendingBatchDelete = listOf(song)
                                },
                                onMove = { from, to ->
                                    vm.moveInPlaylist(playlist, from, to)
                                },
                                onExport = {
                                    exportM3u(playlist.name, playlist.songs)
                                },
                                librarySongs = songs,
                                existingPlaylistNames =
                                    playlists.map { it.name },
                                onImportPlaylist = { name, imported ->
                                    vm.importPlaylist(name, imported)
                                }
                            )
                        }
                    }
                    Detail.Folders -> Column(Modifier.fillMaxSize()) {
                        DetailHeader("Folders") { detail = null }
                        FoldersScreen(
                            vm.folders(songs),
                            { detail = Detail.FolderDetail(it.identity) },
                            play,
                            onAddToPlaylist = { folder ->
                                requestAddAllToPlaylist(folder.name, folder.songs)
                            },
                            listState = foldersListState,
                            sortOrderState = foldersSort
                        )
                    }
                    Detail.Favorites -> SongListDetailScreen(
                        title = "Liked songs",
                        subtitle = "${favorites.size} songs",
                        songs = favorites,
                        artwork = favorites.firstOrNull()?.artwork,
                        currentSongId = playerState.currentSongId,
                        favoriteIds = favoriteIds,
                        onBack = { detail = null },
                        onPlay = play,
                        onMenu = { menuSong = it },
                        selection = songSelection,
                        onExport = { exportM3u("Liked songs", favorites) }
                    )
                    Detail.MostPlayed -> SongListDetailScreen(
                        title = "Most played",
                        subtitle = "Top ${mostPlayed.size} by play count",
                        songs = mostPlayed,
                        artwork = mostPlayed.firstOrNull()?.artwork,
                        currentSongId = playerState.currentSongId,
                        favoriteIds = favoriteIds,
                        onBack = { detail = null },
                        onPlay = play,
                        onMenu = { menuSong = it },
                        selection = songSelection,
                        onExport = { exportM3u("Most played", mostPlayed) }
                    )
                    Detail.RecentlyPlayed -> SongListDetailScreen(
                        title = "Recently played",
                        subtitle = "Last ${recentlyPlayed.size} songs you played",
                        songs = recentlyPlayed,
                        artwork = recentlyPlayed.firstOrNull()?.artwork,
                        currentSongId = playerState.currentSongId,
                        favoriteIds = favoriteIds,
                        onBack = { detail = null },
                        onPlay = play,
                        onMenu = { menuSong = it },
                        selection = songSelection,
                        onExport = {
                            exportM3u("Recently played", recentlyPlayed)
                        }
                    )
                    Detail.RecentlyAdded -> Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(7, 30).forEach { days ->
                                if (recentlyAddedDays == days) {
                                    Button(
                                        onClick = { recentlyAddedDays = days },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Last $days days", maxLines = 1) }
                                } else {
                                    androidx.compose.material3.OutlinedButton(
                                        onClick = { recentlyAddedDays = days },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Last $days days", maxLines = 1) }
                                }
                            }
                        }
                        SongListDetailScreen(
                            title = "Recently added",
                            subtitle = "${recentlyAdded.size} songs in last $recentlyAddedDays days",
                            songs = recentlyAdded,
                            artwork = recentlyAdded.firstOrNull()?.artwork,
                            currentSongId = playerState.currentSongId,
                            favoriteIds = favoriteIds,
                            onBack = { detail = null },
                            onPlay = play,
                            onMenu = { menuSong = it },
                            selection = songSelection,
                            onExport = {
                                exportM3u("Recently added", recentlyAdded)
                            },
                            sourceLabel = "Recently added"
                        )
                    }
                    Detail.Duplicates -> Column(Modifier.fillMaxSize()) {
                        DetailHeader("Duplicate songs") { detail = null }
                        DuplicatesScreen(
                            groups = remember(songs) { vm.duplicates() },
                            currentSongId = playerState.currentSongId,
                            favoriteIds = favoriteIds,
                            onPlay = play,
                            onMenu = { menuSong = it },
                            onDelete = { deleteSong(it) }
                        )
                    }
                    Detail.Search -> Column(Modifier.fillMaxSize()) {
                        DetailHeader("Search") { detail = null }
                        LaunchedEffect(searchQuery) {
                            kotlinx.coroutines.delay(350)
                            vm.searchLyrics(searchQuery)
                        }
                        SearchScreen(
                            query = searchQuery,
                            onQueryChange = { searchQuery = it },
                            results = remember(
                                songs, searchQuery, lyricSnippets
                            ) { vm.searchWithLyrics(searchQuery) },
                            lyricSnippets = lyricSnippets,
                            currentSongId = playerState.currentSongId,
                            favoriteIds = favoriteIds,
                            onPlay = play,
                            onMenu = { menuSong = it },
                            selection = songSelection
                        )
                    }
                    Detail.Settings -> Column(Modifier.fillMaxSize()) {
                        DetailHeader("Settings") { detail = null }
                        SettingsScreen(
                            themeMode = themeMode,
                            onThemeChange = { vm.setThemeMode(it) },
                            accentTheme = accentTheme,
                            onAccentChange = { vm.setAccentTheme(it) },
                            artShape = artShape,
                            onArtShapeChange = { vm.setArtShape(it) },
                            hideShort = hideShort,
                            doubleTapSeekSec = doubleTapSeekSec,
                            onDoubleTapSeekChange = { vm.setDoubleTapSeekSec(it) },
                            resumePosition = resumePosition,
                            onResumePositionChange = { vm.setResumePosition(it) },
                            nextResume = nextResume,
                            onNextResumeChange = { vm.setNextResume(it) },
                            swipeArtwork = swipeArtwork,
                            onSwipeArtworkChange = { vm.setSwipeArtwork(it) },
                            showVolumeSlider = showVolumeSlider,
                            onShowVolumeSliderChange = {
                                vm.setShowVolumeSlider(it)
                            },
                            playerSlideGestures = playerSlideGestures,
                            onPlayerSlideGesturesChange = {
                                vm.setPlayerSlideGestures(it)
                            },
                            crossfadeSec = crossfadeSec,
                            onCrossfadeChange = { vm.setCrossfadeSec(it) },
                            smartContinue = smartContinue,
                            onSmartContinueChange = {
                                vm.setSmartContinue(it)
                            },
                            gapless = gapless,
                            onGaplessChange = { vm.setGapless(it) },
                            normalization = normalization,
                            onNormalizationChange = {
                                vm.setNormalization(it)
                            },
                            autoResume = autoResume,
                            onAutoResumeChange = { vm.setAutoResume(it) },
                            autoPause = autoPause,
                            onAutoPauseChange = { vm.setAutoPause(it) },
                            onExportBackup = {
                                pendingBackup = vm.exportBackupJson()
                                runCatching {
                                    backupExportLauncher.launch(
                                        "music-backup.json"
                                    )
                                }.onFailure {
                                    pendingBackup = null
                                    toast("No app available to save the file")
                                }
                            },
                            onImportBackup = {
                                runCatching {
                                    backupImportLauncher.launch(
                                        com.localwave.player.util.BACKUP_IMPORT_MIME_TYPES
                                    )
                                }.onFailure {
                                    toast("No file picker app was found")
                                }
                            },
                            onOpenDuplicates = { detail = Detail.Duplicates },
                            onHideShortChange = { vm.setHideShort(it) },
                            songCount = songs.size,
                            onRefresh = {
                                vm.refreshLibrary()
                                toast("Rescanning your music library…")
                            }
                        )
                    }
                }

                else -> HorizontalPager(
                    state = pagerState,
                    userScrollEnabled = tabPagerScrollEnabled(
                        selectionActive, playlistDragActive
                    ),
                    beyondViewportPageCount = 1,
                    key = { page -> Tab.entries[page].name },
                    modifier = Modifier.fillMaxSize()
                ) { page ->
                    when (Tab.entries[page]) {
                    Tab.HOME -> HomeScreen(
                        songs = songs,
                        favorites = favorites,
                        recentlyPlayed = recentlyPlayed,
                        continueListening = continueListening,
                        onContinue = { item ->
                            val list = continueListening.map { it.song }
                            vm.playSongs(
                                list,
                                list.indexOfFirst { it.id == item.song.id },
                                false,
                                forceResume = true,
                                source = "Continue listening"
                            )
                        },
                        mostPlayed = mostPlayed,
                        currentSongId = playerState.currentSongId,
                        favoriteIds = favoriteIds,
                        onPlay = play,
                        onMenu = { menuSong = it },
                        onOpenFolders = { detail = Detail.Folders },
                        onOpenFavorites = { detail = Detail.Favorites }
                    )
                    Tab.SONGS -> SongsScreen(
                        songs = songs,
                        sortOrder = sortOrder,
                        currentSongId = playerState.currentSongId,
                        favoriteIds = favoriteIds,
                        onSortChange = { vm.setSortOrder(it) },
                        onPlay = play,
                        onMenu = { menuSong = it },
                        selection = songSelection
                    )
                    Tab.ALBUMS -> AlbumsScreen(
                        vm.albums(songs),
                        onOpen = {
                            detail = Detail.AlbumDetail(it.id, it.name)
                        },
                        onAddToPlaylist = { album ->
                            requestAddAllToPlaylist(album.name, album.songs)
                        },
                        gridState = albumsGridState,
                        listState = albumsListState,
                        gridViewState = albumsGridView,
                        sortOrderState = albumsSort
                    )
                    Tab.ARTISTS -> ArtistsScreen(
                        vm.artists(songs),
                        onOpen = { detail = Detail.ArtistDetail(it.name) },
                        onAddToPlaylist = { artist ->
                            requestAddAllToPlaylist(artist.name, artist.songs)
                        },
                        listState = artistsListState,
                        sortOrderState = artistsSort
                    )
                    // Folders tab root: the folders list directly
                    // (same screen/route the Home banner used);
                    // tapping a folder opens FolderDetail, Back
                    // returns here. No DetailHeader: the top bar
                    // already titles it "Folders".
                    Tab.FOLDERS -> FoldersScreen(
                        vm.folders(songs),
                        { detail = Detail.FolderDetail(it.identity) },
                        play,
                        onAddToPlaylist = { folder ->
                            requestAddAllToPlaylist(folder.name, folder.songs)
                        },
                        listState = foldersListState,
                        sortOrderState = foldersSort
                    )
                    Tab.PLAYLISTS -> PlaylistsScreen(
                        playlists = playlists,
                        onOpenLiked = { detail = Detail.Favorites },
                        likedSongs = favorites,
                        mostPlayedSongs = mostPlayed,
                        recentlyPlayedSongs = recentlyPlayed,
                        recentlyAddedSongs = recentlyAdded30,
                        onOpenMostPlayed = { detail = Detail.MostPlayed },
                        onOpenRecentlyPlayed = {
                            detail = Detail.RecentlyPlayed
                        },
                        onOpenRecentlyAdded = {
                            detail = Detail.RecentlyAdded
                        },
                        pinnedKeys = pinnedPlaylists,
                        onTogglePin = { vm.togglePinnedPlaylist(it) },
                        onExport = { playlist ->
                            exportM3u(playlist.name, playlist.songs)
                        },
                        librarySongs = songs,
                        onImportPlaylist = { name, imported ->
                            vm.importPlaylist(name, imported)
                        },
                        onOpen = { detail = Detail.PlaylistDetail(it.id) },
                        onCreate = { name ->
                            vm.createPlaylist(name)
                            toast("Playlist “$name” created")
                        },
                        onRename = { id, name -> vm.renamePlaylist(id, name) },
                        onDelete = { id ->
                            vm.deletePlaylist(id)
                            toast("Playlist deleted")
                        },
                        savedEntryOrder = playlistEntryOrder,
                        onEntryOrderChange = { order ->
                            vm.savePlaylistEntryOrder(order)
                        },
                        onDragActiveChange = { active ->
                            playlistDragActive = active
                        },
                        gridState = playlistsGridState,
                        sortOrderState = playlistsSort
                    )
                    }
                }
            }

            if (loading && songs.isEmpty()) {
                Column(
                    Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(14.dp))
                    Text("Scanning your music library…")
                }
            }
        }
    }

    // Full player as a morphing sheet over the library: it rises from
    // the mini player (travel + scale + fade + rounded top corners,
    // artwork growing from thumbnail size) and sinks back the same
    // way, following the finger during a pull-down.
    if (showNowPlaying && !plainPlayer) {
        val current = vm.songById(playerState.currentSongId)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
            Box(
                Modifier.fillMaxSize()
                    // Background INSIDE the morph layer (2.0.19):
                    // modifier order is outer-to-inner, so a
                    // background before graphicsLayer stayed
                    // full-screen and untranslated while the sheet
                    // content slid down, painting the revealed
                    // library area black. After the layer, the
                    // opaque sheet background travels/scales/clips
                    // with the sheet and the library behind shows
                    // above it during a pull-down.
                    .then(if (plainPlayer) Modifier else Modifier.graphicsLayer {
                        // Read in the layer phase, not composition, so
                        // the morph does not recompose the player screen
                        // on every frame.
                        val progress = playerProgress.value
                        translationY =
                            playerTranslationFraction(progress) * heightPx
                        val scale = playerScale(progress)
                        scaleX = scale
                        scaleY = scale
                        alpha = playerAlpha(progress)
                        val corner = playerCornerDp(progress)
                        shape = RoundedCornerShape(
                            topStart = corner.dp,
                            topEnd = corner.dp
                        )
                        // No clipping layer once settled (1.9.6):
                        // the resting player is a plain opaque
                        // screen on every phone.
                        clip = corner > 0f
                    })
                    .background(MaterialTheme.colorScheme.background)
                    .then(if (plainPlayer) Modifier else Modifier
                    // Swallow leftover taps ONLY while the sheet is
                    // morphing, so nothing underneath (mini player,
                    // nav, lists) is hit through empty areas
                    // mid-animation. At rest fully open it consumes
                    // nothing, so player gestures are never starved
                    // by this overlay (1.5.6 fix).
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event =
                                    awaitPointerEvent(PointerEventPass.Final)
                                // Final pass: children already had
                                // the event; consume leftovers so
                                // bars under the sheet never take
                                // a tap through an empty area.
                                if (playerProgress.value < 0.999f) {
                                    event.changes.forEach { it.consume() }
                                }
                            }
                        }
                    })
            ) {
                NowPlayingScreen(
                    state = playerState,
                    currentSong = current,
                    isFavorite = current != null && current.id in favoriteIds,
                    controller = vm.player,
                    doubleTapSeekSec = doubleTapSeekSec,
                                onClose = closePlayer,
                    onToggleFavorite = {
                        current?.let { song ->
                            val wasLiked = song.id in favoriteIds
                            vm.toggleFavorite(song)
                            toast(
                                if (wasLiked) "Removed from Liked songs"
                                else "Added to Liked songs — find it in Playlists"
                            )
                        }
                    },
                    onShare = {
                        if (current != null) shareSong(current)
                        else toast("Play a song from your library to share it")
                    },
                    onEqualizer = { openEqualizer() },
                    onOpenQueue = { showQueue = true },
                    artShape = artShape,
                    swipeArtwork = swipeArtwork,
                    showVolumeSlider = showVolumeSlider,
                    playerSlideGestures = playerSlideGestures,
                    expandProgress = { if (plainPlayer) 1f else playerProgress.value },
                    plainPlayerTransition = plainPlayer,
                    onPullDrag = onPlayerPullDrag,
                    onPullRelease = onPlayerPullRelease
                )
            }
        }
    }
    }

    if (showQueue) {
        QueueScreen(
                    state = playerState,
                    controller = vm.player,
                    onBack = { showQueue = false },
                    onAddToPlaylist = { songId ->
                        val song = vm.songById(songId)
                        if (song != null) addToPlaylistSong = song
                        else toast("Song is not in your library")
                    },
                    onEditTags = { songId ->
                        val song = vm.songById(songId)
                        if (song != null) tagSong = song
                        else toast("Song is not in your library")
                    },
                    onSaveQueueAsPlaylist = { name ->
                        val byId = songs.associateBy { it.id }
                        val queueSongs = playerState.queue
                            .mapNotNull { byId[it.songId] }
                        if (queueSongs.isEmpty()) {
                            toast("Nothing in the queue to save")
                        } else {
                            vm.importPlaylist(name, queueSongs) // whole queue, order + duplicates kept
                            toast(
                                "Saved ${queueSongs.size} songs " +
                                    "to \u201c$name\u201d"
                            )
                        }
                    }
                )
    }

    pendingDuplicate?.let { (message, action) ->
        AlertDialog(
            onDismissRequest = { pendingDuplicate = null },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            title = { Text("Already in queue") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDuplicate = null
                    action()
                }) { Text("Add anyway") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDuplicate = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // ---- Song options sheet --------------------------------------------------
    menuSong?.let { song ->
        ModalBottomSheet(
            onDismissRequest = { menuSong = null },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AlbumArt(song.artwork, 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(song.title, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            "${song.artist} • ${song.album}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
                MenuRow(Icons.Filled.PlayArrow, "Play only this song") {
                    menuSong = null
                    play(listOf(song), 0, false, "Single song")
                    openPlayer()
                }
                MenuRow(Icons.Filled.SkipNext, "Play next") {
                    menuSong = null
                    val action = {
                        vm.player.playNext(song)
                        toast("Playing next: ${song.title}")
                    }
                    if (isAlreadyInQueue(
                            playerState.queue.map { it.songId }, song.id
                        )
                    ) {
                        pendingDuplicate =
                            "\u201c${song.title}\u201d is already in " +
                                "the queue. Add it again?" to action
                    } else action()
                }
                MenuRow(Icons.AutoMirrored.Filled.QueueMusic, "Add to queue") {
                    menuSong = null
                    val action = {
                        vm.player.addToQueue(song)
                        toast("Added to queue")
                    }
                    if (isAlreadyInQueue(
                            playerState.queue.map { it.songId }, song.id
                        )
                    ) {
                        pendingDuplicate =
                            "\u201c${song.title}\u201d is already in " +
                                "the queue. Add it again?" to action
                    } else action()
                }
                MenuRow(Icons.AutoMirrored.Filled.PlaylistAdd, "Add to playlist") {
                    menuSong = null; addToPlaylistSong = song
                }
                MenuRow(
                    if (song.id in favoriteIds) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    if (song.id in favoriteIds) "Remove from Liked songs" else "Add to Liked songs"
                ) {
                    val wasLiked = song.id in favoriteIds
                    menuSong = null; vm.toggleFavorite(song)
                    toast(
                        if (wasLiked) "Removed from Liked songs"
                        else "Added to Liked songs — find it in Playlists"
                    )
                }
                MenuRow(Icons.Filled.Album, "Go to album") {
                    menuSong = null
                    vm.albums(songs).firstOrNull { it.id == song.albumId && it.name == song.album }
                        ?.let { detail = Detail.AlbumDetail(it.id, it.name) }
                }
                MenuRow(Icons.Filled.Person, "Go to artist") {
                    menuSong = null
                    vm.artists(songs).firstOrNull { it.name == song.artist }
                        ?.let { detail = Detail.ArtistDetail(it.name) }
                }
                MenuRow(Icons.Filled.Share, "Share") {
                    menuSong = null; shareSong(song)
                }
                MenuRow(Icons.Filled.Edit, "Edit tags") {
                    menuSong = null; tagSong = song
                }
                MenuRow(Icons.Filled.Info, "Song details") {
                    menuSong = null; detailsSong = song
                }
                MenuRow(Icons.Filled.Delete, "Delete from device") {
                    menuSong = null; deleteSong(song)
                }
            }
        }
    }

    // ---- Add to playlist -------------------------------------------------------
    addToPlaylistSong?.let { song ->
        ModalBottomSheet(
            onDismissRequest = { addToPlaylistSong = null },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                Text(
                    "Add to playlist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                if (playlists.isEmpty()) {
                    Text(
                        "You have no playlists yet.",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                playlists.forEach { playlist: PlaylistUi ->
                    ListItem(
                        headlineContent = { Text(playlist.name) },
                        supportingContent = { Text("${playlist.songs.size} songs") },
                        leadingContent = {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .clickable {
                                vm.addToPlaylist(playlist.id, song)
                                toast("Added to \u201c${playlist.name}\u201d")
                                addToPlaylistSong = null
                            }
                    )
                }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Button(
                        onClick = {
                            newPlaylistSong = song
                            addToPlaylistSong = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("New playlist with this song")
                    }
                }
            }
        }
    }

    // ---- Batch delete confirmation -----------------------------------------
    pendingBatchDelete?.let { deleting ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingBatchDelete = null },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            title = {
                Text(
                    if (deleting.size == 1) "Delete this song?"
                    else "Delete ${deleting.size} songs?"
                )
            },
            text = {
                Text(
                    "The selected " +
                        (if (deleting.size == 1) "file" else "files") +
                        " will be deleted from this device. " +
                        "Android will ask you to confirm once more. " +
                        "This cannot be undone."
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(
                    onClick = {
                        pendingBatchDelete = null
                        exitSelection()
                        deleteSongs(deleting)
                    }
                ) {
                    Text(
                        "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(
                    onClick = { pendingBatchDelete = null }
                ) { Text("Cancel") }
            }
        )
    }

    // ---- Add whole folder/album/artist to playlist -----------------------
    addAllToPlaylist?.let { (heading, suggestedName, groupSongs) ->
        ModalBottomSheet(
            onDismissRequest = { addAllToPlaylist = null },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(Modifier.fillMaxWidth().padding(bottom = 28.dp)) {
                Text(
                    "Add to playlist",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
                Text(
                    heading,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (playlists.isEmpty()) {
                    Text(
                        "You have no playlists yet.",
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                // User playlists only: Liked songs and the smart
                // lists (Most/Recently played) are never targets.
                Column(Modifier.fillMaxWidth().heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                playlists.forEach { playlist: PlaylistUi ->
                    ListItem(
                        headlineContent = { Text(playlist.name) },
                        supportingContent = { Text("${playlist.songs.size} songs") },
                        leadingContent = {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null)
                        },
                        modifier = Modifier.fillMaxWidth()
                            .padding(horizontal = 4.dp)
                            .clickable {
                                addAllToPlaylist = null
                                vm.addSongsToPlaylist(
                                    playlist.id, groupSongs
                                ) { result ->
                                    toast(
                                        bulkPlaylistAddMessage(
                                            result.songIdsToAdd.size,
                                            result.skippedCount,
                                            playlist.name
                                        )
                                    )
                                }
                            }
                    )
                }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                    Button(
                        onClick = {
                            newPlaylistSongs = suggestedName to groupSongs
                            addAllToPlaylist = null
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("New playlist with these songs")
                    }
                }
            }
        }
    }

    newPlaylistSongs?.let { (sourceName, groupSongs) ->
        NameDialog(
            title = "New playlist",
            initial = sourceName,
            confirmLabel = "Create",
            onDismiss = { newPlaylistSongs = null },
            onConfirm = { name ->
                vm.createPlaylistWithSongs(name, groupSongs) { result ->
                    toast(
                        bulkPlaylistAddMessage(
                            result.songIdsToAdd.size,
                            result.skippedCount,
                            name.trim()
                        )
                    )
                }
                newPlaylistSongs = null
            }
        )
    }

    newPlaylistSong?.let { song ->
        NameDialog(
            title = "New playlist",
            initial = "",
            confirmLabel = "Create",
            onDismiss = { newPlaylistSong = null },
            onConfirm = { name ->
                vm.createPlaylist(name, song)
                toast("Playlist “$name” created")
                newPlaylistSong = null
            }
        )
    }

    // ---- Tag editor (1.9.0) ---------------------------------------------------
    tagSong?.let { song ->
        TagEditorDialog(
            song = song,
            onDismiss = { tagSong = null },
            onSaved = { title, artist, album, warning ->
                vm.onTagsSaved(song, title, artist, album)
                tagSong = null
                toast(warning ?: "Tags saved")
            },
            onError = { message -> toast(message) }
        )
    }

    // ---- Song details -----------------------------------------------------------
    detailsSong?.let { song ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { detailsSong = null },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            title = { Text(song.title) },
            text = {
                Column {
                    DetailLine("Artist", song.artist)
                    DetailLine("Album", song.album)
                    if (song.track > 0) DetailLine(
                        "Track",
                        if (song.disc > 1) {
                            "Disc ${song.disc} \u2022 ${song.track}"
                        } else song.track.toString()
                    )
                    if (song.year > 0) DetailLine("Year", song.year.toString())
                    song.genre?.let { DetailLine("Genre", it) }
                    DetailLine("Duration", formatDuration(song.durationMs))
                    DetailLine("Size", formatSize(song.sizeBytes))
                    DetailLine("Folder", song.folder)
                    song.mimeType?.let { DetailLine("Format", it) }
                    if (song.dateAddedSec > 0) {
                        DetailLine(
                            "Added",
                            DateFormat.getDateInstance().format(Date(song.dateAddedSec * 1000))
                        )
                    }
                    song.path?.let { DetailLine("Path", it) }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { detailsSong = null }) {
                    Text("Close")
                }
            }
        )
    }
}

@Composable
private fun DetailHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun MenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { Icon(icon, contentDescription = null) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)
            .clickable { onClick() }
    )
}

@Composable
private fun DetailLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(84.dp)
        )
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(dynamicBackgroundBrush()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.LibraryMusic,
            contentDescription = null,
            modifier = Modifier.size(84.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "Welcome to Music",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            "Music plays the music already stored on your phone — MP3, FLAC, " +
                "M4A, OGG and WAV — completely offline.\n\n" +
                "To find your songs, Android needs your permission to read audio files. " +
                "Nothing is uploaded anywhere; your library, playlists and favourites " +
                "stay on this device.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onGrant, modifier = Modifier.fillMaxWidth()) {
            Text("Allow access to my music")
        }
    }
}

/** Tag save failed; [recoverable] carries the API 29 consent
 *  intent when Android offers one, [fileSaved] says the MP3 file
 *  itself was already written before the failure. */
private class TagSaveFailure(
    message: String,
    val recoverable: RecoverableSecurityException? = null,
    val fileSaved: Boolean = false
) : Exception(message)

/**
 * Write tags and update the MediaStore row, honestly: returns a
 * warning when the MP3 file was saved but the library row could
 * not be updated, null on full success, and throws
 * [TagSaveFailure] when nothing (or only the file, with an API 29
 * consent retry available) was saved. A MediaStore update that
 * touches 0 rows or throws is never reported as success.
 * Runs on the caller's IO dispatcher.
 */
private fun saveTags(
    context: android.content.Context,
    song: Song,
    isMp3: Boolean,
    title: String,
    artist: String,
    album: String,
    cover: ByteArray?
): String? {
    var fileSaved = false
    try {
        if (isMp3) {
            com.localwave.player.data.TagEditor.writeMp3Tags(
                context, song, title, artist, album, cover
            )
            fileSaved = true
        }
        // Update MediaStore display fields so lists refresh even
        // before a rescan. For non-MP3 this is the whole save.
        val values = android.content.ContentValues().apply {
            put(MediaStore.Audio.Media.TITLE, title.trim())
            put(MediaStore.Audio.Media.ARTIST, artist.trim())
            put(MediaStore.Audio.Media.ALBUM, album.trim())
        }
        val rows = try {
            context.contentResolver.update(song.uri, values, null, null)
        } catch (e: SecurityException) {
            throw e // outer catch: consent retry / plain message
        } catch (e: Exception) {
            if (fileSaved) return LIBRARY_UPDATE_WARNING
            throw TagSaveFailure(
                "Could not update this song in the library. " +
                    "Tags were not saved."
            )
        }
        if (rows <= 0) {
            if (fileSaved) return LIBRARY_UPDATE_WARNING
            throw TagSaveFailure(
                "Could not update this song in the library. " +
                    "Tags were not saved."
            )
        }
        return null
    } catch (e: RecoverableSecurityException) {
        // API 29: Android offers a one-time consent dialog.
        throw TagSaveFailure(
            "Permission to edit this file was not given",
            recoverable = e,
            fileSaved = fileSaved
        )
    } catch (e: SecurityException) {
        if (fileSaved) return LIBRARY_UPDATE_WARNING
        throw TagSaveFailure(
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                "Editing tags of files Music does not own is not " +
                    "supported on this Android version. " +
                    "Tags were not saved."
            } else {
                "Permission to edit this file was not given. " +
                    "Tags were not saved."
            }
        )
    }
}

private const val LIBRARY_UPDATE_WARNING =
    "Tags saved in the file, but the library could not be updated"

/**
 * Tag editor (1.9.0): title/artist/album/cover.
 * MP3 files get real ID3v2 writing; other formats update the
 * MediaStore display fields only and say so plainly. Android
 * write consent (API 30+) is requested before touching the file.
 */
@Composable
private fun TagEditorDialog(
    song: Song,
    onDismiss: () -> Unit,
    // Fourth value: warning when the file saved but the library
    // row did not (null = fully saved).
    onSaved: (String, String, String, String?) -> Unit,
    onError: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(song.id) { mutableStateOf(cleanTagField(song.title)) }
    var artist by remember(song.id) { mutableStateOf(cleanTagField(song.artist)) }
    var album by remember(song.id) { mutableStateOf(cleanTagField(song.album)) }
    var cover by remember(song.id) { mutableStateOf<ByteArray?>(null) }
    var saving by remember { mutableStateOf(false) }
    val isMp3 = com.localwave.player.data.TagEditor.isMp3(song)

    // Assigned once the consent launcher exists below; doSave
    // (declared first, as the launcher callback calls it) uses
    // this to launch the API 29 recoverable-consent intent.
    var launchRecoverableConsent:
        (RecoverableSecurityException) -> Unit = {}
    fun doSave(afterConsent: Boolean = false) {
        saving = true
        scope.launch {
            val result = runCatching {
                kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.IO
                ) {
                    saveTags(
                        context, song, isMp3,
                        title, artist, album, cover
                    )
                }
            }
            saving = false
            val failure = result.exceptionOrNull()
            when {
                result.isSuccess ->
                    onSaved(title, artist, album, result.getOrNull())
                // API 29: ask once via the recoverable-consent
                // intent, then retry the whole save (rewriting
                // the MP3 is idempotent). Never loop on it.
                failure is TagSaveFailure &&
                    failure.recoverable != null && !afterConsent ->
                    launchRecoverableConsent(failure.recoverable)
                failure is TagSaveFailure && failure.fileSaved ->
                    onSaved(
                        title, artist, album, LIBRARY_UPDATE_WARNING
                    )
                else -> onError(
                    failure?.message ?: "Could not save tags"
                )
            }
        }
    }

    val consentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            doSave(afterConsent = true)
        } else onError("Permission to edit this file was not given")
    }
    launchRecoverableConsent = { error ->
        runCatching {
            consentLauncher.launch(
                IntentSenderRequest.Builder(
                    error.userAction.actionIntent.intentSender
                ).build()
            )
        }.onFailure {
            onError("Permission to edit this file was not given")
        }
    }
    val coverLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.IO
                ) {
                    // Bounded stream read + PNG/JPEG check;
                    // failures carry a plain message to show.
                    runCatching { readCoverImage(context, uri) }
                }
                result.onSuccess { cover = it }
                    .onFailure {
                        onError(
                            it.message
                                ?: "Could not read that cover image"
                        )
                    }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dynamicContainerColor(
            MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        title = { Text("Edit tags") },
        text = {
            // Long values wrap and stay reachable instead of
            // scrolling sideways out of sight. Each field is
            // capped at four lines and the whole dialog body
            // scrolls within a bounded height (small screens).
            Column(
                Modifier.fillMaxWidth().heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                androidx.compose.material3.OutlinedTextField(
                    value = title,
                    onValueChange = { title = cleanTagField(it) },
                    label = { Text("Title") }, maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = cleanTagField(it) },
                    label = { Text("Artist") }, maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = album,
                    onValueChange = { album = cleanTagField(it) },
                    label = { Text("Album") }, maxLines = 4,
                    keyboardOptions = KeyboardOptions(
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                if (isMp3) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = {
                            runCatching {
                                coverLauncher.launch(arrayOf("image/*"))
                            }.onFailure {
                                onError("No image picker app was found")
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (cover == null) "Choose cover image"
                            else "Cover chosen (${cover!!.size / 1024} KB)"
                        )
                    }
                    Text(
                        "MP3: tags and cover are written into the file. " +
                            "Android may ask permission first.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        "This format: title, artist and album are " +
                            "updated in the library. Writing tags and " +
                            "cover into ${song.mimeType ?: "this"} files " +
                            "is not supported yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !saving && title.isNotBlank(),
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        runCatching {
                            val pending = MediaStore.createWriteRequest(
                                context.contentResolver, listOf(song.uri)
                            )
                            consentLauncher.launch(
                                IntentSenderRequest.Builder(
                                    pending.intentSender
                                ).build()
                            )
                        }.onFailure {
                            // Never save without the consent we
                            // just failed to ask for.
                            onError(
                                "Could not ask permission to edit " +
                                    "this file. Tags were not saved."
                            )
                        }
                    } else doSave()
                }
            ) { Text(if (saving) "Saving…" else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/** Retryable library-scan error dialog (P3, 2.0.30). */
@Composable
private fun LibraryErrorDialog(
    message: String,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Library scan failed") },
        text = { Text(message) },
        confirmButton = {
            Button(onClick = onRetry) { Text("Retry") }
        },
        dismissButton = {
            Button(onClick = onDismiss) { Text("Dismiss") }
        }
    )
}
