package com.local.replens.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.local.replens.RepLensApp
import com.local.replens.core.HapticsHelper

private val DarkColorScheme = darkColorScheme(
    primary = RepLensColors.Accent,
    onPrimary = Color.Black,
    primaryContainer = RepLensColors.AccentDark,
    onPrimaryContainer = RepLensColors.AccentBright,
    secondary = RepLensColors.Surface2,
    onSecondary = RepLensColors.Text,
    secondaryContainer = RepLensColors.Surface2,
    onSecondaryContainer = RepLensColors.Text,
    tertiary = RepLensColors.Warmup,
    onTertiary = Color.Black,
    background = RepLensColors.Bg,
    onBackground = RepLensColors.Text,
    surface = RepLensColors.Surface,
    onSurface = RepLensColors.Text,
    surfaceVariant = RepLensColors.Surface2,
    onSurfaceVariant = RepLensColors.TextMuted,
    outline = RepLensColors.Line,
    outlineVariant = RepLensColors.LineSubtle,
    error = RepLensColors.Danger,
    onError = Color.Black,
)

val LocalHaptics = staticCompositionLocalOf<HapticsHelper?> { null }

@Composable
fun RepLensTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val haptics = (context.applicationContext as? RepLensApp)?.haptics

    CompositionLocalProvider(LocalHaptics provides haptics) {
        MaterialTheme(
            colorScheme = DarkColorScheme,
            typography = RepLensTypography,
            content = content,
        )
    }
}
