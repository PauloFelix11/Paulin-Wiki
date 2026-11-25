package com.paulinwiki.ui.list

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
) {
    val container = appContainer()
    val vm = viewModel(key = "list-${category.name}-${initialSub?.name}-$initialGenre") {
        CategoryListViewModel(container.repository, category, initialSub, initialGenre)
    }
    val state by vm.state.collectAsStateWithLifecycle()
    CategoryListScreen(state, vm::selectSub, vm::setSort, onOpen, onSelectGenre = vm::selectGenre) { onCreate(category, state.sub) }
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
            if (state.loaded && state.items.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Nenhuma página aqui ainda",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(state.items, key = { it.id }) { a -> ArticleCard(a, onClick = { onOpen(a.id) }) }
                }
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

