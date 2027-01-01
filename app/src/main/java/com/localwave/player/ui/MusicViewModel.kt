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
import com.localwave.player.util.resumeStartPosition
import com.localwave.player.util.BulkPlaylistAdd
import com.localwave.player.util.planBulkPlaylistAdd
import com.localwave.player.util.withoutSong
import com.localwave.player.util.parsePlaylistEntryOrder
import com.localwave.player.util.serializePlaylistEntryOrder
import com.localwave.player.util.SmartContinueSong
import com.localwave.player.util.smartContinueIds
import com.localwave.player.util.DatedSong
import com.localwave.player.util.recentlyAddedIds
import com.localwave.player.util.jsonEscape
import com.localwave.player.util.isMusicBackup
import com.localwave.player.util.validatedBackupSetting
import com.localwave.player.util.BACKUP_SETTING_SPECS
import com.localwave.player.util.libraryScanErrorMessage
import com.localwave.player.util.isLibrarySongId
import com.localwave.player.util.EditedSongOverride
import com.localwave.player.util.editedOverrideStillNeeded
import com.localwave.player.util.folderDisplayLabels
import com.localwave.player.util.filteredQueueIndex
import kotlinx.coroutines.CancellationException
import com.localwave.player.util.loadSidecarLyrics
import com.localwave.player.util.lyricSnippet
import com.localwave.player.data.Loudness
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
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

    // Type-safe preference reads (P8, 2.0.30): a backup restored
    // by an older build could have written a wrong-typed value;
    // getBoolean/getInt/... would then throw ClassCastException
    // on every launch. These fall back to the default instead.
    private fun safeBoolean(key: String, default: Boolean): Boolean =
        runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)
    private fun safeInt(key: String, default: Int): Int =
        runCatching { prefs.getInt(key, default) }.getOrDefault(default)
    private fun safeString(key: String, default: String?): String? =
        runCatching { prefs.getString(key, default) }.getOrDefault(default)
    private fun safeStringSet(key: String): Set<String> =
        runCatching {
            prefs.getStringSet(key, emptySet())?.toSet() ?: emptySet()
        }.getOrDefault(emptySet())
    private val repository = MusicRepository(app)
    private val dao = AppDatabase.get(app).musicDao()

    val player = PlayerController.shared(app)

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    private val _loadedOnce = MutableStateFlow(false)
    val loadedOnce: StateFlow<Boolean> = _loadedOnce.asStateFlow()

    /** Last library-scan failure, shown with Retry (P3, 2.0.30). */
    private val _libraryError = MutableStateFlow<String?>(null)
    val libraryError: StateFlow<String?> = _libraryError.asStateFlow()

    fun dismissLibraryError() {
        _libraryError.value = null
    }

    private val _sortOrder = MutableStateFlow(
        runCatching { SortOrder.valueOf(safeString("sort", SortOrder.TITLE.name)!!) }
            .getOrDefault(SortOrder.TITLE)
    )
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _themeMode = MutableStateFlow(
        runCatching { ThemeMode.valueOf(safeString("theme", ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
    )
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _accentTheme = MutableStateFlow(
        runCatching {
            AccentTheme.valueOf(safeString("accent", AccentTheme.DYNAMIC.name)!!)
        }.getOrDefault(AccentTheme.DYNAMIC)
    )
    val accentTheme: StateFlow<AccentTheme> = _accentTheme.asStateFlow()

    /** Album-art shape in the player (square rounded corners, or round). */
    private val _artShape = MutableStateFlow(
        runCatching {
            ArtShape.valueOf(safeString("art_shape", ArtShape.SQUARE.name)!!)
        }.getOrDefault(ArtShape.SQUARE)
    )
    val artShape: StateFlow<ArtShape> = _artShape.asStateFlow()

    /** Hide voice notes / ringtones shorter than 30 seconds. */
    private val _hideShort = MutableStateFlow(safeBoolean("hide_short", true))
    val hideShort: StateFlow<Boolean> = _hideShort.asStateFlow()

    /** Seconds jumped by double-tapping the left/right of the artwork. */
    private val _doubleTapSeekSec = MutableStateFlow(
        safeInt("double_tap_seek_sec", 10).takeIf { it in DOUBLE_TAP_SEEK_OPTIONS } ?: 10
    )
    val doubleTapSeekSec: StateFlow<Int> = _doubleTapSeekSec.asStateFlow()

    /**
     * When on, tapping a partially played song resumes it where it was
     * paused instead of starting from the beginning.
     */
    private val _resumePosition = MutableStateFlow(safeBoolean("resume_position", true))
    val resumePosition: StateFlow<Boolean> = _resumePosition.asStateFlow()

    private val _nextResume = MutableStateFlow(safeBoolean("next_resume", true))
    val nextResume: StateFlow<Boolean> = _nextResume.asStateFlow()

    /** Swipe the player artwork left/right for next/previous song. */
    private val _swipeArtwork = MutableStateFlow(safeBoolean("swipe_artwork", true))
    val swipeArtwork: StateFlow<Boolean> = _swipeArtwork.asStateFlow()

    /** Volume slider on the player screen (2.0.25, default on). */
    private val _showVolumeSlider =
        MutableStateFlow(safeBoolean("show_volume_slider", true))
    val showVolumeSlider: StateFlow<Boolean> = _showVolumeSlider.asStateFlow()

    /**
     * Slide down anywhere on the player to the mini player and
     * slide up anywhere to open the queue (2.0.25, default on).
     */
    private val _playerSlideGestures =
        MutableStateFlow(safeBoolean("player_slide_gestures", true))
    val playerSlideGestures: StateFlow<Boolean> =
        _playerSlideGestures.asStateFlow()

    /** Crossfade length in seconds (0 = off, default). */
    /**
     * Saved order of the Playlists list entries (1.6.6): Liked /
     * Most played / Recently played are no longer pinned; every
     * entry can be moved and the order persists here.
     */
    private val _playlistEntryOrder = MutableStateFlow(
        parsePlaylistEntryOrder(safeString("playlist_entry_order", null))
    )
    val playlistEntryOrder: StateFlow<List<String>> =
        _playlistEntryOrder.asStateFlow()

    private val _pinnedPlaylists = MutableStateFlow(
        safeStringSet("pinned_playlists")
    )
    val pinnedPlaylists: StateFlow<Set<String>> =
        _pinnedPlaylists.asStateFlow()
    fun togglePinnedPlaylist(key: String) {
        val next = if (key in _pinnedPlaylists.value)
            _pinnedPlaylists.value - key else _pinnedPlaylists.value + key
        _pinnedPlaylists.value = next
        prefs.edit().putStringSet("pinned_playlists", next).apply()
    }

    private fun boolFlow(key: String, default: Boolean) =
        MutableStateFlow(safeBoolean(key, default))
    private val _gapless = boolFlow("gapless", true)
    val gapless: StateFlow<Boolean> = _gapless.asStateFlow()
    private val _normalization = boolFlow("normalization", false)
    val normalization: StateFlow<Boolean> = _normalization.asStateFlow()
    private val _autoResume = boolFlow("auto_resume_headphones", false)
    val autoResume: StateFlow<Boolean> = _autoResume.asStateFlow()
    private val _autoPause = boolFlow("auto_pause_disconnect", false)
    val autoPause: StateFlow<Boolean> = _autoPause.asStateFlow()
    fun setGapless(v: Boolean) {
        _gapless.value = v; prefs.edit().putBoolean("gapless", v).apply()
        player.setGapless(v)
    }
    fun setNormalization(v: Boolean) {
        _normalization.value = v
        prefs.edit().putBoolean("normalization", v).apply()
        player.setNormalization(v)
        if (v) prepareNormalization(player.state.value.currentSongId)
    }
    fun setAutoResume(v: Boolean) {
        _autoResume.value = v
        prefs.edit().putBoolean("auto_resume_headphones", v).apply()
    }
    fun setAutoPause(v: Boolean) {
        _autoPause.value = v
        prefs.edit().putBoolean("auto_pause_disconnect", v).apply()
    }
    private val loudnessCache = mutableMapOf<Long, Float?>()
    fun prepareNormalization(songId: Long?) {
        if (!_normalization.value || songId == null) return
        if (loudnessCache.containsKey(songId)) {
            player.refreshNormalization(); return
        }
        val song = songById(songId) ?: return
        viewModelScope.launch {
            val gain = withContext(Dispatchers.IO) {
                val key = "loudness_${song.id}_${song.sizeBytes}"
                if (prefs.contains(key)) {
                    runCatching { prefs.getFloat(key, 0f) }.getOrDefault(0f)
                        .takeIf { it != 999f }
                } else {
                    val computed = Loudness.gainDb(getApplication(), song)
                    prefs.edit().putFloat(key, computed ?: 999f).apply()
                    computed
                }
            }
            loudnessCache[songId] = gain
            player.refreshNormalization()
        }
    }

    fun savePlaylistEntryOrder(order: List<String>) {
        _playlistEntryOrder.value = order
        prefs.edit()
            .putString("playlist_entry_order", serializePlaylistEntryOrder(order))
            .apply()
    }

    /** Smart continue (1.8.0): opt-in, default OFF. */
    private val _smartContinue = MutableStateFlow(
        safeBoolean("smart_continue", false)
    )
    val smartContinue: StateFlow<Boolean> = _smartContinue.asStateFlow()

    private val _crossfadeSec = MutableStateFlow(
        safeInt("crossfade_sec", 0).takeIf { it in CROSSFADE_OPTIONS } ?: 0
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

    fun recentlyAdded(days: Int): List<Song> {
        val byId = _songs.value.associateBy { it.id }
        return recentlyAddedIds(
            _songs.value.map { DatedSong(it.id, it.dateAddedSec) },
            System.currentTimeMillis() / 1000, days
        ).mapNotNull { byId[it] }
    }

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
    // Tag edits applied immediately and kept over a stale
    // MediaStore reload until the rescan catches up (1.9.1).
    private val editedSongs = mutableMapOf<Long, Song>()

    init {
        player.onTrackStarted = { songId ->
            // External files (negative ids) write no stats.
            if (isLibrarySongId(songId)) {
                viewModelScope.launch { dao.recordPlay(songId) }
                prepareNormalization(songId)
            }
        }
        player.onPositionChanged = { songId, positionMs, durationMs ->
            if (isLibrarySongId(songId)) {
                viewModelScope.launch {
                    dao.savePlaybackPosition(songId, positionMs, durationMs)
                }
            }
        }
        player.setCrossfadeSeconds(_crossfadeSec.value)
        player.smartContinueEnabled = _smartContinue.value
        player.normalizationProvider = { id -> id?.let { loudnessCache[it] } }
        player.normalizationEnabled = _normalization.value
        player.gaplessEnabled = _gapless.value
        player.smartContinueProvider = { lastSongId, queueIds ->
            val byId = _songs.value.associateBy { it.id }
            val last = lastSongId?.let { byId[it] }
            val ids = smartContinueIds(
                library = _songs.value.map {
                    SmartContinueSong(it.id, it.artist, it.album, it.folderPath.ifEmpty { it.folder })
                },
                last = last?.let {
                    SmartContinueSong(it.id, it.artist, it.album, it.folderPath.ifEmpty { it.folder })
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
        // Map the saved position into the filtered queue, so a
        // deleted song before the current one (or a duplicated
        // current song) resumes at the right entry (2.0.31).
        val restoredIndex = filteredQueueIndex(
            session.queueSongIds, byId.keys,
            session.queueIndex, session.currentSongId
        )
        if (player.restoreSession(
                queue, session.copy(queueIndex = restoredIndex)
            )) {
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
            saved?.let { resumeStartPosition(it.positionMs, it.durationMs) } ?: 0L
        } else 0L
        player.playSongs(list, index, shuffle, startPositionMs = startPosition, source = source)
    }

    fun refreshLibrary() {
        if (_loading.value) return
        _loading.value = true
        viewModelScope.launch {
            try {
                val loaded = repository.loadSongs(
                    if (_hideShort.value) 30_000L else 0L
                )
                // Evict tag-edit overrides MediaStore has caught
                // up with (or a newer external edit superseded),
                // so they cannot mask later changes forever.
                val loadedById = loaded.associateBy { it.id }
                editedSongs.entries.removeAll { (id, edited) ->
                    val scanned = loadedById[id] ?: return@removeAll false
                    !editedOverrideStillNeeded(
                        EditedSongOverride(
                            edited.title, edited.artist, edited.album,
                            edited.dateModifiedSec
                        ),
                        EditedSongOverride(
                            scanned.title, scanned.artist, scanned.album,
                            scanned.dateModifiedSec
                        )
                    )
                }
                _songs.value = loaded.filter { it.id !in deletedSongIds }
                    .map { editedSongs[it.id] ?: it }
                _libraryError.value = null
                _loadedOnce.value = true
                tryRestoreSession()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                // Keep the previous library; never mark a failed
                // scan as loaded (P3, 2.0.30).
                _libraryError.value = libraryScanErrorMessage(
                    error is SecurityException, error.message
                )
            } finally {
                _loading.value = false
            }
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
        distinct.forEach { editedSongs.remove(it) }
        _songs.value = _songs.value.filter { it.id !in distinct }
        distinct.forEach { player.removeSongFromQueue(it) }
        viewModelScope.launch {
            distinct.forEach { dao.removeSongReferences(it) }
        }
    }

    fun onTagsSaved(song: Song, title: String, artist: String, album: String) {
        val updated = song.copy(
            title = title.trim(), artist = artist.trim(), album = album.trim(),
            dateModifiedSec = System.currentTimeMillis() / 1000
        )
        editedSongs.remove(updated.id)
        editedSongs[updated.id] = updated
        while (editedSongs.size > 100) {
            editedSongs.remove(editedSongs.keys.first())
        }
        _songs.value = com.localwave.player.util.replaceById(
            _songs.value, updated.id, { it.id }, updated
        )
        com.localwave.player.data.SongArtworkLoader.invalidate(updated.artwork)
        player.updateSongMetadata(updated)
        // Rescan just this file, then reload; editedSongs keeps
        // the new values if MediaStore is still stale.
        val path = updated.path
        if (!path.isNullOrBlank()) {
            android.media.MediaScannerConnection.scanFile(
                getApplication(), arrayOf(path), null
            ) { _, _ -> refreshLibrary() }
        } else refreshLibrary()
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
                    songs = list.sortedWith(compareBy({ it.disc }, { it.track }, { it.title.lowercase() }))
                )
            }
            .sortedBy { it.name.lowercase() }

    fun artists(songs: List<Song>): List<Artist> =
        songs.groupBy { it.artist }
            .map { (name, list) -> Artist(name, list.sortedBy { it.title.lowercase() }) }
            .sortedBy { it.name.lowercase() }

    fun folders(songs: List<Song>): List<Folder> {
        // Group by folder path, not leaf name: "Music" and
        // "Download/Music" are different folders (2.0.31).
        // Songs without a known path fall back to the leaf.
        val grouped = songs.groupBy { it.folderPath.ifEmpty { it.folder } }
        val labels = folderDisplayLabels(grouped.keys)
        return grouped.map { (key, list) ->
            Folder(
                name = labels[key] ?: key,
                songs = list.sortedBy { it.title.lowercase() },
                key = key
            )
        }.sortedBy { it.name.lowercase() }
    }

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
                it.folderPath.lowercase().contains(q) ||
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
            if (firstSong != null) {
                dao.insertPlaylistWithSongs(clean, listOf(firstSong.id))
            } else {
                dao.insertPlaylist(PlaylistEntity(name = clean))
            }
        }
    }

    fun renamePlaylist(id: Long, name: String) {
        if (name.isBlank()) return
        viewModelScope.launch { dao.renamePlaylist(id, name.trim()) }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch { dao.deletePlaylistWithSongs(id) }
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

    // ---- Lyrics search (1.9.0) ---------------------------------------------
    private val lyricsCache = mutableMapOf<Long, List<com.localwave.player.util.LyricLine>>()
    private val _lyricSnippets =
        MutableStateFlow<Map<Long, String>>(emptyMap())
    val lyricSnippets: StateFlow<Map<Long, String>> =
        _lyricSnippets.asStateFlow()
    fun searchLyrics(query: String) {
        if (query.trim().length < 2) {
            _lyricSnippets.value = emptyMap(); return
        }
        viewModelScope.launch {
            val songs = _songs.value
            val found = withContext(Dispatchers.IO) {
                val out = mutableMapOf<Long, String>()
                for (song in songs) {
                    val lines = lyricsCache.getOrPut(song.id) {
                        loadSidecarLyrics(song.path)
                    }
                    lyricSnippet(lines, query)?.let { out[song.id] = it }
                    if (out.size >= 100) break
                }
                out
            }
            _lyricSnippets.value = found
        }
    }
    fun searchWithLyrics(query: String): List<Song> {
        val base = search(query)
        val lyricIds = _lyricSnippets.value.keys
        val extra = _songs.value.filter {
            it.id in lyricIds && base.none { b -> b.id == it.id }
        }
        return base + extra
    }

    // ---- Backup / restore (1.9.0) -------------------------------------------
    fun exportBackupJson(): String {
        val root = JSONObject()
        root.put("app", "com.localwave.player")
        root.put("backupVersion", 1)
        root.put("exportedAt", System.currentTimeMillis())
        val lists = JSONArray()
        for (playlist in playlists.value) {
            val obj = JSONObject()
            obj.put("name", playlist.name)
            val arr = JSONArray()
            for (song in playlist.songs) {
                arr.put(JSONObject().apply {
                    put("id", song.id); put("title", song.title)
                    put("artist", song.artist); put("path", song.path ?: "")
                })
            }
            obj.put("songs", arr); lists.put(obj)
        }
        root.put("playlists", lists)
        root.put("favourites", JSONArray(favoriteIds.value.toList()))
        val stats = JSONArray()
        for ((id, count) in playCounts.value) {
            stats.put(JSONObject().apply {
                put("id", id); put("count", count)
            })
        }
        root.put("playCounts", stats)
        // Only allowlisted settings are exported (P8, 2.0.30),
        // so a backup can never carry loudness caches or
        // unknown/future keys into a restore.
        val settings = JSONObject()
        for ((key, value) in prefs.all) {
            if (key !in BACKUP_SETTING_SPECS) continue
            val raw: Any? = when (value) {
                is Set<*> -> value.map { it.toString() }
                else -> value
            }
            when (val valid = validatedBackupSetting(key, raw)) {
                is String -> settings.put(key, valid)
                is Boolean -> settings.put(key, valid)
                is Int -> settings.put(key, valid)
                is Set<*> -> settings.put(key, JSONArray(valid.toList()))
            }
        }
        root.put("settings", settings)
        return root.toString(2)
    }

    /**
     * Restore by merging; returns a plain report.
     *
     * Validate-first (P8, 2.0.30): the whole file is parsed,
     * type-checked, size-capped and matched against the library
     * before anything is written. Structural problems reject
     * the backup with existing data untouched. Settings are
     * allowlisted with exact types/values; unknown or
     * wrong-typed settings are skipped and counted, never
     * written. Database changes then apply in one transaction.
     */
    suspend fun restoreBackupJson(text: String): String {
        require(text.length <= 20_000_000) { "Backup file is too large" }
        require(isMusicBackup(text)) { "Not a Music backup file" }
        val root = try {
            JSONObject(text)
        } catch (error: Exception) {
            throw IllegalArgumentException("Backup file is damaged")
        }
        require(root.opt("app") == "com.localwave.player") {
            "Not a Music backup file"
        }
        val version = root.opt("backupVersion")
        require(
            (version is Int || version is Long) &&
                (version as Number).toLong() == 1L
        ) { "Unsupported backup version" }

        fun bad(): Nothing =
            throw IllegalArgumentException("Backup file is damaged")
        fun optArray(key: String): JSONArray {
            val value = root.opt(key) ?: return JSONArray()
            return value as? JSONArray ?: bad()
        }
        fun integral(value: Any?): Long? = when (value) {
            is Int -> value.toLong()
            is Long -> value
            else -> null
        }
        fun optText(obj: JSONObject, key: String, max: Int): String {
            val value = obj.opt(key) ?: return ""
            val textValue = value as? String ?: bad()
            if (textValue.length > max) bad()
            return textValue
        }

        val byId = _songs.value.associateBy { it.id }
        val byPath = _songs.value.mapNotNull { s ->
            s.path?.let { it to s }
        }.toMap()
        val byTitleArtist = _songs.value.associateBy {
            it.title.lowercase() + "|" + it.artist.lowercase()
        }

        // ---- Validate + match playlists (no writes yet) ----
        val lists = optArray("playlists")
        require(lists.length() <= 1_000) { "Backup file is too large" }
        val plannedPlaylists = mutableListOf<Pair<String, List<Long>>>()
        var totalPlaylistSongs = 0
        val existingNames = playlists.value.map { it.name }.toMutableList()
        for (i in 0 until lists.length()) {
            val obj = lists.opt(i) as? JSONObject ?: bad()
            val rawName = optText(obj, "name", 200).trim()
            val arrValue = obj.opt("songs")
            val arr = when (arrValue) {
                null -> JSONArray()
                is JSONArray -> arrValue
                else -> bad()
            }
            require(arr.length() <= 20_000) {
                "Backup file is too large"
            }
            totalPlaylistSongs += arr.length()
            require(totalPlaylistSongs <= 100_000) {
                "Backup file is too large"
            }
            val matchedIds = mutableListOf<Long>()
            for (j in 0 until arr.length()) {
                val songObj = arr.opt(j) as? JSONObject ?: bad()
                val idValue = songObj.opt("id")
                val id = if (idValue == null) -1L
                    else integral(idValue) ?: bad()
                val path = optText(songObj, "path", 4_096)
                val title = optText(songObj, "title", 1_000)
                val artist = optText(songObj, "artist", 1_000)
                val song = byId[id] ?: byPath[path]
                    ?: byTitleArtist[
                        title.lowercase() + "|" + artist.lowercase()
                    ]
                if (song != null) matchedIds += song.id
            }
            if (matchedIds.isEmpty()) continue
            val name = com.localwave.player.util.uniquePlaylistName(
                rawName.ifEmpty { "Restored playlist" }, existingNames
            )
            existingNames += name
            plannedPlaylists += name to matchedIds
        }

        // ---- Validate favourites + play counts ----
        val favs = optArray("favourites")
        require(favs.length() <= 100_000) { "Backup file is too large" }
        val plannedFavourites = LinkedHashSet<Long>()
        for (i in 0 until favs.length()) {
            val id = integral(favs.opt(i)) ?: bad()
            if (id in byId) plannedFavourites += id
        }
        val counts = optArray("playCounts")
        require(counts.length() <= 100_000) {
            "Backup file is too large"
        }
        val plannedCounts = mutableMapOf<Long, Int>()
        for (i in 0 until counts.length()) {
            val obj = counts.opt(i) as? JSONObject ?: bad()
            val id = integral(obj.opt("id")) ?: bad()
            val count = integral(obj.opt("count")) ?: bad()
            require(count in 0..10_000_000L) {
                "Backup file is damaged"
            }
            if (id in byId && count > 0) {
                val existing = plannedCounts[id] ?: 0
                plannedCounts[id] = maxOf(existing, count.toInt())
            }
        }

        // ---- Validate settings (allowlist; skip + count bad) ----
        val settingsValue = root.opt("settings")
        val settings = when (settingsValue) {
            null -> null
            is JSONObject -> settingsValue
            else -> bad()
        }
        val plannedSettings = mutableMapOf<String, Any>()
        var skippedSettings = 0
        if (settings != null) {
            require(settings.length() <= 200) {
                "Backup file is too large"
            }
            val keys = settings.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val raw = settings.opt(key)
                val rawValue: Any? = if (raw is JSONArray) {
                    (0 until raw.length()).map { raw.opt(it) }
                } else raw
                val valid = validatedBackupSetting(key, rawValue)
                if (valid == null) skippedSettings++
                else plannedSettings[key] = valid
            }
        }

        // ---- Apply: database in one transaction, then settings ----
        dao.restoreBackupData(
            plannedPlaylists, plannedFavourites, plannedCounts
        )
        var settingsApplied = false
        if (plannedSettings.isNotEmpty()) {
            val editor = prefs.edit()
            for ((key, value) in plannedSettings) {
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Set<*> -> editor.putStringSet(
                        key, value.map { it.toString() }.toSet()
                    )
                }
            }
            settingsApplied = editor.commit()
            if (settingsApplied) reloadSettingsFromPrefs()
        }
        val songCount = plannedPlaylists.sumOf { it.second.size }
        return "Restored ${plannedPlaylists.size} playlists " +
            "($songCount songs) and ${plannedFavourites.size} " +
            "favourites, ${plannedCounts.size} history entries." +
            when {
                plannedSettings.isEmpty() -> ""
                settingsApplied -> " Settings applied."
                else -> " Settings could not be saved."
            } +
            if (skippedSettings > 0) {
                " $skippedSettings invalid setting(s) skipped."
            } else ""
    }

    private fun reloadSettingsFromPrefs() {
        _themeMode.value = runCatching {
            ThemeMode.valueOf(safeString("theme", "SYSTEM")!!)
        }.getOrDefault(ThemeMode.SYSTEM)
        _accentTheme.value = runCatching {
            AccentTheme.valueOf(safeString("accent", "DYNAMIC")!!)
        }.getOrDefault(AccentTheme.DYNAMIC)
        _artShape.value = runCatching {
            ArtShape.valueOf(safeString("art_shape", "SQUARE")!!)
        }.getOrDefault(ArtShape.SQUARE)
        _hideShort.value = safeBoolean("hide_short", true)
        _resumePosition.value = safeBoolean("resume_position", true)
        _nextResume.value = safeBoolean("next_resume", true)
        _swipeArtwork.value = safeBoolean("swipe_artwork", true)
        _showVolumeSlider.value = safeBoolean("show_volume_slider", true)
        _playerSlideGestures.value =
            safeBoolean("player_slide_gestures", true)
        _smartContinue.value = safeBoolean("smart_continue", false)
        player.smartContinueEnabled = _smartContinue.value
        _crossfadeSec.value = safeInt("crossfade_sec", 0)
            .takeIf { it in CROSSFADE_OPTIONS } ?: 0
        player.setCrossfadeSeconds(_crossfadeSec.value)
        _gapless.value = safeBoolean("gapless", true)
        player.setGapless(_gapless.value)
        _normalization.value = safeBoolean("normalization", false)
        player.setNormalization(_normalization.value)
        _autoResume.value =
            safeBoolean("auto_resume_headphones", false)
        _autoPause.value =
            safeBoolean("auto_pause_disconnect", false)
        _pinnedPlaylists.value =
            safeStringSet("pinned_playlists")
        _playlistEntryOrder.value = parsePlaylistEntryOrder(
            safeString("playlist_entry_order", null)
        )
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

    fun setShowVolumeSlider(enabled: Boolean) {
        _showVolumeSlider.value = enabled
        prefs.edit().putBoolean("show_volume_slider", enabled).apply()
    }

    fun setPlayerSlideGestures(enabled: Boolean) {
        _playerSlideGestures.value = enabled
        prefs.edit().putBoolean("player_slide_gestures", enabled).apply()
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
        // PlayerController is process-shared (1.9.9) with the
        // Android 11 player activity; releasing it here would kill
        // controls in the other activity. It lives with the process,
        // like the playback service it talks to.
        super.onCleared()
    }
}

/** Choices offered for the double-tap seek amount, in seconds. */
val DOUBLE_TAP_SEEK_OPTIONS = listOf(0, 5, 10, 15, 30)

/** Crossfade choices offered in Settings, in seconds (0 = off). */
val CROSSFADE_OPTIONS = listOf(0, 2, 4, 6)
