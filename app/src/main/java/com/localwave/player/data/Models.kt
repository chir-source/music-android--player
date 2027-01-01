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
    val dateModifiedSec: Long = 0L,
    // Disc number decoded from MediaStore's disc*1000+track
    // encoding (2.0.31); [track] itself is the plain track
    // number. 0 = unknown, 1 = first/plain disc.
    val disc: Int = 0,
    // Stable folder identity (path), so same-name folders in
    // different places stay separate (2.0.31). [folder] remains
    // the leaf name for display/search. "" = unknown.
    val folderPath: String = ""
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
    // Display label: leaf name, qualified when another folder
    // shares it, e.g. "Music (Download)" (2.0.31).
    val name: String,
    val songs: List<Song>,
    // Stable identity (folder path); navigation keys on this,
    // never on the label. "" falls back to [name].
    val key: String = ""
) {
    val identity: String get() = key.ifEmpty { name }
}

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
 * cover at its own aspect ratio in the full player, no crop;
 * FULL_SCREEN (2.0.23) fills the top of the player edge-to-edge
 * behind the header and blends into the lower background. The
 * mini player and lists stay square so rows stay uniform. */
enum class ArtShape(val label: String) {
    SQUARE("Square"),
    ROUND("Round"),
    ORIGINAL("Original"),
    FULL_SCREEN("Full screen")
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

enum class AlbumSortOrder(val label: String) {
    NAME("Album A–Z"), ARTIST("Artist A–Z"),
    YEAR("Year (newest)"), SONGS("Most songs"),
    RECENT("Recently added")
}
enum class ArtistSortOrder(val label: String) {
    NAME("Artist A–Z"), SONGS("Most songs"), ALBUMS("Most albums")
}
enum class FolderSortOrder(val label: String) {
    NAME("Folder A–Z"), SONGS("Most songs"), DURATION("Longest first")
}
enum class PlaylistSortOrder(val label: String) {
    CUSTOM("Custom order"), NAME("Name A–Z"),
    SONGS("Most songs"), DURATION("Longest first")
}

fun List<Album>.sortedAlbums(order: AlbumSortOrder): List<Album> = when (order) {
    AlbumSortOrder.NAME -> sortedBy { it.name.lowercase() }
    AlbumSortOrder.ARTIST -> sortedWith(compareBy({ it.artist.lowercase() }, { it.name.lowercase() }))
    AlbumSortOrder.YEAR -> sortedWith(compareByDescending<Album> { it.songs.maxOfOrNull { s -> s.year } ?: 0 }.thenBy { it.name.lowercase() })
    AlbumSortOrder.SONGS -> sortedWith(compareByDescending<Album> { it.songs.size }.thenBy { it.name.lowercase() })
    AlbumSortOrder.RECENT -> sortedWith(compareByDescending<Album> { it.songs.maxOfOrNull { s -> s.dateAddedSec } ?: 0L }.thenBy { it.name.lowercase() })
}
fun List<Artist>.sortedArtists(order: ArtistSortOrder): List<Artist> = when (order) {
    ArtistSortOrder.NAME -> sortedBy { it.name.lowercase() }
    ArtistSortOrder.SONGS -> sortedWith(compareByDescending<Artist> { it.songs.size }.thenBy { it.name.lowercase() })
    ArtistSortOrder.ALBUMS -> sortedWith(compareByDescending<Artist> { it.albumCount }.thenBy { it.name.lowercase() })
}
fun List<Folder>.sortedFolders(order: FolderSortOrder): List<Folder> = when (order) {
    FolderSortOrder.NAME -> sortedWith(compareBy({ it.name.lowercase() }, { it.identity.lowercase() }))
    FolderSortOrder.SONGS -> sortedWith(compareByDescending<Folder> { it.songs.size }.thenBy { it.name.lowercase() })
    FolderSortOrder.DURATION -> sortedWith(compareByDescending<Folder> { it.songs.sumOf { s -> s.durationMs } }.thenBy { it.name.lowercase() })
}

fun List<Song>.sortedBy(order: SortOrder): List<Song> = when (order) {
    SortOrder.TITLE -> sortedBy { it.title.lowercase() }
    SortOrder.ARTIST -> sortedWith(compareBy({ it.artist.lowercase() }, { it.album.lowercase() }, { it.disc }, { it.track }, { it.title.lowercase() }))
    SortOrder.ALBUM -> sortedWith(compareBy({ it.album.lowercase() }, { it.disc }, { it.track }, { it.title.lowercase() }))
    SortOrder.DATE_ADDED -> sortedByDescending { it.dateAddedSec }
    SortOrder.DURATION -> sortedByDescending { it.durationMs }
    SortOrder.YEAR -> sortedByDescending { it.year }
}
