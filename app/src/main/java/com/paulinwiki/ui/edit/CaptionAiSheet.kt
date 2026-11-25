package com.paulinwiki.ui.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Face
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paulinwiki.ai.formatUsd
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.theme.ArcadeButton
import com.paulinwiki.ui.theme.ArcadeOutlinedButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptionAiSheet(editVm: EditArticleViewModel, path: String, index: Int, onDismiss: () -> Unit) {
    val container = appContainer()
    val vm = viewModel(key = "caption-ai") { CaptionAiViewModel(container.claude, container.images::jpegForAi) }
    val state by vm.state.collectAsStateWithLifecycle()
    val articles by editVm.allArticles.collectAsStateWithLifecycle()
    val draft = editVm.ui.draft
    ModalBottomSheet(
        onDismissRequest = { vm.back(); onDismiss() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        CaptionAiContent(
            state = state,
            path = path,
            index = index,
            articles = articles,
            excludeId = draft.article.id,
            onInstruction = vm::setInstruction,
            onUsePhoto = vm::setUsePhoto,
            onRun = {
                val d = editVm.ui.draft
                vm.run(
                    d.article, path,
                    titles = articles.filter { it.id != d.article.id }.map { it.title }.filter { it.isNotBlank() }.sorted(),
                    otherCaptions = d.gallery.filter { it != path }.mapNotNull { d.captions[it] },
                )
            },
            onCancel = vm::cancel,
            onEdit = vm::edit,
            onUse = { vm.take()?.let { editVm.setCaption(path, it) }; onDismiss() },
            onBack = vm::back,
        )
    }
}

@Composable
fun CaptionAiContent(
    state: CaptionAiState,
    path: String,
    index: Int,
    articles: List<ArticleSummary>,
    excludeId: Long,
    onInstruction: (String) -> Unit,
    onUsePhoto: (Boolean) -> Unit,
    onRun: () -> Unit,
    onCancel: () -> Unit,
    onEdit: (String) -> Unit,
    onUse: () -> Unit,
    onBack: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("✨ Legenda com IA", style = MaterialTheme.typography.titleLarge)
        Row(verticalAlignment = Alignment.CenterVertically) {
            WikiImage(path, Icons.Filled.Face, Modifier.size(72.dp).clip(CutCornerShape(6.dp)))
            Spacer(Modifier.size(12.dp))
            Text("Foto ${index + 1}", style = MaterialTheme.typography.titleMedium)
        }
        when (state) {
            is CaptionAiState.Input -> {
                OutlinedTextField(
                    value = state.instruction,
                    onValueChange = onInstruction,
                    label = { Text(if (state.usePhoto) "Instrução (opcional)" else "Instrução") },
                    placeholder = { Text("ex.: foi na formatura do IFTM, com a Ana") },
                    minLines = 2,
                    isError = state.error != null,
                    supportingText = state.error?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onUsePhoto(!state.usePhoto) }) {
                    Checkbox(checked = state.usePhoto, onCheckedChange = onUsePhoto)
                    Text("Deixar a IA ver a foto")
                }
                Text(
                    if (state.usePhoto) "A foto (reduzida) é enviada à Anthropic junto com o contexto da página."
                    else "Só a instrução e o contexto da página são enviados; a foto fica no celular.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ArcadeButton(onClick = onRun, modifier = Modifier.fillMaxWidth()) { Text("Gerar legenda") }
            }
            CaptionAiState.Loading -> AiWorking("A IA está escrevendo a legenda…", onCancel)
            is CaptionAiState.Result -> {
                MentionField("Legenda proposta", state.caption, onEdit, articles, excludeId, minLines = 2, showHint = false)
                Text(
                    "Custo desta chamada: ${formatUsd(state.costUsd)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArcadeOutlinedButton(onClick = onBack) { Text("Voltar") }
                    Box(Modifier.weight(1f))
                    ArcadeButton(onClick = onUse, enabled = state.caption.isNotBlank()) { Text("Usar legenda") }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
