package com.paulinwiki.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.paulinwiki.ui.theme.WikiColors

data class InfoRow(val label: String, val value: String, val onClick: (() -> Unit)? = null)

@Composable
internal fun wikiHeaderColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) WikiColors.surfaceDark else WikiColors.black

/** A "caixa de informações" das wikis Fandom: cabeçalho preto, imagem, faixa verde e linhas. */
@Composable
fun Infobox(
    title: String,
    image: String?,
    placeholderIcon: ImageVector,
    rows: List<InfoRow>,
    modifier: Modifier = Modifier,
    sectionTitle: String = "Informações básicas",
    imageAspect: Float = 1f,
    extra: @Composable ColumnScope.() -> Unit = {},
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column {
            Box(Modifier.fillMaxWidth().background(wikiHeaderColor()).padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    title,
                    color = Color.White,
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // Imagens verticais (pôsteres, capas de livro) ficam um pouco mais estreitas, centralizadas.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                WikiImage(
                    path = image,
                    placeholderIcon = placeholderIcon,
                    contentDescription = title,
                    modifier = Modifier.fillMaxWidth(if (imageAspect < 1f) 0.72f else 1f).aspectRatio(imageAspect),
                )
            }
            val visible = rows.filter { it.value.isNotBlank() }
            if (visible.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(
                        sectionTitle,
                        color = MaterialTheme.colorScheme.onPrimary,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                visible.forEachIndexed { i, row ->
                    if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            row.label,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(0.4f).padding(end = 8.dp),
                        )
                        val clickable = row.onClick
                        Text(
                            row.value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (clickable != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            textDecoration = if (clickable != null) TextDecoration.Underline else null,
                            modifier = Modifier.weight(0.6f).then(if (clickable != null) Modifier.clickable(onClick = clickable) else Modifier),
                        )
                    }
                }
            }
            Column(Modifier.fillMaxWidth(), content = extra)
        }
    }
}
