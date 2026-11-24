package com.paulinwiki.ui.edit

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.paulinwiki.domain.Rating
import kotlin.math.roundToInt

/** Nota de 0,0 a 10,0: número grande, botões −/+ de 0,1 e slider. `null` = sem nota. */
@Composable
fun RatingInput(tenths: Int?, onChange: (Int?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (tenths == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Sem nota", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                ArcadeOutlinedButton(onClick = { onChange(50) }) { Text("Dar nota") }
            }
            return@Column
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            FilledTonalIconButton(
                onClick = { onChange(Rating.clamp(tenths - 1)) },
                modifier = Modifier.semantics { contentDescription = "Diminuir nota" },
            ) {
                Text("−", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(
                Rating.format(tenths),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            FilledTonalIconButton(onClick = { onChange(Rating.clamp(tenths + 1)) }) {
                Icon(Icons.Filled.Add, contentDescription = "Aumentar nota")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onChange(null) }) { Text("Remover nota") }
        }
        Slider(
            value = tenths.toFloat(),
            onValueChange = { onChange(Rating.clamp(it.roundToInt())) },
            valueRange = 0f..Rating.MAX_TENTHS.toFloat(),
            steps = Rating.MAX_TENTHS - 1,
            colors = SliderDefaults.colors(activeTickColor = MaterialTheme.colorScheme.primary, inactiveTickColor = MaterialTheme.colorScheme.primaryContainer),
        )
    }
}
