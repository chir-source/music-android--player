package com.localwave.player

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.localwave.player.data.AccentTheme
import com.localwave.player.data.AppDatabase
import com.localwave.player.data.ArtShape
import com.localwave.player.data.FavoriteEntity
import com.localwave.player.data.Song
import com.localwave.player.data.ThemeMode
import com.localwave.player.playback.PlayerController
import com.localwave.player.playback.PlayerService
import com.localwave.player.ui.LocalWaveTheme
import com.localwave.player.ui.NowPlayingScreen
import com.localwave.player.ui.QueueScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full player in its OWN activity/window, used on Android 11 and
 * older (1.9.9).
 *
 * Why: on Sathi's Poco M2 Pro (Android 11) the player composed
 * inside the library window painted black on every mini-player
 * tap — controls worked, nothing drew — until minimise/reopen or
 * lock/unlock recreated the window surface. Removing the morph,
 * clipping, pager, gradient and scroll layers (1.9.7/1.9.8) did
 * not cure it, which points at the MIUI/HWUI surface itself, not
 * the player content. A separate activity gets a fresh window
 * and surface on every open — the same thing minimise/reopen
 * did — and composes none of the library, so it also uses less
 * memory: no tab pager, no lists, no animated gradient, one
 * 512px cover.
 *
 * Playback state comes from the process-shared [PlayerController]
 * (the same one the library uses), settings are read straight
 * from preferences, favourites from the database flow. No
 * MusicViewModel, so the library is never loaded here.
 */
class PlayerActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val controller = PlayerController.shared(this)
        controller.connect()
        val prefs = getSharedPreferences(
            "localwave_settings", Context.MODE_PRIVATE
        )
        val themeMode = runCatching {
            ThemeMode.valueOf(
                prefs.getString("theme", ThemeMode.SYSTEM.name)!!
            )
        }.getOrDefault(ThemeMode.SYSTEM)
        val accentTheme = runCatching {
            AccentTheme.valueOf(
                prefs.getString("accent", AccentTheme.DYNAMIC.name)!!
            )
        }.getOrDefault(AccentTheme.DYNAMIC)
        val artShape = runCatching {
            ArtShape.valueOf(
                prefs.getString("art_shape", ArtShape.SQUARE.name)!!
            )
        }.getOrDefault(ArtShape.SQUARE)
        val doubleTapSeekSec =
            prefs.getInt("double_tap_seek_sec", 10)
        val dao = AppDatabase.get(this).musicDao()

        setContent {
            LocalWaveTheme(themeMode, accentTheme, null) {
                val state by controller.state.collectAsState()
                val favoriteIds by remember {
                    dao.observeFavorites()
                        .map { favs -> favs.map { it.songId }.toSet() }
                }.collectAsState(initial = emptySet())
                var showQueue by remember { mutableStateOf(false) }
                val scope = rememberCoroutineScope()

                // One-row MediaStore lookup for the current song
                // (path for sidecar lyrics, uri for share). Never
                // loads the whole library.
                val currentSong by produceState<Song?>(
                    initialValue = null, state.currentSongId
                ) {
                    val id = state.currentSongId
                    value = if (id == null) null else withContext(
                        Dispatchers.IO
                    ) { lookupSong(id) }
                }

                fun close() {
                    finish()
                    @Suppress("DEPRECATION")
                    overridePendingTransition(0, 0)
                }

                BackHandler {
                    if (showQueue) showQueue = false else close()
                }

                Box(
                    Modifier.fillMaxSize().background(
                        MaterialTheme.colorScheme.background
                    )
                ) {
                    if (showQueue) {
                        QueueScreen(
                            state = state,
                            controller = controller,
                            onBack = { showQueue = false },
                            onSaveQueueAsPlaylist = { name ->
                                val ids = state.queue.map { it.songId }
                                if (ids.isNotEmpty()) {
                                    scope.launch {
                                        dao.insertPlaylistWithSongs(
                                            name, ids
                                        )
                                    }
                                    Toast.makeText(
                                        this@PlayerActivity,
                                        "Saved ${ids.size} songs " +
                                            "to \u201c$name\u201d",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        )
                    } else {
                        NowPlayingScreen(
                            state = state,
                            currentSong = currentSong,
                            isFavorite = state.currentSongId != null &&
                                state.currentSongId in favoriteIds,
                            controller = controller,
                            doubleTapSeekSec = doubleTapSeekSec,
                            onClose = { close() },
                            onToggleFavorite = {
                                val id = state.currentSongId
                                if (id != null) {
                                    val wasLiked = id in favoriteIds
                                    scope.launch {
                                        if (wasLiked) {
                                            dao.removeFavorite(id)
                                        } else {
                                            dao.addFavorite(
                                                FavoriteEntity(id)
                                            )
                                        }
                                    }
                                    Toast.makeText(
                                        this@PlayerActivity,
                                        if (wasLiked) {
                                            "Removed from Liked songs"
                                        } else {
                                            "Added to Liked songs — " +
                                                "find it in Playlists"
                                        },
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onShare = {
                                val song = currentSong
                                if (song == null) {
                                    Toast.makeText(
                                        this@PlayerActivity,
                                        "Play a song from your " +
                                            "library to share it",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    val intent = Intent(
                                        Intent.ACTION_SEND
                                    ).apply {
                                        type = song.mimeType ?: "audio/*"
                                        putExtra(
                                            Intent.EXTRA_STREAM, song.uri
                                        )
                                        putExtra(
                                            Intent.EXTRA_TITLE,
                                            "${song.title} — " +
                                                song.artist
                                        )
                                        addFlags(
                                            Intent
                                                .FLAG_GRANT_READ_URI_PERMISSION
                                        )
                                    }
                                    runCatching {
                                        startActivity(
                                            Intent.createChooser(
                                                intent, "Share song"
                                            )
                                        )
                                    }.onFailure {
                                        Toast.makeText(
                                            this@PlayerActivity,
                                            "No app available to share with",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            },
                            onEqualizer = {
                                val sessionId = PlayerService.instance
                                    ?.player?.audioSessionId ?: 0
                                val intent = Intent(
                                    AudioEffect
                                        .ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL
                                ).apply {
                                    putExtra(
                                        AudioEffect.EXTRA_AUDIO_SESSION,
                                        sessionId
                                    )
                                    putExtra(
                                        AudioEffect.EXTRA_PACKAGE_NAME,
                                        packageName
                                    )
                                    putExtra(
                                        AudioEffect.EXTRA_CONTENT_TYPE,
                                        AudioEffect.CONTENT_TYPE_MUSIC
                                    )
                                }
                                runCatching { startActivity(intent) }
                                    .onFailure {
                                        Toast.makeText(
                                            this@PlayerActivity,
                                            "No equalizer app found " +
                                                "on this phone",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            },
                            onOpenQueue = { showQueue = true },
                            artShape = artShape,
                            swipeArtwork = false,
                            expandProgress = { 1f },
                            plainPlayerTransition = true,
                            onPullDrag = {},
                            onPullRelease = { minimise ->
                                if (minimise) close()
                            }
                        )
                    }
                }
            }
        }
    }

    /** Single-song lookup by MediaStore id; null if it is gone. */
    private fun lookupSong(id: Long): Song? {
        val uri = Uri.withAppendedPath(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id.toString()
        )
        val projection = arrayOf(
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.SIZE,
            MediaStore.Audio.Media.DATE_MODIFIED
        )
        return runCatching {
            contentResolver.query(
                uri, projection, null, null, null
            )?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                fun str(col: String): String? {
                    val i = cursor.getColumnIndex(col)
                    return if (i >= 0 && !cursor.isNull(i)) {
                        cursor.getString(i)
                    } else null
                }
                fun lng(col: String): Long {
                    val i = cursor.getColumnIndex(col)
                    return if (i >= 0 && !cursor.isNull(i)) {
                        cursor.getLong(i)
                    } else 0L
                }
                Song(
                    id = id,
                    title = str(MediaStore.Audio.Media.TITLE)
                        ?: "Unknown title",
                    artist = str(MediaStore.Audio.Media.ARTIST)
                        ?: "Unknown artist",
                    album = str(MediaStore.Audio.Media.ALBUM)
                        ?: "Unknown album",
                    albumId = lng(MediaStore.Audio.Media.ALBUM_ID),
                    durationMs = lng(MediaStore.Audio.Media.DURATION),
                    uri = uri,
                    folder = "",
                    path = str(MediaStore.Audio.Media.DATA),
                    dateAddedSec = 0,
                    sizeBytes = lng(MediaStore.Audio.Media.SIZE),
                    track = 0,
                    year = 0,
                    genre = null,
                    mimeType = str(MediaStore.Audio.Media.MIME_TYPE),
                    dateModifiedSec =
                        lng(MediaStore.Audio.Media.DATE_MODIFIED)
                )
            }
        }.getOrNull()
    }
}
