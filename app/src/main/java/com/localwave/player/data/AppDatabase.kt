package com.localwave.player.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import com.localwave.player.util.BulkPlaylistAdd
import com.localwave.player.util.planBulkPlaylistAdd

data class PlaylistEntity(
    val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class PlaylistSongEntity(
    val playlistId: Long,
    val songId: Long,
    val position: Int,
    /** Row id (DB v3+). A playlist may hold the same song twice. */
    val id: Long = 0
)

data class FavoriteEntity(
    val songId: Long,
    val addedAt: Long = System.currentTimeMillis()
)

data class PlaybackPositionEntity(
    val songId: Long,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long
)

data class PlayStatEntity(
    val songId: Long,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0
)

/**
 * Local storage for playlists, favourites and play counts.
 *
 * Plain SQLite (no code generation, no extra dependencies) with
 * [MutableStateFlow]s re-queried after every write, so the UI updates
 * immediately. Everything stays on the device.
 */
class MusicDao(context: Context) {

    private val helper = object : SQLiteOpenHelper(context, "localwave.db", null, 4) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE playlists (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, createdAt INTEGER NOT NULL)"
            )
            // No (playlistId, songId) primary key: the same song may
            // appear twice in one playlist (imported .m3u order and
            // duplicates are preserved, 1.6.2).
            db.execSQL(
                "CREATE TABLE playlist_songs (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "playlistId INTEGER NOT NULL, songId INTEGER NOT NULL, " +
                    "position INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE favorites (" +
                    "songId INTEGER PRIMARY KEY, addedAt INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE play_stats (" +
                    "songId INTEGER PRIMARY KEY, playCount INTEGER NOT NULL, " +
                    "lastPlayedAt INTEGER NOT NULL)"
            )
            createPositionsTable(db)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            // v2: per-song resume positions. Existing data is kept.
            if (oldVersion < 2) createPositionsTable(db)
            // v3: playlist_songs gains a row id and loses its
            // (playlistId, songId) primary key so duplicate songs in
            // one playlist are possible. Rows are copied in order.
            // v4: backfill play counts left at 0 by older builds
            // while lastPlayedAt was recorded, which left Most
            // played empty while Recently played filled (1.9.2).
            if (oldVersion < 4) {
                db.execSQL(
                    "UPDATE play_stats SET playCount = 1 " +
                        "WHERE playCount <= 0 AND lastPlayedAt > 0"
                )
            }
            if (oldVersion < 3) {
                db.execSQL(
                    "CREATE TABLE playlist_songs_new (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                        "playlistId INTEGER NOT NULL, songId INTEGER NOT NULL, " +
                        "position INTEGER NOT NULL)"
                )
                db.execSQL(
                    "INSERT INTO playlist_songs_new (playlistId, songId, position) " +
                        "SELECT playlistId, songId, position FROM playlist_songs " +
                        "ORDER BY playlistId ASC, position ASC"
                )
                db.execSQL("DROP TABLE playlist_songs")
                db.execSQL("ALTER TABLE playlist_songs_new RENAME TO playlist_songs")
            }
        }

        private fun createPositionsTable(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS playback_positions (" +
                    "songId INTEGER PRIMARY KEY, positionMs INTEGER NOT NULL, " +
                    "durationMs INTEGER NOT NULL, updatedAt INTEGER NOT NULL)"
            )
        }
    }

    private val db: SQLiteDatabase get() = helper.writableDatabase

    private val playlistsFlow = MutableStateFlow<List<PlaylistEntity>>(emptyList())
    private val playlistSongsFlow = MutableStateFlow<List<PlaylistSongEntity>>(emptyList())
    private val favoritesFlow = MutableStateFlow<List<FavoriteEntity>>(emptyList())
    private val playStatsFlow = MutableStateFlow<List<PlayStatEntity>>(emptyList())
    private val positionsFlow = MutableStateFlow<List<PlaybackPositionEntity>>(emptyList())

    // All database work runs on IO (P4, 2.0.30): construction
    // happens on the main thread (ViewModel), so the first open,
    // backfill and full refresh are deferred to a background
    // scope instead of blocking the first frame. Flows start
    // empty and fill in when the initial load lands; writes are
    // synchronized with refreshes, so an early write cannot be
    // overwritten by the initial load.
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        ioScope.launch {
            runCatching {
                synchronized(this@MusicDao) {
                    // Defensive backfill (1.9.2): any played row
                    // must count at least once, whatever build
                    // wrote it.
                    runCatching {
                        db.execSQL(
                            "UPDATE play_stats SET playCount = 1 " +
                                "WHERE playCount <= 0 AND lastPlayedAt > 0"
                        )
                    }
                }
                refreshAll()
            }
        }
    }

    /** Run a database operation off the caller's thread. */
    private suspend fun <T> io(block: () -> T): T =
        withContext(Dispatchers.IO) { block() }

    private fun refreshPlaylists() {
        synchronized(this) { playlistsFlow.value = queryPlaylists() }
    }

    private fun refreshPlaylistSongs() {
        synchronized(this) {
            playlistSongsFlow.value = queryPlaylistSongs()
        }
    }

    private fun refreshFavorites() {
        synchronized(this) { favoritesFlow.value = queryFavorites() }
    }

    private fun refreshPlayStats() {
        synchronized(this) { playStatsFlow.value = queryPlayStats() }
    }

    private fun refreshPositions() {
        synchronized(this) { positionsFlow.value = queryPositions() }
    }

    private fun refreshAll() {
        refreshPlaylists()
        refreshPlaylistSongs()
        refreshFavorites()
        refreshPlayStats()
        refreshPositions()
    }

    private fun queryPlaylists(): List<PlaylistEntity> {
        val out = mutableListOf<PlaylistEntity>()
        db.rawQuery("SELECT id, name, createdAt FROM playlists ORDER BY name COLLATE NOCASE ASC", null)
            .use { c ->
                while (c.moveToNext()) {
                    out += PlaylistEntity(c.getLong(0), c.getString(1), c.getLong(2))
                }
            }
        return out
    }

    private fun queryPlaylistSongs(): List<PlaylistSongEntity> {
        val out = mutableListOf<PlaylistSongEntity>()
        db.rawQuery(
            "SELECT playlistId, songId, position, id FROM playlist_songs " +
                "ORDER BY playlistId ASC, position ASC, id ASC", null
        ).use { c ->
            while (c.moveToNext()) {
                out += PlaylistSongEntity(
                    c.getLong(0), c.getLong(1), c.getInt(2), c.getLong(3)
                )
            }
        }
        return out
    }

    private fun queryFavorites(): List<FavoriteEntity> {
        val out = mutableListOf<FavoriteEntity>()
        db.rawQuery("SELECT songId, addedAt FROM favorites ORDER BY addedAt DESC", null)
            .use { c ->
                while (c.moveToNext()) out += FavoriteEntity(c.getLong(0), c.getLong(1))
            }
        return out
    }

    private fun queryPlayStats(): List<PlayStatEntity> {
        val out = mutableListOf<PlayStatEntity>()
        db.rawQuery("SELECT songId, playCount, lastPlayedAt FROM play_stats", null)
            .use { c ->
                while (c.moveToNext()) {
                    out += PlayStatEntity(c.getLong(0), c.getInt(1), c.getLong(2))
                }
            }
        return out
    }

    private fun queryPositions(): List<PlaybackPositionEntity> {
        val out = mutableListOf<PlaybackPositionEntity>()
        db.rawQuery(
            "SELECT songId, positionMs, durationMs, updatedAt FROM playback_positions " +
                "ORDER BY updatedAt DESC", null
        ).use { c ->
            while (c.moveToNext()) {
                out += PlaybackPositionEntity(c.getLong(0), c.getLong(1), c.getLong(2), c.getLong(3))
            }
        }
        return out
    }

    // ---- Playback positions (resume / continue listening) -------------------

    fun observePlaybackPositions(): StateFlow<List<PlaybackPositionEntity>> = positionsFlow

    /**
     * Remember where a song was paused. Positions that are not genuinely
     * partial (see resumablePosition) clear any saved position instead, so
     * finished songs start from the beginning next time.
     */
    suspend fun savePlaybackPosition(songId: Long, positionMs: Long, durationMs: Long) = io {
        // External files (negative ids) never write positions.
        if (songId > 0) {
        val resumable = com.localwave.player.util.resumablePosition(positionMs, durationMs)
        synchronized(this) {
            if (resumable == null) {
                db.delete("playback_positions", "songId = ?", arrayOf(songId.toString()))
            } else {
                val now = System.currentTimeMillis()
                val updated = db.update(
                    "playback_positions",
                    ContentValues().apply {
                        put("positionMs", resumable)
                        put("durationMs", durationMs)
                        put("updatedAt", now)
                    },
                    "songId = ?", arrayOf(songId.toString())
                )
                if (updated == 0) {
                    db.insertWithOnConflict(
                        "playback_positions", null, ContentValues().apply {
                            put("songId", songId)
                            put("positionMs", resumable)
                            put("durationMs", durationMs)
                            put("updatedAt", now)
                        }, SQLiteDatabase.CONFLICT_IGNORE
                    )
                }
            }
        }
        refreshPositions()
        }
    }

    // ---- Playlists ---------------------------------------------------------

    fun observePlaylists(): Flow<List<PlaylistEntity>> = playlistsFlow

    suspend fun insertPlaylist(playlist: PlaylistEntity): Long = io {
        val id = synchronized(this) {
            db.insert("playlists", null, ContentValues().apply {
                put("name", playlist.name)
                put("createdAt", playlist.createdAt)
            })
        }
        refreshPlaylists()
        id
    }

    suspend fun renamePlaylist(id: Long, name: String) = io {
        synchronized(this) {
            db.update("playlists", ContentValues().apply { put("name", name) },
                "id = ?", arrayOf(id.toString()))
        }
        refreshPlaylists()
    }

    suspend fun deletePlaylist(id: Long) = io {
        synchronized(this) {
            db.delete("playlists", "id = ?", arrayOf(id.toString()))
        }
        refreshPlaylists()
    }

    suspend fun deletePlaylistSongs(id: Long) = io {
        synchronized(this) {
            db.delete("playlist_songs", "playlistId = ?", arrayOf(id.toString()))
        }
        refreshPlaylistSongs()
    }

    fun observePlaylistSongs(): Flow<List<PlaylistSongEntity>> = playlistSongsFlow

    suspend fun maxPosition(playlistId: Long): Int = io { synchronized(this) {
        db.rawQuery(
            "SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = ?",
            arrayOf(playlistId.toString())
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else -1 }
    } }

    private fun insertPlaylistSongRow(playlistId: Long, songId: Long, position: Int) {
        db.insert("playlist_songs", null, ContentValues().apply {
            put("playlistId", playlistId)
            put("songId", songId)
            put("position", position)
        })
    }

    suspend fun insertPlaylistSong(entry: PlaylistSongEntity) = io {
        synchronized(this) {
            insertPlaylistSongRow(entry.playlistId, entry.songId, entry.position)
        }
        refreshPlaylistSongs()
    }

    /**
     * Create a playlist with all its songs in one transaction and a
     * single refresh (.m3u import). Order and duplicates in [songIds]
     * are preserved. Returns the new playlist id.
     */
    suspend fun insertPlaylistWithSongs(name: String, songIds: List<Long>): Long = io {
        val id = synchronized(this) {
            db.beginTransaction()
            try {
                val playlistId = db.insert("playlists", null, ContentValues().apply {
                    put("name", name)
                    put("createdAt", System.currentTimeMillis())
                })
                songIds.forEachIndexed { index, songId ->
                    insertPlaylistSongRow(playlistId, songId, index)
                }
                db.setTransactionSuccessful()
                playlistId
            } finally {
                db.endTransaction()
            }
        }
        refreshPlaylists()
        refreshPlaylistSongs()
        id
    }

    /**
     * Add a whole folder/album/artist to an existing playlist in
     * one transaction: songs already in the playlist (or repeated
     * in [songIds]) are skipped, the rest are appended in the
     * given order after the current last position. Returns what
     * was added/skipped so the UI can report it honestly.
     */
    suspend fun addSongsToPlaylist(
        playlistId: Long,
        songIds: List<Long>
    ): BulkPlaylistAdd = io {
        val plan = synchronized(this) {
            val existing = mutableListOf<Long>()
            var nextPosition = 0
            db.rawQuery(
                "SELECT songId, position FROM playlist_songs " +
                    "WHERE playlistId = ?",
                arrayOf(playlistId.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    existing.add(c.getLong(0))
                    nextPosition = maxOf(nextPosition, c.getInt(1) + 1)
                }
            }
            val planned = planBulkPlaylistAdd(songIds, existing)
            if (planned.songIdsToAdd.isNotEmpty()) {
                db.beginTransaction()
                try {
                    planned.songIdsToAdd.forEachIndexed { index, songId ->
                        insertPlaylistSongRow(
                            playlistId, songId, nextPosition + index
                        )
                    }
                    db.setTransactionSuccessful()
                } finally {
                    db.endTransaction()
                }
            }
            planned
        }
        if (plan.songIdsToAdd.isNotEmpty()) refreshPlaylistSongs()
        plan
    }

    /** Replace a playlist's entries with [songIds] in order (reorder). */
    suspend fun replacePlaylistSongs(playlistId: Long, songIds: List<Long>) = io {
        synchronized(this) {
            db.beginTransaction()
            try {
                db.delete(
                    "playlist_songs", "playlistId = ?",
                    arrayOf(playlistId.toString())
                )
                songIds.forEachIndexed { index, songId ->
                    insertPlaylistSongRow(playlistId, songId, index)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        refreshPlaylistSongs()
    }

    /** Remove ONE occurrence of a song (the earliest in the playlist). */
    suspend fun removePlaylistSong(playlistId: Long, songId: Long) = io {
        synchronized(this) {
            db.execSQL(
                "DELETE FROM playlist_songs WHERE id = (" +
                    "SELECT id FROM playlist_songs " +
                    "WHERE playlistId = ? AND songId = ? " +
                    "ORDER BY position ASC, id ASC LIMIT 1)",
                arrayOf(playlistId.toString(), songId.toString())
            )
        }
        refreshPlaylistSongs()
    }

    /** Remove one exact playlist entry by row id. */
    suspend fun removePlaylistSongById(entryId: Long) = io {
        synchronized(this) {
            db.delete("playlist_songs", "id = ?", arrayOf(entryId.toString()))
        }
        refreshPlaylistSongs()
    }

    /**
     * Insert a song back at [position] (Undo of swipe-remove):
     * entries at/after it shift one place down, one transaction.
     */
    suspend fun insertPlaylistSongAt(
        playlistId: Long, songId: Long, position: Int
    ) = io {
        synchronized(this) {
            db.beginTransaction()
            try {
                db.execSQL(
                    "UPDATE playlist_songs SET position = position + 1 " +
                        "WHERE playlistId = ? AND position >= ?",
                    arrayOf(playlistId.toString(), position.toString())
                )
                insertPlaylistSongRow(playlistId, songId, position)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        refreshPlaylistSongs()
    }

    /** Remove exact playlist entries by row id (batch select). */
    suspend fun removePlaylistSongsByIds(entryIds: List<Long>) = io {
        if (entryIds.isNotEmpty()) {
        synchronized(this) {
            db.beginTransaction()
            try {
                for (entryId in entryIds) {
                    db.delete(
                        "playlist_songs", "id = ?",
                        arrayOf(entryId.toString())
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        refreshPlaylistSongs()
        }
    }

    /** Set positions by entry row id, one transaction + refresh. */
    suspend fun updatePlaylistSongPositions(positions: List<Pair<Long, Int>>) = io {
        synchronized(this) {
            db.beginTransaction()
            try {
                for ((entryId, position) in positions) {
                    db.update(
                        "playlist_songs",
                        ContentValues().apply { put("position", position) },
                        "id = ?", arrayOf(entryId.toString())
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        refreshPlaylistSongs()
    }

    /** Drop every local reference to a song deleted from the device. */
    suspend fun removeSongReferences(songId: Long) = io {
        synchronized(this) {
            val args = arrayOf(songId.toString())
            db.delete("playlist_songs", "songId = ?", args)
            db.delete("favorites", "songId = ?", args)
            db.delete("playback_positions", "songId = ?", args)
            db.delete("play_stats", "songId = ?", args)
        }
        refreshAll()
    }

    // ---- Favourites ----------------------------------------------------------

    fun observeFavorites(): Flow<List<FavoriteEntity>> = favoritesFlow

    fun isFavorite(songId: Long): Boolean =
        favoritesFlow.value.any { it.songId == songId }

    suspend fun addFavorite(favorite: FavoriteEntity) = io {
        if (favorite.songId > 0) synchronized(this) {
            db.insertWithOnConflict("favorites", null, ContentValues().apply {
                put("songId", favorite.songId)
                put("addedAt", favorite.addedAt)
            }, SQLiteDatabase.CONFLICT_IGNORE)
        }
        refreshFavorites()
    }

    suspend fun removeFavorite(songId: Long) = io {
        synchronized(this) {
            db.delete("favorites", "songId = ?", arrayOf(songId.toString()))
        }
        refreshFavorites()
    }

    // ---- Play stats ------------------------------------------------------------

    fun observePlayStats(): Flow<List<PlayStatEntity>> = playStatsFlow

    suspend fun recordPlay(songId: Long, now: Long = System.currentTimeMillis()) = io {
        // External files (negative ids) never write play stats.
        if (songId > 0) synchronized(this) {
            // Insert-or-ignore then increment, in one transaction,
            // and refresh the flows before releasing the lock so
            // Most/Recently can never observe a half-written row
            // (lastPlayedAt set, playCount still 0). No upsert
            // syntax: that needs SQLite 3.24 / API 30, min is 26.
            db.beginTransaction()
            try {
                db.insertWithOnConflict(
                    "play_stats", null, ContentValues().apply {
                        put("songId", songId)
                        put("playCount", 0)
                        put("lastPlayedAt", now)
                    }, SQLiteDatabase.CONFLICT_IGNORE
                )
                db.compileStatement(
                    "UPDATE play_stats SET playCount = playCount + 1, " +
                        "lastPlayedAt = ? WHERE songId = ?"
                ).use { statement ->
                    statement.bindLong(1, now)
                    statement.bindLong(2, songId)
                    statement.executeUpdateDelete()
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
            refreshPlayStats()
        }
    }

    /** Backup restore: keep the higher of existing/restored counts. */
    suspend fun restorePlayStat(songId: Long, count: Int) = io {
        if (count > 0 && songId > 0) {
        synchronized(this) {
            val updated = db.compileStatement(
                "UPDATE play_stats SET playCount = MAX(playCount, ?) " +
                    "WHERE songId = ?"
            ).use { st ->
                st.bindLong(1, count.toLong()); st.bindLong(2, songId)
                st.executeUpdateDelete()
            }
            if (updated == 0) {
                db.insertWithOnConflict(
                    "play_stats", null, ContentValues().apply {
                        put("songId", songId); put("playCount", count)
                        put("lastPlayedAt", System.currentTimeMillis())
                    }, SQLiteDatabase.CONFLICT_IGNORE
                )
            }
        }
        refreshPlayStats()
        }
    }

    /**
     * Backup restore in ONE transaction (P8, 2.0.30): playlists
     * (name to matched song ids, duplicates preserved),
     * favourites and play counts are applied together or not at
     * all, then every flow refreshes once. Input must already be
     * validated/matched by the caller.
     */
    suspend fun restoreBackupData(
        playlists: List<Pair<String, List<Long>>>,
        favouriteIds: Collection<Long>,
        playCounts: Map<Long, Int>
    ) = io {
        synchronized(this) {
            db.beginTransaction()
            try {
                for ((name, songIds) in playlists) {
                    val playlistId = db.insert(
                        "playlists", null, ContentValues().apply {
                            put("name", name)
                            put("createdAt", System.currentTimeMillis())
                        }
                    )
                    songIds.forEachIndexed { index, songId ->
                        insertPlaylistSongRow(playlistId, songId, index)
                    }
                }
                for (songId in favouriteIds) {
                    if (songId <= 0) continue
                    db.insertWithOnConflict(
                        "favorites", null, ContentValues().apply {
                            put("songId", songId)
                            put("addedAt", System.currentTimeMillis())
                        }, SQLiteDatabase.CONFLICT_IGNORE
                    )
                }
                for ((songId, count) in playCounts) {
                    if (songId <= 0 || count <= 0) continue
                    val updated = db.compileStatement(
                        "UPDATE play_stats SET playCount = MAX(playCount, ?) " +
                            "WHERE songId = ?"
                    ).use { st ->
                        st.bindLong(1, count.toLong())
                        st.bindLong(2, songId)
                        st.executeUpdateDelete()
                    }
                    if (updated == 0) {
                        db.insertWithOnConflict(
                            "play_stats", null, ContentValues().apply {
                                put("songId", songId)
                                put("playCount", count)
                                put(
                                    "lastPlayedAt",
                                    System.currentTimeMillis()
                                )
                            }, SQLiteDatabase.CONFLICT_IGNORE
                        )
                    }
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        refreshAll()
    }

    /** Delete a playlist and its entries in one transaction. */
    suspend fun deletePlaylistWithSongs(id: Long) = io {
        synchronized(this) {
            db.beginTransaction()
            try {
                db.delete(
                    "playlist_songs", "playlistId = ?",
                    arrayOf(id.toString())
                )
                db.delete("playlists", "id = ?", arrayOf(id.toString()))
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
        refreshPlaylists()
        refreshPlaylistSongs()
    }
}

class AppDatabase private constructor(context: Context) {
    private val dao = MusicDao(context.applicationContext)
    fun musicDao(): MusicDao = dao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: AppDatabase(context).also { instance = it }
            }
    }
}