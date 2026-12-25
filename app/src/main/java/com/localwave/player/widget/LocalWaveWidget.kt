package com.localwave.player.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.content.res.Configuration
import android.widget.RemoteViews
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.media3.common.Player
import com.localwave.player.MainActivity
import com.localwave.player.R
import com.localwave.player.data.ArtworkSource
import com.localwave.player.data.SongArtworkLoader
import com.localwave.player.playback.PlayerService
import com.localwave.player.util.WidgetKind
import com.localwave.player.util.WidgetVariant
import com.localwave.player.util.widgetBoundsDp
import com.localwave.player.util.widgetPlan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Home-screen widgets.
 *
 * Two sizes are offered in the widget picker: a large player card and a
 * compact bar. Both show the current song with previous / play-pause / next
 * controls, and tapping the artwork or text opens the app.
 *
 * The last known playback state is kept in SharedPreferences so a widget can
 * redraw itself after a reboot or launcher restart without the app running.
 * Button taps drive [PlayerService]'s player directly in-process, the same
 * route the notification and headset buttons use.
 */
object LocalWaveWidgets {

    const val ACTION_PLAY_PAUSE = "com.localwave.player.widget.PLAY_PAUSE"
    const val ACTION_NEXT = "com.localwave.player.widget.NEXT"
    const val ACTION_PREVIOUS = "com.localwave.player.widget.PREVIOUS"
    const val ACTION_HEART = "com.localwave.player.widget.HEART"
    const val ACTION_SHUFFLE = "com.localwave.player.widget.SHUFFLE"
    const val ACTION_REPEAT = "com.localwave.player.widget.REPEAT"

    private const val PREFS = "localwave_widget"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_ART_URI = "art_uri"
    private const val KEY_SONG_URI = "song_uri"
    private const val KEY_ART_IDENTITY = "art_identity"
    private const val KEY_SONG_SIZE = "song_size"
    private const val KEY_SONG_MODIFIED = "song_modified"
    private const val KEY_PLAYING = "playing"
    private const val KEY_POSITION = "position_ms"
    private const val KEY_DURATION = "duration_ms"
    private const val KEY_SONG_ID = "song_id"
    private const val KEY_LIKED = "liked"
    private const val KEY_SHUFFLE = "shuffle"
    private const val KEY_REPEAT = "repeat_mode"
    private const val KEY_ACCENT = "accent_argb"
    private const val KEY_BACKGROUND = "background_argb"
    private const val KEY_THEME_KEY = "theme_key"

    /** Called by the player whenever the track or play state changes. */
    fun update(
        context: Context, title: String, artist: String,
        artwork: ArtworkSource?,
        isPlaying: Boolean, positionMs: Long = -1L, durationMs: Long = -1L,
        songId: Long = -1L, liked: Boolean = false,
        shuffle: Boolean = false, repeatMode: Int = 0
    ) {
        val editor = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_TITLE, title)
            .putString(KEY_ARTIST, artist)
            .putString(KEY_ART_URI, artwork?.albumArtUri?.toString())
            .putString(KEY_SONG_URI, artwork?.songUri?.toString())
            .putString(KEY_ART_IDENTITY, artwork?.identity)
            .putLong(KEY_SONG_SIZE, artwork?.sizeBytes ?: 0L)
            .putLong(KEY_SONG_MODIFIED, artwork?.modifiedSec ?: 0L)
            .putBoolean(KEY_PLAYING, isPlaying)
            .putLong(KEY_SONG_ID, songId)
            .putBoolean(KEY_LIKED, liked)
            .putBoolean(KEY_SHUFFLE, shuffle)
            .putInt(KEY_REPEAT, repeatMode)
        if (positionMs >= 0) editor.putLong(KEY_POSITION, positionMs)
        if (durationMs >= 0) editor.putLong(KEY_DURATION, durationMs)
        editor.apply()
        refreshAll(context)
    }

    /** Progress-only redraw, called once a second while playing. */
    fun updateProgress(context: Context, positionMs: Long, durationMs: Long) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong(KEY_POSITION, positionMs)
            .putLong(KEY_DURATION, durationMs)
            .apply()
        refreshAll(context)
    }

    /**
     * Widget icon tint follows the player theme (1.8.0): the
     * app stores its current accent colour here whenever the
     * theme or song changes, and every widget redraw uses it.
     * RemoteViews cannot run Compose theming, so a stored
     * colour + setColorFilter is the honest mechanism.
     */
    fun setAccentColor(context: Context, argb: Int) {
        setThemeColors(context, argb, argb)
    }

    /** Accent + colourful semi-transparent background (1.9.0). */
    fun setThemeColors(
        context: Context, accentArgb: Int, backgroundArgb: Int,
        themeKey: String? = null
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Single source of truth (1.9.1): only the playback service
        // writes song colours, keyed by song/theme. A stale writer
        // with no key can no longer overwrite the current colour
        // and make the widget revert after a few milliseconds.
        if (themeKey == null && prefs.contains(KEY_THEME_KEY)) return
        if (prefs.getInt(KEY_ACCENT, 0) == accentArgb &&
            prefs.getInt(KEY_BACKGROUND, 0) == backgroundArgb &&
            prefs.getString(KEY_THEME_KEY, null) == themeKey) return
        prefs.edit().putInt(KEY_ACCENT, accentArgb)
            .putInt(KEY_BACKGROUND, backgroundArgb)
            .putString(KEY_THEME_KEY, themeKey).apply()
        refreshAll(context)
    }

    private fun widgetBackgroundBitmap(accent: Int, background: Int): Bitmap {
        val bmp = Bitmap.createBitmap(640, 320, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        fun withAlpha(color: Int, alpha: Int): Int =
            (alpha shl 24) or (color and 0x00FFFFFF)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 640f, 320f,
                intArrayOf(
                    withAlpha(background, 0xD9),
                    withAlpha(accent, 0x99),
                    withAlpha(0xFF000000.toInt(), 0xB3)
                ),
                floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(RectF(0f, 0f, 640f, 320f), 56f, 56f, paint)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 2f
            color = withAlpha(0xFFFFFFFF.toInt(), 0x33)
        }
        canvas.drawRoundRect(RectF(1f, 1f, 639f, 319f), 56f, 56f, stroke)
        return bmp
    }

    fun currentSongId(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_SONG_ID, -1L)

    fun setLiked(context: Context, liked: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_LIKED, liked)
            .apply()
        refreshAll(context)
    }

    /** Mark playback as stopped (e.g. the service was destroyed). */
    fun setPlaying(context: Context, isPlaying: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_PLAYING, isPlaying)
            .apply()
        refreshAll(context)
    }

    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        for ((provider, kind) in PROVIDERS) {
            val ids = manager.getAppWidgetIds(ComponentName(context, provider))
            for (id in ids) {
                // Each placed widget gets the variant that fits the
                // bounds its own launcher reports (1.9.3): a narrower
                // grid no longer clips shuffle/repeat or squeezes
                // the compact previous button.
                manager.updateAppWidget(
                    id, buildViews(context, kind, manager.getAppWidgetOptions(id))
                )
            }
        }
    }

    private fun layoutFor(variant: WidgetVariant): Int = when (variant) {
        WidgetVariant.LARGE_FULL -> R.layout.widget_localwave
        WidgetVariant.LARGE_MEDIUM -> R.layout.widget_localwave_medium
        WidgetVariant.LARGE_NARROW -> R.layout.widget_localwave_narrow
        WidgetVariant.COMPACT_FULL -> R.layout.widget_localwave_compact
        WidgetVariant.COMPACT_MEDIUM -> R.layout.widget_localwave_compact_medium
        WidgetVariant.COMPACT_NARROW -> R.layout.widget_localwave_compact_narrow
        WidgetVariant.TWO_BY_ONE -> R.layout.widget_localwave_2x1
    }

    fun buildViews(
        context: Context, kind: WidgetKind, options: Bundle? = null
    ): RemoteViews {
        val landscape = context.resources.configuration.orientation ==
            Configuration.ORIENTATION_LANDSCAPE
        val (widthDp, heightDp) = widgetBoundsDp(
            options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0) ?: 0,
            options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0) ?: 0,
            options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0) ?: 0,
            options?.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0) ?: 0,
            landscape
        )
        val plan = widgetPlan(kind, widthDp, heightDp)
        val layoutId = layoutFor(plan.variant)
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, "").orEmpty()
        val artist = prefs.getString(KEY_ARTIST, "").orEmpty()
        // Per-song artwork: embedded cover first, album art fallback.
        // Older installs only stored the album-art uri; that still
        // works as the fallback until the next track update.
        val artwork = ArtworkSource(
            identity = prefs.getString(KEY_ART_IDENTITY, null)
                ?: "song:${prefs.getLong(KEY_SONG_ID, -1L)}",
            songUri = prefs.getString(KEY_SONG_URI, null)?.let { Uri.parse(it) },
            albumArtUri = prefs.getString(KEY_ART_URI, null)?.let { Uri.parse(it) },
            sizeBytes = prefs.getLong(KEY_SONG_SIZE, 0L),
            modifiedSec = prefs.getLong(KEY_SONG_MODIFIED, 0L)
        ).takeIf { it.songUri != null || it.albumArtUri != null }
        val playing = prefs.getBoolean(KEY_PLAYING, false)
        val positionMs = prefs.getLong(KEY_POSITION, 0L)
        val durationMs = prefs.getLong(KEY_DURATION, 0L)
        val liked = prefs.getBoolean(KEY_LIKED, false)
        val shuffle = prefs.getBoolean(KEY_SHUFFLE, false)
        val repeatMode = prefs.getInt(KEY_REPEAT, 0)

        val views = RemoteViews(context.packageName, layoutId)
        // Narrow variants hide secondary controls entirely (GONE,
        // so they take no width) instead of clipping them; the
        // primary previous/play/next row always fits.
        views.setViewVisibility(
            R.id.widget_heart,
            if (plan.showHeart) View.VISIBLE else View.GONE
        )
        views.setViewVisibility(
            R.id.widget_shuffle,
            if (plan.showShuffleRepeat) View.VISIBLE else View.GONE
        )
        views.setViewVisibility(
            R.id.widget_repeat,
            if (plan.showShuffleRepeat) View.VISIBLE else View.GONE
        )
        views.setTextViewText(
            R.id.widget_title,
            title.ifBlank { "Music" }
        )
        views.setTextViewText(
            R.id.widget_artist,
            when {
                artist.isNotBlank() -> artist
                title.isBlank() -> "Tap to open your music"
                else -> "Unknown artist"
            }
        )
        views.setImageViewResource(
            R.id.widget_play_pause,
            if (playing) R.drawable.ic_widget_pause_dark
            else R.drawable.ic_widget_play_dark
        )
        views.setContentDescription(
            R.id.widget_play_pause,
            if (playing) "Pause" else "Play"
        )

        // Progress bar + times (layouts without them ignore these).
        val progress = if (durationMs > 0) {
            ((positionMs * 1000L) / durationMs).toInt().coerceIn(0, 1000)
        } else 0
        views.setProgressBar(R.id.widget_progress, 1000, progress, false)
        views.setTextViewText(R.id.widget_elapsed, formatMs(positionMs))
        views.setTextViewText(R.id.widget_total, formatMs(durationMs))
        // Icon tint follows the player theme/accent (1.8.0);
        // shuffle/repeat on-state uses the same accent instead
        // of the old fixed green, grey when off.
        val accent = prefs.getInt(KEY_ACCENT, 0)
            .takeIf { it != 0 } ?: 0xFF1DB954.toInt()
        val background = prefs.getInt(KEY_BACKGROUND, 0)
            .takeIf { it != 0 } ?: accent
        views.setImageViewBitmap(
            R.id.widget_background_image,
            widgetBackgroundBitmap(accent, background)
        )
        val grey = 0xFFD1D5DB.toInt()
        views.setInt(R.id.widget_previous, "setColorFilter", accent)
        views.setInt(R.id.widget_next, "setColorFilter", accent)
        views.setInt(
            R.id.widget_heart, "setColorFilter",
            if (liked) accent else grey
        )
        views.setInt(
            R.id.widget_shuffle, "setColorFilter",
            if (shuffle) accent else grey
        )
        views.setImageViewResource(
            R.id.widget_repeat,
            if (repeatMode == Player.REPEAT_MODE_ONE)
                R.drawable.ic_widget_repeat_one
            else R.drawable.ic_widget_repeat
        )
        views.setInt(
            R.id.widget_repeat, "setColorFilter",
            if (repeatMode != Player.REPEAT_MODE_OFF) accent else grey
        )
        views.setImageViewResource(
            R.id.widget_heart,
            if (liked) R.drawable.ic_widget_heart
            else R.drawable.ic_widget_heart_outline
        )

        val art = SongArtworkLoader.peek(artwork, 256)
        if (art == null && artwork != null &&
            !SongArtworkLoader.isKnownNoArt(artwork)
        ) {
            // Extract off the main thread, then redraw with the cover.
            SongArtworkLoader.loadAsync(context, artwork, 256) {
                refreshAll(context)
            }
        }
        if (art != null) {
            views.setImageViewBitmap(R.id.widget_art, art)
        } else {
            views.setImageViewResource(R.id.widget_art, R.drawable.widget_placeholder)
        }

        val openApp = PendingIntent.getActivity(
            context, 0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_open, openApp)
        // Explicit broadcast pending intents to our own receiver, which
        // drives the running PlayerService directly in-process. (The
        // support-library media-button PendingIntent sent
        // ACTION_MEDIA_BUTTON to the service; Media3's onStartCommand
        // does not recognise that action, so every tap was dropped.)
        views.setOnClickPendingIntent(
            R.id.widget_previous, actionIntent(context, ACTION_PREVIOUS, 1)
        )
        views.setOnClickPendingIntent(
            R.id.widget_play_pause, actionIntent(context, ACTION_PLAY_PAUSE, 2)
        )
        views.setOnClickPendingIntent(
            R.id.widget_next, actionIntent(context, ACTION_NEXT, 3)
        )
        // Heart / shuffle / repeat go through the same receiver.
        views.setOnClickPendingIntent(
            R.id.widget_heart, actionIntent(context, ACTION_HEART, 4)
        )
        views.setOnClickPendingIntent(
            R.id.widget_shuffle, actionIntent(context, ACTION_SHUFFLE, 5)
        )
        views.setOnClickPendingIntent(
            R.id.widget_repeat, actionIntent(context, ACTION_REPEAT, 6)
        )
        return views
    }

    // Same hours format as the main app (1.9.4): a 65-minute song
    // shows 1:05:20, not 65:20.
    private fun formatMs(ms: Long): String =
        com.localwave.player.util.formatDuration(ms)

    private fun actionIntent(context: Context, action: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, LocalWaveWidgetProvider::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private val PROVIDERS:
        List<Pair<Class<out AppWidgetProvider>, WidgetKind>> = listOf(
        LocalWaveWidgetProvider::class.java to WidgetKind.LARGE,
        LocalWaveCompactWidgetProvider::class.java to WidgetKind.COMPACT,
        LocalWaveTwoByOneWidgetProvider::class.java to WidgetKind.TWO_BY_ONE
    )
}

/** Shared behaviour for both widget sizes. */
abstract class BaseLocalWaveWidgetProvider(
    private val kind: WidgetKind
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (id in appWidgetIds) {
            appWidgetManager.updateAppWidget(
                id,
                LocalWaveWidgets.buildViews(
                    context, kind, appWidgetManager.getAppWidgetOptions(id)
                )
            )
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        // Resized or moved to a different grid: re-pick the variant
        // for the new bounds immediately.
        appWidgetManager.updateAppWidget(
            appWidgetId,
            LocalWaveWidgets.buildViews(context, kind, newOptions)
        )
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return

        if (action == LocalWaveWidgets.ACTION_HEART) {
            // Toggle Liked for the current song; no player needed.
            val songId = LocalWaveWidgets.currentSongId(context)
            if (songId > 0) {
                val pending = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    val dao = com.localwave.player.data.AppDatabase
                        .get(context).musicDao()
                    val liked = dao.isFavorite(songId)
                    if (liked) dao.removeFavorite(songId)
                    else dao.addFavorite(
                        com.localwave.player.data.FavoriteEntity(songId)
                    )
                    LocalWaveWidgets.setLiked(context, !liked)
                    pending.finish()
                }
            }
            return
        }

        val known = action == LocalWaveWidgets.ACTION_PLAY_PAUSE ||
            action == LocalWaveWidgets.ACTION_NEXT ||
            action == LocalWaveWidgets.ACTION_PREVIOUS ||
            action == LocalWaveWidgets.ACTION_SHUFFLE ||
            action == LocalWaveWidgets.ACTION_REPEAT
        if (!known) return

        // Drive the running service's player directly, in-process.
        // No controller connection, no media-button routing: the tap
        // applies immediately and the service listener redraws widgets.
        val player = PlayerService.instance?.player
        if (player == null || player.mediaItemCount == 0) {
            // Nothing loaded (app not opened since boot / service dead):
            // open the app so the user can pick a song.
            context.startActivity(
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                }
            )
            return
        }

        when (action) {
            LocalWaveWidgets.ACTION_PLAY_PAUSE -> {
                val playing = player.playWhenReady &&
                    player.playbackState != Player.STATE_ENDED
                // Flip the icon at once so the tap visibly registers.
                LocalWaveWidgets.setPlaying(context, !playing)
                if (playing) player.pause() else {
                    if (player.playbackState == Player.STATE_ENDED) {
                        player.seekTo(0L)
                    }
                    player.play()
                }
            }
            LocalWaveWidgets.ACTION_NEXT -> player.seekToNextMediaItem()
            LocalWaveWidgets.ACTION_PREVIOUS -> {
                if (player.currentPosition > 3000) player.seekTo(0L)
                else player.seekToPreviousMediaItem()
            }
            LocalWaveWidgets.ACTION_SHUFFLE ->
                player.shuffleModeEnabled = !player.shuffleModeEnabled
            LocalWaveWidgets.ACTION_REPEAT -> {
                player.repeatMode = when (player.repeatMode) {
                    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                    else -> Player.REPEAT_MODE_OFF
                }
            }
        }
        // Redraw from the player's real state right away; the service
        // listener keeps it in step afterwards.
        val item = player.currentMediaItem
        val songId = item?.mediaId?.toLongOrNull() ?: -1L
        LocalWaveWidgets.update(
            context,
            title = item?.mediaMetadata?.title?.toString().orEmpty(),
            artist = item?.mediaMetadata?.artist?.toString().orEmpty(),
            artwork = item?.let {
                val extras = it.mediaMetadata.extras
                ArtworkSource(
                    identity = "song:${it.mediaId}",
                    songUri = extras?.getString("songUri")
                        ?.let { uri -> Uri.parse(uri) }
                        ?: it.localConfiguration?.uri,
                    albumArtUri = it.mediaMetadata.artworkUri,
                    sizeBytes = extras?.getLong("songSize") ?: 0L,
                    modifiedSec = extras?.getLong("songModified") ?: 0L
                )
            },
            isPlaying = player.playWhenReady &&
                player.playbackState != Player.STATE_ENDED,
            positionMs = player.currentPosition.coerceAtLeast(0),
            durationMs = player.duration.takeIf { it > 0 } ?: 0L,
            songId = songId,
            liked = songId > 0 && com.localwave.player.data.AppDatabase
                .get(context).musicDao().isFavorite(songId),
            shuffle = player.shuffleModeEnabled,
            repeatMode = player.repeatMode
        )
    }
}

/** Large player card widget (about 4×2 cells). */
class LocalWaveWidgetProvider :
    BaseLocalWaveWidgetProvider(WidgetKind.LARGE)

/** Compact player bar widget (about 4×1 cells). */
class LocalWaveCompactWidgetProvider :
    BaseLocalWaveWidgetProvider(WidgetKind.COMPACT)

/** Small widget (2×1 cells): art, title and controls in a row. */
class LocalWaveTwoByOneWidgetProvider :
    BaseLocalWaveWidgetProvider(WidgetKind.TWO_BY_ONE)
