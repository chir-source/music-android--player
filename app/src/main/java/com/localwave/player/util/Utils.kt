package com.localwave.player.util

import java.io.File
import java.util.Locale

/** 3:07  /  1:02:33 */
fun formatDuration(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%d:%02d", m, s)
}

fun formatTotalDuration(ms: Long): String {
    val minutes = ms / 60_000
    return when {
        minutes < 1 -> "under a minute"
        minutes < 60 -> "$minutes min"
        else -> "${minutes / 60} hr ${minutes % 60} min"
    }
}

fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> "—"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    bytes < 1024L * 1024 * 1024 -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024))
    else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024 * 1024))
}

data class LyricLine(val timeMs: Long, val text: String)

/** Parses an .lrc sidecar file. Lines without timestamps are kept at time 0. */
fun parseLrc(content: String): List<LyricLine> {
    val stamp = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    val out = mutableListOf<LyricLine>()
    for (raw in content.lineSequence()) {
        val matches = stamp.findAll(raw).toList()
        val text = raw.replace(stamp, "").trim()
        if (matches.isEmpty()) {
            if (text.isNotEmpty() && !text.startsWith("[ti:") && !text.startsWith("[ar:")) {
                out += LyricLine(0L, text)
            }
        } else {
            for (m in matches) {
                val min = m.groupValues[1].toLongOrNull() ?: 0
                val sec = m.groupValues[2].toLongOrNull() ?: 0
                val fracRaw = m.groupValues[3]
                val frac = when (fracRaw.length) {
                    0 -> 0
                    1 -> (fracRaw.toLongOrNull() ?: 0) * 100
                    2 -> (fracRaw.toLongOrNull() ?: 0) * 10
                    else -> fracRaw.take(3).toLongOrNull() ?: 0
                }
                if (text.isNotEmpty()) out += LyricLine(min * 60_000 + sec * 1000 + frac, text)
            }
        }
    }
    return out.sortedBy { it.timeMs }
}

/** Looks for a same-name .lrc file next to the audio file, if the path is readable. */
fun loadSidecarLyrics(audioPath: String?): List<LyricLine> {
    if (audioPath.isNullOrBlank()) return emptyList()
    val base = audioPath.substringBeforeLast('.', audioPath)
    for (candidate in listOf("$base.lrc", "$base.txt")) {
        val f = File(candidate)
        // Cap the size so a huge or malicious sidecar file cannot exhaust memory.
        if (f.isFile && f.canRead() && f.length() in 1..1_000_000) {
            return runCatching { parseLrc(f.readText(Charsets.UTF_8)) }.getOrDefault(emptyList())
        }
    }
    return emptyList()
}

/**
 * Where a relative seek (e.g. double-tap ±10 seconds) should land:
 * clamped to the start, and to the end when the duration is known.
 */
fun seekTarget(positionMs: Long, deltaMs: Long, durationMs: Long): Long {
    val target = positionMs + deltaMs
    return if (durationMs > 0) target.coerceIn(0L, durationMs) else target.coerceAtLeast(0L)
}

/**
 * The position a song should resume from, or null when it should start over:
 * only genuinely partial plays count (past the first 5 seconds and not
 * within the last 10 seconds, so finished songs restart cleanly).
 */
fun resumablePosition(positionMs: Long, durationMs: Long): Long? =
    if (positionMs >= 5_000 && (durationMs <= 0 || positionMs < durationMs - 10_000)) {
        positionMs
    } else {
        null
    }

/**
 * Which colour the dynamic player background should target.
 *
 * Once a cover colour has been extracted it must stick for the whole
 * song: a bitmap reload, a recomposition, or the next song still being
 * extracted must never flash back to the static theme [fallback].
 * [extracted] is the colour for the current cover, [lastExtracted] the
 * most recent one from any cover; [fallback] is used only when there
 * is genuinely no cover art, or nothing has been extracted yet.
 */
fun artColorTarget(
    hasArt: Boolean,
    extracted: Int?,
    lastExtracted: Int?,
    fallback: Int
): Int = when {
    !hasArt -> fallback
    extracted != null -> extracted
    lastExtracted != null -> lastExtracted
    else -> fallback
}
