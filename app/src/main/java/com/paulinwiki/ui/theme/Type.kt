package com.paulinwiki.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.paulinwiki.R

/** Fonte geométrica de ficção científica (títulos, rótulos, botões, placar). OFL. */
val Orbitron = FontFamily(
    Font(R.font.orbitron_500, FontWeight.Medium),
    Font(R.font.orbitron_700, FontWeight.Bold),
    Font(R.font.orbitron_900, FontWeight.Black),
)

/** Fonte de texto corrido, com cara de jogo e boa leitura. OFL. */
val Exo2 = FontFamily(
    Font(R.font.exo2_400, FontWeight.Normal),
    Font(R.font.exo2_400_italic, FontWeight.Normal, FontStyle.Italic),
    Font(R.font.exo2_500, FontWeight.Medium),
    Font(R.font.exo2_600, FontWeight.SemiBold),
    Font(R.font.exo2_700, FontWeight.Bold),
)

/** Brilho verde de tubo de imagem (CRT) em volta das letras. */
val NeonGlow = Shadow(color = WikiColors.neon.copy(alpha = 0.55f), offset = Offset.Zero, blurRadius = 18f)

private val base = Typography()

private fun TextStyle.orbitron(weight: FontWeight, spacing: Float = 0.5f) =
    copy(fontFamily = Orbitron, fontWeight = weight, letterSpacing = spacing.sp)

private fun TextStyle.exo(weight: FontWeight = FontWeight.Normal) = copy(fontFamily = Exo2, fontWeight = weight)

val WikiTypography = Typography(
    displayLarge = base.displayLarge.orbitron(FontWeight.Black).copy(shadow = NeonGlow),
    displayMedium = base.displayMedium.orbitron(FontWeight.Black).copy(shadow = NeonGlow),
    displaySmall = base.displaySmall.orbitron(FontWeight.Bold).copy(shadow = NeonGlow),
    headlineLarge = base.headlineLarge.orbitron(FontWeight.Bold).copy(fontSize = 28.sp, lineHeight = 36.sp, shadow = NeonGlow),
    headlineMedium = base.headlineMedium.orbitron(FontWeight.Bold).copy(fontSize = 24.sp, lineHeight = 32.sp, shadow = NeonGlow),
    headlineSmall = base.headlineSmall.orbitron(FontWeight.Bold).copy(fontSize = 19.sp, lineHeight = 26.sp),
    titleLarge = base.titleLarge.orbitron(FontWeight.Bold).copy(fontSize = 19.sp),
    titleMedium = base.titleMedium.orbitron(FontWeight.Bold).copy(fontSize = 15.sp),
    titleSmall = base.titleSmall.exo(FontWeight.Bold).copy(fontSize = 15.sp),
    bodyLarge = base.bodyLarge.exo().copy(fontSize = 17.sp, lineHeight = 25.sp),
    bodyMedium = base.bodyMedium.exo().copy(fontSize = 15.sp, lineHeight = 21.sp),
    bodySmall = base.bodySmall.exo().copy(fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = base.labelLarge.orbitron(FontWeight.Bold, spacing = 1f).copy(fontSize = 13.sp),
    labelMedium = base.labelMedium.orbitron(FontWeight.Medium, spacing = 0.8f).copy(fontSize = 11.sp),
    labelSmall = TextStyle(fontFamily = Orbitron, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp),
)
