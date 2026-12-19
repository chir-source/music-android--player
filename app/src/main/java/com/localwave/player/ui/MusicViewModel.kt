package com.localwave.player.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.localwave.player.data.Album
import com.localwave.player.data.AppDatabase
import com.localwave.player.data.Artist
import com.localwave.player.data.FavoriteEntity
import com.localwave.player.data.Folder
import com.localwave.player.data.MusicRepository
import com.localwave.player.data.PlaylistEntity
import com.localwave.player.data.PlaylistSongEntity
import com.localwave.player.data.Song
import com.localwave.player.data.SortOrder
import com.localwave.player.data.AccentTheme
import com.localwave.player.data.ArtShape
import com.localwave.player.data.ThemeMode
import com.localwave.player.playback.PlayerController
import com.localwave.player.util.DuplicateInput
import com.localwave.player.util.PlayStatInput
import com.localwave.player.util.duplicateGroups
import com.localwave.player.util.mostPlayedIds
import com.localwave.player.util.recentlyPlayedIds
import com.localwave.player.util.resumablePosition
import com.localwave.player.util.BulkPlaylistAdd
import com.localwave.player.util.planBulkPlaylistAdd
import com.localwave.player.util.withoutSong
import com.localwave.player.util.parsePlaylistEntryOrder
import com.localwave.player.util.serializePlaylistEntryOrder
import com.localwave.player.util.SmartContinueSong
import com.localwave.player.util.smartContinueIds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A partially played song that can be resumed where it was paused. */
data class ContinueItem(
    val song: Song,
    val positionMs: Long,
    val durationMs: Long
)

data class PlaylistUi(
    val id: Long,
    val name: String,
    val songs: List<Song>,
    /** Playlist row id per song in [songs] (same order/size). */
    val entryIds: List<Long> = emptyList()
)

class MusicViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = app.getSharedPreferences("localwave_settings", Context.MODE_PRIVATE)
    private val repository = MusicRepository(app)
    private val dao = AppDatabase.get(app).musicDao()

    val player = PlayerController(app)

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _loadedOnce = MutableStateFlow(false)
    val loadedOnce: StateFlow<Boolean> = _loadedOnce.asStateFlow()

    private val _sortOrder = MutableStateFlow(
        runCatching { SortOrder.valueOf(prefs.getString("sort", SortOrder.TITLE.name)!!) }
            .getOrDefault(SortOrder.TITLE)
    )
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(prefs.getString("theme", ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _accentTheme = MutableStateFlow(
        runCatching {
            AccentTheme.valueOf(prefs.getString("accent", AccentTheme.DYNAMIC.name)!!)
        }.getOrDefault(AccentTheme.DYNAMIC)
    )
    val accentTheme: StateFlow<AccentTheme> = _accentTheme.asStateFlow()

    /** Album-art shape in the player (square rounded corners, or round). */
    private val _artShape = MutableStateFlow(
        runCatching {
            ArtShape.valueOf(prefs.getString("art_shape", ArtShape.SQUARE.name)!!)
        }.getOrDefault(ArtShape.SQUARE)
    )
    val artShape: StateFlow<ArtShape> = _artShape.asStateFlow()

    /** Hide voice notes / ringtones shorter than 30 seconds. */
    private val _hideShort = MutableStateFlow(prefs.getBoolean("hide_short", true))
    val hideShort: StateFlow<Boolean> = _hideShort.asStateFlow()

    /** Seconds jumped by double-tapping the left/right of the artwork. */
    private val _doubleTapSeekSec = MutableStateFlow(
        prefs.getInt("double_tap_seek_sec", 10).takeIf { it in DOUBLE_TAP_SEEK_OPTIONS } ?: 10
    )
    val doubleTapSeekSec: StateFlow<Int> = _doubleTapSeekSec.asStateFlow()

    /**
     * When on, tapping a partially played song resumes it where it was
     * paused instead of starting from the beginning.
     */
    private val _resumePosition = MutableStateFlow(prefs.getBoolean("resume_position", true))
    val resumePosition: StateFlow<Boolean> = _resumePosition.asStateFlow()

    private val _nextResume = MutableStateFlow(prefs.getBoolean("next_resume", true))
    val nextResume: StateFlow<Boolean> = _nextResume.asStateFlow()

    /** Swipe the player artwork left/right for next/previous song. */
    private val _swipeArtwork = MutableStateFlow(prefs.getBoolean("swipe_artwork", true))
    val swipeArtwork: StateFlow<Boolean> = _swipeArtwork.asStateFlow()

    /** Crossfade length in seconds (0 = off, default). */
    /**
     * Saved order of the Playlists list entries (1.6.6): Liked /
     * Most played / Recently played are no longer pinned; every
     * entry can be moved and the order persists here.
     */
    private val _playlistEntryOrder = MutableStateFlow(
        parsePlaylistEntryOrder(prefs.getString("playlist_entry_order", null))
    )
    val playlistEntryOrder: StateFlow<List<String>> =
        _playlistEntryOrder.asStateFlow()

    fun savePlaylistEntryOrder(order: List<String>) {
        _playlistEntryOrder.value = order
        prefs.edit()
            .putString("playlist_entry_order", serializePlaylistEntryOrder(order))
            .apply()
    }

    /** Smart continue (1.8.0): opt-in, default OFF. */
    private val _smartContinue = MutableStateFlow(
        prefs.getBoolean("smart_continue", false)
    )
    val smartContinue: StateFlow<Boolean> = _smartContinue.asStateFlow()

    private val _crossfadeSec = MutableStateFlow(
        prefs.getInt("crossfade_sec", 0).takeIf { it in CROSSFADE_OPTIONS } ?: 0
    )
    val crossfadeSec: StateFlow<Int> = _crossfadeSec.asStateFlow()

    /**
     * Songs deleted from the device this session. MediaStore can lag
     * behind a delete, so refreshes filter these out instead of
     * resurrecting the row until the next manual rescan.
     */
    private val deletedSongIds = mutableSetOf<Long>()

    private val favoritesFlow = dao.observeFavorites()
    private val statsFlow = dao.observePlayStats()
    private val positionsFlow = dao.observePlaybackPositions()

    /**
     * Every partially played song, most recent first. Positions are stored
     * per song with no count limit, so any song resumes where it was paused;
     * Continue listening simply shows them most-recent-first.
     */
    val continueListening: StateFlow<List<ContinueItem>> =
        combine(_songs, positionsFlow) { songs, positions ->
            val byId = songs.associateBy { it.id }
            positions.sortedByDescending { it.updatedAt }
                .mapNotNull { pos ->
                    byId[pos.songId]?.let { song ->
                        ContinueItem(
                            song = song,
                            positionMs = pos.positionMs,
                            durationMs = if (pos.durationMs > 0) pos.durationMs else song.durationMs
                        )
                    }
                }
                .take(50)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val favoriteIds: StateFlow<Set<Long>> = favoritesFlow
        .combine(_songs) { favs, _ -> favs.map { it.songId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favoriteSongs: StateFlow<List<Song>> =
        combine(_songs, favoritesFlow) { songs, favs ->
            val byId = songs.associateBy { it.id }
            favs.mapNotNull { byId[it.songId] }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Smart playlists (1.6.0): top 50 from the existing play_stats
    // table (playCount + lastPlayedAt already tracked; no migration).
    val recentlyPlayed: StateFlow<List<Song>> =
        combine(_songs, statsFlow) { songs, stats ->
            val byId = songs.associateBy { it.id }
            recentlyPlayedIds(
                stats.map { PlayStatInput(it.songId, it.playCount, it.lastPlayedAt) }
            ).mapNotNull { byId[it] }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val mostPlayed: StateFlow<List<Song>> =
        combine(_songs, statsFlow) { songs, stats ->
            val byId = songs.associateBy { it.id }
            mostPlayedIds(
                stats.map { PlayStatInput(it.songId, it.playCount, it.lastPlayedAt) }
            ).mapNotNull { byId[it] }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val playCounts: StateFlow<Map<Long, Int>> = statsFlow
        .combine(_songs) { stats, _ -> stats.associate { it.songId to it.playCount } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val playlists: StateFlow<List<PlaylistUi>> =
        combine(_songs, dao.observePlaylists(), dao.observePlaylistSongs()) { songs, lists, entries ->
            val byId = songs.associateBy { it.id }
            lists.map { playlist ->
                val visible = entries.filter { it.playlistId == playlist.id }
                    .sortedWith(compareBy({ it.position }, { it.id }))
                    .mapNotNull { entry ->
                        byId[entry.songId]?.let { song -> song to entry.id }
                    }
                PlaylistUi(
                    id = playlist.id,
                    name = playlist.name,
                    songs = visible.map { it.first },
                    entryIds = visible.map { it.second }
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var sessionRestoreAttempted = false

    init {
        player.onTrackStarted = { songId ->
            viewModelScope.launch { dao.recordPlay(songId) }
        }
        player.onPositionChanged = { songId, positionMs, durationMs ->
            viewModelScope.launch { dao.savePlaybackPosition(songId, positionMs, durationMs) }
        }
        player.setCrossfadeSeconds(_crossfadeSec.value)
        player.smartContinueEnabled = _smartContinue.value
        player.smartContinueProvider = { lastSongId, queueIds ->
            val byId = _songs.value.associateBy { it.id }
            val last = lastSongId?.let { byId[it] }
            val ids = smartContinueIds(
                library = _songs.value.map {
                    SmartContinueSong(it.id, it.artist, it.album, it.folder)
                },
                last = last?.let {
                    SmartContinueSong(it.id, it.artist, it.album, it.folder)
                },
                queueIds = queueIds
            )
            ids.mapNotNull { byId[it] }
        }
        player.connect()
        // Restore the previous session once the controller is connected and
        // the library is loaded (whichever happens last).
        viewModelScope.launch {
            player.state.collect { state ->
                if (state.connected && _songs.value.isNotEmpty()) tryRestoreSession()
            }
        }
    }

    /**
     * If the app was killed since the last session, bring back its queue,
     * song and position, paused. Does nothing when playback is already
     * loaded (e.g. the service kept playing while the app was swiped away).
     */
    private fun tryRestoreSession() {
        if (sessionRestoreAttempted) return
        if (player.state.value.hasTrack) {
            sessionRestoreAttempted = true
            return
        }
        val session = player.savedSession() ?: run {
            sessionRestoreAttempted = true
            return
        }
        val byId = _songs.value.associateBy { it.id }
        val queue = session.queueSongIds.mapNotNull { byId[it] }
        if (queue.isEmpty()) {
            sessionRestoreAttempted = true
            return
        }
        if (player.restoreSession(queue, session)) {
            sessionRestoreAttempted = true
        }
    }

    /**
     * Play [list] from [index]. When the resume option is on (or [forceResume]
     * is set, as from Continue listening), a partially played song starts
     * where it was paused instead of from the beginning.
     */
    fun playSongs(
        list: List<Song>,
        index: Int,
        shuffle: Boolean,
        forceResume: Boolean = false,
        source: String? = null
    ) {
        val target = list.getOrNull(index)
        val startPosition = if (!shuffle && target != null &&
            (forceResume || _resumePosition.value)
        ) {
            val saved = positionsFlow.value.firstOrNull { it.songId == target.id }
            saved?.let { resumablePosition(it.positionMs, it.durationMs) } ?: 0L
        } else 0L
        player.playSongs(list, index, shuffle, startPositionMs = startPosition, source = source)
    }

    fun refreshLibrary() {
        if (_loading.value) return
        _loading.value = true
        viewModelScope.launch {
            runCatching {
                repository.loadSongs(if (_hideShort.value) 30_000L else 0L)
            }.onSuccess { loaded ->
                _songs.value = loaded.filter { it.id !in deletedSongIds }
                tryRestoreSession()
            }
            _loading.value = false
            _loadedOnce.value = true
        }
    }

    /**
     * A song was successfully deleted from the device: remove it from
     * every list immediately (all screens derive from [_songs]), drop
     * its local references, and take it out of the play queue. No
     * manual refresh needed.
     */
    fun onSongDeleted(songId: Long) = onSongsDeleted(listOf(songId))

    /** Batch form of [onSongDeleted] (batch select delete). */
    fun onSongsDeleted(songIds: List<Long>) {
        val distinct = songIds.distinct()
        deletedSongIds += distinct
        _songs.value = _songs.value.filter { it.id !in distinct }
        distinct.forEach { player.removeSongFromQueue(it) }
        viewModelScope.launch {
            distinct.forEach { dao.removeSongReferences(it) }
        }
    }

    fun songById(id: Long?): Song? = id?.let { wanted -> _songs.value.firstOrNull { it.id == wanted } }

    // ---- Derived groupings -------------------------------------------------

    fun albums(songs: List<Song>): List<Album> =
        songs.groupBy { it.albumId to it.album }
            .map { (key, list) ->
                Album(
                    id = key.first,
                    name = key.second,
                    artist = list.map { it.artist }.distinct().joinToString(", "),
                    songs = list.sortedWith(compareBy({ it.track }, { it.title.lowercase() }))
                )
            }
            .sortedBy { it.name.lowercase() }

    fun artists(songs: List<Song>): List<Artist> =
        songs.groupBy { it.artist }
            .map { (name, list) -> Artist(name, list.sortedBy { it.title.lowercase() }) }
            .sortedBy { it.name.lowercase() }

    fun folders(songs: List<Song>): List<Folder> =
        songs.groupBy { it.folder }
            .map { (name, list) -> Folder(name, list.sortedBy { it.title.lowercase() }) }
            .sortedBy { it.name.lowercase() }

    /** Duplicate groups (same title/artist/duration), biggest file first. */
    fun duplicates(): List<List<Song>> {
        val byId = _songs.value.associateBy { it.id }
        return duplicateGroups(
            _songs.value.map {
                DuplicateInput(it.id, it.title, it.artist, it.durationMs, it.sizeBytes)
            }
        ).map { group -> group.mapNotNull { byId[it.songId] } }
            .filter { it.size > 1 }
    }

    fun search(query: String): List<Song> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        return _songs.value.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q) ||
                it.folder.lowercase().contains(q) ||
                (it.genre?.lowercase()?.contains(q) == true)
        }
    }

    // ---- Favourites ---------------------------------------------------------

    fun toggleFavorite(song: Song) {
        viewModelScope.launch {
            if (song.id in favoriteIds.value) dao.removeFavorite(song.id)
            else dao.addFavorite(FavoriteEntity(song.id))
        }
    }

    /** Mark every song favourite (batch select; never un-favourites). */
    fun addFavorites(songs: List<Song>) {
        viewModelScope.launch {
            songs.map { it.id }.distinct().forEach { id ->
                if (id !in favoriteIds.value) {
                    dao.addFavorite(FavoriteEntity(id))
                }
            }
        }
    }

    // ---- Playlists ----------------------------------------------------------

    fun createPlaylist(name: String, firstSong: Song? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val id = dao.insertPlaylist(PlaylistEntity(name = clean))
            if (firstSong != null) {
                dao.insertPlaylistSong(PlaylistSongEntity(id, firstSong.id, 0))
            }
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { dao.renamePlaylist(id, name.trim()) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            dao.deletePlaylistSongs(id)
            dao.deletePlaylist(id)
        }
    }

    fun addToPlaylist(playlistId: Long, song: Song) {
        viewModelScope.launch {
            val next = dao.maxPosition(playlistId) + 1
            dao.insertPlaylistSong(PlaylistSongEntity(playlistId, song.id, next))
        }
    }

    /**
     * Add a whole folder/album/artist to [playlistId], in displayed
     * order, skipping songs already there. [onResult] runs on the
     * main thread with the added/skipped counts for the toast.
     */
    fun addSongsToPlaylist(
        playlistId: Long,
        songs: List<Song>,
        onResult: (BulkPlaylistAdd) -> Unit
    ) {
        viewModelScope.launch {
            onResult(dao.addSongsToPlaylist(playlistId, songs.map { it.id }))
        }
    }

    /**
     * Create a new playlist holding a whole folder/album/artist,
     * distinct songs in displayed order.
     */
    fun createPlaylistWithSongs(
        name: String,
        songs: List<Song>,
        onResult: (BulkPlaylistAdd) -> Unit
    ) {
        val clean = name.trim()
        if (clean.isEmpty() || songs.isEmpty()) return
        val plan = planBulkPlaylistAdd(songs.map { it.id }, emptyList())
        viewModelScope.launch {
            dao.insertPlaylistWithSongs(clean, plan.songIdsToAdd)
            onResult(plan)
        }
    }

    /**
     * Create a playlist from an imported .m3u file. [songs] is the
     * matched list in file order, duplicates included. The caller
     * (Screens) has already made [name] unique and reports the
     * matched/unmatched counts to the user.
     */
    fun importPlaylist(name: String, songs: List<Song>) {
        val clean = name.trim()
        if (clean.isEmpty() || songs.isEmpty()) return
        viewModelScope.launch {
            dao.insertPlaylistWithSongs(clean, songs.map { it.id })
        }
    }

    fun removeFromPlaylist(playlistId: Long, songId: Long) {
        viewModelScope.launch { dao.removePlaylistSong(playlistId, songId) }
    }

    /** Remove one exact entry (the right copy of a duplicated song). */
    fun removeFromPlaylistEntry(entryId: Long) {
        viewModelScope.launch { dao.removePlaylistSongById(entryId) }
    }

    /** Put a swipe-removed song back at its old place (Undo). */
    fun restoreToPlaylist(playlistId: Long, songId: Long, index: Int) {
        viewModelScope.launch {
            dao.insertPlaylistSongAt(playlistId, songId, index.coerceAtLeast(0))
        }
    }

    /** Remove the selected entries of a playlist (batch select). */
    fun removeFromPlaylistEntries(entryIds: List<Long>) {
        viewModelScope.launch { dao.removePlaylistSongsByIds(entryIds) }
    }

    fun moveInPlaylist(playlistId: Long, songs: List<Song>, from: Int, to: Int) {
        if (from !in songs.indices || to !in songs.indices) return
        val reordered = songs.toMutableList().apply { add(to, removeAt(from)) }
        viewModelScope.launch {
            // Rewrite in one go so duplicated songs keep their places.
            dao.replacePlaylistSongs(playlistId, reordered.map { it.id })
        }
    }

    /**
     * Move by entry row id: only positions change, so entries whose
     * song is currently missing from the library are left untouched.
     */
    fun moveInPlaylist(playlist: PlaylistUi, from: Int, to: Int) {
        if (from !in playlist.songs.indices || to !in playlist.songs.indices) return
        if (playlist.entryIds.size != playlist.songs.size) {
            moveInPlaylist(playlist.id, playlist.songs, from, to)
            return
        }
        val reorderedIds = playlist.entryIds.toMutableList()
            .apply { add(to, removeAt(from)) }
        viewModelScope.launch {
            dao.updatePlaylistSongPositions(
                reorderedIds.mapIndexed { index, entryId -> entryId to index }
            )
        }
    }

    // ---- Settings -----------------------------------------------------------

    fun setSortOrder(order: SortOrder) {
        _sortOrder.value = order
        prefs.edit().putString("sort", order.name).apply()
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
        prefs.edit().putString("theme", mode.name).apply()
    }

    fun setAccentTheme(accent: AccentTheme) {
        _accentTheme.value = accent
        prefs.edit().putString("accent", accent.name).apply()
    }

    fun setArtShape(shape: ArtShape) {
        _artShape.value = shape
        prefs.edit().putString("art_shape", shape.name).apply()
    }

    fun setResumePosition(enabled: Boolean) {
        _resumePosition.value = enabled
        prefs.edit().putBoolean("resume_position", enabled).apply()
    }

    fun setNextResume(enabled: Boolean) {
        _nextResume.value = enabled
        prefs.edit().putBoolean("next_resume", enabled).apply()
    }

    fun setCrossfadeSec(seconds: Int) {
        if (seconds !in CROSSFADE_OPTIONS) return
        _crossfadeSec.value = seconds
        prefs.edit().putInt("crossfade_sec", seconds).apply()
        player.setCrossfadeSeconds(seconds)
    }

    fun setSmartContinue(enabled: Boolean) {
        _smartContinue.value = enabled
        prefs.edit().putBoolean("smart_continue", enabled).apply()
        player.smartContinueEnabled = enabled
    }

    fun setSwipeArtwork(enabled: Boolean) {
        _swipeArtwork.value = enabled
        prefs.edit().putBoolean("swipe_artwork", enabled).apply()
    }

    fun setDoubleTapSeekSec(seconds: Int) {
        if (seconds !in DOUBLE_TAP_SEEK_OPTIONS) return
        _doubleTapSeekSec.value = seconds
        prefs.edit().putInt("double_tap_seek_sec", seconds).apply()
    }

    fun setHideShort(hide: Boolean) {
        _hideShort.value = hide
        prefs.edit().putBoolean("hide_short", hide).apply()
        refreshLibrary()
    }

    override fun onCleared() {
        player.release()
        super.onCleared()
    }
}

/** Choices offered for the double-tap seek amount, in seconds. */
val DOUBLE_TAP_SEEK_OPTIONS = listOf(0, 5, 10, 15, 30)

/** Crossfade choices offered in Settings, in seconds (0 = off). */
val CROSSFADE_OPTIONS = listOf(0, 2, 4, 6)
