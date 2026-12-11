package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val DarkColorScheme = darkColorScheme(
    primary = CobaltPrimaryDark,
    onPrimary = ObsidianBg,
    primaryContainer = DeepCobaltContainer,
    onPrimaryContainer = SoftCobaltContainer,
    secondary = CoralAccentDark,
    onSecondary = ObsidianBg,
    secondaryContainer = CoralContainerDark,
    onSecondaryContainer = CoralContainerLight,
    tertiary = TealTertiaryDark,
    onTertiary = ObsidianBg,
    background = ObsidianBg,
    onBackground = MoonWhite,
    surface = DarkroomSurface,
    onSurface = MoonWhite,
    surfaceVariant = DarkroomElevated,
    onSurfaceVariant = SilverMuted,
    outline = DarkOutline,
    error = ErrorCrimsonDark,
    onError = ObsidianBg
)

private val LightColorScheme = lightColorScheme(
    primary = CobaltPrimary,
    onPrimary = Color.White,
    primaryContainer = SoftCobaltContainer,
    onPrimaryContainer = DeepCobaltContainer,
    secondary = CoralAccent,
    onSecondary = Color.White,
    secondaryContainer = CoralContainerLight,
    onSecondaryContainer = CoralContainerDark,
    tertiary = TealTertiary,
    onTertiary = Color.White,
    background = AlabasterBg,
    onBackground = SlateInk,
    surface = CrispWhiteSurface,
    onSurface = SlateInk,
    surfaceVariant = MistSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = SlateOutline,
    error = ErrorCrimson,
    onError = Color.White
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

@Composable
fun PhotoSearchTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
