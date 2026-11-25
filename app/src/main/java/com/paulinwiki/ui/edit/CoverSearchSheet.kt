package com.paulinwiki.ui.edit

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import com.paulinwiki.ui.theme.ArcadeButton
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.widget.Toast
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.SubcomposeAsyncImage
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.covers.RawgSource
import com.paulinwiki.covers.failureSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.InfoLinks
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.components.icon
import com.paulinwiki.ui.openExternal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Janela de busca de capa pelo nome, aberta a partir da edição de uma mídia. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoverSearchSheet(editVm: EditArticleViewModel, onDismiss: () -> Unit) {
    val container = appContainer()
    val vm = viewModel {
        CoverSearchViewModel(
            container.coverSearch, container.http::getBytes, container.images,
            hasTmdbKey = { container.settings.tmdbKey.first() != null },
            isOnline = container::isOnline,
            details = container.details::details,
            aiCovers = container.claude,
        )
    }
    val anthropicKey by container.settings.anthropicKey.collectAsStateWithLifecycle(initialValue = null)
    val rawgKey by container.settings.rawgKey.collectAsStateWithLifecycle(initialValue = "?")
    val state by vm.state.collectAsStateWithLifecycle()
    val tmdbHint by vm.tmdbHint.collectAsStateWithLifecycle()
    val edit = editVm.ui
    val sub = edit.draft.subcategories.firstOrNull()
    var query by remember { mutableStateOf(edit.draft.article.title) }
    var downloading by remember { mutableStateOf(false) }
    var useCover by remember { mutableStateOf(edit.draft.article.imagePath == null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { editVm.setProfileImage(uri); onDismiss() }
    }

    LaunchedEffect(Unit) { if (sub != null) vm.query(sub, query) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Box {
            CoverSearchContent(
                query = query,
                onQueryChange = { query = it },
                onSearch = { if (sub != null) vm.query(sub, query) },
                state = if (sub == null) CoverUiState.Error("Escolha o tipo de mídia primeiro") else state,
                onPick = { result ->
                    downloading = true
                    scope.launch {
                        val chosen = vm.choose(result, useCover)
                        downloading = false
                        if (chosen != null) {
                            editVm.applyChoice(result, chosen.imagePath, chosen.details)
                            if (chosen.detailsFailed) {
                                Toast.makeText(context, "Não foi possível buscar os detalhes", Toast.LENGTH_SHORT).show()
                            }
                            onDismiss()
                        }
                    }
                },
                onImageSearch = { if (sub != null) openExternal(context, InfoLinks.imageSearch(sub, query)) },
                onGallery = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                tmdbHint = tmdbHint,
                useCover = useCover,
                onUseCover = { useCover = it },
                onAiSearch = if (anthropicKey != null && sub != null) ({ vm.queryWithAi(sub, query) }) else null,
                onCancelAi = vm::cancelAi,
                rawgHint = sub == Subcategory.JOGO && rawgKey == null,
                onOpenUrl = { openExternal(context, it) },
            )
            if (downloading) CircularProgressIndicator(Modifier.align(Alignment.Center))
        }
    }
}

@Composable
fun CoverSearchContent(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    state: CoverUiState,
    onPick: (CoverResult) -> Unit,
    onImageSearch: () -> Unit,
    onGallery: () -> Unit,
    tmdbHint: Boolean = false,
    useCover: Boolean = true,
    onUseCover: (Boolean) -> Unit = {},
    onAiSearch: (() -> Unit)? = null,
    onCancelAi: () -> Unit = {},
    rawgHint: Boolean = false,
    onOpenUrl: (String) -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Buscar capa e dados", style = MaterialTheme.typography.titleLarge)
        Text(
            "Escolha o item certo: os campos públicos vazios (sinopse, ano, gênero…) são preenchidos.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onUseCover(!useCover) }) {
            Checkbox(checked = useCover, onCheckedChange = onUseCover)
            Text("Usar esta capa")
        }
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Nome em português ou inglês (livros: também ISBN)") },
            singleLine = true,
            trailingIcon = { IconButton(onClick = onSearch) { Icon(Icons.Filled.Search, contentDescription = "Buscar") } },
            modifier = Modifier.fillMaxWidth(),
        )
        when (state) {
            CoverUiState.Idle -> Text("Digite o nome e toque na lupa.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            CoverUiState.AiLoading -> AiWorking("A IA está procurando capas na web…", onCancelAi)
            CoverUiState.Loading -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            is CoverUiState.Error -> Text(state.message, color = MaterialTheme.colorScheme.error)
            is CoverUiState.Results -> {
                if (state.failures.isNotEmpty()) {
                    Text(
                        "Algumas fontes não responderam: ${failureSummary(state.failures)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (state.items.isEmpty()) {
                    Text("Nada encontrado. Tente o nome original ou em inglês.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().height(420.dp),
                    ) {
                        items(state.items, key = { it.imageUrl }) { r ->
                            Column(Modifier.clickable { onPick(r) }) {
                                SubcomposeAsyncImage(
                                    model = r.imageUrl,
                                    contentDescription = r.title,
                                    contentScale = ContentScale.Crop,
                                    loading = { Box(Modifier.aspectRatio(2f / 3f), contentAlignment = Alignment.Center) { CircularProgressIndicator() } },
                                    error = { Box(Modifier.aspectRatio(2f / 3f), contentAlignment = Alignment.Center) { Icon(Category.MIDIA.icon(), null) } },
                                    modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(CutCornerShape(6.dp)),
                                )
                                Text(r.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOfNotNull(r.year, r.source).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
        if (onAiSearch != null && state != CoverUiState.AiLoading) {
            if (state is CoverUiState.Error) {
                ArcadeButton(onClick = onAiSearch, modifier = Modifier.fillMaxWidth()) { Text("✨ Buscar com IA") }
            } else {
                ArcadeOutlinedButton(onClick = onAiSearch, modifier = Modifier.fillMaxWidth()) { Text("✨ Buscar com IA") }
            }
        }
        if (state is CoverUiState.Results && state.items.any { it.source == RawgSource.NAME }) {
            // Pedido dos termos da RAWG: citar a fonte com link.
            Text(
                "Dados e imagens de jogos: RAWG (rawg.io)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.clickable { onOpenUrl(RawgSource.SITE) },
            )
        }
        if (rawgHint) {
            Text(RAWG_HINT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        if (tmdbHint) {
            Text(CoverSearchViewModel.TMDB_HINT, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        ArcadeOutlinedButton(onClick = onImageSearch, modifier = Modifier.fillMaxWidth()) { Text("Buscar no Google Imagens") }
        ArcadeOutlinedButton(onClick = onGallery, modifier = Modifier.fillMaxWidth()) { Text("Escolher da galeria") }
    }
}

const val RAWG_HINT = "Dica: com a chave grátis da RAWG (Configurações), a busca de jogos fica mais rápida e completa."
