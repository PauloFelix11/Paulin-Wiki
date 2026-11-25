package com.paulinwiki.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextOverflow
import com.paulinwiki.domain.Mentions
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/** Grade de 3 colunas (não preguiçosa: vive dentro da lista do artigo). */
@Composable
fun PhotoGrid(paths: List<String>, onClick: (Int) -> Unit, modifier: Modifier = Modifier, captions: List<String> = emptyList()) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        paths.chunked(3).forEachIndexed { row, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                chunk.forEachIndexed { col, path ->
                    val index = row * 3 + col
                    val caption = captions.getOrNull(index).orEmpty()
                    Column(Modifier.weight(1f).clickable { onClick(index) }) {
                        WikiImage(
                            path = path,
                            placeholderIcon = Icons.Filled.Face,
                            contentDescription = Mentions.plain(caption).ifBlank { "Foto ${index + 1}" },
                            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(CutCornerShape(4.dp)),
                        )
                        if (caption.isNotBlank()) {
                            Text(
                                mentionAnnotated(caption),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                }
                repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

