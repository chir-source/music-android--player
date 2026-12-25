package com.localwave.player.data

import android.net.Uri
import com.localwave.player.util.artworkCacheKey

/** One audio file found on the device through MediaStore. */
data class Song(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val albumId: Long,
    val durationMs: Long,
    val uri: Uri,
    val folder: String,
    val path: String?,
    val dateAddedSec: Long,
    val sizeBytes: Long,
    val track: Int,
    val year: Int,
    val genre: String?,
    val mimeType: String?,
    val dateModifiedSec: Long = 0L
) {
    val albumArtUri: Uri?
        get() = if (albumId > 0) Uri.parse("content://media/external/audio/albumart/$albumId") else null

    /**
     * This song's own artwork: embedded cover first, shared MediaStore
     * album art only as fallback. Keyed by song, not album, because
     * songs sharing an album tag can embed different covers.
     */
    val artwork: ArtworkSource
        get() = ArtworkSource(
            identity = "song:$id",
            songUri = uri,
            albumArtUri = albumArtUri,
            sizeBytes = sizeBytes,
            modifiedSec = dateModifiedSec
        )
}

/**
 * Everything needed to load one song's cover: the song file itself
 * (for its embedded picture) plus the shared album-art fallback.
 */
data class ArtworkSource(
    val identity: String,
    val songUri: Uri?,
    val albumArtUri: Uri?,
    val sizeBytes: Long = 0L,
    val modifiedSec: Long = 0L
) {
    /** Stable per-song identity (no size bucket), for colour caching. */
    val identityKey: String
        get() = artworkCacheKey(
            identity, songUri?.toString(), albumArtUri?.toString(),
            sizeBytes, modifiedSec, 256
        ).substringBeforeLast('|')

    fun cacheKey(targetPx: Int): String = artworkCacheKey(
        identity, songUri?.toString(), albumArtUri?.toString(),
        sizeBytes, modifiedSec, targetPx
    )
}

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val songs: List<Song>
) {
    val artwork: ArtworkSource? get() = songs.firstOrNull()?.artwork
    val totalDurationMs: Long get() = songs.sumOf { it.durationMs }
}

data class Artist(
    val name: String,
    val songs: List<Song>
) {
    val albumCount: Int get() = songs.map { it.albumId }.distinct().size
    val artwork: ArtworkSource? get() = songs.firstOrNull()?.artwork
}

data class Folder(
    val name: String,
    val songs: List<Song>
)

enum class SortOrder(val label: String) {
    TITLE("Title A–Z"),
    ARTIST("Artist A–Z"),
    ALBUM("Album A–Z"),
    DATE_ADDED("Recently added"),
    DURATION("Longest first"),
    YEAR("Year (newest)")
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

/** Album-art shape in the player. ORIGINAL (1.9.4) fits the whole
 * cover at its own aspect ratio in the full player, no crop; the
 * mini player and lists stay square so rows stay uniform. */
enum class ArtShape(val label: String) {
    SQUARE("Square"),
    ROUND("Round"),
    ORIGINAL("Original")
}

/** Accent colour themes; DYNAMIC follows the current song's cover (1.8.0). */
enum class AccentTheme(val label: String) {
    DYNAMIC("Dynamic"),
    PURPLE("Purple"),
    TEAL("Teal"),
    SUNSET("Sunset"),
    ROSE("Rose"),
    OCEAN("Ocean"),
    FOREST("Forest"),
    MONO("Mono"),
    WHITE("White")
}

fun List<Song>.sortedBy(order: SortOrder): List<Song> = when (order) {
    SortOrder.TITLE -> sortedBy { it.title.lowercase() }
    SortOrder.ARTIST -> sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.track }, { it.title.lowercase() }))
    SortOrder.ALBUM -> sortedWith(compareBy({ it.album.lowercase() }, { it.track }, { it.title.lowercase() }))
    SortOrder.DATE_ADDED -> sortedByDescending { it.dateAddedSec }
    SortOrder.DURATION -> sortedByDescending { it.durationMs }
    SortOrder.YEAR -> sortedByDescending { it.year }
}
