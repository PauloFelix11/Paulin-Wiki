package com.paulinwiki.ui.theme

import androidx.compose.ui.graphics.Color

/** Paleta arcade da PaulinWiki: verde neon, branco e preto (o app é sempre escuro). */
object WikiColors {
    /** Fundo, topo e barra inferior: preto de tela de fliperama desligada. */
    val black = Color(0xFF07090A)
    val surface = Color(0xFF101412)
    val surfaceHigh = Color(0xFF161B18)
    val surfaceHighest = Color(0xFF1D2420)

    /** Verde neon: links, destaques, botão principal, placar. */
    val neon = Color(0xFF39FF7A)

    /** Verde médio: bordas e trilhas (não é cor de texto pequeno). */
    val greenMid = Color(0xFF1E9E4A)

    /** Verde bem escuro: fundos de destaque e as linhas de varredura. */
    val greenDeep = Color(0xFF0B3D1E)
    val white = Color(0xFFF2F5F3)

    /** Texto secundário. */
    val textDim = Color(0xFFA9BDB0)
    val divider = Color(0xFF24332A)
    val error = Color(0xFFFF6B86)
}
