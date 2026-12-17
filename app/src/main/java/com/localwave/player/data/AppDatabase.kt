package com.localwave.player.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class PlaylistEntity(
    val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class PlaylistSongEntity(
    val playlistId: Long,
    val songId: Long,
    val position: Int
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

    private val helper = object : SQLiteOpenHelper(context, "localwave.db", null, 2) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE playlists (" +
                    "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                    "name TEXT NOT NULL, createdAt INTEGER NOT NULL)"
            )
            db.execSQL(
                "CREATE TABLE playlist_songs (" +
                    "playlistId INTEGER NOT NULL, songId INTEGER NOT NULL, " +
                    "position INTEGER NOT NULL, PRIMARY KEY (playlistId, songId))"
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

    init {
        refreshAll()
    }

    private fun refreshAll() {
        synchronized(this) {
            playlistsFlow.value = queryPlaylists()
            playlistSongsFlow.value = queryPlaylistSongs()
            favoritesFlow.value = queryFavorites()
            playStatsFlow.value = queryPlayStats()
            positionsFlow.value = queryPositions()
        }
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
            "SELECT playlistId, songId, position FROM playlist_songs " +
                "ORDER BY playlistId ASC, position ASC", null
        ).use { c ->
            while (c.moveToNext()) {
                out += PlaylistSongEntity(c.getLong(0), c.getLong(1), c.getInt(2))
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
    suspend fun savePlaybackPosition(songId: Long, positionMs: Long, durationMs: Long) {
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
        refreshAll()
    }

    // ---- Playlists ---------------------------------------------------------

    fun observePlaylists(): Flow<List<PlaylistEntity>> = playlistsFlow

    suspend fun insertPlaylist(playlist: PlaylistEntity): Long {
        val id = synchronized(this) {
            db.insert("playlists", null, ContentValues().apply {
                put("name", playlist.name)
                put("createdAt", playlist.createdAt)
            })
        }
        refreshAll()
        return id
    }

    suspend fun renamePlaylist(id: Long, name: String) {
        synchronized(this) {
            db.update("playlists", ContentValues().apply { put("name", name) },
                "id = ?", arrayOf(id.toString()))
        }
        refreshAll()
    }

    suspend fun deletePlaylist(id: Long) {
        synchronized(this) {
            db.delete("playlists", "id = ?", arrayOf(id.toString()))
        }
        refreshAll()
    }

    suspend fun deletePlaylistSongs(id: Long) {
        synchronized(this) {
            db.delete("playlist_songs", "playlistId = ?", arrayOf(id.toString()))
        }
        refreshAll()
    }

    fun observePlaylistSongs(): Flow<List<PlaylistSongEntity>> = playlistSongsFlow

    suspend fun maxPosition(playlistId: Long): Int = synchronized(this) {
        db.rawQuery(
            "SELECT COALESCE(MAX(position), -1) FROM playlist_songs WHERE playlistId = ?",
            arrayOf(playlistId.toString())
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else -1 }
    }

    suspend fun insertPlaylistSong(entry: PlaylistSongEntity) {
        synchronized(this) {
            db.insertWithOnConflict("playlist_songs", null, ContentValues().apply {
                put("playlistId", entry.playlistId)
                put("songId", entry.songId)
                put("position", entry.position)
            }, SQLiteDatabase.CONFLICT_IGNORE)
        }
        refreshAll()
    }

    suspend fun removePlaylistSong(playlistId: Long, songId: Long) {
        synchronized(this) {
            db.delete(
                "playlist_songs", "playlistId = ? AND songId = ?",
                arrayOf(playlistId.toString(), songId.toString())
            )
        }
        refreshAll()
    }

    suspend fun setPlaylistSongPosition(playlistId: Long, songId: Long, position: Int) {
        synchronized(this) {
            db.update(
                "playlist_songs", ContentValues().apply { put("position", position) },
                "playlistId = ? AND songId = ?",
                arrayOf(playlistId.toString(), songId.toString())
            )
        }
        refreshAll()
    }

    /** Drop every local reference to a song deleted from the device. */
    suspend fun removeSongReferences(songId: Long) {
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

    suspend fun addFavorite(favorite: FavoriteEntity) {
        synchronized(this) {
            db.insertWithOnConflict("favorites", null, ContentValues().apply {
                put("songId", favorite.songId)
                put("addedAt", favorite.addedAt)
            }, SQLiteDatabase.CONFLICT_IGNORE)
        }
        refreshAll()
    }

    suspend fun removeFavorite(songId: Long) {
        synchronized(this) {
            db.delete("favorites", "songId = ?", arrayOf(songId.toString()))
        }
        refreshAll()
    }

    // ---- Play stats ------------------------------------------------------------

    fun observePlayStats(): Flow<List<PlayStatEntity>> = playStatsFlow

    suspend fun recordPlay(songId: Long, now: Long = System.currentTimeMillis()) {
        synchronized(this) {
            // Not an INSERT ... ON CONFLICT upsert: that syntax needs
            // SQLite 3.24, which Android only bundles from API 30, while
            // LocalWave supports API 26+. On Android 8-10 the upsert is a
            // syntax error, and because this runs when a track starts, it
            // would crash the app on first play. Update-then-insert works
            // on every supported version.
            val updated = db.compileStatement(
                "UPDATE play_stats SET playCount = playCount + 1, " +
                    "lastPlayedAt = ? WHERE songId = ?"
            ).use { statement ->
                statement.bindLong(1, now)
                statement.bindLong(2, songId)
                statement.executeUpdateDelete()
            }
            if (updated == 0) {
                db.insertWithOnConflict(
                    "play_stats", null, ContentValues().apply {
                        put("songId", songId)
                        put("playCount", 1)
                        put("lastPlayedAt", now)
                    }, SQLiteDatabase.CONFLICT_IGNORE
                )
            }
        }
        refreshAll()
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
