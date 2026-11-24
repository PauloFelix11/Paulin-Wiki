package com.paulinwiki.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColors = lightColorScheme(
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
)

private val DarkColors = darkColorScheme(
    primary = WikiColors.green,
    onPrimary = WikiColors.white,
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
)

@Composable
fun PaulinWikiTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = WikiTypography,
        content = content,
    )
}
