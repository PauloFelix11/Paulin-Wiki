package com.paulinwiki.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

/** Título de seção com "▸" neon e a linha verde embaixo, como nas wikis. */
@Composable
fun WikiSection(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Decorativo: o leitor de tela lê só o título.
            Text(
                "▸ ",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clearAndSetSemantics {},
            )
            Text(title, style = MaterialTheme.typography.headlineSmall)
        }
        Spacer(Modifier.height(2.dp))
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

/** Parágrafo comum de artigo. */
@Composable
fun BodyText(text: String, modifier: Modifier = Modifier) {
    Text(text.trim(), style = MaterialTheme.typography.bodyLarge, modifier = modifier)
}

/** Curiosidades: cada linha não vazia vira um item. */
@Composable
fun BulletList(text: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        text.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach {
            Text("▪  $it", style = MaterialTheme.typography.bodyLarge, modifier = Modifier)
            Spacer(Modifier.height(4.dp))
        }
    }
}
