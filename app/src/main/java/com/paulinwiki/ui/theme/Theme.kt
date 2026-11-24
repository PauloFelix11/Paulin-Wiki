package com.paulinwiki.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val ArcadeColors = darkColorScheme(
    primary = WikiColors.neon,
    onPrimary = WikiColors.black,
    primaryContainer = WikiColors.greenDeep,
    onPrimaryContainer = WikiColors.neon,
    inversePrimary = WikiColors.greenMid,
    secondary = WikiColors.white,
    onSecondary = WikiColors.black,
    secondaryContainer = WikiColors.greenDeep,
    onSecondaryContainer = WikiColors.white,
    tertiary = WikiColors.neon,
    onTertiary = WikiColors.black,
    background = WikiColors.black,
    onBackground = WikiColors.white,
    surface = WikiColors.black,
    onSurface = WikiColors.white,
    surfaceVariant = WikiColors.surfaceHigh,
    onSurfaceVariant = WikiColors.textDim,
    surfaceTint = Color.Transparent,
    inverseSurface = WikiColors.white,
    inverseOnSurface = WikiColors.black,
    error = WikiColors.error,
    onError = WikiColors.black,
    outline = WikiColors.greenMid,
    outlineVariant = WikiColors.divider,
    scrim = Color.Black,
    surfaceBright = WikiColors.surfaceHighest,
    surfaceDim = WikiColors.black,
    surfaceContainerLowest = WikiColors.black,
    surfaceContainerLow = Color(0xFF0C100E),
    surfaceContainer = WikiColors.surface,
    surfaceContainerHigh = WikiColors.surfaceHigh,
    surfaceContainerHighest = WikiColors.surfaceHighest,
)

/** Tema arcade: sempre escuro, independente do tema do sistema. */
@Composable
fun PaulinWikiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ArcadeColors,
        typography = WikiTypography,
        shapes = WikiShapes,
        content = content,
    )
}
