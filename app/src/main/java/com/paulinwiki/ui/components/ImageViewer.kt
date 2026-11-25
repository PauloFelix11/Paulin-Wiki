package com.paulinwiki.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Fotos em tela cheia, deslizando entre elas. */
@Composable
fun ImageViewer(paths: List<String>, start: Int, onDismiss: () -> Unit, captions: List<String> = emptyList()) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val pager = rememberPagerState(initialPage = start.coerceIn(0, (paths.size - 1).coerceAtLeast(0))) { paths.size }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
                WikiImage(
                    path = paths[page],
                    placeholderIcon = Icons.Filled.Face,
                    contentScale = ContentScale.Fit,
                    contentDescription = "Foto ${page + 1}",
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(Icons.Filled.Close, contentDescription = "Fechar", tint = Color.White)
                }
                Column(
                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color.Black.copy(alpha = 0.6f)).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val caption = captions.getOrNull(pager.currentPage).orEmpty()
                    if (caption.isNotBlank()) {
                        Text(mentionAnnotated(caption), color = Color.White, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                    }
                    Text("${pager.currentPage + 1} / ${paths.size}", color = Color.White, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
