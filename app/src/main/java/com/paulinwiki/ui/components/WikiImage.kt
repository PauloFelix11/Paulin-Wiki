package com.paulinwiki.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil3.compose.SubcomposeAsyncImage
import com.paulinwiki.domain.Category
import java.io.File

fun Category.icon(): ImageVector = when (this) {
    Category.PESSOA -> Icons.Filled.Person
    Category.LUGAR -> Icons.Filled.Place
    Category.MIDIA -> Icons.Filled.PlayArrow
    Category.PET -> PawIcon
    Category.STORY -> BookIcon
}

val HomeIcon: ImageVector get() = Icons.Filled.Home

/** Imagem guardada no app (caminho relativo a filesDir) ou um ícone no lugar. */
@Composable
fun WikiImage(
    path: String?,
    placeholderIcon: ImageVector,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    contentDescription: String? = null,
) {
    val context = LocalContext.current
    if (path == null) {
        Placeholder(placeholderIcon, modifier)
        return
    }
    SubcomposeAsyncImage(
        model = File(context.filesDir, path),
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        loading = { Placeholder(placeholderIcon, Modifier.fillMaxSize()) },
        error = { Placeholder(placeholderIcon, Modifier.fillMaxSize()) },
    )
}

@Composable
private fun Placeholder(icon: ImageVector, modifier: Modifier) {
    Box(modifier.background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
        Icon(
            icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxSize(0.4f),
        )
    }
}
