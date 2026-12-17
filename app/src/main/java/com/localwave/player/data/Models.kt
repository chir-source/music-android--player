package com.localwave.player.data

import android.net.Uri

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
    val mimeType: String?
) {
    val albumArtUri: Uri?
        get() = if (albumId > 0) Uri.parse("content://media/external/audio/albumart/$albumId") else null
}

data class Album(
    val id: Long,
    val name: String,
    val artist: String,
    val songs: List<Song>
) {
    val artUri: Uri? get() = songs.firstOrNull()?.albumArtUri
    val totalDurationMs: Long get() = songs.sumOf { it.durationMs }
}

data class Artist(
    val name: String,
    val songs: List<Song>
) {
    val albumCount: Int get() = songs.map { it.albumId }.distinct().size
    val artUri: Uri? get() = songs.firstOrNull { it.albumArtUri != null }?.albumArtUri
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

/** Album-art shape in the player: rounded square (default) or round. */
enum class ArtShape(val label: String) {
    SQUARE("Square"),
    ROUND("Round")
}

/** Accent colour themes; DYNAMIC follows the wallpaper on Android 12+. */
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
