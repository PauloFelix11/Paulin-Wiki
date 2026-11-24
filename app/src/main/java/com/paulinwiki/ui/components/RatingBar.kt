package com.paulinwiki.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paulinwiki.domain.Rating
import com.paulinwiki.ui.theme.NeonGlow
import com.paulinwiki.ui.theme.Orbitron
import com.paulinwiki.ui.theme.WikiColors

/**
 * Placar da nota, como num fliperama: "SCORE", o número grande com brilho e uma barra de
 * energia de 10 blocos (o último bloco enche pela fração, ex.: 8,7 = 8 cheios e 70% do nono).
 * Para o leitor de tela (e os testes) o texto continua "8,7 / 10".
 */
@Composable
fun RatingBar(tenths: Int, modifier: Modifier = Modifier) {
    val label = "${Rating.format(tenths)} / 10"
    Column(
        modifier.clearAndSetSemantics { text = AnnotatedString(label) },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("SCORE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                Rating.format(tenths),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp, shadow = NeonGlow),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                " / 10",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 5.dp),
            )
        }
        EnergyBar(tenths / Rating.MAX_TENTHS.toFloat(), Modifier.fillMaxWidth().height(14.dp))
    }
}

/** Barra de energia em blocos. `fraction` vai de 0 a 1. */
@Composable
fun EnergyBar(fraction: Float, modifier: Modifier = Modifier, blocks: Int = 10) {
    val on = MaterialTheme.colorScheme.primary
    val off = WikiColors.greenDeep
    Canvas(modifier) {
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (blocks - 1)) / blocks
        val filled = fraction.coerceIn(0f, 1f) * blocks
        for (i in 0 until blocks) {
            val x = i * (w + gap)
            drawRect(off, Offset(x, 0f), Size(w, size.height))
            val part = (filled - i).coerceIn(0f, 1f)
            if (part > 0f) drawRect(on, Offset(x, 0f), Size(w * part, size.height))
        }
    }
}

/** Selo pequeno com a nota, para cards. */
@Composable
fun RatingBadge(tenths: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(MaterialTheme.colorScheme.primary, CutCornerShape(5.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    ) {
        Text(
            Rating.format(tenths),
            color = MaterialTheme.colorScheme.onPrimary,
            fontFamily = Orbitron,
            fontWeight = FontWeight.Black,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
