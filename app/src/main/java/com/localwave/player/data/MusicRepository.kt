package com.localwave.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.localwave.player.util.discAndTrack
import com.localwave.player.util.folderKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Scans the device music library through MediaStore.
 * Works for MP3, FLAC, AAC/M4A, OGG/Opus, WAV and anything else
 * Android has indexed as music. No files are copied or modified.
 */
class MusicRepository(private val context: Context) {

    suspend fun loadSongs(minDurationMs: Long): List<Song> =
        querySongs(minDurationMs, null, null)

    /**
     * Load only the given library songs (playback resumption,
     * 2.0.31): the saved queue can be rebuilt without scanning
     * the whole library. Order/duplicates of [ids] are the
     * caller's concern; missing ids are simply absent. Short
     * songs are included regardless of the hide-short setting,
     * because they were already queued once.
     */
    suspend fun loadSongsByIds(ids: Collection<Long>): List<Song> {
        val wanted = ids.filter { it > 0 }.distinct()
        if (wanted.isEmpty()) return emptyList()
        val out = mutableListOf<Song>()
        // Chunked: older SQLite builds cap bound variables at 999.
        for (chunk in wanted.chunked(400)) {
            val placeholders = chunk.joinToString(",") { "?" }
            out += querySongs(
                0L,
                "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND " +
                    "${MediaStore.Audio.Media._ID} IN ($placeholders)",
                chunk.map { it.toString() }.toTypedArray()
            )
        }
        return out
    }

    private suspend fun querySongs(
        minDurationMs: Long,
        selectionOverride: String?,
        selectionArgs: Array<String>?
    ): List<Song> = withContext(Dispatchers.IO) {
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = mutableListOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_ADDED,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.MIME_TYPE,
            @Suppress("DEPRECATION") MediaStore.Audio.Media.DATA
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection += MediaStore.Audio.Media.RELATIVE_PATH
            projection += MediaStore.Audio.Media.VOLUME_NAME
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            projection += MediaStore.Audio.Media.GENRE
        }

        val selection = selectionOverride
            ?: "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        val songs = mutableListOf<Song>()
        // A null cursor is a provider failure, not an empty
        // library: throw so the caller keeps the previous
        // library and shows a retryable error (P3, 2.0.30).
        val cursor = context.contentResolver.query(
            collection, projection.toTypedArray(), selection, selectionArgs, sortOrder
        ) ?: throw IllegalStateException("MediaStore returned no result")
        cursor.use { cursor ->
                fun idx(name: String) = cursor.getColumnIndex(name)
                val idCol = idx(MediaStore.Audio.Media._ID)
                require(idCol >= 0) { "MediaStore result has no song id" }
                val titleCol = idx(MediaStore.Audio.Media.TITLE)
                val artistCol = idx(MediaStore.Audio.Media.ARTIST)
                val albumCol = idx(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = idx(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = idx(MediaStore.Audio.Media.DURATION)
                val dateCol = idx(MediaStore.Audio.Media.DATE_ADDED)
                val modifiedCol = idx(MediaStore.Audio.Media.DATE_MODIFIED)
                val sizeCol = idx(MediaStore.Audio.Media.SIZE)
                val trackCol = idx(MediaStore.Audio.Media.TRACK)
                val yearCol = idx(MediaStore.Audio.Media.YEAR)
                val mimeCol = idx(MediaStore.Audio.Media.MIME_TYPE)
                @Suppress("DEPRECATION")
                val dataCol = idx(MediaStore.Audio.Media.DATA)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    idx(MediaStore.Audio.Media.RELATIVE_PATH)
                } else -1
                val volumeCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    idx(MediaStore.Audio.Media.VOLUME_NAME)
                } else -1
                val genreCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    idx(MediaStore.Audio.Media.GENRE)
                } else -1

                while (cursor.moveToNext()) {
                    val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L
                    if (duration < minDurationMs) continue
                    val id = cursor.getLong(idCol)
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val relative = if (relCol >= 0) cursor.getString(relCol) else null
                    val folder = folderName(relative, path)
                    val discTrack = discAndTrack(
                        if (trackCol >= 0) cursor.getInt(trackCol) else 0
                    )
                    songs += Song(
                        id = id,
                        title = clean(if (titleCol >= 0) cursor.getString(titleCol) else null, "Unknown title"),
                        artist = clean(if (artistCol >= 0) cursor.getString(artistCol) else null, "Unknown artist"),
                        album = clean(if (albumCol >= 0) cursor.getString(albumCol) else null, "Unknown album"),
                        albumId = if (albumIdCol >= 0) cursor.getLong(albumIdCol) else -1L,
                        durationMs = duration,
                        uri = ContentUris.withAppendedId(collection, id),
                        folder = folder,
                        path = path,
                        dateAddedSec = if (dateCol >= 0) cursor.getLong(dateCol) else 0L,
                        sizeBytes = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L,
                        track = discTrack.track,
                        year = if (yearCol >= 0) cursor.getInt(yearCol) else 0,
                        genre = if (genreCol >= 0) cursor.getString(genreCol)?.takeIf { it.isNotBlank() } else null,
                        mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) else null,
                        dateModifiedSec = if (modifiedCol >= 0) cursor.getLong(modifiedCol) else 0L,
                        disc = discTrack.disc,
                        folderPath = folderKey(
                            relative, path,
                            if (volumeCol >= 0) {
                                cursor.getString(volumeCol)
                            } else null
                        )
                    )
                }
            }
        songs
    }

    private fun clean(value: String?, fallback: String): String {
        val v = value?.trim().orEmpty()
        return if (v.isEmpty() || v.equals("<unknown>", ignoreCase = true)) fallback else v
    }

    private fun folderName(relativePath: String?, path: String?): String {
        if (!relativePath.isNullOrBlank()) {
            val parts = relativePath.trim('/').split('/').filter { it.isNotBlank() }
            if (parts.isNotEmpty()) return parts.last()
        }
        if (!path.isNullOrBlank()) {
            // A song in the storage root has parent "0" (or "");
            // that is not a folder name.
            val leaf = File(path).parentFile?.name.orEmpty()
            return if (leaf.isEmpty() || leaf == "0") {
                "Internal storage"
            } else leaf
        }
        return "Internal storage"
    }
}
