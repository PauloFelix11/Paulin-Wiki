package com.paulinwiki.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Fundo com linhas de varredura (scanlines) de tela de tubo. As linhas ficam atrás do
 * conteúdo, para o texto continuar nítido.
 */
fun Modifier.scanlines(
    background: Color = WikiColors.black,
    line: Color = WikiColors.greenDeep.copy(alpha = 0.55f),
    spacing: Dp = 3.dp,
): Modifier = drawBehind {
    drawRect(background)
    val step = spacing.toPx()
    val stroke = 1.dp.toPx()
    var y = 0f
    while (y < size.height) {
        drawLine(line, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
        y += step
    }
}

/** Botão principal: verde neon, cantos chanfrados, texto em Orbitron. */
@Composable
fun ArcadeButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = Button(onClick = onClick, modifier = modifier, enabled = enabled, shape = ButtonShape, content = content)

/** Botão secundário: moldura verde, cantos chanfrados. */
@Composable
fun ArcadeOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) = OutlinedButton(
    onClick = onClick,
    modifier = modifier,
    enabled = enabled,
    shape = ButtonShape,
    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
    border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    content = content,
)
