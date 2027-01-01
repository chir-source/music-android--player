package com.localwave.player.ui

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import androidx.compose.foundation.Image
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlaylistRemove
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.localwave.player.data.Album
import com.localwave.player.data.ArtworkSource
import com.localwave.player.data.SongArtworkLoader
import com.localwave.player.data.Artist
import com.localwave.player.data.Folder
import com.localwave.player.data.Song
import com.localwave.player.data.SortOrder
import com.localwave.player.data.sortedFolders
import com.localwave.player.data.sortedArtists
import com.localwave.player.data.sortedAlbums
import com.localwave.player.data.PlaylistSortOrder
import com.localwave.player.data.FolderSortOrder
import com.localwave.player.data.ArtistSortOrder
import com.localwave.player.data.AlbumSortOrder
import com.localwave.player.data.ThemeMode
import com.localwave.player.data.sortedBy
import com.localwave.player.util.M3uLibrarySong
import com.localwave.player.util.decodeM3uBytes
import com.localwave.player.util.formatDuration
import com.localwave.player.util.formatTotalDuration
import com.localwave.player.util.m3uEntryLabel
import com.localwave.player.util.matchM3uEntries
import com.localwave.player.util.parseM3u
import com.localwave.player.util.playlistNameFromFileName
import com.localwave.player.util.PLAYLIST_KEY_LIKED
import com.localwave.player.util.PLAYLIST_KEY_MOST
import com.localwave.player.util.PLAYLIST_KEY_RECENT
import com.localwave.player.util.PLAYLIST_KEY_ADDED
import com.localwave.player.util.PLAYLIST_IMPORT_MIME_TYPES
import com.localwave.player.util.isPlaylistFileName
import com.localwave.player.util.looksLikePlaylistContent
import com.localwave.player.util.pinnedPlaylistOrder
import com.localwave.player.util.settingsSectionVisible
import com.localwave.player.util.movePlaylistEntry
import com.localwave.player.util.playlistEntryOrder
import com.localwave.player.util.playlistRowHeightDp
import com.localwave.player.util.playlistGridDragCrossing
import com.localwave.player.util.albumGridColumns
import com.localwave.player.util.appVersionLabel
import com.localwave.player.util.collageCoverKeys
import com.localwave.player.util.queueDragCrossing
import com.localwave.player.util.queueEdgeScrollSpeedPxPerSec
import com.localwave.player.util.selectionKey
import com.localwave.player.util.userPlaylistIdFromKey
import com.localwave.player.util.uniquePlaylistName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// Shared pieces
// ---------------------------------------------------------------------------

@Composable
fun AlbumArt(
    artwork: ArtworkSource?,
    size: Dp,
    modifier: Modifier = Modifier,
    corner: Dp = 10.dp,
    round: Boolean = false,
    // Fill the caller's box instead of the fixed [size] (album
    // grid: the cell is a perfect square via aspectRatio(1f), and
    // the artwork must be exactly that square, crop-filled).
    // Without this, .size(400.dp) overrode fillMaxSize and the
    // thumbnail overflowed its cell instead of being square.
    fill: Boolean = false,
    // Previous song's cover, shown only while this song's cover is
    // still extracting. AnimatedContent creates a fresh AlbumArt for
    // the incoming song, so without this (and adjacent prefetch) the
    // placeholder flashed during the slide (1.5.6 recording).
    holdBitmap: Bitmap? = null
) {
    Box(
        modifier = modifier
            .then(if (fill) Modifier.fillMaxSize() else Modifier.size(size))
            .clip(if (round) CircleShape else RoundedCornerShape(corner))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            Icons.Filled.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.size(size * 0.45f)
        )
        run {
            val load = rememberSongArtKeyed(artwork, artTargetPx(size))
            // Own cover when ready; previous cover only while still
            // extracting; placeholder only for genuinely no art.
            val bitmap = load.bitmap ?: if (!load.finished) holdBitmap else null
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
}


/** Decode bucket for an artwork slot: lists 256, cards 512, player 1024. */
internal fun artTargetPx(size: Dp): Int = when {
    // 1.9.9: player cover capped at 512px (was 1024). On a phone
    // the cover slot is ~330dp; 512px is still sharp and uses a
    // quarter of the bitmap/texture memory.
    size >= 100.dp -> 512
    else -> 256
}

/** One artwork load, tagged with the song identity it belongs to. */
internal data class ArtworkLoad(
    val key: String?,
    val bitmap: Bitmap?,
    val finished: Boolean
)

@Composable
internal fun rememberSongArt(artwork: ArtworkSource?, targetPx: Int): Bitmap? =
    rememberSongArtKeyed(artwork, targetPx).bitmap

/**
 * Per-song artwork (embedded cover first, shared album art fallback),
 * tagged with the song identity it belongs to.
 *
 * The tag matters: produceState keeps its previous value while a new
 * cover loads, so callers that cache per-song results (the dynamic
 * background colour) must be able to tell "bitmap for this song" from
 * "previous song's bitmap still showing" — two songs can share an
 * album tag yet embed different covers. [ArtworkLoad.finished] tells
 * "still loading" apart from "this song genuinely has no art".
 */
@Composable
internal fun rememberSongArtKeyed(
    artwork: ArtworkSource?,
    targetPx: Int
): ArtworkLoad {
    val context = LocalContext.current
    val key = artwork?.identityKey
    val state = produceState(
        initialValue = ArtworkLoad(
            key,
            SongArtworkLoader.peek(artwork, targetPx),
            SongArtworkLoader.peek(artwork, targetPx) != null ||
                SongArtworkLoader.isKnownNoArt(artwork)
        ),
        key, targetPx
    ) {
        if (artwork == null || key == null) {
            value = ArtworkLoad(null, null, finished = true)
        } else if (value.key != key || !value.finished) {
            val cached = SongArtworkLoader.peek(artwork, targetPx)
            if (cached != null) {
                value = ArtworkLoad(key, cached, finished = true)
            } else if (SongArtworkLoader.isKnownNoArt(artwork)) {
                value = ArtworkLoad(key, null, finished = true)
            } else {
                val loaded = SongArtworkLoader.load(context, artwork, targetPx)
                // Only publish for the song still being asked for; a slow
                // extraction for a skipped song must not overwrite it.
                value = ArtworkLoad(key, loaded, finished = true)
            }
        }
    }
    return state.value
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SongRow(
    song: Song,
    isCurrent: Boolean,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
    modifier: Modifier = Modifier,
    leadingNumber: Int? = null,
    // Batch selection (1.6.5): long-press enters selection mode;
    // in that mode taps toggle and a checkbox shows the state.
    selectionMode: Boolean = false,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    ListItem(
        modifier = modifier.combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick
        ),
        colors = if (selected) {
            ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
                    .copy(alpha = 0.55f)
            )
        } else {
            ListItemDefaults.colors()
        },
        headlineContent = {
            Text(
                song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface
            )
        },
        supportingContent = {
            Text(
                "${song.artist} • ${song.album}",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingContent = {
            if (selectionMode) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = selected,
                        onCheckedChange = { onClick() }
                    )
                    AlbumArt(song.artwork, 48.dp)
                }
            } else if (leadingNumber != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        leadingNumber.toString(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.width(28.dp)
                    )
                    AlbumArt(song.artwork, 48.dp)
                }
            } else {
                AlbumArt(song.artwork, 52.dp)
            }
        },
        trailingContent = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isFavorite) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = "Favourite",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    formatDuration(song.durationMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!selectionMode) {
                    IconButton(onClick = onMenu) {
                        Icon(Icons.Filled.MoreVert, contentDescription = "Song options")
                    }
                }
            }
        }
    )
}

@Composable
fun SectionTitle(title: String, modifier: Modifier = Modifier) {
    Text(
        title,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        modifier = modifier.padding(horizontal = 16.dp, vertical = 10.dp)
    )
}

@Composable
fun EmptyState(title: String, message: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Filled.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        )
        Spacer(Modifier.height(16.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Batch-selection state handed to a song list screen. Null (the
 * default) disables selection on that screen. [bar] is rendered by
 * the screen above its list and receives the displayed songs, so
 * the caller can compute the selected songs in displayed order.
 */
class SongSelection(
    val active: Boolean,
    val selectedKeys: Set<String>,
    val onToggle: (Int, Song) -> Unit,
    val onLongPress: (Int, Song) -> Unit,
    val bar: @Composable (List<Song>) -> Unit
)

/**
 * Selection action bar: count, Select all, Clear, close (X), and
 * the batch actions as a horizontally scrolling row of labelled
 * buttons. Actions are disabled when nothing is selected.
 * [onRemoveFromPlaylist] is only passed inside a user playlist.
 */
@Composable
fun SelectionActionBar(
    selectedCount: Int,
    totalCount: Int,
    onSelectAll: () -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onAddToQueue: () -> Unit,
    onPlayNext: () -> Unit,
    onFavorite: () -> Unit,
    onRemoveFromPlaylist: (() -> Unit)?,
    onDelete: () -> Unit
) {
    Surface(
        color = dynamicContainerColor(
            MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Exit selection")
                }
                Text(
                    "$selectedCount selected",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onSelectAll,
                    enabled = selectedCount < totalCount
                ) { Text("Select all") }
                TextButton(
                    onClick = onClear,
                    enabled = selectedCount > 0
                ) { Text("Clear") }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val enabled = selectedCount > 0
                TextButton(onClick = onAddToPlaylist, enabled = enabled) {
                    Icon(
                        Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(4.dp)); Text("Add to playlist")
                }
                TextButton(onClick = onAddToQueue, enabled = enabled) {
                    Icon(
                        Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(4.dp)); Text("Add to queue")
                }
                TextButton(onClick = onPlayNext, enabled = enabled) {
                    Icon(Icons.Filled.SkipNext, contentDescription = null)
                    Spacer(Modifier.width(4.dp)); Text("Play next")
                }
                TextButton(onClick = onFavorite, enabled = enabled) {
                    Icon(Icons.Filled.Favorite, contentDescription = null)
                    Spacer(Modifier.width(4.dp)); Text("Favourite")
                }
                if (onRemoveFromPlaylist != null) {
                    TextButton(
                        onClick = onRemoveFromPlaylist, enabled = enabled
                    ) {
                        Icon(
                            Icons.Filled.PlaylistRemove,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("Remove from playlist")
                    }
                }
                TextButton(onClick = onDelete, enabled = enabled) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Delete",
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Home
// ---------------------------------------------------------------------------

@Composable
fun HomeScreen(
    songs: List<Song>,
    favorites: List<Song>,
    recentlyPlayed: List<Song>,
    continueListening: List<ContinueItem>,
    onContinue: (ContinueItem) -> Unit,
    mostPlayed: List<Song>,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    onPlay: (List<Song>, Int, Boolean, String) -> Unit,
    onMenu: (Song) -> Unit,
    // Kept for call-site compatibility; the banner no longer shows a
    // Folders button now that Folders has its own bottom tab (1.6.2).
    onOpenFolders: () -> Unit = {},
    onOpenFavorites: () -> Unit = {}
) {
    if (songs.isEmpty()) {
        EmptyState(
            "No music found",
            "Copy some MP3, FLAC, M4A, OGG or WAV files to this phone, then tap Refresh. Music plays everything offline — no account, no internet needed."
        )
        return
    }
    val recentlyAdded = remember(songs) { songs.sortedBy(SortOrder.DATE_ADDED).take(20) }
    val albumCount = remember(songs) { songs.map { it.albumId }.distinct().size }
    val artistCount = remember(songs) { songs.map { it.artist }.distinct().size }
    val totalDuration = remember(songs) { songs.sumOf { it.durationMs } }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            // No banner card (1.6.2): Home starts with the sections
            // below. Library stats are one small line and Shuffle
            // all is a compact button; Folders has its own tab now.
            Row(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${songs.size} songs • $albumCount albums • " +
                        "$artistCount artists • " +
                        formatTotalDuration(totalDuration),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = { onPlay(songs, 0, true, "All songs") },
                    contentPadding = PaddingValues(
                        horizontal = 16.dp, vertical = 10.dp
                    )
                ) {
                    Icon(
                        Icons.Filled.Shuffle, contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Shuffle all", fontWeight = FontWeight.Bold)
                }
            }
        }

        if (continueListening.isNotEmpty()) {
            item { SectionTitle("Continue listening") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(continueListening, key = { it.song.id }) { item ->
                        Column(
                            Modifier.width(128.dp).clickable { onContinue(item) }
                        ) {
                            AlbumArt(item.song.artwork, 128.dp, corner = 14.dp)
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = {
                                    if (item.durationMs > 0) {
                                        (item.positionMs.toFloat() / item.durationMs)
                                            .coerceIn(0f, 1f)
                                    } else 0f
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(item.song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Resume at " + formatDuration(item.positionMs) +
                                    " of " + formatDuration(item.durationMs),
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (recentlyPlayed.isNotEmpty()) {
            item { SectionTitle("Recently played") }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(recentlyPlayed.take(15), key = { it.id }) { song ->
                        Column(
                            Modifier.width(128.dp).clickable {
                                onPlay(recentlyPlayed, recentlyPlayed.indexOf(song), false, "Recently played")
                            }
                        ) {
                            AlbumArt(song.artwork, 128.dp, corner = 14.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall)
                            Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        item {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SectionTitle("Liked songs")
                if (favorites.isNotEmpty()) {
                    TextButton(onClick = onOpenFavorites) { Text("See all") }
                }
            }
        }
        if (favorites.isEmpty()) {
            item {
                Text(
                    "Tap the heart on any song and it will be saved here.",
                    modifier = Modifier.padding(horizontal = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(favorites.take(5), key = { "fav-${it.id}" }) { song ->
                SongRow(
                    song, song.id == currentSongId, true,
                    onClick = { onPlay(favorites, favorites.indexOf(song), false, "Liked songs") },
                    onMenu = { onMenu(song) }
                )
            }
        }

        if (mostPlayed.isNotEmpty()) {
            item { SectionTitle("Most played") }
            itemsIndexed(mostPlayed.take(5), key = { _, s -> "most-${s.id}" }) { index, song ->
                SongRow(
                    song, song.id == currentSongId, song.id in favoriteIds,
                    onClick = { onPlay(mostPlayed, index, false, "Most played") },
                    onMenu = { onMenu(song) },
                    leadingNumber = index + 1
                )
            }
        }

        item { SectionTitle("Recently added") }
        items(recentlyAdded, key = { "added-${it.id}" }) { song ->
            SongRow(
                song, song.id == currentSongId, song.id in favoriteIds,
                onClick = { onPlay(recentlyAdded, recentlyAdded.indexOf(song), false, "Recently added") },
                onMenu = { onMenu(song) }
            )
        }
    }
}

// ---------------------------------------------------------------------------
// Songs / Albums / Artists / Folders / Playlists
// ---------------------------------------------------------------------------

@Composable
private fun <T> SortMenu(
    options: List<T>, selected: T, label: (T) -> String,
    contentDescription: String, onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = contentDescription)
        }
        DropdownMenu(
            expanded = expanded, onDismissRequest = { expanded = false },
            containerColor = dynamicContainerColor(MaterialTheme.colorScheme.surfaceContainer)
        ) {
            Text("Sort by", style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(label(option)) },
                    leadingIcon = { if (option == selected) Icon(Icons.Filled.Check, null) },
                    onClick = { onSelect(option); expanded = false }
                )
            }
        }
    }
}

@Composable
fun SongsScreen(
    songs: List<Song>,
    sortOrder: SortOrder,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    onSortChange: (SortOrder) -> Unit,
    onPlay: (List<Song>, Int, Boolean, String) -> Unit,
    onMenu: (Song) -> Unit,
    selection: SongSelection? = null
) {
    val sorted = remember(songs, sortOrder) { songs.sortedBy(sortOrder) }
    var sortMenu by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${sorted.size} songs", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            Row {
                IconButton(onClick = { if (sorted.isNotEmpty()) onPlay(sorted, 0, true, "Songs") }) {
                    Icon(Icons.Filled.Shuffle, contentDescription = "Shuffle all songs")
                }
                Box {
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort songs")
                    }
                    DropdownMenu(
                                expanded = sortMenu,
                                onDismissRequest = { sortMenu = false },
                                containerColor = dynamicContainerColor(
                                    MaterialTheme.colorScheme.surfaceContainer
                                )
                            ) {
                        Text("Sort by", style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
                        SortOrder.entries.forEach { order ->
                            DropdownMenuItem(
                                text = { Text(order.label) },
                                leadingIcon = {
                                    if (order == sortOrder) Icon(Icons.Filled.Check, null)
                                },
                                onClick = { onSortChange(order); sortMenu = false }
                            )
                        }
                    }
                }
            }
        }
        if (selection?.active == true) selection.bar(sorted)
        if (sorted.isEmpty()) {
            EmptyState("No songs", "No audio files were found on this device yet.")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(sorted, key = { _, s -> s.id }) { index, song ->
                    SongRow(
                        song, song.id == currentSongId, song.id in favoriteIds,
                        onClick = {
                            if (selection?.active == true) {
                                selection.onToggle(index, song)
                            } else onPlay(sorted, index, false, "Songs")
                        },
                        onMenu = { onMenu(song) },
                        selectionMode = selection?.active == true,
                        selected = selection != null &&
                            selectionKey(index, song.id) in selection.selectedKeys,
                        onLongClick = selection?.let {
                            { it.onLongPress(index, song) }
                        }
                    )
                }
            }
        }
    }
}

/**
 * Overflow (\u22ee) menu for an album/artist/folder row or card:
 * currently one action, "Add to playlist" for the whole group
 * (1.6.5). [contentDescription] names the group for accessibility.
 */
@Composable
private fun GroupOverflowMenu(
    contentDescription: String,
    onAddToPlaylist: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        if (compact) {
            // 1.6.7: small subtle circle on album covers — the
            // 40dp touch target stays, the visible disc is
            // only 28dp and semi-transparent so it no longer
            // covers the cover corner.
            IconButton(
                onClick = { expanded = true },
                modifier = Modifier.size(40.dp)
            ) {
                Box(
                    Modifier.size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.MoreVert,
                        contentDescription = contentDescription,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            IconButton(onClick = { expanded = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = contentDescription)
            }
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Add to playlist") },
                leadingIcon = {
                    Icon(
                        Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null
                    )
                },
                onClick = {
                    expanded = false
                    onAddToPlaylist()
                }
            )
        }
    }
}

@Composable
fun AlbumsScreen(
    albums: List<Album>,
    onOpen: (Album) -> Unit,
    onAddToPlaylist: ((Album) -> Unit)? = null,
    // Hoisted by MainActivity (2.0.20): detail replaces the tab
    // pager, disposing this screen; states held at the root keep
    // the scroll position (and grid/sort choice, so the restored
    // index is the same album) for Back.
    gridState: LazyGridState = rememberLazyGridState(),
    listState: LazyListState = rememberLazyListState(),
    gridViewState: androidx.compose.runtime.MutableState<Boolean>? = null,
    sortOrderState: androidx.compose.runtime.MutableState<AlbumSortOrder>? = null
) {
    if (albums.isEmpty()) {
        EmptyState("No albums", "Albums from your music files will appear here.")
        return
    }
    // True grid by default (1.6.8): fixed 2 columns portrait,
    // 3 on wide/landscape, square thumbnails; toggle for list.
    val gridViewHolder = gridViewState ?: rememberSaveable(key = "albums_grid_view_fallback") { mutableStateOf(true) }
    var gridView by gridViewHolder
    val sortOrderHolder = sortOrderState ?: rememberSaveable(key = "albums_sort_fallback") { mutableStateOf(AlbumSortOrder.NAME) }
    var sortOrder by sortOrderHolder
    val sortedAlbums = remember(albums, sortOrder) { albums.sortedAlbums(sortOrder) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("${albums.size} albums",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            Row {
            SortMenu(AlbumSortOrder.entries, sortOrder, { it.label }, "Sort albums") { sortOrder = it }
            IconButton(onClick = { gridView = !gridView }) {
                Icon(
                    if (gridView) Icons.AutoMirrored.Filled.ViewList
                    else Icons.Filled.GridView,
                    contentDescription = if (gridView) "List view" else "Grid view"
                )
            }
            }
        }
        if (gridView) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Fixed(albumGridColumns(maxWidth.value)),
                    contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(sortedAlbums, key = { "${it.id}-${it.name}" }) { album ->
                        Column(Modifier.clickable { onOpen(album) }) {
                            Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
                                AlbumArt(album.artwork, 400.dp, corner = 14.dp, fill = true)
                                if (onAddToPlaylist != null) {
                                    GroupOverflowMenu(
                                        contentDescription = "Album options",
                                        onAddToPlaylist = { onAddToPlaylist(album) },
                                        compact = true,
                                        modifier = Modifier.align(Alignment.TopEnd).padding(2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(album.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold)
                            Text("${album.artist} • ${album.songs.size} songs",
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(sortedAlbums, key = { "${it.id}-${it.name}" }) { album ->
                    ListItem(
                        modifier = Modifier.clickable { onOpen(album) },
                        headlineContent = { Text(album.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = { Text("${album.artist} • ${album.songs.size} songs", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingContent = { AlbumArt(album.artwork, 56.dp, corner = 8.dp) },
                        trailingContent = {
                            if (onAddToPlaylist != null) {
                                GroupOverflowMenu(
                                    contentDescription = "Album options",
                                    onAddToPlaylist = { onAddToPlaylist(album) }
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ArtistsScreen(
    artists: List<Artist>,
    onOpen: (Artist) -> Unit,
    onAddToPlaylist: ((Artist) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    sortOrderState: androidx.compose.runtime.MutableState<ArtistSortOrder>? = null
) {
    if (artists.isEmpty()) {
        EmptyState("No artists", "Artists from your music files will appear here.")
        return
    }
    val sortOrderHolder = sortOrderState ?: rememberSaveable(key = "artists_sort_fallback") { mutableStateOf(ArtistSortOrder.NAME) }
    var sortOrder by sortOrderHolder
    val sortedArtists = remember(artists, sortOrder) { artists.sortedArtists(sortOrder) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${artists.size} artists", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            SortMenu(ArtistSortOrder.entries, sortOrder, { it.label }, "Sort artists") { sortOrder = it }
        }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(sortedArtists, key = { it.name }) { artist ->
            ListItem(
                modifier = Modifier.clickable { onOpen(artist) },
                headlineContent = { Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = {
                    Text("${artist.songs.size} songs • ${artist.albumCount} albums")
                },
                leadingContent = { AlbumArt(artist.artwork, 52.dp, corner = 26.dp) },
                trailingContent = {
                    if (onAddToPlaylist != null) {
                        GroupOverflowMenu(
                            contentDescription = "Artist options",
                            onAddToPlaylist = { onAddToPlaylist(artist) }
                        )
                    } else {
                        Icon(Icons.Filled.Person, contentDescription = null)
                    }
                }
            )
        }
    }
    }
}

@Composable
fun FoldersScreen(
    folders: List<Folder>,
    onOpen: (Folder) -> Unit,
    onPlay: (List<Song>, Int, Boolean, String) -> Unit = { _, _, _, _ -> },
    onAddToPlaylist: ((Folder) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    sortOrderState: androidx.compose.runtime.MutableState<FolderSortOrder>? = null
) {
    if (folders.isEmpty()) {
        EmptyState("No folders", "Folders containing music will appear here.")
        return
    }
    val sortOrderHolder = sortOrderState ?: rememberSaveable(key = "folders_sort_fallback") { mutableStateOf(FolderSortOrder.NAME) }
    var sortOrder by sortOrderHolder
    val sortedFolders = remember(folders, sortOrder) { folders.sortedFolders(sortOrder) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${folders.size} folders", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            SortMenu(FolderSortOrder.entries, sortOrder, { it.label }, "Sort folders") { sortOrder = it }
        }
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        items(sortedFolders, key = { it.identity }) { folder ->
            ListItem(
                modifier = Modifier.clickable { onOpen(folder) },
                headlineContent = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = {
                    Text("${folder.songs.size} songs \u2022 ${formatTotalDuration(folder.songs.sumOf { it.durationMs })}")
                },
                leadingContent = {
                    Icon(Icons.Filled.Folder, contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                },
                trailingContent = {
                    Row {
                        IconButton(onClick = {
                            if (folder.songs.isNotEmpty()) onPlay(folder.songs, 0, false, "Folder \u2022 ${folder.name}")
                        }) {
                            Icon(Icons.Filled.PlayArrow,
                                contentDescription = "Play all in folder")
                        }
                        IconButton(onClick = {
                            if (folder.songs.isNotEmpty()) onPlay(folder.songs, 0, true, "Folder \u2022 ${folder.name}")
                        }) {
                            Icon(Icons.Filled.Shuffle,
                                contentDescription = "Shuffle folder")
                        }
                        if (onAddToPlaylist != null) {
                            GroupOverflowMenu(
                                contentDescription = "Folder options",
                                onAddToPlaylist = { onAddToPlaylist(folder) }
                            )
                        }
                    }
                }
            )
        }
    }
    }
}

/**
 * System picker with a real primary type (1.9.1). The stock
 * OpenDocument contract sends wildcard type plus EXTRA_MIME_TYPES;
 * many providers then DISPLAY every file and only grey out the
 * unsupported ones. Setting the intent type itself to the first
 * accepted MIME type is the strongest filter the system picker
 * accepts. Providers may still show other files greyed; Android
 * gives apps no way to force hiding them in the system picker.
 */
class MimeOpenDocument : ActivityResultContracts.OpenDocument() {
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).apply {
            if (input.isNotEmpty()) {
                type = input.first()
                putExtra(Intent.EXTRA_MIME_TYPES, input)
            }
            addCategory(Intent.CATEGORY_OPENABLE)
        }
}

// ---------------------------------------------------------------------------
// Playlist import (.m3u / .m3u8 via SAF, no storage permission)
// ---------------------------------------------------------------------------

private data class PlaylistImportReport(
    val title: String,
    val message: String,
    val unmatched: List<String> = emptyList()
)

private data class PlaylistImportOutcome(
    val report: PlaylistImportReport,
    val playlistName: String? = null,
    val matchedSongs: List<Song> = emptyList()
)

/** Largest playlist file accepted for import (a .m3u is plain text). */
private const val MAX_M3U_BYTES = 10 * 1024 * 1024

/**
 * Labelled "Import playlist" button: opens the system file picker,
 * reads the chosen .m3u/.m3u8 file, matches its entries against
 * [librarySongs] and, when at least one song matches, calls
 * [onImportPlaylist] with a unique playlist name (from the file name)
 * and the matched songs in file order, duplicates included. A dialog
 * always reports matched/unmatched counts and lists what was not
 * found. Used in the Playlists header and the playlist detail screen
 * so import is easy to find (1.6.2).
 */
@Composable
private fun PlaylistImportButton(
    librarySongs: List<Song>,
    existingPlaylistNames: List<String>,
    onImportPlaylist: (String, List<Song>) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    var report by remember { mutableStateOf<PlaylistImportReport?>(null) }

    val picker = rememberLauncherForActivityResult(
        MimeOpenDocument()
    ) { uri ->
        if (uri != null) {
            importing = true
            scope.launch {
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        importM3uFile(
                            context, uri, librarySongs, existingPlaylistNames
                        )
                    }.getOrElse {
                        PlaylistImportOutcome(
                            PlaylistImportReport(
                                "Could not import playlist",
                                "That file could not be read. " +
                                    "Please choose an .m3u or .m3u8 playlist file."
                            )
                        )
                    }
                }
                importing = false
                outcome.playlistName?.let { name ->
                    onImportPlaylist(name, outcome.matchedSongs)
                }
                report = outcome.report
            }
        }
    }

    OutlinedButton(
        onClick = {
            // Only playlist types (1.9.0): Sathi reported the old
            // wildcard picker listed images/video/audio/PDF.
            runCatching { picker.launch(PLAYLIST_IMPORT_MIME_TYPES) }
                .onFailure {
                    report = PlaylistImportReport(
                        "Could not import playlist",
                        "No file picker app was found on this phone."
                    )
                }
        },
        enabled = !importing,
        modifier = modifier,
        contentPadding = if (compact) {
            PaddingValues(horizontal = 4.dp, vertical = 6.dp)
        } else {
            ButtonDefaults.ContentPadding
        }
    ) {
        Icon(
            Icons.Filled.FileOpen, contentDescription = null,
            modifier = Modifier.size(if (compact) 18.dp else 24.dp)
        )
        Spacer(Modifier.width(if (compact) 3.dp else 6.dp))
        Text(
            when {
                importing -> "Importing…"
                compact -> "Import"
                else -> "Import playlist"
            },
            maxLines = 1,
            style = if (compact) {
                MaterialTheme.typography.labelMedium
            } else {
                MaterialTheme.typography.labelLarge
            }
        )
    }

    report?.let { shown ->
        AlertDialog(
            onDismissRequest = { report = null },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            title = { Text(shown.title) },
            text = {
                Column {
                    Text(shown.message)
                    if (shown.unmatched.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            "Not found in your library (${shown.unmatched.size}):",
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Column(
                            Modifier.heightIn(max = 240.dp)
                                .verticalScroll(rememberScrollState())
                        ) {
                            shown.unmatched.take(50).forEach { label ->
                                Text(
                                    "• $label",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            if (shown.unmatched.size > 50) {
                                Text(
                                    "…and ${shown.unmatched.size - 50} more",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { report = null }) { Text("OK") }
            }
        )
    }
}

/** Read + parse + match one picked file. Runs on Dispatchers.IO. */
private fun importM3uFile(
    context: android.content.Context,
    uri: Uri,
    librarySongs: List<Song>,
    existingPlaylistNames: List<String>
): PlaylistImportOutcome {
    val displayName = runCatching {
        context.contentResolver.query(
            uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull() ?: uri.lastPathSegment

    if (!isPlaylistFileName(displayName)) {
        return PlaylistImportOutcome(
            PlaylistImportReport(
                "Could not import playlist",
                "Please choose an .m3u or .m3u8 playlist file."
            )
        )
    }
    val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > MAX_M3U_BYTES) {
                return PlaylistImportOutcome(
                    PlaylistImportReport(
                        "Could not import playlist",
                        "That file is too large to be an .m3u playlist."
                    )
                )
            }
        }
        out.toByteArray()
    } ?: return PlaylistImportOutcome(
        PlaylistImportReport(
            "Could not import playlist",
            "That file could not be opened."
        )
    )

    val decoded = decodeM3uBytes(bytes)
    if (!looksLikePlaylistContent(decoded)) {
        return PlaylistImportOutcome(
            PlaylistImportReport(
                "Could not import playlist",
                "That file does not look like an .m3u playlist."
            )
        )
    }
    val entries = parseM3u(decoded)
    if (entries.isEmpty()) {
        return PlaylistImportOutcome(
            PlaylistImportReport(
                "No songs in that file",
                "No playlist entries were found. " +
                    "Please choose an .m3u or .m3u8 playlist file."
            )
        )
    }

    val matches = matchM3uEntries(
        entries,
        librarySongs.map { song ->
            M3uLibrarySong(
                songId = song.id,
                title = song.title,
                artist = song.artist,
                durationMs = song.durationMs,
                path = song.path,
                uri = song.uri.toString()
            )
        }
    )
    val byId = librarySongs.associateBy { it.id }
    val matchedSongs = matches.mapNotNull { match -> match.songId?.let { byId[it] } }
    val unmatched = matches.filter { it.songId == null }
        .map { m3uEntryLabel(it.entry) }

    if (matchedSongs.isEmpty()) {
        return PlaylistImportOutcome(
            PlaylistImportReport(
                title = "No songs matched",
                message = "None of the ${entries.size} songs in that file " +
                    "were found in your library, so no playlist was created. " +
                    "Import works when the songs are already on this phone.",
                unmatched = unmatched
            )
        )
    }

    val name = uniquePlaylistName(
        playlistNameFromFileName(displayName), existingPlaylistNames
    )
    return PlaylistImportOutcome(
        report = PlaylistImportReport(
            title = "Playlist imported",
            message = "Created “$name” with ${matchedSongs.size} of " +
                "${entries.size} songs" +
                if (unmatched.isEmpty()) "."
                else "; ${unmatched.size} could not be found on this phone.",
            unmatched = unmatched
        ),
        playlistName = name,
        matchedSongs = matchedSongs
    )
}

/**
 * User-playlist card cover (1.7.0 recommendation): 2x2 collage
 * of the first four distinct covers. Fewer covers degrade
 * gracefully: 3 = one tall left + two stacked right, 2 = side
 * by side, 1 = single cover, 0 = queue icon on the card colour.
 */
@Composable
private fun PlaylistCoverCollage(
    songs: List<Song>,
    cellWidthDp: Float
) {
    val byKey = songs.associateBy { it.artwork.identityKey }
    val covers = collageCoverKeys(songs.map { it.artwork.identityKey })
        .mapNotNull { byKey[it] }
    when (covers.size) {
        0 -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
                Icons.AutoMirrored.Filled.QueueMusic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(64.dp)
            )
        }
        1 -> AlbumArt(
            covers[0].artwork, cellWidthDp.dp,
            modifier = Modifier.fillMaxSize(), corner = 0.dp, fill = true
        )
        2 -> Row(Modifier.fillMaxSize()) {
            covers.forEach { song ->
                AlbumArt(
                    song.artwork, (cellWidthDp / 2).dp,
                    modifier = Modifier.weight(1f).fillMaxSize(),
                    corner = 0.dp, fill = true
                )
            }
        }
        3 -> Row(Modifier.fillMaxSize()) {
            AlbumArt(
                covers[0].artwork, (cellWidthDp / 2).dp,
                modifier = Modifier.weight(1f).fillMaxSize(),
                corner = 0.dp, fill = true
            )
            Column(Modifier.weight(1f).fillMaxSize()) {
                covers.drop(1).forEach { song ->
                    AlbumArt(
                        song.artwork, (cellWidthDp / 2).dp,
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        corner = 0.dp, fill = true
                    )
                }
            }
        }
        else -> Column(Modifier.fillMaxSize()) {
            covers.chunked(2).forEach { rowSongs ->
                Row(Modifier.weight(1f).fillMaxWidth()) {
                    rowSongs.forEach { song ->
                        AlbumArt(
                            song.artwork, (cellWidthDp / 2).dp,
                            modifier = Modifier.weight(1f).fillMaxSize(),
                            corner = 0.dp, fill = true
                        )
                    }
                }
            }
        }
    }
}

/**
 * Smart-playlist card cover (1.7.1): the same 2x2 collage of
 * the first four songs' covers as a user playlist card replaces
 * the gradient colour; the heart / trending / history sign
 * stays as a badge over it, and a dark scrim at the bottom
 * keeps the badge and card text readable over any cover. An
 * empty list falls back to gradient + big icon, and fewer than
 * four distinct covers degrade exactly like the user-playlist
 * collage (3 / 2 / 1 layouts).
 */
@Composable
private fun SmartPlaylistCover(
    songs: List<Song>,
    cellWidthDp: Float,
    icon: @Composable (Modifier, Color) -> Unit
) {
    if (songs.isEmpty()) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.secondaryContainer
                    )
                )
            ),
            contentAlignment = Alignment.Center
        ) {
            icon(Modifier.size(72.dp), MaterialTheme.colorScheme.primary)
        }
        return
    }
    Box(Modifier.fillMaxSize()) {
        PlaylistCoverCollage(songs, cellWidthDp)
        // Dark scrim rising from the bottom edge.
        Box(
            Modifier.fillMaxWidth().fillMaxSize(0.55f)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f))
                    )
                )
        )
        // The sign, as a badge over the cover (bottom-start,
        // opposite the options menu).
        Box(
            Modifier.align(Alignment.BottomStart)
                .padding(10.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center
        ) {
            icon(Modifier.size(26.dp), Color.White)
        }
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<PlaylistUi>,
    onOpenLiked: () -> Unit = {},
    // Smart lists (1.7.1): the first four songs' covers become
    // the card's 2x2 collage, with the heart/trending/history
    // sign as a badge over it. Empty keeps gradient + icon.
    likedSongs: List<Song> = emptyList(),
    mostPlayedSongs: List<Song> = emptyList(),
    recentlyPlayedSongs: List<Song> = emptyList(),
    recentlyAddedSongs: List<Song> = emptyList(),
    onOpenMostPlayed: () -> Unit = {},
    onOpenRecentlyPlayed: () -> Unit = {},
    onOpenRecentlyAdded: () -> Unit = {},
    pinnedKeys: Set<String> = emptySet(),
    onTogglePin: (String) -> Unit = {},
    onExport: (PlaylistUi) -> Unit = {},
    librarySongs: List<Song> = emptyList(),
    onImportPlaylist: (String, List<Song>) -> Unit = { _, _ -> },
    onOpen: (PlaylistUi) -> Unit,
    onCreate: (String) -> Unit,
    onRename: (Long, String) -> Unit,
    onDelete: (Long) -> Unit,
    savedEntryOrder: List<String> = emptyList(),
    onEntryOrderChange: (List<String>) -> Unit = {},
    // Reports grid drag-reorder activity so the tab pager can
    // lock its own swipe while a card is being dragged (1.7.1).
    onDragActiveChange: (Boolean) -> Unit = {},
    gridState: LazyGridState = rememberLazyGridState(),
    sortOrderState: androidx.compose.runtime.MutableState<PlaylistSortOrder>? = null
) {
    val likedCount = likedSongs.size
    val mostPlayedCount = mostPlayedSongs.size
    val recentlyPlayedCount = recentlyPlayedSongs.size
    val recentlyAddedCount = recentlyAddedSongs.size
    var showCreate by remember { mutableStateOf(false) }
    var showExportChooser by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<PlaylistUi?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaylistUi?>(null) }
    val playlistSortHolder = sortOrderState ?: rememberSaveable(key = "playlists_sort_fallback") { mutableStateOf(PlaylistSortOrder.CUSTOM) }
    var playlistSort by playlistSortHolder

    Column(Modifier.fillMaxSize()) {
        // Narrow header (1.6.8): New / Import / Export one compact
        // line, count inline in hint, no description paragraph.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { showCreate = true },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(3.dp))
                Text("New", maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
            PlaylistImportButton(
                librarySongs = librarySongs,
                existingPlaylistNames = playlists.map { it.name },
                onImportPlaylist = onImportPlaylist,
                modifier = Modifier.weight(1f),
                compact = true
            )
            OutlinedButton(
                onClick = { showExportChooser = true },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(3.dp))
                Text("Export", maxLines = 1, style = MaterialTheme.typography.labelMedium)
            }
            SortMenu(PlaylistSortOrder.entries, playlistSort, { it.label }, "Sort playlists") {
                playlistSort = it
            }
        }
        // Unified, reorderable list (1.6.6): Liked / Most played /
        // Recently played are no longer pinned above user
        // playlists. Every entry moves by long-press drag (or
        // Move up/down in its menu) and the order is persisted.
        // All rows share one height so drag crossing is exact;
        // the dragged row renders once, in place, opaque and
        // elevated, others slide aside (the proven queue model).
        Text(
            if (playlistSort == PlaylistSortOrder.CUSTOM)
                "${playlists.size} playlists \u2022 Hold and drag to rearrange"
            else "${playlists.size} playlists \u2022 Sorted by ${playlistSort.label.lowercase()}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(
                start = 16.dp, end = 16.dp, top = 2.dp, bottom = 6.dp
            )
        )
        val entryKeys = pinnedPlaylistOrder(
            playlistEntryOrder(savedEntryOrder, playlists.map { it.id }),
            pinnedKeys
        )
        val orderState = remember(entryKeys) {
            mutableStateListOf<String>().apply { addAll(entryKeys) }
        }
        fun playlistEntryName(key: String): String = when (key) {
            PLAYLIST_KEY_LIKED -> "Liked songs"
            PLAYLIST_KEY_MOST -> "Most played"
            PLAYLIST_KEY_RECENT -> "Recently played"
            PLAYLIST_KEY_ADDED -> "Recently added"
            else -> playlists.firstOrNull { it.id == userPlaylistIdFromKey(key) }?.name ?: ""
        }
        fun playlistEntrySongs(key: String): List<Song> = when (key) {
            PLAYLIST_KEY_LIKED -> likedSongs
            PLAYLIST_KEY_MOST -> mostPlayedSongs
            PLAYLIST_KEY_RECENT -> recentlyPlayedSongs
            PLAYLIST_KEY_ADDED -> recentlyAddedSongs
            else -> playlists.firstOrNull { it.id == userPlaylistIdFromKey(key) }?.songs ?: emptyList()
        }
        val displayOrder = remember(orderState.toList(), playlistSort, playlists, likedSongs, mostPlayedSongs, recentlyPlayedSongs, recentlyAddedSongs) {
            when (playlistSort) {
                PlaylistSortOrder.CUSTOM -> orderState.toList()
                PlaylistSortOrder.NAME -> orderState.sortedBy { playlistEntryName(it).lowercase() }
                PlaylistSortOrder.SONGS -> orderState.sortedWith(
                    compareByDescending<String> { playlistEntrySongs(it).size }
                        .thenBy { playlistEntryName(it).lowercase() })
                PlaylistSortOrder.DURATION -> orderState.sortedWith(
                    compareByDescending<String> { playlistEntrySongs(it).sumOf { song -> song.durationMs } }
                        .thenBy { playlistEntryName(it).lowercase() })
            }
        }
        var draggingKey by remember { mutableStateOf<String?>(null) }
        var dragOffsetX by remember { mutableFloatStateOf(0f) }
        var dragOffsetY by remember { mutableFloatStateOf(0f) }
        var dragFingerY by remember { mutableFloatStateOf(0f) }
        var settling by remember { mutableStateOf(false) }
        val dragActive = draggingKey != null || settling
        LaunchedEffect(dragActive) { onDragActiveChange(dragActive) }
        DisposableEffect(Unit) {
            onDispose { onDragActiveChange(false) }
        }
        val haptics = LocalHapticFeedback.current
        val dragScope = rememberCoroutineScope()
        val density = LocalDensity.current
        val edgePx = with(density) { 72.dp.toPx() }
        val maxScrollSpeedPx = with(density) { 800.dp.toPx() }

        // Playlists GRID (1.6.9): 2 columns portrait, 3 wide.
        // Square cover/icon area, name + count below, like
        // Albums. Long-press drag reorders in the grid (2D
        // midpoint crossing), order persisted; menu Move
        // up/down kept. Header above stays narrow one line.
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val columns = albumGridColumns(maxWidth.value)
            val cellWidthDp = (maxWidth.value - 32f -
                12f * (columns - 1)) / columns
            val textBlockDp = 54f *
                density.fontScale.coerceIn(1f, 1.35f)
            val pitchXPx = with(density) {
                (cellWidthDp + 12f).dp.toPx()
            }
            val pitchYPx = with(density) {
                (cellWidthDp + textBlockDp + 12f).dp.toPx()
            }

            fun applyDragDelta(key: String, dx: Float, dy: Float) {
                val currentPos = orderState.indexOf(key)
                if (currentPos < 0) return
                val (newPos, resX, resY) =
                    playlistGridDragCrossing(
                        currentPos, dragOffsetX + dx,
                        dragOffsetY + dy, pitchXPx, pitchYPx,
                        columns, orderState.size
                    )
                if (newPos != currentPos) {
                    orderState.removeAt(currentPos)
                    orderState.add(newPos, key)
                    haptics.performHapticFeedback(
                        HapticFeedbackType.TextHandleMove
                    )
                }
                dragOffsetX = resX
                dragOffsetY = resY
            }

            LaunchedEffect(draggingKey) {
                val key = draggingKey ?: return@LaunchedEffect
                while (draggingKey == key) {
                    val viewport =
                        gridState.layoutInfo.viewportSize.height
                    val speed = queueEdgeScrollSpeedPxPerSec(
                        dragFingerY, viewport.toFloat(),
                        edgePx, maxScrollSpeedPx
                    )
                    if (speed != 0f) {
                        val consumed =
                            gridState.scrollBy(speed / 60f)
                        if (consumed != 0f) {
                            applyDragDelta(key, 0f, consumed)
                        }
                    }
                    delay(16)
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = gridState,
                userScrollEnabled = draggingKey == null,
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = 4.dp, bottom = 16.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    displayOrder,
                    key = { key -> "playlist-entry-$key" }
                ) { key ->
                    val pos = displayOrder.indexOf(key)
                    val isDragging = draggingKey == key
                    val userId = userPlaylistIdFromKey(key)
                    val playlist = userId?.let { id ->
                        playlists.firstOrNull { it.id == id }
                    }
                    var menu by remember(key) { mutableStateOf(false) }
                    val title: String
                    val subtitle: String
                    val containerColor: Color
                    val onOpenEntry: () -> Unit
                    when (key) {
                        PLAYLIST_KEY_LIKED -> {
                            title = "Liked songs"
                            subtitle = if (likedCount == 0)
                                "Tap the heart on a song"
                            else "$likedCount songs"
                            containerColor = MaterialTheme
                                .colorScheme.primaryContainer
                            onOpenEntry = onOpenLiked
                        }
                        PLAYLIST_KEY_MOST -> {
                            title = "Most played"
                            subtitle = if (mostPlayedCount == 0)
                                "Your top songs"
                            else "Top $mostPlayedCount by play count"
                            containerColor = MaterialTheme
                                .colorScheme.surfaceVariant
                            onOpenEntry = onOpenMostPlayed
                        }
                        PLAYLIST_KEY_RECENT -> {
                            title = "Recently played"
                            subtitle = if (recentlyPlayedCount == 0)
                                "Recently played songs"
                            else "Last $recentlyPlayedCount songs"
                            containerColor = MaterialTheme
                                .colorScheme.surfaceVariant
                            onOpenEntry = onOpenRecentlyPlayed
                        }
                        PLAYLIST_KEY_ADDED -> {
                            title = "Recently added"
                            subtitle = if (recentlyAddedCount == 0)
                                "New songs on this phone"
                            else "$recentlyAddedCount songs (30 days)"
                            containerColor = MaterialTheme
                                .colorScheme.surfaceVariant
                            onOpenEntry = onOpenRecentlyAdded
                        }
                        else -> {
                            title = playlist?.name ?: ""
                            subtitle = playlist?.let {
                                "${it.songs.size} songs • " +
                                    formatTotalDuration(
                                        it.songs.sumOf { song ->
                                            song.durationMs
                                        }
                                    )
                            } ?: ""
                            containerColor = MaterialTheme
                                .colorScheme.surfaceContainerLow
                            onOpenEntry = {
                                playlist?.let { onOpen(it) }
                            }
                        }
                    }
                    val lift by animateFloatAsState(
                        if (isDragging) 1f else 0f,
                        spring(stiffness = Spring.StiffnessMedium),
                        label = "playlistLift"
                    )
                    Card(
                        modifier = Modifier.fillMaxWidth()
                            .then(
                                if (isDragging || lift > 0.01f) {
                                    Modifier.zIndex(1f)
                                        .graphicsLayer {
                                            translationX = dragOffsetX
                                            translationY = dragOffsetY
                                            val scale = 1f + 0.03f * lift
                                            scaleX = scale; scaleY = scale
                                            shadowElevation = 12f * lift
                                        }
                                } else {
                                    Modifier.animateItem(
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                }
                            )
                            .pointerInput(key, columns) {
                                var ownsDrag = false
                                var startOrder: List<String> =
                                    emptyList()
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { offset ->
                                        if (settling ||
                                            draggingKey != null ||
                                            playlistSort != PlaylistSortOrder.CUSTOM
                                        ) {
                                            ownsDrag = false
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        ownsDrag = true
                                        startOrder =
                                            orderState.toList()
                                        draggingKey = key
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                        val info = gridState
                                            .layoutInfo
                                            .visibleItemsInfo
                                            .firstOrNull {
                                                it.key ==
                                                    "playlist-entry-$key"
                                            }
                                        dragFingerY =
                                            (info?.offset?.y ?: 0) +
                                                offset.y
                                        haptics
                                            .performHapticFeedback(
                                                HapticFeedbackType
                                                    .LongPress
                                            )
                                    },
                                    onDrag = { change, dragAmount ->
                                        if (!ownsDrag) {
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        change.consume()
                                        dragFingerY += dragAmount.y
                                        applyDragDelta(
                                            key, dragAmount.x,
                                            dragAmount.y
                                        )
                                    },
                                    onDragEnd = {
                                        if (!ownsDrag) {
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        ownsDrag = false
                                        settling = true
                                        val finalOrder =
                                            orderState.toList()
                                        dragScope.launch {
                                            // 1.9.5: settle BOTH axes
                                            // together (X used to snap).
                                            coroutineScope {
                                                val settleX = async {
                                                    animate(initialValue = dragOffsetX, targetValue = 0f, animationSpec =
                                                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                                                    ) { v, _ -> dragOffsetX = v }
                                                }
                                                val settleY = async {
                                                    animate(initialValue = dragOffsetY, targetValue = 0f, animationSpec =
                                                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium)
                                                    ) { v, _ -> dragOffsetY = v }
                                                }
                                                settleX.await(); settleY.await()
                                            }
                                            if (finalOrder !=
                                                startOrder
                                            ) {
                                                onEntryOrderChange(
                                                    finalOrder
                                                )
                                            }
                                            draggingKey = null
                                            dragOffsetX = 0f
                                            dragOffsetY = 0f
                                            settling = false
                                        }
                                    },
                                    onDragCancel = {
                                        if (!ownsDrag) {
                                            return@detectDragGesturesAfterLongPress
                                        }
                                        ownsDrag = false
                                        orderState.clear()
                                        orderState.addAll(startOrder)
                                        draggingKey = null
                                        dragOffsetX = 0f
                                        dragOffsetY = 0f
                                    }
                                )
                            }
                            .clickable(
                                enabled = draggingKey == null
                            ) { onOpenEntry() },
                        colors = CardDefaults.cardColors(
                            containerColor = containerColor
                        ),
                        elevation = CardDefaults.cardElevation(
                            defaultElevation =
                                if (isDragging) 8.dp else 0.dp
                        )
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier.fillMaxWidth()
                                    .aspectRatio(1f)
                            ) {
                                when (key) {
                                    PLAYLIST_KEY_LIKED ->
                                        SmartPlaylistCover(
                                            likedSongs, cellWidthDp
                                        ) { mod, tint ->
                                            Icon(
                                                Icons.Filled.Favorite,
                                                contentDescription = null,
                                                tint = tint, modifier = mod
                                            )
                                        }
                                    PLAYLIST_KEY_MOST ->
                                        SmartPlaylistCover(
                                            mostPlayedSongs, cellWidthDp
                                        ) { mod, tint ->
                                            Icon(
                                                Icons.AutoMirrored.Filled
                                                    .TrendingUp,
                                                contentDescription = null,
                                                tint = tint, modifier = mod
                                            )
                                        }
                                    PLAYLIST_KEY_RECENT ->
                                        SmartPlaylistCover(
                                            recentlyPlayedSongs,
                                            cellWidthDp
                                        ) { mod, tint ->
                                            Icon(
                                                Icons.Filled.History,
                                                contentDescription = null,
                                                tint = tint, modifier = mod
                                            )
                                        }
                                    PLAYLIST_KEY_ADDED ->
                                        SmartPlaylistCover(
                                            recentlyAddedSongs,
                                            cellWidthDp
                                        ) { mod, tint ->
                                            Icon(
                                                Icons.Filled.NewReleases,
                                                contentDescription = null,
                                                tint = tint, modifier = mod
                                            )
                                        }
                                    else -> PlaylistCoverCollage(
                                        playlist?.songs ?: emptyList(),
                                        cellWidthDp
                                    )
                                }
                                Box(
                                    Modifier.align(
                                        Alignment.TopEnd
                                    )
                                ) {
                                    IconButton(
                                        onClick = { menu = true }
                                    ) {
                                        Icon(
                                            Icons.Filled.MoreVert,
                                            contentDescription =
                                                "Playlist options"
                                        )
                                    }
                                    DropdownMenu(
                                        expanded = menu,
                                        onDismissRequest = {
                                            menu = false
                                        },
                                        containerColor =
                                            dynamicContainerColor(
                                                MaterialTheme
                                                    .colorScheme
                                                    .surfaceContainer
                                            )
                                    ) {
                                        DropdownMenuItem(
                                            text = {
                                                Text(
                                                    if (key in pinnedKeys)
                                                        "Unpin from top"
                                                    else "Pin to top"
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled.PushPin,
                                                    null
                                                )
                                            },
                                            onClick = {
                                                menu = false
                                                onTogglePin(key)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Move up") },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled
                                                        .KeyboardArrowUp,
                                                    null
                                                )
                                            },
                                            enabled = pos > 0,
                                            onClick = {
                                                menu = false
                                                onEntryOrderChange(
                                                    movePlaylistEntry(
                                                        orderState
                                                            .toList(),
                                                        key, -1
                                                    )
                                                )
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = {
                                                Text("Move down")
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled
                                                        .KeyboardArrowDown,
                                                    null
                                                )
                                            },
                                            enabled = pos <
                                                orderState.size - 1,
                                            onClick = {
                                                menu = false
                                                onEntryOrderChange(
                                                    movePlaylistEntry(
                                                        orderState
                                                            .toList(),
                                                        key, 1
                                                    )
                                                )
                                            }
                                        )
                                        if (playlist != null) {
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "Export as .m3u"
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled
                                                            .Share,
                                                        null
                                                    )
                                                },
                                                onClick = {
                                                    menu = false
                                                    onExport(playlist)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Rename") },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.Edit,
                                                        null
                                                    )
                                                },
                                                onClick = {
                                                    menu = false
                                                    renameTarget =
                                                        playlist
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "Delete playlist"
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled
                                                            .Delete,
                                                        null
                                                    )
                                                },
                                                onClick = {
                                                    menu = false
                                                    deleteTarget =
                                                        playlist
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            Column(
                                Modifier.fillMaxWidth()
                                    .height(textBlockDp.dp)
                                    .padding(
                                        horizontal = 10.dp,
                                        vertical = 6.dp
                                    )
                            ) {
                                Text(
                                    if (key in pinnedKeys)
                                        "\uD83D\uDCCC $title" else title,
                                    maxLines = 1,
                                    overflow =
                                        TextOverflow.Ellipsis,
                                    style = MaterialTheme
                                        .typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    subtitle, maxLines = 1,
                                    overflow =
                                        TextOverflow.Ellipsis,
                                    style = MaterialTheme
                                        .typography.bodyMedium,
                                    color = MaterialTheme
                                        .colorScheme
                                        .onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        if (playlists.isEmpty()) {
            Text(
                "No playlists yet. Create a playlist or " +
                    "import an .m3u file above, then add " +
                    "songs from any song's ⋮ menu.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(
                    horizontal = 16.dp, vertical = 8.dp
                )
            )
        }
    }

    if (showExportChooser) {
        AlertDialog(
            onDismissRequest = { showExportChooser = false },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            title = { Text("Export playlist (.m3u)") },
            text = {
                if (playlists.isEmpty()) {
                    Text(
                        "No playlists to export yet. " +
                            "Create or import one first."
                    )
                } else {
                    Column(
                        Modifier.heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text("Choose a playlist to save as an .m3u file:")
                        Spacer(Modifier.height(8.dp))
                        playlists.forEach { playlist ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clickable {
                                        showExportChooser = false
                                        onExport(playlist)
                                    }
                                    .padding(vertical = 10.dp)
                            ) {
                                Text(
                                    playlist.name, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "${playlist.songs.size} songs",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportChooser = false }) {
                    Text("Cancel")
                }
            }
        )
    }
    if (showCreate) {
        NameDialog(
            title = "New playlist", initial = "", confirmLabel = "Create",
            onDismiss = { showCreate = false },
            onConfirm = { onCreate(it); showCreate = false }
        )
    }
    renameTarget?.let { target ->
        NameDialog(
            title = "Rename playlist", initial = target.name, confirmLabel = "Rename",
            onDismiss = { renameTarget = null },
            onConfirm = { onRename(target.id, it); renameTarget = null }
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            title = { Text("Delete playlist?") },
            text = { Text("“${target.name}” will be deleted. The songs themselves stay on your phone.") },
            confirmButton = {
                TextButton(onClick = { onDelete(target.id); deleteTarget = null }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = dynamicContainerColor(
            MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = text, onValueChange = { text = it },
                label = { Text("Playlist name") }, singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { if (text.isNotBlank()) onConfirm(text) }, enabled = text.isNotBlank()) {
                Text(confirmLabel)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------------------------------------------------------------------------
// Detail list (album / artist / folder / playlist / favourites)
// ---------------------------------------------------------------------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongListDetailScreen(
    title: String,
    subtitle: String,
    songs: List<Song>,
    artwork: ArtworkSource?,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int, Boolean, String) -> Unit,
    onMenu: (Song) -> Unit,
    onRemoveFromList: ((Song) -> Unit)? = null,
    onMove: ((Int, Int) -> Unit)? = null,
    onExport: (() -> Unit)? = null,
    // Import (.m3u) from the detail screen too: creates a NEW
    // playlist, it does not add to the one being viewed.
    librarySongs: List<Song> = emptyList(),
    existingPlaylistNames: List<String> = emptyList(),
    onImportPlaylist: ((String, List<Song>) -> Unit)? = null,
    // Exact-row remove (index + song), so removing one copy of a
    // duplicated song removes the copy that was tapped.
    onRemoveFromListAt: ((Int, Song) -> Unit)? = null,
    // Add every song shown here (whole album/folder/artist) to a
    // playlist (1.6.5). Null hides the button (playlists, Liked,
    // smart lists are not bulk-added to themselves).
    onAddAllToPlaylist: (() -> Unit)? = null,
    selection: SongSelection? = null,
    // Queue "Playing from" label (1.8.0); defaults to the title.
    sourceLabel: String = title
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            AlbumArt(artwork, 56.dp, corner = 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        // One compact action line (1.8.0, Sathi): Play all /
        // Export / Shuffle for Liked, Most, Recent; Play all /
        // Shuffle / Add to playlist for Album, Artist, Folder.
        // Narrower header, more songs visible, more beautiful.
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = {
                    if (songs.isNotEmpty()) onPlay(songs, 0, false, sourceLabel)
                },
                enabled = songs.isNotEmpty(),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(3.dp))
                Text("Play all", maxLines = 1,
                    style = MaterialTheme.typography.labelMedium)
            }
            if (onExport != null) {
                OutlinedButton(
                    onClick = onExport,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Export", maxLines = 1,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            OutlinedButton(
                onClick = {
                    if (songs.isNotEmpty()) onPlay(songs, 0, true, sourceLabel)
                },
                enabled = songs.isNotEmpty(),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                Icon(Icons.Filled.Shuffle, contentDescription = null,
                    modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(3.dp))
                Text("Shuffle", maxLines = 1,
                    style = MaterialTheme.typography.labelMedium)
            }
            if (onAddAllToPlaylist != null) {
                OutlinedButton(
                    onClick = onAddAllToPlaylist,
                    enabled = songs.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.PlaylistAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(3.dp))
                    Text("Add to playlist", maxLines = 1,
                        style = MaterialTheme.typography.labelMedium)
                }
            }
            if (onImportPlaylist != null) {
                PlaylistImportButton(
                    librarySongs = librarySongs,
                    existingPlaylistNames = existingPlaylistNames,
                    onImportPlaylist = onImportPlaylist,
                    modifier = Modifier.weight(1f),
                    compact = true
                )
            }
        }
        if (selection?.active == true) selection.bar(songs)
        if (songs.isEmpty()) {
            EmptyState("Nothing here yet", "Songs you add will appear in this list.")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                // Index in the key: a playlist may contain the same
                // song twice (imported duplicates), and a song-id key
                // would crash on the duplicate.
                itemsIndexed(
                    songs, key = { index, s -> "detail-$index-${s.id}" }
                ) { index, song ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            SongRow(
                                song, song.id == currentSongId, song.id in favoriteIds,
                                onClick = {
                                    if (selection?.active == true) {
                                        selection.onToggle(index, song)
                                    } else onPlay(songs, index, false, sourceLabel)
                                },
                                onMenu = { onMenu(song) },
                                leadingNumber = index + 1,
                                selectionMode = selection?.active == true,
                                selected = selection != null &&
                                    selectionKey(index, song.id) in
                                    selection.selectedKeys,
                                onLongClick = selection?.let {
                                    { it.onLongPress(index, song) }
                                }
                            )
                        }
                        if (onMove != null && selection?.active != true) {
                            Column {
                                TextButton(
                                    onClick = { onMove(index, index - 1) },
                                    enabled = index > 0,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                ) { Text("↑") }
                                TextButton(
                                    onClick = { onMove(index, index + 1) },
                                    enabled = index < songs.lastIndex,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
                                ) { Text("↓") }
                            }
                        }
                        if ((onRemoveFromList != null ||
                                onRemoveFromListAt != null) &&
                            selection?.active != true
                        ) {
                            IconButton(onClick = {
                                if (onRemoveFromListAt != null) {
                                    onRemoveFromListAt(index, song)
                                } else {
                                    onRemoveFromList?.invoke(song)
                                }
                            }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove from playlist")
                            }
                        }
                    }
                }
            }
        }
    }
}


/**
 * User playlist detail (1.6.6 redesign, per Sathi): no batch
 * selection here, for beauty — batch select stays on Songs,
 * Folder, Album, Artist and Search. Instead:
 *  - swipe left (end to start) removes the song from this
 *    playlist, with Undo restoring it at its old place;
 *  - swipe right (start to end) deletes it from the device,
 *    behind the in-app confirmation + Android consent dialog
 *    (the row springs back; nothing is deleted by the swipe
 *    alone);
 *  - press and hold, then drag to change a song's position,
 *    like the queue: haptic on lift/crossing, dragged row once,
 *    in place, opaque and elevated, others slide aside, edge
 *    auto-scroll, order persisted once on release;
 *  - the row menu offers Move up / Move down / Remove from
 *    playlist / Delete from device / Song options.
 * Swipe backgrounds are clearly coloured and labelled so the
 * two directions can never be confused. Rows are keyed by
 * playlist ENTRY id, never index, so duplicated songs and
 * removals cannot hand state to the wrong row.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistDetailScreen(
    playlist: PlaylistUi,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    onBack: () -> Unit,
    onPlay: (List<Song>, Int, Boolean, String) -> Unit,
    onMenu: (Song) -> Unit,
    onRemoveAt: (Int, Song) -> Unit,
    onRestoreAt: (Int, Song) -> Unit,
    onDeleteFromDevice: (Song) -> Unit,
    onMove: (Int, Int) -> Unit,
    onExport: () -> Unit,
    librarySongs: List<Song> = emptyList(),
    existingPlaylistNames: List<String> = emptyList(),
    onImportPlaylist: (String, List<Song>) -> Unit = { _, _ -> }
) {
    val songs = playlist.songs
    // Stable entry keys in displayed order.
    val entryKeys = songs.indices.map { index ->
        val entryId = playlist.entryIds.getOrNull(index)
        if (entryId != null) "pl-entry-$entryId"
        else "pl-legacy-$index-${songs[index].id}"
    }
    val orderState = remember(entryKeys) {
        mutableStateListOf<String>().apply { addAll(entryKeys) }
    }
    val songByKey = entryKeys.zip(songs).toMap()
    val indexByKey = entryKeys.withIndex()
        .associate { (index, key) -> key to index }
    val orderedSongs = orderState.mapNotNull { songByKey[it] }

    var draggingKey by remember { mutableStateOf<String?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var dragFingerY by remember { mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf(false) }
    val rowHeightPx = with(LocalDensity.current) { 72.dp.toPx() }
    val edgePx = with(LocalDensity.current) { 72.dp.toPx() }
    val maxScrollSpeedPx = with(LocalDensity.current) { 800.dp.toPx() }
    val haptics = LocalHapticFeedback.current
    val listState = rememberLazyListState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun applyDragDelta(key: String, deltaY: Float) {
        val currentPos = orderState.indexOf(key)
        if (currentPos < 0) return
        val (newPos, residual) = queueDragCrossing(
            currentPos, dragOffsetY + deltaY,
            rowHeightPx, orderState.size
        )
        if (newPos != currentPos) {
            orderState.removeAt(currentPos)
            orderState.add(newPos, key)
            haptics.performHapticFeedback(
                HapticFeedbackType.TextHandleMove
            )
        }
        dragOffsetY = residual
    }

    LaunchedEffect(draggingKey) {
        val key = draggingKey ?: return@LaunchedEffect
        while (draggingKey == key) {
            val viewport = listState.layoutInfo.viewportSize.height
            val speed = queueEdgeScrollSpeedPxPerSec(
                dragFingerY, viewport.toFloat(), edgePx, maxScrollSpeedPx
            )
            if (speed != 0f) {
                val consumed = listState.scrollBy(speed / 60f)
                if (consumed != 0f) applyDragDelta(key, consumed)
            }
            delay(16)
        }
    }

    fun removeWithUndo(pos: Int, song: Song) {
        val originalIndex = indexByKey[
            orderState.getOrNull(pos)
        ] ?: pos
        onRemoveAt(originalIndex, song)
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = "Removed \u201c${song.title}\u201d from " +
                    "\u201c${playlist.name}\u201d",
                actionLabel = "Undo",
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onRestoreAt(originalIndex, song)
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
            AlbumArt(songs.firstOrNull()?.artwork, 56.dp, corner = 12.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    playlist.name,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold, maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${songs.size} songs",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis
                )
            }
        }
        // 1.6.7: all four actions on one compact line —
        // Play all / Shuffle / Import / Export, equal width,
        // short labels, so the header is narrower and more
        // songs are visible.
        Row(
            Modifier.fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = {
                    if (orderedSongs.isNotEmpty()) {
                        onPlay(orderedSongs, 0, false, "Playlist \u2022 ${playlist.name}")
                    }
                },
                enabled = songs.isNotEmpty(),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    horizontal = 4.dp, vertical = 6.dp
                )
            ) {
                Icon(
                    Icons.Filled.PlayArrow, contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    "Play all", maxLines = 1,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            OutlinedButton(
                onClick = {
                    if (orderedSongs.isNotEmpty()) {
                        onPlay(orderedSongs, 0, true, "Playlist \u2022 ${playlist.name}")
                    }
                },
                enabled = songs.isNotEmpty(),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    horizontal = 4.dp, vertical = 6.dp
                )
            ) {
                Icon(
                    Icons.Filled.Shuffle, contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    "Shuffle", maxLines = 1,
                    style = MaterialTheme.typography.labelMedium
                )
            }
            PlaylistImportButton(
                librarySongs = librarySongs,
                existingPlaylistNames = existingPlaylistNames,
                onImportPlaylist = onImportPlaylist,
                modifier = Modifier.weight(1f),
                compact = true
            )
            OutlinedButton(
                onClick = onExport,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    horizontal = 4.dp, vertical = 6.dp
                )
            ) {
                Icon(
                    Icons.Filled.Share, contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(3.dp))
                Text(
                    "Export", maxLines = 1,
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
        Text(
            "Hold and drag to rearrange \u2022 swipe left to remove " +
                "from playlist \u2022 swipe right to delete from device",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
        )
        if (songs.isEmpty()) {
            EmptyState(
                "Nothing here yet",
                "Songs you add will appear in this list."
            )
        } else {
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    state = listState,
                    userScrollEnabled = draggingKey == null
                ) {
                    itemsIndexed(
                        orderState,
                        key = { _, key -> key }
                    ) { pos, key ->
                        val song = songByKey[key]
                            ?: return@itemsIndexed
                        val isDragging = draggingKey == key
                        var menu by remember(key) {
                            mutableStateOf(false)
                        }
                        val dismissState =
                            rememberSwipeToDismissBoxState(
                                confirmValueChange = { value ->
                                    when (value) {
                                        SwipeToDismissBoxValue
                                            .EndToStart -> {
                                            if (draggingKey == null) {
                                                removeWithUndo(pos, song)
                                                true
                                            } else false
                                        }
                                        SwipeToDismissBoxValue
                                            .StartToEnd -> {
                                            // Spring back; the
                                            // confirmation dialog
                                            // decides, never the
                                            // swipe alone.
                                            if (draggingKey == null) {
                                                onDeleteFromDevice(song)
                                            }
                                            false
                                        }
                                        else -> false
                                    }
                                }
                            )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd =
                                draggingKey == null,
                            enableDismissFromEndToStart =
                                draggingKey == null,
                            modifier = if (isDragging) {
                                Modifier.zIndex(1f).graphicsLayer {
                                    translationY = dragOffsetY
                                    shadowElevation = 12f
                                }
                            } else {
                                Modifier.animateItem()
                            },
                            backgroundContent = {
                                val direction =
                                    dismissState.dismissDirection
                                if (direction ==
                                    SwipeToDismissBoxValue.StartToEnd
                                ) {
                                    // Swipe right: delete from
                                    // device (red, labelled).
                                    Row(
                                        Modifier.fillMaxSize()
                                            .background(
                                                MaterialTheme
                                                    .colorScheme.error
                                            )
                                            .padding(horizontal = 20.dp),
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            Icons.Filled.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme
                                                .colorScheme.onError
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            "Delete from device",
                                            color = MaterialTheme
                                                .colorScheme.onError,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                } else if (direction ==
                                    SwipeToDismissBoxValue.EndToStart
                                ) {
                                    // Swipe left: remove from
                                    // playlist only (amber,
                                    // labelled).
                                    Row(
                                        Modifier.fillMaxSize()
                                            .background(Color(0xFFF59E0B))
                                            .padding(horizontal = 20.dp),
                                        verticalAlignment =
                                            Alignment.CenterVertically,
                                        horizontalArrangement =
                                            Arrangement.End
                                    ) {
                                        Text(
                                            "Remove from playlist",
                                            color = Color(0xFF1A1200),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            Icons.Filled.PlaylistRemove,
                                            contentDescription = null,
                                            tint = Color(0xFF1A1200)
                                        )
                                    }
                                }
                            }
                        ) {
                            Surface(
                                tonalElevation =
                                    if (isDragging) 6.dp else 0.dp,
                                shadowElevation =
                                    if (isDragging) 8.dp else 0.dp,
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                                    .height(72.dp)
                                    .pointerInput(key) {
                                        var ownsDrag = false
                                        var startOrder:
                                            List<String> = emptyList()
                                        var startPos = -1
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { offset ->
                                                if (settling ||
                                                    draggingKey != null
                                                ) {
                                                    ownsDrag = false
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                ownsDrag = true
                                                startOrder =
                                                    orderState.toList()
                                                startPos =
                                                    orderState.indexOf(key)
                                                draggingKey = key
                                                dragOffsetY = 0f
                                                val info = listState
                                                    .layoutInfo
                                                    .visibleItemsInfo
                                                    .firstOrNull {
                                                        it.key == key
                                                    }
                                                dragFingerY =
                                                    (info?.offset ?: 0) +
                                                        offset.y
                                                haptics
                                                    .performHapticFeedback(
                                                        HapticFeedbackType
                                                            .LongPress
                                                    )
                                            },
                                            onDrag = { change, dragAmount ->
                                                if (!ownsDrag) {
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                change.consume()
                                                dragFingerY += dragAmount.y
                                                applyDragDelta(
                                                    key, dragAmount.y
                                                )
                                            },
                                            onDragEnd = {
                                                if (!ownsDrag) {
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                ownsDrag = false
                                                settling = true
                                                val finalPos =
                                                    orderState.indexOf(key)
                                                scope.launch {
                                                    animate(
                                                        initialValue =
                                                            dragOffsetY,
                                                        targetValue = 0f,
                                                        animationSpec =
                                                            tween(
                                                                150,
                                                                easing =
                                                                    FastOutSlowInEasing
                                                            )
                                                    ) { value, _ ->
                                                        dragOffsetY = value
                                                    }
                                                    if (startPos >= 0 &&
                                                        finalPos >= 0 &&
                                                        finalPos != startPos
                                                    ) {
                                                        // Persisted
                                                        // once, as a
                                                        // single move
                                                        // of the entry.
                                                        onMove(
                                                            startPos,
                                                            finalPos
                                                        )
                                                    }
                                                    draggingKey = null
                                                    dragOffsetY = 0f
                                                    settling = false
                                                }
                                            },
                                            onDragCancel = {
                                                if (!ownsDrag) {
                                                    return@detectDragGesturesAfterLongPress
                                                }
                                                ownsDrag = false
                                                orderState.clear()
                                                orderState.addAll(
                                                    startOrder
                                                )
                                                draggingKey = null
                                                dragOffsetY = 0f
                                            }
                                        )
                                    }
                                    .clickable(
                                        enabled = draggingKey == null
                                    ) {
                                        onPlay(orderedSongs, pos, false, "Playlist \u2022 ${playlist.name}")
                                    }
                            ) {
                                Row(
                                    Modifier.fillMaxSize()
                                        .padding(
                                            start = 12.dp, end = 4.dp
                                        ),
                                    verticalAlignment =
                                        Alignment.CenterVertically
                                ) {
                                    Text(
                                        (pos + 1).toString(),
                                        style = MaterialTheme
                                            .typography.labelLarge,
                                        color = MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant,
                                        modifier = Modifier.width(28.dp)
                                    )
                                    AlbumArt(song.artwork, 48.dp)
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            song.title, maxLines = 1,
                                            overflow =
                                                TextOverflow.Ellipsis,
                                            fontWeight =
                                                if (song.id ==
                                                    currentSongId
                                                ) FontWeight.Bold
                                                else FontWeight.Normal,
                                            color =
                                                if (song.id ==
                                                    currentSongId
                                                ) MaterialTheme
                                                    .colorScheme.primary
                                                else MaterialTheme
                                                    .colorScheme.onSurface
                                        )
                                        Text(
                                            "${song.artist} • " +
                                                song.album,
                                            maxLines = 1,
                                            overflow =
                                                TextOverflow.Ellipsis,
                                            style = MaterialTheme
                                                .typography.bodyMedium,
                                            color = MaterialTheme
                                                .colorScheme
                                                .onSurfaceVariant
                                        )
                                    }
                                    if (song.id in favoriteIds) {
                                        Icon(
                                            Icons.Filled.Favorite,
                                            contentDescription =
                                                "Favourite",
                                            tint = MaterialTheme
                                                .colorScheme.primary,
                                            modifier =
                                                Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                    }
                                    Text(
                                        formatDuration(song.durationMs),
                                        style = MaterialTheme
                                            .typography.labelMedium,
                                        color = MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant
                                    )
                                    Icon(
                                        Icons.Filled.DragHandle,
                                        contentDescription =
                                            "Hold and drag to rearrange",
                                        tint = MaterialTheme
                                            .colorScheme
                                            .onSurfaceVariant
                                    )
                                    Box {
                                        IconButton(
                                            onClick = { menu = true }
                                        ) {
                                            Icon(
                                                Icons.Filled.MoreVert,
                                                contentDescription =
                                                    "Song options"
                                            )
                                        }
                                        DropdownMenu(
                                            expanded = menu,
                                            onDismissRequest = {
                                                menu = false
                                            },
                                            containerColor =
                                                dynamicContainerColor(
                                                    MaterialTheme
                                                        .colorScheme
                                                        .surfaceContainer
                                                )
                                        ) {
                                            DropdownMenuItem(
                                                text = { Text("Move up") },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled
                                                            .KeyboardArrowUp,
                                                        null
                                                    )
                                                },
                                                enabled = pos > 0,
                                                onClick = {
                                                    menu = false
                                                    onMove(pos, pos - 1)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text("Move down")
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled
                                                            .KeyboardArrowDown,
                                                        null
                                                    )
                                                },
                                                enabled =
                                                    pos < orderState.size - 1,
                                                onClick = {
                                                    menu = false
                                                    onMove(pos, pos + 1)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "Remove from " +
                                                            "playlist"
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.PlaylistRemove,
                                                        null
                                                    )
                                                },
                                                onClick = {
                                                    menu = false
                                                    removeWithUndo(
                                                        pos, song
                                                    )
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        "Delete from device"
                                                    )
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.Delete,
                                                        null
                                                    )
                                                },
                                                onClick = {
                                                    menu = false
                                                    onDeleteFromDevice(song)
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text("Song options")
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled
                                                            .MoreVert,
                                                        null
                                                    )
                                                },
                                                onClick = {
                                                    menu = false
                                                    onMenu(song)
                                                }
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
    }
}

// ---------------------------------------------------------------------------
// Search + Settings
// ---------------------------------------------------------------------------

@Composable
fun SearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    results: List<Song>,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    onPlay: (List<Song>, Int, Boolean, String) -> Unit,
    onMenu: (Song) -> Unit,
    selection: SongSelection? = null,
    lyricSnippets: Map<Long, String> = emptyMap()
) {
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    fun hideKeyboard() { keyboard?.hide(); focusManager.clearFocus() }
    // Opening Search should put the cursor in the field and raise the
    // keyboard straight away, without a second tap on the field.
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    Column(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures(onTap = { hideKeyboard() }) }.padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Search songs, artists, albums, lyrics…") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { hideKeyboard() }),
            modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)
                .focusRequester(focusRequester)
        )
        when {
            query.isBlank() -> EmptyState(
                "Search your library",
                "Type a song, artist, album, folder or genre name. Bengali and other Unicode names work too."
            )
            results.isEmpty() -> EmptyState("No matches", "Nothing in your library matches “$query”.")
            else -> Column(Modifier.fillMaxSize()) {
                if (selection?.active == true) selection.bar(results)
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(results, key = { _, s -> s.id }) { index, song ->
                        Column {
                        SongRow(
                            song, song.id == currentSongId, song.id in favoriteIds,
                            onClick = {
                                if (selection?.active == true) {
                                    selection.onToggle(index, song)
                                } else onPlay(results, index, false, "Search results")
                            },
                            onMenu = { onMenu(song) },
                            selectionMode = selection?.active == true,
                            selected = selection != null &&
                                selectionKey(index, song.id) in
                                selection.selectedKeys,
                            onLongClick = selection?.let {
                                { it.onLongPress(index, song) }
                            }
                        )
                        lyricSnippets[song.id]?.let { snippet ->
                            Text(
                                "\u201C$snippet\u201D",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(
                                    start = 72.dp, end = 16.dp, bottom = 6.dp
                                )
                            )
                        }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        colors = CardDefaults.cardColors(
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerLow, 0.35f
            )
        )
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                title, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String, description: String,
    checked: Boolean, onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
    Spacer(Modifier.height(12.dp))
}

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeChange: (ThemeMode) -> Unit,
    accentTheme: com.localwave.player.data.AccentTheme,
    onAccentChange: (com.localwave.player.data.AccentTheme) -> Unit,
    artShape: com.localwave.player.data.ArtShape = com.localwave.player.data.ArtShape.SQUARE,
    onArtShapeChange: (com.localwave.player.data.ArtShape) -> Unit = {},
    hideShort: Boolean,
    onHideShortChange: (Boolean) -> Unit,
    doubleTapSeekSec: Int,
    onDoubleTapSeekChange: (Int) -> Unit,
    resumePosition: Boolean,
    onResumePositionChange: (Boolean) -> Unit,
    nextResume: Boolean,
    onNextResumeChange: (Boolean) -> Unit,
    swipeArtwork: Boolean = true,
    onSwipeArtworkChange: (Boolean) -> Unit = {},
    showVolumeSlider: Boolean = true,
    onShowVolumeSliderChange: (Boolean) -> Unit = {},
    playerSlideGestures: Boolean = true,
    onPlayerSlideGesturesChange: (Boolean) -> Unit = {},
    crossfadeSec: Int = 0,
    onCrossfadeChange: (Int) -> Unit = {},
    smartContinue: Boolean = false,
    onSmartContinueChange: (Boolean) -> Unit = {},
    gapless: Boolean = true,
    onGaplessChange: (Boolean) -> Unit = {},
    normalization: Boolean = false,
    onNormalizationChange: (Boolean) -> Unit = {},
    autoResume: Boolean = false,
    onAutoResumeChange: (Boolean) -> Unit = {},
    autoPause: Boolean = false,
    onAutoPauseChange: (Boolean) -> Unit = {},
    onExportBackup: () -> Unit = {},
    onImportBackup: () -> Unit = {},
    onOpenDuplicates: () -> Unit = {},
    songCount: Int,
    onRefresh: () -> Unit
) {
    var showLicenses by remember { mutableStateOf(false) }
    var settingsQuery by remember { mutableStateOf("") }
    val settingsKeyboard = LocalSoftwareKeyboardController.current
    val settingsFocus = LocalFocusManager.current
    val showAppearance = settingsSectionVisible(
        settingsQuery,
        "appearance theme dark light system colour color dynamic purple teal sunset rose ocean forest mono white artwork shape square round original fullscreen full screen widget"
    )
    val showPlayback = settingsSectionVisible(
        settingsQuery,
        "playback resume position next previous swipe artwork slide down mini player slide up queue smart continue crossfade double tap seek gapless volume slider normalisation normalization replaygain loudness bluetooth headphone auto resume pause disconnect sleep"
    )
    val showLibrary = settingsSectionVisible(
        settingsQuery,
        "library hide short audio rescan duplicate songs scan"
    )
    val showBackup = settingsSectionVisible(
        settingsQuery,
        "backup restore export import playlists favourites favorites history settings file"
    )
    val showAbout = settingsSectionVisible(
        settingsQuery,
        "about version licence license copyright open source"
    )
    // Actual installed version (1.7.1), read from the package at
    // runtime so About never shows a hardcoded stale version.
    val aboutContext = LocalContext.current
    val versionLabel = remember(aboutContext) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.TIRAMISU
            ) {
                aboutContext.packageManager.getPackageInfo(
                    aboutContext.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                aboutContext.packageManager.getPackageInfo(
                    aboutContext.packageName, 0
                )
            }
            val code = if (Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.P
            ) info.longVersionCode
            else @Suppress("DEPRECATION") info.versionCode.toLong()
            appVersionLabel(info.versionName, code)
        }.getOrDefault("Music")
    }
    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            containerColor = dynamicContainerColor(
                MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            title = { Text("Open-source licenses") },
            text = {
                Column(
                    Modifier.heightIn(max = 480.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(MUSIC_LICENSE_TEXT, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { showLicenses = false }) { Text("Close") }
            }
        )
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp)) {
        item {
            OutlinedTextField(
                value = settingsQuery,
                onValueChange = { settingsQuery = it },
                placeholder = { Text("Search settings") },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (settingsQuery.isNotEmpty()) {
                        IconButton(onClick = { settingsQuery = "" }) {
                            Icon(Icons.Filled.Close, "Clear settings search")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { settingsKeyboard?.hide(); settingsFocus.clearFocus() }),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
            )
            if (!showAppearance && !showPlayback && !showLibrary &&
                !showBackup && !showAbout) {
                EmptyState(
                    "No settings found",
                    "Try words like theme, gapless, backup or Bluetooth."
                )
            }
            if (showAppearance) SettingsCard("Appearance") {
            ThemeMode.entries.forEach { mode ->
                Row(
                    Modifier.fillMaxWidth().clickable { onThemeChange(mode) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = themeMode == mode, onClick = { onThemeChange(mode) })
                    Spacer(Modifier.width(8.dp))
                    Text(mode.label)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Colour theme", style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold)
            Text(
                "Dynamic follows the current song's cover colour. " +
                    "Other themes keep their own colour.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(com.localwave.player.data.AccentTheme.entries) { accent ->
                    val dot = when (accent) {
                        com.localwave.player.data.AccentTheme.DYNAMIC -> Color(0xFF5B3DF0)
                        com.localwave.player.data.AccentTheme.PURPLE -> Color(0xFF5B3DF0)
                        com.localwave.player.data.AccentTheme.TEAL -> Color(0xFF00897B)
                        com.localwave.player.data.AccentTheme.SUNSET -> Color(0xFFE65100)
                        com.localwave.player.data.AccentTheme.ROSE -> Color(0xFFC2185B)
                        com.localwave.player.data.AccentTheme.OCEAN -> Color(0xFF0277BD)
                        com.localwave.player.data.AccentTheme.FOREST -> Color(0xFF2E7D32)
                        com.localwave.player.data.AccentTheme.MONO -> Color(0xFF37474F)
                        com.localwave.player.data.AccentTheme.WHITE -> Color(0xFFFFFFFF)
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.clickable { onAccentChange(accent) }
                    ) {
                        Box(
                            Modifier.size(44.dp)
                                .background(dot, CircleShape)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                    CircleShape
                                )
                                .padding(2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (accentTheme == accent) {
                                Icon(Icons.Filled.Check, contentDescription = "Selected",
                                    tint = if (accent ==
                                        com.localwave.player.data.AccentTheme.WHITE
                                    ) Color(0xFF111111) else Color.White)
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(accent.label, style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (accentTheme == accent)
                                FontWeight.Bold else FontWeight.Normal)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Player artwork shape", style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold)
            Text(
                "Shape of the album cover on the player screen. " +
                    "Original fits the whole cover at its own size with " +
                    "no crop. Full screen fills the top of the player " +
                    "edge-to-edge and blends into the background below " +
                    "the song name. Mini player and lists stay square.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            com.localwave.player.data.ArtShape.entries.forEach { shape ->
                Row(
                    Modifier.fillMaxWidth().clickable { onArtShapeChange(shape) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = artShape == shape,
                        onClick = { onArtShapeChange(shape) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier
                            .size(
                                if (shape == com.localwave.player.data
                                        .ArtShape.ORIGINAL ||
                                    shape == com.localwave.player.data
                                        .ArtShape.FULL_SCREEN
                                ) 36.dp else 28.dp,
                                if (shape == com.localwave.player.data
                                        .ArtShape.ORIGINAL ||
                                    shape == com.localwave.player.data
                                        .ArtShape.FULL_SCREEN
                                ) 24.dp else 28.dp
                            )
                            .background(
                                MaterialTheme.colorScheme.primaryContainer,
                                if (shape == com.localwave.player.data.ArtShape.ROUND)
                                    CircleShape
                                else if (shape ==
                                    com.localwave.player.data.ArtShape.FULL_SCREEN
                                ) RoundedCornerShape(0.dp)
                                else RoundedCornerShape(6.dp)
                            )
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(shape.label)
                }
            }
            }
            if (showPlayback) SettingsCard("Playback") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Remember playback position")
                    Text(
                        "Partially played songs resume where you paused them. " +
                            "Your last 5 unfinished songs also appear under " +
                            "Continue listening on Home, and reopening the app " +
                            "restores your last song and queue.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = resumePosition, onCheckedChange = onResumePositionChange)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Resume on Next / Previous")
                    Text(
                        "When you tap Next or Previous and that song was " +
                            "half played earlier, resume it where you stopped. " +
                            "Turn off to always start such songs from the beginning.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = nextResume, onCheckedChange = onNextResumeChange)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Swipe artwork for next / previous")
                    Text(
                        "On the player screen, swipe the album cover left " +
                            "for the next song or right for the previous one.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = swipeArtwork, onCheckedChange = onSwipeArtworkChange)
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Volume slider on player")
                    Text(
                        "Show the volume slider on the player screen. " +
                            "Turn it off to free space: a two-line song " +
                            "name then fits without the player screen " +
                            "scrolling. Hardware volume buttons still work.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = showVolumeSlider,
                    onCheckedChange = onShowVolumeSliderChange
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Slide player up / down")
                    Text(
                        "On the player screen, slide down from any " +
                            "position to go to the mini player, and " +
                            "slide up from any position to open the " +
                            "queue. No extra button is needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = playerSlideGestures,
                    onCheckedChange = onPlayerSlideGesturesChange
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Smart continue")
                    Text(
                        "Off by default. When on and the queue ends, " +
                            "Music continues with songs by the same " +
                            "artist, album or folder instead of stopping.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = smartContinue,
                    onCheckedChange = onSmartContinueChange
                )
            }
            SettingsSwitchRow(
                "Gapless playback",
                "Songs flow into the next with no silence gap where " +
                    "the file format allows. Crossfade, when on, " +
                    "takes precedence.",
                gapless, onGaplessChange
            )
            SettingsSwitchRow(
                "Volume normalisation",
                "Quiet and loud songs play at a similar volume. " +
                    "Uses ReplayGain tags when present; otherwise " +
                    "an approximate loudness estimate from the song.",
                normalization, onNormalizationChange
            )
            SettingsSwitchRow(
                "Resume on headphone / Bluetooth connect",
                "Off by default. When headphones or a Bluetooth " +
                    "speaker/car connects, resume the paused song.",
                autoResume, onAutoResumeChange
            )
            SettingsSwitchRow(
                "Pause on headphone / Bluetooth disconnect",
                "Off by default. Pause when headphones or Bluetooth " +
                    "audio disconnects.",
                autoPause, onAutoPauseChange
            )
            Text("Crossfade between songs")
            Text(
                "The end of each song fades out and the next song " +
                    "fades in, like a radio DJ. Songs do not overlap. " +
                    "Manual skips fade in quickly; repeat-one does not fade.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            CROSSFADE_OPTIONS.forEach { seconds ->
                Row(
                    Modifier.fillMaxWidth().clickable { onCrossfadeChange(seconds) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = crossfadeSec == seconds,
                        onClick = { onCrossfadeChange(seconds) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (seconds == 0) "Off" else "$seconds seconds")
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Double-tap seek")
            Text(
                "On the player screen, double-tap the left side of the artwork " +
                    "to go back, or the right side to jump forward — like YouTube.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            DOUBLE_TAP_SEEK_OPTIONS.forEach { seconds ->
                Row(
                    Modifier.fillMaxWidth().clickable { onDoubleTapSeekChange(seconds) }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = doubleTapSeekSec == seconds,
                        onClick = { onDoubleTapSeekChange(seconds) }
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(if (seconds == 0) "Off" else "$seconds seconds")
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Home-screen widgets", fontWeight = FontWeight.SemiBold)
            Text(
                "Long-press your home screen, tap Widgets, and add a Music " +
                    "player or compact widget to control playback without opening the app.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            }
            if (showLibrary) SettingsCard("Library") {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Hide short audio")
                    Text(
                        "Hide clips under 30 seconds (voice notes, ringtones)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = hideShort, onCheckedChange = onHideShortChange)
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onRefresh) { Text("Rescan music library") }
            Spacer(Modifier.height(10.dp))
            Text("Duplicate songs", fontWeight = FontWeight.SemiBold)
            Text(
                "Find the same song saved more than once. Nothing is " +
                    "deleted automatically \u2014 you choose each copy.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenDuplicates) {
                Text("Find duplicate songs")
            }
            }
            if (showBackup) SettingsCard("Backup") {
                Text(
                    "Save playlists, favourites, play history and " +
                        "settings to one backup file. Restore merges " +
                        "them back — songs themselves stay on your phone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onExportBackup,
                        modifier = Modifier.weight(1f)
                    ) { Text("Export backup", maxLines = 1) }
                    OutlinedButton(
                        onClick = onImportBackup,
                        modifier = Modifier.weight(1f)
                    ) { Text("Restore backup", maxLines = 1) }
                }
            }
            if (showAbout) SettingsCard("About") {
            Text(
                "$versionLabel \u2014 a full-featured offline music player.\n" +
                    "$songCount songs in your library.\n" +
                    "Copyright \u00a9 2026 Sathi Patra. " +
                    "Free and open-source software under the MIT License.\n\n" +
                    "Plays MP3, FLAC, AAC/M4A, OGG/Opus and WAV files stored on this phone. " +
                    "Background playback, notification and headset controls, playlists, " +
                    "favourites, queue, shuffle, repeat, sleep timer, playback speed, " +
                    "equalizer and .lrc lyrics — with no account and no internet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.History, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Recently and most played are stored only on this device.")
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.TrendingUp, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Tip: tap the mini player at the bottom to open the full player with all controls.")
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Album, contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Each song shows its own embedded cover art.")
            }
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = { showLicenses = true }) {
                Text("Open-source licenses")
            }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Duplicate finder (1.6.0)
// ---------------------------------------------------------------------------

@Composable
fun DuplicatesScreen(
    groups: List<List<Song>>,
    currentSongId: Long?,
    favoriteIds: Set<Long>,
    onPlay: (List<Song>, Int, Boolean, String) -> Unit,
    onMenu: (Song) -> Unit,
    onDelete: (Song) -> Unit
) {
    if (groups.isEmpty()) {
        EmptyState(
            "No duplicates found",
            "No two songs share the same title, artist and length. " +
                "Your library looks clean."
        )
        return
    }
    val extraCopies = groups.sumOf { it.size - 1 }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item {
            Text(
                "${groups.size} duplicated songs \u2022 $extraCopies extra copies",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Text(
                "Keep one copy of each song (the biggest file is shown " +
                    "first and marked Keep) and delete the others if you " +
                    "want. Nothing is deleted automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
        groups.forEachIndexed { groupIndex, group ->
            item(key = "dup-head-$groupIndex") {
                SectionTitle(
                    "${group.first().title} \u2014 ${group.first().artist} " +
                        "(${group.size} copies)"
                )
            }
            itemsIndexed(group, key = { _, s -> "dup-${s.id}" }) { index, song ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        SongRow(
                            song, song.id == currentSongId,
                            song.id in favoriteIds,
                            onClick = { onPlay(group, index, false, "Duplicate songs") },
                            onMenu = { onMenu(song) }
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (index == 0) {
                            Text(
                                "Keep",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            com.localwave.player.util.formatSize(song.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            song.folder,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.width(90.dp)
                        )
                    }
                    IconButton(onClick = { onDelete(song) }) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = "Delete this copy from device"
                        )
                    }
                }
            }
        }
    }
}
