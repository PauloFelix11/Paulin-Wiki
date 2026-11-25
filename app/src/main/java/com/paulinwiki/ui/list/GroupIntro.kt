package com.paulinwiki.ui.list

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.paulinwiki.ai.formatUsd
import com.paulinwiki.data.db.GroupIntro
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.InfoLinks
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.components.mentionAnnotated
import com.paulinwiki.ui.edit.AiWorking
import com.paulinwiki.ui.edit.MentionField
import com.paulinwiki.ui.openExternal
import com.paulinwiki.ui.theme.ArcadeButton
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import kotlinx.coroutines.launch

/** Cartão no topo da lista de um grupo: foto larga do lugar e descrição breve. */
@Composable
fun GroupIntroCard(sub: Subcategory, intro: GroupIntro?, onEdit: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column {
            WikiImage(
                intro?.imagePath, Icons.Filled.LocationOn,
                Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                contentDescription = "Foto do ${sub.label}",
            )
            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(sub.label, style = MaterialTheme.typography.headlineSmall)
                val text = intro?.description.orEmpty()
                if (text.isNotBlank()) {
                    Text(mentionAnnotated(text), style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text(
                        "Adicione uma foto do lugar e uma descrição breve do ${sub.label}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(onClick = onEdit, modifier = Modifier.align(Alignment.End)) {
                    Text(if (intro == null) "Criar apresentação" else "Editar apresentação")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupIntroSheet(sub: Subcategory, onDismiss: () -> Unit) {
    val container = appContainer()
    val anthropicKey by container.settings.anthropicKey.collectAsStateWithLifecycle(initialValue = null)
    val vm = viewModel(key = "intro-${sub.name}") {
        GroupIntroViewModel(
            container.repository, sub, container.claude,
            download = container.http::getBytes,
            importBytes = container.images::importBytes,
            importUri = container.images::importUri,
            deleteImage = container.images::delete,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val articles by remember(container) { container.repository.observeAll() }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.setImageFromUri(uri) }
    }
    ModalBottomSheet(
        onDismissRequest = { vm.discard(); onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        GroupIntroContent(
            state = state.copy(aiAvailable = state.aiAvailable && anthropicKey != null),
            sub = sub,
            articles = articles,
            onInstruction = vm::setInstruction,
            onDescription = vm::setDescription,
            onGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
            onGoogle = { openExternal(context, InfoLinks.groupImageSearch(sub.label, state.instruction)) },
            onAiPhotos = vm::findPhotos,
            onChoosePhoto = { r -> scope.launch { vm.choosePhoto(r) } },
            onRemovePhoto = vm::removeImage,
            onDescribe = { vm.describe(articles.map { it.title }.filter { it.isNotBlank() }.sorted()) },
            onCancelAi = vm::cancelAi,
            onSave = { scope.launch { if (vm.save()) onDismiss() } },
        )
    }
}

@Composable
fun GroupIntroContent(
    state: GroupIntroUi,
    sub: Subcategory,
    articles: List<ArticleSummary>,
    onInstruction: (String) -> Unit,
    onDescription: (String) -> Unit,
    onGallery: () -> Unit,
    onGoogle: () -> Unit,
    onAiPhotos: () -> Unit,
    onChoosePhoto: (com.paulinwiki.covers.CoverResult) -> Unit,
    onRemovePhoto: () -> Unit,
    onDescribe: () -> Unit,
    onCancelAi: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Apresentação: ${sub.label}", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(
            value = state.instruction,
            onValueChange = onInstruction,
            label = { Text("O que é o ${sub.label}? (para a busca e a IA)") },
            placeholder = { Text("ex.: campus de Uberaba, loja de Uberlândia, minha banda de rock") },
            modifier = Modifier.fillMaxWidth(),
        )

        Text("Foto do lugar", style = MaterialTheme.typography.titleMedium)
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(CutCornerShape(8.dp))) {
            WikiImage(state.imagePath, Icons.Filled.LocationOn, Modifier.fillMaxWidth().aspectRatio(16f / 9f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ArcadeOutlinedButton(onClick = onGallery) { Text("Galeria") }
            ArcadeOutlinedButton(onClick = onGoogle) { Text("Google Imagens") }
        }
        if (state.aiAvailable) {
            ArcadeOutlinedButton(onClick = onAiPhotos, enabled = !state.aiBusy, modifier = Modifier.fillMaxWidth()) { Text("✨ Buscar foto com IA") }
        }
        if (state.imagePath != null) TextButton(onClick = onRemovePhoto) { Text("Remover foto") }
        when (val p = state.photos) {
            PhotoSearch.Loading -> AiWorking("A IA está procurando fotos na web…", onCancelAi)
            is PhotoSearch.Results -> if (p.items.isNotEmpty()) {
                Text("Toque numa foto para usar:", style = MaterialTheme.typography.bodyMedium)
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth().height(300.dp),
                ) {
                    items(p.items, key = { it.imageUrl }) { r ->
                        AsyncImage(
                            model = r.imageUrl,
                            contentDescription = r.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(CutCornerShape(6.dp)).clickable { onChoosePhoto(r) },
                        )
                    }
                }
            }
            PhotoSearch.Idle -> Unit
        }

        Text("Descrição breve", style = MaterialTheme.typography.titleMedium)
        MentionField("Descrição do ${sub.label}", state.description, onDescription, articles, excludeId = 0, minLines = 3)
        if (state.aiAvailable) {
            if (state.describing) {
                AiWorking("A IA está escrevendo a descrição…", onCancelAi)
            } else {
                ArcadeOutlinedButton(onClick = onDescribe, enabled = !state.aiBusy, modifier = Modifier.fillMaxWidth()) { Text("✨ Gerar descrição com IA") }
            }
        }
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        state.costUsd?.let {
            Text("Custo da última chamada: ${formatUsd(it)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ArcadeButton(onClick = onSave, enabled = state.loaded && !state.saving && !state.aiBusy, modifier = Modifier.fillMaxWidth()) { Text("Salvar apresentação") }
        if (state.saving) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(8.dp))
    }
}
