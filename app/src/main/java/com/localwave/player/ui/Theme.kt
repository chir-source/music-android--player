package com.localwave.player.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.localwave.player.util.dynamicAccentArgb
import com.localwave.player.data.AccentTheme
import com.localwave.player.data.ThemeMode

private data class Seed(val primary: Color, val secondary: Color, val tertiary: Color)

private fun seedFor(accent: AccentTheme): Seed = when (accent) {
    AccentTheme.DYNAMIC, AccentTheme.PURPLE ->
        Seed(Color(0xFF5B3DF0), Color(0xFF00A896), Color(0xFFF59E0B))
    AccentTheme.TEAL ->
        Seed(Color(0xFF00897B), Color(0xFF26A69A), Color(0xFFFFB300))
    AccentTheme.SUNSET ->
        Seed(Color(0xFFE65100), Color(0xFFFF7043), Color(0xFF8E24AA))
    AccentTheme.ROSE ->
        Seed(Color(0xFFC2185B), Color(0xFFEC407A), Color(0xFF7B1FA2))
    AccentTheme.OCEAN ->
        Seed(Color(0xFF0277BD), Color(0xFF039BE5), Color(0xFF00897B))
    AccentTheme.FOREST ->
        Seed(Color(0xFF2E7D32), Color(0xFF66BB6A), Color(0xFFEF6C00))
    AccentTheme.MONO ->
        Seed(Color(0xFF37474F), Color(0xFF607D8B), Color(0xFF90A4AE))
    AccentTheme.WHITE ->
        Seed(Color(0xFFFFFFFF), Color(0xFFD9D9D9), Color(0xFFBDBDBD))
}

/** Fixed-theme accent colour (also used to tint widget icons). */
fun accentSeedArgb(accent: AccentTheme): Int = seedFor(accent).primary.toArgb()

@Composable
fun LocalWaveTheme(
    themeMode: ThemeMode,
    accent: AccentTheme = AccentTheme.DYNAMIC,
    // Current song's cover colour (1.8.0): Dynamic accent is
    // derived from THIS, same hue lighter/brighter, never the
    // wallpaper colour. Null = no cover yet, purple fallback.
    dynamicArtArgb: Int? = null,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val seed = if (accent == AccentTheme.DYNAMIC && dynamicArtArgb != null) {
        val accentColour = Color(dynamicAccentArgb(dynamicArtArgb, dark))
        Seed(accentColour, accentColour, accentColour)
    } else seedFor(accent)
    val colors = when {
        // White theme: neutral white/grey accents made to sit on the
        // dark appearance and the dynamic cover-art background — white
        // text and icons, no colour cast. In light appearance it flips
        // to near-black accents on white so it stays readable there too.
        accent == AccentTheme.WHITE && dark -> darkColorScheme(
            primary = Color(0xFFFFFFFF),
            onPrimary = Color(0xFF111111),
            primaryContainer = Color(0xFF2E2E2E),
            onPrimaryContainer = Color(0xFFFFFFFF),
            secondary = Color(0xFFD9D9D9),
            onSecondary = Color(0xFF111111),
            secondaryContainer = Color(0xFF333333),
            onSecondaryContainer = Color(0xFFFFFFFF),
            tertiary = Color(0xFFBDBDBD),
            onTertiary = Color(0xFF111111),
            background = Color(0xFF101010),
            onBackground = Color(0xFFFFFFFF),
            surface = Color(0xFF1C1C1C),
            onSurface = Color(0xFFFFFFFF),
            surfaceVariant = Color(0xFF2A2A2A),
            onSurfaceVariant = Color(0xFFD6D6D6),
            outline = Color(0xFF8A8A8A)
        )
        accent == AccentTheme.WHITE -> lightColorScheme(
            primary = Color(0xFF111111),
            onPrimary = Color(0xFFFFFFFF),
            primaryContainer = Color(0xFFE8E8E8),
            onPrimaryContainer = Color(0xFF111111),
            secondary = Color(0xFF444444),
            onSecondary = Color(0xFFFFFFFF),
            secondaryContainer = Color(0xFFE0E0E0),
            onSecondaryContainer = Color(0xFF111111),
            tertiary = Color(0xFF666666),
            onTertiary = Color(0xFFFFFFFF),
            background = Color(0xFFFFFFFF),
            onBackground = Color(0xFF111111),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFF0F0F0),
            onSurfaceVariant = Color(0xFF444444),
            outline = Color(0xFF777777)
        )
        dark -> darkColorScheme(
            primary = if (accent == AccentTheme.DYNAMIC) seed.primary
            else seed.primary.copy(alpha = 1f).let {
                Color(
                    red = (it.red + 0.35f).coerceAtMost(1f),
                    green = (it.green + 0.35f).coerceAtMost(1f),
                    blue = (it.blue + 0.35f).coerceAtMost(1f)
                )
            },
            onPrimary = if (accent == AccentTheme.DYNAMIC)
                Color(0xFF111111) else Color(0xFFFFFFFF),
            primaryContainer = if (accent == AccentTheme.DYNAMIC)
                seed.primary.copy(alpha = 0.35f)
            else Color(0xFF2A2440),
            onPrimaryContainer = Color(0xFFFFFFFF),
            secondary = seed.secondary,
            tertiary = seed.tertiary,
            background = Color(0xFF0F0D17),
            // Explicit on-colours: primary text/icons are white and
            // secondary text light grey in dark appearance, in every
            // theme, so nothing can fall back to black on the dark or
            // dynamic background.
            onBackground = Color(0xFFF5F2FA),
            surface = Color(0xFF171423),
            onSurface = Color(0xFFF5F2FA),
            onSurfaceVariant = Color(0xFFD6D0DC)
        )
        else -> lightColorScheme(
            primary = seed.primary,
            secondary = seed.secondary,
            tertiary = seed.tertiary,
            onBackground = Color(0xFF17141F),
            onSurface = Color(0xFF17141F),
            onSurfaceVariant = Color(0xFF3A3640)
        )
    }
    MaterialTheme(colorScheme = colors) {
        // Root-cause fix for black text in dark appearance: the app
        // root paints the dynamic gradient in a plain Box with a
        // transparent Scaffold and no Surface, so nothing ever set
        // LocalContentColor and every Text/Icon without an explicit
        // colour used its black default — unreadable on dark/dynamic
        // backgrounds. Provide the scheme's on-background colour as
        // the default content colour for the whole app (white in dark
        // appearance, near-black in light).
        CompositionLocalProvider(
            LocalContentColor provides colors.onBackground,
            content = content
        )
    }
}
