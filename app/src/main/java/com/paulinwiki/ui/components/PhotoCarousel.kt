package com.paulinwiki.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.paulinwiki.domain.Mentions

/**
 * Carrossel de fotos (pets): desliza para os lados, com pontinhos embaixo e a legenda da foto.
 * Tocar abre a foto em tela cheia.
 */
@Composable
fun PhotoCarousel(
    paths: List<String>,
    captions: List<String>,
    placeholder: ImageVector,
    onOpen: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (paths.isEmpty()) {
        WikiImage(null, placeholder, modifier.fillMaxWidth().aspectRatio(1f))
        return
    }
    val pager = rememberPagerState { paths.size }
    Column(modifier.fillMaxWidth()) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().aspectRatio(1f).testTag("photo_carousel")) { page ->
            WikiImage(
                paths[page], placeholder,
                Modifier.fillMaxWidth().aspectRatio(1f).clickable { onOpen(page) },
                contentDescription = Mentions.plain(captions.getOrNull(page).orEmpty()).ifBlank { "Foto ${page + 1} de ${paths.size}" },
            )
        }
        val caption = captions.getOrNull(pager.currentPage).orEmpty()
        if (caption.isNotBlank()) {
            Text(
                mentionAnnotated(caption),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        if (paths.size > 1) {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                paths.indices.forEach { i ->
                    val on = i == pager.currentPage
                    Box(
                        Modifier.padding(horizontal = 3.dp).size(if (on) 10.dp else 7.dp)
                            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CutCornerShape(2.dp)),
                    )
                }
            }
        }
    }
}
