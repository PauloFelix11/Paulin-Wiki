package com.paulinwiki.ui.article

import androidx.compose.material.icons.filled.Person
import com.paulinwiki.domain.StoryFields
import androidx.compose.material3.AssistChip
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import com.paulinwiki.domain.OwnerField
import com.paulinwiki.domain.OwnerFields
import com.paulinwiki.domain.PetFields
import com.paulinwiki.ui.components.PhotoCarousel
import com.paulinwiki.ui.components.StarBorderWiki
import androidx.compose.material.icons.filled.Star
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.InfoLinks
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.breadcrumb
import com.paulinwiki.ui.components.BodyText
import com.paulinwiki.ui.components.BulletList
import com.paulinwiki.ui.components.CategoryFooter
import com.paulinwiki.ui.components.ImageViewer
import com.paulinwiki.ui.components.Infobox
import com.paulinwiki.ui.components.LocalMentionLinks
import com.paulinwiki.ui.components.MentionLinks
import com.paulinwiki.domain.Genres
import com.paulinwiki.domain.folded
import androidx.compose.runtime.CompositionLocalProvider
import com.paulinwiki.ui.components.PhotoGrid
import com.paulinwiki.ui.components.RatingBar
import com.paulinwiki.ui.components.TableOfContents
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.components.WikiSection
import com.paulinwiki.ui.components.icon
import com.paulinwiki.ui.isHttpUrl
import com.paulinwiki.ui.openExternal
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun ArticleRouteScreen(
    id: Long,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onOpenArticle: (Long) -> Unit,
    onOpenCategory: (Category, Subcategory?) -> Unit,
    onOpenGenre: (Subcategory, String) -> Unit = { _, _ -> },
) {
    val container = appContainer()
    val vm = viewModel(key = "article-$id") { ArticleViewModel(container.repository, id) }
    val state by vm.state.collectAsStateWithLifecycle()
    val missing by vm.missing.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = state
    if (s == null && missing) {
        Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Página não encontrada", style = MaterialTheme.typography.titleLarge)
            Text("Ela pode ter sido apagada.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onBack) { Text("Voltar") }
        }
    } else if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else {
        ArticleScreen(
            state = s,
            today = vm.today(),
            onBack = onBack,
            onEdit = { onEdit(id) },
            onDelete = { scope.launch { vm.delete(); onBack() } },
            onOpenArticle = onOpenArticle,
            onOpenCategory = onOpenCategory,
            onOpenGenre = onOpenGenre,
            onOpenUrl = { openExternal(context, it) },
            onToggleFavorite = vm::setFavorite,
        )
    }
}

@Composable
fun ArticleScreen(
    state: ArticleState,
    today: LocalDate,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onOpenArticle: (Long) -> Unit,
    onOpenCategory: (Category, Subcategory?) -> Unit,
    onOpenUrl: (String) -> Unit,
    onOpenGenre: (Subcategory, String) -> Unit = { _, _ -> },
    onToggleFavorite: (Boolean) -> Unit = {},
) {
    val a = state.full.article
    val subs = state.full.subcategoryList
    val sub = subs.firstOrNull()
    val gallery = state.full.orderedGallery.map { it.path }
    val captions = state.full.orderedGallery.map { it.caption }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var viewerIndex by remember { mutableStateOf<Int?>(null) }
    var characterViewer by remember { mutableStateOf<Pair<List<String>, Int>?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val summary = ArticleSummary(a.id, a.category, a.title, a.imagePath, subs, a.ratingTenths, "", a.updatedAt)
    val firstSectionIndex = 3
    val mentionLinks = remember(state.mentionTargets, onOpenArticle) {
        MentionLinks(state.mentionTargets.associate { it.title.folded() to it.id }, onOpenArticle)
    }

    CompositionLocalProvider(LocalMentionLinks provides mentionLinks) { LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag("article_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar") }
                    Text(
                        summary.breadcrumb(),
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).clickable { onOpenCategory(a.category, null) },
                    )
                    IconButton(onClick = { onToggleFavorite(!a.favorite) }) {
                        Icon(
                            if (a.favorite) Icons.Filled.Star else Icons.Outlined.StarBorderWiki,
                            contentDescription = if (a.favorite) "Remover dos favoritos" else "Favoritar",
                            tint = if (a.favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onEdit) { Icon(Icons.Filled.Edit, contentDescription = "Editar") }
                    Box {
                        IconButton(onClick = { menuOpen = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Mais opções") }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("Apagar página") }, onClick = { menuOpen = false; confirmDelete = true })
                        }
                    }
                }
                Text(a.title, style = MaterialTheme.typography.headlineLarge)
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }

        item {
            Infobox(
                title = a.title,
                image = a.imagePath,
                placeholderIcon = a.category.icon(),
                rows = infoRowsFor(state, today, onOpenArticle),
                sectionTitle = if (a.category == Category.PESSOA) "Informações básicas" else "Informações",
                imageAspect = when {
                    a.category != Category.MIDIA -> 1f
                    sub == Subcategory.ALBUM -> 1f
                    else -> 2f / 3f
                },
                imageContent = if (a.category == Category.PET) {
                    { PhotoCarousel(gallery, captions, a.category.icon(), onOpen = { viewerIndex = it }) }
                } else {
                    null
                },
            ) {
                if (a.category == Category.MIDIA && a.ratingTenths != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Column(Modifier.padding(12.dp)) {
                        Text("Minha nota", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        RatingBar(a.ratingTenths)
                    }
                }
                if (a.category == Category.LUGAR && a.address.isNotBlank()) {
                    ArcadeOutlinedButton(
                        onClick = { onOpenUrl(InfoLinks.maps(a.address)) },
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                    ) {
                        Icon(Icons.Filled.LocationOn, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Abrir no Maps")
                    }
                }
            }
        }

        item {
            if (state.sections.isNotEmpty()) {
                TableOfContents(state.sections, onClick = { i -> scope.launch { listState.animateScrollToItem(firstSectionIndex + i) } })
            }
        }

        itemsIndexed(state.sections) { _, title ->
            WikiSection(title) {
                when (title) {
                    Sections.DESCRICAO, Sections.DESCRICAO_GERAL, Sections.SINOPSE -> BodyText(a.description)
                    Sections.SENTIMENTOS -> BodyText(a.feelings)
                    Sections.CURIOSIDADES -> BulletList(a.trivia)
                    Sections.GALERIA -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (gallery.isNotEmpty()) PhotoGrid(gallery, onClick = { viewerIndex = it }, captions = captions)
                        if (isHttpUrl(a.googlePhotosUrl)) {
                            ArcadeOutlinedButton(onClick = { onOpenUrl(a.googlePhotosUrl!!.trim()) }, modifier = Modifier.fillMaxWidth()) {
                                Text("Abrir álbum no Google Fotos")
                            }
                        }
                    }
                    Sections.APARICOES -> ArticleLinkList(state.appearances, onOpenArticle)
                    Sections.LUGARES_AQUI -> ArticleLinkList(state.childPlaces, onOpenArticle)
                    Sections.EXPERIENCIA -> MediaExperience(a, sub, state.linkedPeople, onOpenArticle)
                    Sections.SAIBA_MAIS -> MoreInfoLinks(a, sub, onOpenUrl)
                    Sections.MENCIONADO_EM -> ArticleLinkList(state.mentionedIn, onOpenArticle)
                    Sections.QUEM_EU_SOU -> BodyText(a.description)
                    Sections.AUTOAVALIACAO -> OwnerTexts(a, OwnerFields.selfAssessment)
                    Sections.PESSOAS_FAVORITAS -> BodyText(a.extras[OwnerFields.favoritePeople.key].orEmpty())
                    Sections.MIDIAS_FAVORITAS -> OwnerFavoriteMedia(a, state.favoriteMedia, onOpenArticle)
                    Sections.ANOTACOES -> BodyText(a.extras[OwnerFields.notes.key].orEmpty())
                    Sections.APRESENTACAO, Sections.RESUMO -> BodyText(a.description)
                    Sections.PERSONAGENS -> CharacterList(a.characters, onOpenPhoto = { paths, i -> characterViewer = paths to i })
                    else -> (PetFields.texts + StoryFields.texts).firstOrNull { it.label == title }?.let { f -> BodyText(a.extras[f.key].orEmpty()) }
                }
            }
        }

        item {
            val genreChips = if (Genres.appliesTo(sub)) Genres.split(a.genre).map { g -> g to { onOpenGenre(sub!!, g) } } else emptyList()
            CategoryFooter(
                listOf(a.category.label to { onOpenCategory(a.category, null) }) +
                    subs.map { s -> s.label to { onOpenCategory(a.category, s) } } +
                    genreChips,
            )
        }
    } }

    viewerIndex?.let { start -> ImageViewer(gallery, start, onDismiss = { viewerIndex = null }, captions = captions) }
    characterViewer?.let { (paths, start) ->
        val names = a.characters.filter { it.imagePath != null }.map { it.name }
        ImageViewer(paths, start, onDismiss = { characterViewer = null }, captions = names)
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Apagar página?") },
            text = { Text("“${a.title}” e as fotos dela serão apagadas. Isso não pode ser desfeito.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Apagar") } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") } },
        )
    }
}

/** Personagens: foto (tocar amplia), nome e descrição com @. */
@Composable
private fun CharacterList(characters: List<com.paulinwiki.data.db.StoryCharacter>, onOpenPhoto: (List<String>, Int) -> Unit) {
    val withPhoto = characters.mapNotNull { it.imagePath }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        characters.filter { it.name.isNotBlank() }.forEach { c ->
            Row(verticalAlignment = Alignment.Top) {
                WikiImage(
                    c.imagePath, Icons.Filled.Person,
                    Modifier.size(72.dp).clip(CutCornerShape(6.dp)).then(
                        if (c.imagePath != null) Modifier.clickable { onOpenPhoto(withPhoto, withPhoto.indexOf(c.imagePath)) } else Modifier,
                    ),
                    contentDescription = "Foto de ${c.name}",
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.name, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    if (c.description.isNotBlank()) BodyText(c.description)
                }
            }
        }
    }
}

@Composable
private fun OwnerTexts(a: com.paulinwiki.data.db.Article, fields: List<OwnerField>) {
    Column {
        fields.filter { !a.extras[it.key].isNullOrBlank() }.forEach { f ->
            SubHeading(f.label)
            BodyText(a.extras[f.key].orEmpty())
        }
    }
}

/** Para cada tipo: o texto de Paulo e os artigos daquele tipo marcados com ★. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OwnerFavoriteMedia(
    a: com.paulinwiki.data.db.Article,
    starred: Map<Subcategory, List<ArticleSummary>>,
    onOpenArticle: (Long) -> Unit,
) {
    Column {
        OwnerFields.favoriteMedia.forEach { f ->
            val text = a.extras[f.key].orEmpty()
            val marked = f.sub?.let { starred[it] }.orEmpty()
            if (text.isNotBlank() || marked.isNotEmpty()) {
                SubHeading(f.label)
                if (text.isNotBlank()) BodyText(text)
                if (marked.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        marked.forEach { m ->
                            AssistChip(
                                onClick = { onOpenArticle(m.id) },
                                label = { Text("★ ${m.title}") },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArticleLinkList(items: List<ArticleSummary>, onOpenArticle: (Long) -> Unit) {
    Column {
        items.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { onOpenArticle(item.id) }.padding(vertical = 8.dp),
            ) {
                WikiImage(item.imagePath, item.category.icon(), Modifier.size(48.dp).clip(CutCornerShape(4.dp)))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(item.breadcrumb(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
