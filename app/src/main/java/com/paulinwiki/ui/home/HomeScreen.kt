package com.paulinwiki.ui.home

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Star
import com.paulinwiki.ui.theme.ArcadeButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.breadcrumb
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.components.icon

@Composable
fun HomeRouteScreen(
    onOpenArticle: (Long) -> Unit,
    onOpenCategory: (Category, Subcategory?) -> Unit,
    onCreate: () -> Unit,
) {
    val container = appContainer()
    val vm = viewModel { HomeViewModel(container.repository, container.settings) }
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    HomeTabs(state, tab, { tab = it }, onOpenArticle, onOpenCategory, onCreate)
}

/** Início com duas abas: a página inicial e a contagem para os aniversários. */
@Composable
fun HomeTabs(
    state: HomeState,
    tab: Int,
    onTab: (Int) -> Unit,
    onOpenArticle: (Long) -> Unit,
    onOpenCategory: (Category, Subcategory?) -> Unit,
    onCreate: () -> Unit,
    notificationsGranted: Boolean? = null,
) {
    Column(Modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
            Tab(selected = tab == 0, onClick = { onTab(0) }, text = { Text("Visão geral") })
            Tab(
                selected = tab == 1,
                onClick = { onTab(1) },
                text = {
                    val today = state.birthdays.count { it.upcoming.daysUntil == 0 }
                    Text(if (today > 0) "🎂 Aniversários ($today hoje)" else "🎂 Aniversários")
                },
            )
        }
        if (tab == 0) {
            HomeScreen(state, onOpenArticle, onOpenCategory, onCreate)
        } else {
            BirthdaysTab(state.birthdays, onOpenArticle, notificationsGranted)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    state: HomeState,
    onOpenArticle: (Long) -> Unit,
    onOpenCategory: (Category, Subcategory?) -> Unit,
    onCreate: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("home_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        state.ownerBirthdayToday?.let { e ->
            item { OwnerBirthdayBanner(e) { onOpenArticle(e.person.id) } }
        }
        item {
            Column {
                Text("Bem-vindo à PaulinWiki", style = MaterialTheme.typography.headlineMedium)
                val artigos = if (state.total == 1) "1 artigo" else "${state.total} artigos"
                Text(
                    "a enciclopédia da vida de Paulin · $artigos",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            val aotd = state.articleOfTheDay
            OutlinedCard(
                border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Star, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        SectionLabel("ARTIGO DO DIA")
                    }
                    if (aotd == null) {
                        Text("A wiki ainda está vazia.", style = MaterialTheme.typography.bodyLarge)
                        ArcadeButton(onClick = onCreate) {
                            Icon(Icons.Filled.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Crie sua primeira página")
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.clickable { onOpenArticle(aotd.id) },
                        ) {
                            WikiImage(
                                aotd.imagePath,
                                aotd.category.icon(),
                                Modifier.width(96.dp).height(if (aotd.category == Category.MIDIA) 144.dp else 96.dp)
                                    .clip(CutCornerShape(6.dp)),
                            )
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(aotd.title, style = MaterialTheme.typography.headlineSmall)
                                Text(
                                    aotd.breadcrumb(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                if (aotd.excerpt.isNotBlank()) {
                                    Text(
                                        "“${aotd.excerpt}”",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontStyle = FontStyle.Italic,
                                        maxLines = 4,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        TextButton(onClick = { onOpenArticle(aotd.id) }, modifier = Modifier.align(Alignment.End)) {
                            Text("Ler artigo →", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        item { SectionLabel("NAVEGAR") }
        items(Category.entries) { category ->
            Card(
                onClick = { onOpenCategory(category, null) },
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(category.icon(), null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(category.label, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                        val n = state.counts[category] ?: 0
                        Text(
                            if (n == 1) "1 artigo" else "$n artigos",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Subcategory.of(category).forEach { sub ->
                            SuggestionChip(
                                onClick = { onOpenCategory(category, sub) },
                                label = { Text(sub.label, color = MaterialTheme.colorScheme.primary) },
                            )
                        }
                    }
                }
            }
        }

        if (state.recent.isNotEmpty()) {
            item { SectionLabel("EDITADOS RECENTEMENTE") }
            item {
                Column {
                    state.recent.forEachIndexed { i, a ->
                        if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().clickable { onOpenArticle(a.id) }.padding(vertical = 10.dp),
                        ) {
                            Icon(a.category.icon(), null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(a.title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                relativeTime(a.updatedAt, state.now),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}
