package com.localwave.player.ui

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
}

@Composable
fun LocalWaveTheme(
    themeMode: ThemeMode,
    accent: AccentTheme = AccentTheme.DYNAMIC,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val seed = seedFor(accent)
    val colors = when {
        accent == AccentTheme.DYNAMIC &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        dark -> darkColorScheme(
            primary = seed.primary.copy(alpha = 1f).let {
                Color(
                    red = (it.red + 0.35f).coerceAtMost(1f),
                    green = (it.green + 0.35f).coerceAtMost(1f),
                    blue = (it.blue + 0.35f).coerceAtMost(1f)
                )
            },
            secondary = seed.secondary,
            tertiary = seed.tertiary,
            background = Color(0xFF0F0D17),
            surface = Color(0xFF171423)
        )
        else -> lightColorScheme(
            primary = seed.primary,
            secondary = seed.secondary,
            tertiary = seed.tertiary
        )
    }
    MaterialTheme(colorScheme = colors, content = content)
}
