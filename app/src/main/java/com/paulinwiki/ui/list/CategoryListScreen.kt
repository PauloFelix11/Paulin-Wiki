package com.paulinwiki.ui.list

import com.paulinwiki.ui.components.icon
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.components.MentionLinks
import com.paulinwiki.ui.components.LocalMentionLinks
import com.paulinwiki.domain.ArticleSummary
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Surface
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.domain.folded
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.components.ArticleCard

@Composable
fun CategoryListRouteScreen(
    category: Category,
    initialSub: Subcategory?,
    onOpen: (Long) -> Unit,
    onCreate: (Category, Subcategory?) -> Unit,
    initialGenre: String? = null,
    onCreateOwner: () -> Unit = {},
) {
    val container = appContainer()
    val vm = viewModel(key = "list-${category.name}-${initialSub?.name}-$initialGenre") {
        CategoryListViewModel(container.repository, category, initialSub, initialGenre)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val all by remember(container) { container.repository.observeAll() }.collectAsState(initial = emptyList())
    var editIntro by remember { mutableStateOf<Subcategory?>(null) }
    val links = remember(all, onOpen) { MentionLinks(all.associate { it.title.folded() to it.id }, onOpen) }
    CompositionLocalProvider(LocalMentionLinks provides links) {
        CategoryListScreen(
            state, vm::selectSub, vm::setSort, onOpen,
            onSelectGenre = vm::selectGenre,
            onFavoritesOnly = vm::setFavoritesOnly,
            onOpenOwner = { id -> if (id == null) onCreateOwner() else onOpen(id) },
            onEditIntro = { editIntro = it },
        ) { onCreate(category, state.sub) }
    }
    editIntro?.let { s -> GroupIntroSheet(s) { editIntro = null } }
}

@Composable
private fun WikiFilterChip(selected: Boolean, label: String, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
        ),
    )
}

@Composable
fun CategoryListScreen(
    state: ListState,
    onSelectSub: (Subcategory?) -> Unit,
    onSort: (SortOrder) -> Unit,
    onOpen: (Long) -> Unit,
    onSelectGenre: (String?) -> Unit = {},
    onFavoritesOnly: (Boolean) -> Unit = {},
    onOpenOwner: (Long?) -> Unit = {},
    onEditIntro: (Subcategory) -> Unit = {},
    onCreate: () -> Unit,
) {
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            Text(
                state.category.label,
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp),
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { WikiFilterChip(state.favoritesOnly, "★ Favoritos") { onFavoritesOnly(!state.favoritesOnly) } }
                item { WikiFilterChip(state.sub == null, "Todos") { onSelectSub(null) } }
                items(Subcategory.of(state.category)) { s ->
                    WikiFilterChip(state.sub == s, s.label) { onSelectSub(s) }
                }
            }
            if (state.genres.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item { Text("Gênero:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    item { WikiFilterChip(state.genre == null, "Todos") { onSelectGenre(null) } }
                    items(state.genres) { g ->
                        WikiFilterChip(state.genre?.folded() == g.folded(), g) { onSelectGenre(g) }
                    }
                }
            }
            if (state.sortOptions.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item { Text("Ordenar:", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    items(state.sortOptions) { o -> WikiFilterChip(state.sort == o, o.label) { onSort(o) } }
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (state.category == Category.PESSOA && state.sub == null && !state.favoritesOnly && state.loaded) {
                    item(key = "owner", span = { GridItemSpan(maxLineSpan) }) { OwnerCard(state.owner) { onOpenOwner(state.owner?.id) } }
                }
                if (state.introAvailable && state.sub != null) {
                    item(key = "intro", span = { GridItemSpan(maxLineSpan) }) { GroupIntroCard(state.sub, state.intro, onEdit = { onEditIntro(state.sub) }) }
                }
                if (state.loaded && state.items.isEmpty()) {
                    item(key = "empty", span = { GridItemSpan(maxLineSpan) }) {
                        Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                            Text(
                                if (state.favoritesOnly) "Nenhum favorito aqui ainda. Toque na ★ de uma página." else "Nenhuma página aqui ainda",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                items(state.items, key = { it.id }) { a -> ArticleCard(a, onClick = { onOpen(a.id) }) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = onCreate,
            icon = { Icon(Icons.Filled.Add, null) },
            text = { Text("Nova página") },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
                .semantics { contentDescription = "Nova página" },
        )
    }
}

/** "★ Sua página": a página especial de Paulo no topo de Pessoas (ou o convite para criá-la). */
@Composable
private fun OwnerCard(owner: ArticleSummary?, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            WikiImage(owner?.imagePath, Category.PESSOA.icon(), Modifier.size(64.dp).clip(CutCornerShape(8.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("★ SUA PÁGINA", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(owner?.title ?: "Criar sua página", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Autoavaliação, pessoas e mídias favoritas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
