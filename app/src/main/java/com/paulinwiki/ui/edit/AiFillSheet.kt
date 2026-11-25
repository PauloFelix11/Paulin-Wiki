package com.paulinwiki.ui.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.paulinwiki.ui.theme.ArcadeButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paulinwiki.ai.formatUsd
import com.paulinwiki.domain.Category
import com.paulinwiki.ui.appContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiFillSheet(editVm: EditArticleViewModel, onDismiss: () -> Unit) {
    val container = appContainer()
    val vm = viewModel(key = "ai-fill") { AiFillViewModel(container.claude) }
    val state by vm.state.collectAsStateWithLifecycle()
    val draft = editVm.ui.draft
    ModalBottomSheet(onDismissRequest = { vm.backToNotes(); onDismiss() }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        AiFillContent(
            state = state,
            category = draft.article.category,
            onNotes = vm::setNotes,
            onRun = {
                val d = editVm.ui.draft
                val titles = editVm.allArticles.value.filter { it.id != d.article.id }.map { it.title }.filter { it.isNotBlank() }.sorted()
                vm.run(d.article, d.subcategories.firstOrNull(), titles)
            },
            onToggle = vm::toggle,
            onReplaceFilled = vm::setReplaceFilled,
            onApply = { editVm.update { vm.applyTo(it) }; onDismiss() },
            onBack = vm::backToNotes,
            onCancel = vm::cancel,
        )
    }
}

@Composable
fun AiFillContent(
    state: AiFillState,
    category: Category,
    onNotes: (String) -> Unit,
    onRun: () -> Unit,
    onToggle: (String) -> Unit,
    onReplaceFilled: (Boolean) -> Unit,
    onApply: () -> Unit,
    onBack: () -> Unit,
    onCancel: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("✨ Preencher com IA", style = MaterialTheme.typography.titleLarge)
        when (state) {
            is AiFillState.Input -> {
                Text(
                    if (category == Category.PESSOA) {
                        "Escreva o que você lembra sobre a pessoa. A IA organiza nos campos e não inventa nada."
                    } else if (category == Category.PET) {
                        "Escreva o que você sabe do bichinho. A IA organiza nos campos e não inventa nada."
                    } else {
                        "A IA completa os dados públicos (com busca na web). Os campos pessoais saem só das suas anotações."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = state.notes,
                    onValueChange = onNotes,
                    label = { Text(if (category.aiNotesOnly) "Suas anotações" else "Suas anotações (opcional)") },
                    placeholder = { Text("Escreva ou dite (microfone do teclado) o que você lembra…") },
                    minLines = 5,
                    isError = state.error != null,
                    supportingText = state.error?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )
                ArcadeButton(onClick = onRun, modifier = Modifier.fillMaxWidth()) { Text("Preencher") }
            }
            AiFillState.Loading -> AiWorking("A IA está trabalhando… pode levar alguns segundos.", onCancel)
            is AiFillState.Preview -> {
                if (state.items.isEmpty()) {
                    Text("A IA não encontrou nada novo para preencher.", style = MaterialTheme.typography.bodyLarge)
                } else {
                    Text("Marque o que deve entrar no formulário:", style = MaterialTheme.typography.bodyMedium)
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 420.dp)) {
                        items(state.items, key = { it.field.key }) { item ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                modifier = Modifier.fillMaxWidth().clickable { onToggle(item.field.key) }.padding(vertical = 6.dp),
                            ) {
                                Checkbox(checked = item.selected, onCheckedChange = { onToggle(item.field.key) })
                                Column(Modifier.padding(top = 12.dp)) {
                                    Text(item.field.label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                    if (item.current.isNotBlank()) {
                                        Text(
                                            item.current,
                                            textDecoration = TextDecoration.LineThrough,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            style = MaterialTheme.typography.bodySmall,
                                        )
                                    }
                                    Text(item.proposed, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Também substituir campos já preenchidos", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = state.replaceFilled, onCheckedChange = onReplaceFilled)
                    }
                }
                Text(
                    "Custo desta chamada: ${formatUsd(state.costUsd)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ArcadeOutlinedButton(onClick = onBack) { Text("Voltar") }
                    Box(Modifier.weight(1f))
                    ArcadeButton(onClick = onApply, enabled = state.items.any { it.selected }) { Text("Aplicar") }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

const val AI_CANCEL_COST_NOTE = "Se a IA já começou, a Anthropic pode cobrar esta chamada mesmo cancelada."

/** Progresso de uma chamada da IA, com o botão Cancelar. */
@Composable
fun AiWorking(message: String, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator()
        Text(message, style = MaterialTheme.typography.bodyMedium)
        ArcadeOutlinedButton(onClick = onCancel) { Text("Cancelar") }
        Text(
            AI_CANCEL_COST_NOTE,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
