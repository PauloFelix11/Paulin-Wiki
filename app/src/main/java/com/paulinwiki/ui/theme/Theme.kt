package com.paulinwiki.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val LightColors = lightColorScheme(
    primary = WikiColors.green,
    onPrimary = WikiColors.white,
    primaryContainer = WikiColors.greenLight,
    onPrimaryContainer = WikiColors.greenDark,
    secondary = WikiColors.black,
    onSecondary = WikiColors.white,
    background = WikiColors.white,
    onBackground = WikiColors.black,
    surface = WikiColors.white,
    onSurface = WikiColors.black,
    surfaceVariant = WikiColors.greenLight,
    onSurfaceVariant = WikiColors.gray,
    outline = WikiColors.divider,
    outlineVariant = WikiColors.divider,
    surfaceContainerLowest = WikiColors.white,
    surfaceContainerLow = Color(0xFFF7F8F7),
    surfaceContainer = Color(0xFFF2F4F2),
    surfaceContainerHigh = Color(0xFFECEFEC),
    surfaceContainerHighest = Color(0xFFE6E9E6),
    secondaryContainer = WikiColors.greenLight,
    onSecondaryContainer = WikiColors.greenDark,
)

internal val DarkColors = darkColorScheme(
    primary = WikiColors.greenBright,
    onPrimary = WikiColors.black,
    primaryContainer = WikiColors.greenDark,
    onPrimaryContainer = WikiColors.greenLight,
    secondary = WikiColors.white,
    onSecondary = WikiColors.black,
    background = WikiColors.black,
    onBackground = WikiColors.white,
    surface = WikiColors.black,
    onSurface = WikiColors.white,
    surfaceVariant = WikiColors.surfaceDark,
    onSurfaceVariant = WikiColors.divider,
    outline = WikiColors.gray,
    outlineVariant = WikiColors.gray,
    surfaceContainerLowest = WikiColors.black,
    surfaceContainerLow = Color(0xFF161616),
    surfaceContainer = WikiColors.surfaceDark,
    surfaceContainerHigh = Color(0xFF222222),
    surfaceContainerHighest = Color(0xFF2A2A2A),
    secondaryContainer = WikiColors.greenDark,
    onSecondaryContainer = WikiColors.greenLight,
)

@Composable
fun PaulinWikiTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = WikiTypography,
        content = content,
    )
}
