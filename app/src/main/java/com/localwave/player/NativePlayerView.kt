package com.localwave.player

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.media3.common.Player
import com.localwave.player.data.AppDatabase
import com.localwave.player.data.FavoriteEntity
import com.localwave.player.data.Song
import com.localwave.player.data.SongArtworkLoader
import com.localwave.player.playback.PlayerController
import com.localwave.player.playback.PlayerService
import com.localwave.player.playback.PlayerUiState
import com.localwave.player.util.formatDuration
import com.localwave.player.util.loadSidecarLyrics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full player for Android 11 and older (2.0.2): plain native
 * Views embedded INSIDE MainActivity's window via AndroidView.
 *
 * Why not a separate activity any more: on Sathi's Poco M2 Pro
 * (Android 11 / MIUI) the separate PlayerActivity window never
 * presented at all — in 2.0.1 even its bright teal diagnostic
 * first frame and teal window background never appeared, only
 * black, while Back still returned to the library. Manifest
 * audit: both activities were singleTop, same default
 * taskAffinity, no intent flags; PlayerActivity differed only
 * by excludeFromRecents, its theme, and plain Activity vs
 * ComponentActivity. Whatever MIUI does with that second
 * window, it does not present it.
 *
 * MainActivity's window demonstrably draws (the library), so
 * the player now lives in that same window as a native View
 * tree — no Compose player tree (which painted black in
 * 1.9.7/1.9.8), no second window, no dialog/bottom-sheet
 * window, no layers/clipping/animation. The library Scaffold
 * is not composed underneath while it shows.
 *
 * Playback state comes from the process-shared
 * [PlayerController]; favourites from the database flow.
 * Android 12+ keep the Compose morph player.
 */
class NativePlayerView(
    context: Context,
    private val controller: PlayerController,
    private val onClose: () -> Unit
) : ScrollView(context) {

    private var scope: CoroutineScope? = null
    private var stateJob: Job? = null
    private var favJob: Job? = null
    private var favoriteIds: Set<Long> = emptySet()
    private var currentSong: Song? = null
    private var shownSongId: Long? = null
    private var scrubbing = false
    private var firstFrameLogged = false

    private lateinit var artView: ImageView
    private lateinit var titleView: TextView
    private lateinit var artistView: TextView
    private lateinit var seekBar: SeekBar
    private lateinit var posView: TextView
    private lateinit var durView: TextView
    private lateinit var playBtn: Button
    private lateinit var shuffleBtn: Button
    private lateinit var repeatBtn: Button
    private lateinit var favBtn: Button

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    private fun text(sizeSp: Float, color: Int, bold: Boolean = false) =
        TextView(context).apply {
            textSize = sizeSp
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun button(label: String, onClick: () -> Unit) =
        Button(context).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(0xFF2A2A2A.toInt())
            setOnClickListener { onClick() }
        }

    init {
        setBackgroundColor(BG)
        buildPlayer()
        viewTreeObserver.addOnDrawListener {
            if (!firstFrameLogged) {
                firstFrameLogged = true
                Log.i(
                    TAG,
                    "native embedded player first frame drawn, sdk=" +
                        "${Build.VERSION.SDK_INT} hwAccel=" +
                        "$isHardwareAccelerated"
                )
            }
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        val s = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        scope = s
        val dao = AppDatabase.get(context).musicDao()
        favJob = s.launch {
            dao.observeFavorites()
                .map { favs -> favs.map { it.songId }.toSet() }
                .collect { ids ->
                    favoriteIds = ids
                    renderFav(controller.state.value)
                }
        }
        stateJob = s.launch {
            controller.state.collect { render(it) }
        }
    }

    override fun onDetachedFromWindow() {
        stateJob?.cancel()
        favJob?.cancel()
        scope?.cancel()
        scope = null
        super.onDetachedFromWindow()
    }

    private fun buildPlayer() {
        val dao = AppDatabase.get(context).musicDao()
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(BG)
            setPadding(dp(24), dp(16), dp(24), dp(16))
        }

        root.addView(
            text(13f, Color.WHITE, bold = true).apply {
                text = "Music ${appVersion()} · Android " +
                    "${Build.VERSION.RELEASE} · native player"
                setBackgroundColor(DIAG_BG)
                setPadding(dp(8), dp(8), dp(8), dp(8))
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        )

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(button("Close") { onClose() })
        header.addView(
            text(14f, MUTED, bold = true).apply { text = "NOW PLAYING" },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        header.addView(button("Queue") { showQueue() })
        root.addView(
            header,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        artView = ImageView(context).apply {
            setBackgroundColor(0xFF2A2A2A.toInt())
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Album cover"
        }
        val artSize = minOf(
            resources.displayMetrics.widthPixels - dp(48), dp(340)
        ).coerceAtLeast(dp(160))
        root.addView(
            artView,
            LinearLayout.LayoutParams(artSize, artSize).apply {
                topMargin = dp(16)
            }
        )

        titleView = text(20f, Color.WHITE, bold = true).apply {
            maxLines = 2
            text = "Nothing playing"
        }
        root.addView(
            titleView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(20) }
        )
        artistView = text(15f, MUTED).apply { maxLines = 2 }
        root.addView(
            artistView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        )

        seekBar = SeekBar(context).apply {
            max = 1000
            setOnSeekBarChangeListener(object :
                SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(
                    bar: SeekBar?, progress: Int, fromUser: Boolean
                ) {
                    if (fromUser) {
                        val d = controller.state.value.durationMs
                        posView.text = formatDuration(d * progress / 1000)
                    }
                }

                override fun onStartTrackingTouch(bar: SeekBar?) {
                    scrubbing = true
                }

                override fun onStopTrackingTouch(bar: SeekBar?) {
                    scrubbing = false
                    val d = controller.state.value.durationMs
                    if (d > 0) {
                        controller.seekTo(d * (bar?.progress ?: 0) / 1000)
                    }
                }
            })
        }
        root.addView(
            seekBar,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        )
        val times = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        posView = text(13f, MUTED).apply {
            gravity = Gravity.START
            text = "0:00"
        }
        durView = text(13f, MUTED).apply {
            gravity = Gravity.END
            text = "0:00"
        }
        times.addView(
            posView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        times.addView(
            durView,
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        )
        root.addView(
            times,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val controls = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        shuffleBtn = button("Shuffle") { controller.toggleShuffle() }
        val prevBtn = button("Prev") { controller.previousTrack() }
        playBtn = button("Play") { controller.togglePlayPause() }
        val nextBtn = button("Next") { controller.next() }
        repeatBtn = button("Repeat") { controller.cycleRepeat() }
        for (b in listOf(shuffleBtn, prevBtn, playBtn, nextBtn, repeatBtn)) {
            controls.addView(
                b,
                LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
                ).apply { marginStart = dp(3); marginEnd = dp(3) }
            )
        }
        root.addView(
            controls,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        )

        val extras = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        favBtn = button("Like") {
            val id = controller.state.value.currentSongId ?: return@button
            val wasLiked = id in favoriteIds
            scope?.launch {
                if (wasLiked) dao.removeFavorite(id)
                else dao.addFavorite(FavoriteEntity(id))
            }
            toast(if (wasLiked) "Removed from Liked songs"
                  else "Added to Liked songs")
        }
        extras.addView(favBtn, weightParams())
        extras.addView(button("Lyrics") { showLyrics() }, weightParams())
        extras.addView(button("Share") { share() }, weightParams())
        extras.addView(button("Equalizer") { equalizer() }, weightParams())
        root.addView(
            extras,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        )

        root.addView(
            text(11f, MUTED).apply {
                text = "Music ${appVersion()} · Android " +
                    "${Build.VERSION.RELEASE} · native player"
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        )

        addView(
            root,
            LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        render(controller.state.value)
    }

    private fun weightParams() = LinearLayout.LayoutParams(
        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
    ).apply { marginStart = dp(3); marginEnd = dp(3) }

    private fun appVersion(): String = runCatching {
        context.packageManager
            .getPackageInfo(context.packageName, 0).versionName
    }.getOrNull() ?: "?"

    private fun toast(msg: String) =
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()

    private fun render(state: PlayerUiState) {
        titleView.text = state.title.ifBlank { "Nothing playing" }
        artistView.text = listOf(state.artist, state.album)
            .filter { it.isNotBlank() }.joinToString(" • ")
        playBtn.text = if (state.showPauseIcon) "Pause" else "Play"
        shuffleBtn.text = if (state.shuffle) "Shuffle on" else "Shuffle"
        repeatBtn.text = when (state.repeatMode) {
            Player.REPEAT_MODE_ONE -> "Repeat one"
            Player.REPEAT_MODE_ALL -> "Repeat all"
            else -> "Repeat"
        }
        if (!scrubbing) {
            val d = state.durationMs.coerceAtLeast(0)
            seekBar.progress =
                if (d > 0) (state.positionMs * 1000 / d).toInt()
                    .coerceIn(0, 1000) else 0
            posView.text = formatDuration(state.positionMs)
            durView.text = formatDuration(d)
        }
        renderFav(state)
        if (state.currentSongId != shownSongId) {
            shownSongId = state.currentSongId
            artView.setImageBitmap(null)
            val artwork = state.artwork
            val id = state.currentSongId
            scope?.launch {
                currentSong = if (id == null) null else withContext(
                    Dispatchers.IO
                ) { lookupSong(id) }
                // 384px is plenty for the cover slot and keeps
                // bitmap memory tiny.
                val bmp = SongArtworkLoader.load(context, artwork, 384)
                if (shownSongId == id && bmp != null) {
                    artView.setImageBitmap(bmp)
                }
            } ?: run {
                // Not attached yet (initial render from init):
                // onAttachedToWindow's state collection re-renders
                // and loads artwork then; reset so it retries.
                shownSongId = null
            }
        }
    }

    private fun renderFav(state: PlayerUiState) {
        val liked = state.currentSongId != null &&
            state.currentSongId in favoriteIds
        favBtn.text = if (liked) "Liked" else "Like"
    }

    private fun showQueue() {
        val state = controller.state.value
        if (state.queue.isEmpty()) {
            toast("Queue is empty")
            return
        }
        val labels = state.queue.mapIndexed { i, item ->
            val mark = if (i == state.queueIndex) "▶ " else ""
            "$mark${item.title} — ${item.artist}"
        }.toTypedArray()
        AlertDialog.Builder(context)
            .setTitle("Play queue")
            .setItems(labels) { _, which ->
                controller.playQueueIndex(which)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showLyrics() {
        val song = currentSong
        scope?.launch {
            val lines = withContext(Dispatchers.IO) {
                loadSidecarLyrics(song?.path)
            }
            val body = if (lines.isEmpty()) {
                "No lyrics file (.lrc) found next to this song."
            } else {
                lines.joinToString("\n") { it.text }
            }
            AlertDialog.Builder(context)
                .setTitle("Lyrics")
                .setMessage(body)
                .setPositiveButton("Close", null)
                .show()
        }
    }

    private fun share() {
        val song = currentSong
        if (song == null) {
            toast("Play a song from your library to share it")
            return
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = song.mimeType ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, song.uri)
            putExtra(Intent.EXTRA_TITLE, "${song.title} — ${song.artist}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share song"))
        }.onFailure { toast("No app available to share with") }
    }

    private fun equalizer() {
        val sessionId = PlayerService.instance?.player?.audioSessionId ?: 0
        val intent = Intent(
            AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL
        ).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            putExtra(
                AudioEffect.EXTRA_CONTENT_TYPE,
                AudioEffect.CONTENT_TYPE_MUSIC
            )
        }
        runCatching { context.startActivity(intent) }
            .onFailure { toast("No equalizer app found on this phone") }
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
            context.contentResolver.query(uri, projection, null, null, null)
                ?.use { cursor ->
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

    companion object {
        private const val TAG = "MusicPlayer"
        private val BG = 0xFF1B3A4B.toInt()
        private val DIAG_BG = 0xFF00695C.toInt()
        private val MUTED = 0xFFBDBDBD.toInt()
    }
}
