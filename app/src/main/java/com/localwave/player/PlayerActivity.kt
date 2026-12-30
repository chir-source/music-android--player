package com.localwave.player

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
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
 * Full player for Android 11 and older (2.0.0): a plain native
 * Android View screen, NO Compose at all.
 *
 * Why, after three failed rounds: on Sathi's Poco M2 Pro
 * (Android 11 / MIUI) every Compose version of this screen
 * painted black on mini-player tap while its controls kept
 * working — morph sheet (1.9.6), plain opaque Compose in the
 * library window (1.9.7/1.9.8), and Compose in its own fresh
 * activity window (1.9.9). Minimise/reopen or lock/unlock
 * forced a redraw and the player appeared. The library (also
 * Compose) draws fine on the same phone, so something about
 * this screen's Compose tree + that phone's HWUI path never
 * presents its first frame.
 *
 * This activity removes every suspect at once:
 *  - 2.0.1: hardware acceleration back ON (native Views,
 *    like the library that draws fine) and no software
 *    layers: 2.0.0's software-rendered window still
 *    presented black on the Poco;
 *  - classic Views (LinearLayout/TextView/ImageView/SeekBar/
 *    Button) built in code — no Compose, no graphics layers,
 *    no clipping, no animations, no window transition;
 *  - a solid opaque window background in its own theme, so
 *    even the first frame before layout is the player colour,
 *    never black;
 *  - one 384px RGB_565 cover, no pager, no gradient, no
 *    library composed: the smallest memory of any version.
 *
 * Playback state comes from the process-shared
 * [PlayerController]; favourites from the database flow.
 * Android 12+ keep the Compose morph player in MainActivity.
 */
class PlayerActivity : Activity() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var controller: PlayerController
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
        TextView(this).apply {
            textSize = sizeSp
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        }

    private fun button(label: String, onClick: () -> Unit) =
        Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            setBackgroundColor(0xFF2A2A2A.toInt())
            setOnClickListener { onClick() }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 2.0.1: FIRST FRAME FIRST. 2.0.0 did controller/DB
        // init and built the whole view tree before
        // setContentView, with a near-black window background,
        // preview disabled and zero transitions: on the Poco
        // that presented as a plain black window, no footer.
        // Now a bright diagnostic screen is the content view
        // immediately, and everything else is built after it
        // has had a chance to draw.
        val diagnostic = FrameLayout(this).apply {
            setBackgroundColor(DIAG_BG)
            addView(
                text(22f, Color.WHITE, bold = true).apply {
                    text = "Music ${appVersion()} player\n" +
                        "Android ${Build.VERSION.RELEASE} · opening…"
                },
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.CENTER
                )
            )
        }
        setContentView(diagnostic)
        diagnostic.post {
            if (!isFinishing && !isDestroyed) buildPlayer()
        }
    }

    private fun buildPlayer() {
        controller = PlayerController.shared(this)
        controller.connect()
        val dao = AppDatabase.get(this).musicDao()

        val root = LinearLayout(this).apply {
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

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(button("Close") { close() })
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

        artView = ImageView(this).apply {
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

        seekBar = SeekBar(this).apply {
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
        val times = LinearLayout(this).apply {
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

        val controls = LinearLayout(this).apply {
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

        val extras = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        favBtn = button("Like") {
            val id = controller.state.value.currentSongId ?: return@button
            val wasLiked = id in favoriteIds
            scope.launch {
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

        // Diagnostics footer: proves at a glance which renderer
        // and version is on screen if the fault ever returns.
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

        val scroll = ScrollView(this).apply {
            setBackgroundColor(BG)
            addView(root)
        }
        setContentView(scroll)
        // Diagnostics: confirm the first frame really drew.
        scroll.viewTreeObserver.addOnDrawListener {
            if (!firstFrameLogged) {
                firstFrameLogged = true
                Log.i(
                    TAG,
                    "native player first frame drawn, sdk=" +
                        "${Build.VERSION.SDK_INT} hwAccel=" +
                        "${scroll.isHardwareAccelerated}"
                )
            }
        }

        favJob = scope.launch {
            dao.observeFavorites()
                .map { favs -> favs.map { it.songId }.toSet() }
                .collect { ids ->
                    favoriteIds = ids
                    renderFav(controller.state.value)
                }
        }
        stateJob = scope.launch {
            controller.state.collect { render(it) }
        }
    }

    private fun weightParams() = LinearLayout.LayoutParams(
        0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
    ).apply { marginStart = dp(3); marginEnd = dp(3) }

    private fun appVersion(): String = runCatching {
        packageManager.getPackageInfo(packageName, 0).versionName
    }.getOrNull() ?: "?"

    private fun toast(msg: String) =
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun close() {
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        close()
    }

    override fun onDestroy() {
        stateJob?.cancel()
        favJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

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
            scope.launch {
                currentSong = if (id == null) null else withContext(
                    Dispatchers.IO
                ) { lookupSong(id) }
                // 384px is plenty for the cover slot and keeps
                // this window's bitmap memory tiny.
                val bmp = SongArtworkLoader.load(
                    this@PlayerActivity, artwork, 384
                )
                if (shownSongId == id && bmp != null) {
                    artView.setImageBitmap(bmp)
                }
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
        AlertDialog.Builder(this)
            .setTitle("Play queue")
            .setItems(labels) { _, which ->
                controller.playQueueIndex(which)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun showLyrics() {
        val song = currentSong
        scope.launch {
            val lines = withContext(Dispatchers.IO) {
                loadSidecarLyrics(song?.path)
            }
            val body = if (lines.isEmpty()) {
                "No lyrics file (.lrc) found next to this song."
            } else {
                lines.joinToString("\n") { it.text }
            }
            AlertDialog.Builder(this@PlayerActivity)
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
            startActivity(Intent.createChooser(intent, "Share song"))
        }.onFailure { toast("No app available to share with") }
    }

    private fun equalizer() {
        val sessionId = PlayerService.instance?.player?.audioSessionId ?: 0
        val intent = Intent(
            AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL
        ).apply {
            putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            putExtra(
                AudioEffect.EXTRA_CONTENT_TYPE,
                AudioEffect.CONTENT_TYPE_MUSIC
            )
        }
        runCatching { startActivity(intent) }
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
            contentResolver.query(uri, projection, null, null, null)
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
