package com.paulinwiki.ui.edit

import androidx.compose.foundation.clickable
import com.paulinwiki.domain.StoryFields
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.InputChip
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.OwnerFields
import com.paulinwiki.domain.PetFields
import androidx.compose.ui.platform.testTag
import com.paulinwiki.domain.Birthday
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Genres
import com.paulinwiki.domain.MediaLabels
import com.paulinwiki.domain.MediaStatus
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.components.icon
import com.paulinwiki.ui.components.imageAspectFor
import com.paulinwiki.ui.components.wikiHeaderColor
import kotlinx.coroutines.launch

@Composable
fun EditRouteScreen(
    id: Long,
    category: Category?,
    initialSub: Subcategory?,
    onCancel: () -> Unit,
    onSaved: (id: Long, isNew: Boolean) -> Unit,
    coverSheet: (@Composable (vm: EditArticleViewModel, onDismiss: () -> Unit) -> Unit)? = null,
    aiSheet: (@Composable (vm: EditArticleViewModel, onDismiss: () -> Unit) -> Unit)? = null,
    onOpenSettings: () -> Unit = {},
    captionSheet: (@Composable (vm: EditArticleViewModel, path: String, index: Int, onDismiss: () -> Unit) -> Unit)? = null,
    owner: Boolean = false,
) {
    val container = appContainer()
    val vm = viewModel(key = "edit-$id-${category?.name}-${initialSub?.name}-$owner") {
        EditArticleViewModel(container.repository, container.images, id, category, initialSub, createSavedStateHandle(), owner = owner)
    }
    var showCover by remember { mutableStateOf(false) }
    var showAi by remember { mutableStateOf(false) }
    var askForKey by remember { mutableStateOf(false) }
    var captionFor by remember { mutableStateOf<Pair<String, Int>?>(null) }
    val anthropicKey by container.settings.anthropicKey.collectAsStateWithLifecycle(initialValue = null)
    EditArticleScreen(
        vm, onCancel, onSaved = { onSaved(it, id == 0L) },
        onSearchCover = coverSheet?.let { { showCover = true } },
        onAiFill = aiSheet?.let { { if (anthropicKey != null) showAi = true else askForKey = true } },
        onAiCaption = captionSheet?.let { { path, i -> if (anthropicKey != null) captionFor = path to i else askForKey = true } },
    )
    if (showCover && coverSheet != null) coverSheet(vm) { showCover = false }
    if (showAi && aiSheet != null) aiSheet(vm) { showAi = false }
    captionFor?.let { (path, i) -> captionSheet?.invoke(vm, path, i) { captionFor = null } }
    if (askForKey) {
        AlertDialog(
            onDismissRequest = { askForKey = false },
            title = { Text("Configure a IA") },
            text = { Text("Para usar a IA (“Preencher com IA” e legendas), cadastre a chave da API da Anthropic em Configurações.") },
            confirmButton = { TextButton(onClick = { askForKey = false; onOpenSettings() }) { Text("Abrir Configurações") } },
            dismissButton = { TextButton(onClick = { askForKey = false }) { Text("Agora não") } },
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(text, style = MaterialTheme.typography.titleLarge)
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    error: String? = null,
    hint: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = error != null,
        supportingText = (error ?: hint)?.let { { Text(it) } },
        singleLine = singleLine,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, keyboardType = keyboardType),
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Grupos de uma pessoa: os escolhidos (com ✕ para tirar) e, no fim, "+ Adicionar outro grupo",
 * para quem faz parte de mais de um (ex.: amigo da UFU que também trabalhou na Band).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GroupPicker(selected: Set<Subcategory>, all: List<Subcategory>, onToggle: (Subcategory) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val remaining = all.filter { it !in selected }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        all.filter { it in selected }.forEach { s ->
            InputChip(
                selected = true,
                onClick = { onToggle(s) },
                label = { Text(s.label) },
                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Tirar do grupo ${s.label}", modifier = Modifier.size(16.dp)) },
                colors = InputChipDefaults.inputChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
        if (remaining.isNotEmpty()) {
            Box {
                AssistChip(
                    onClick = { open = true },
                    label = { Text(if (selected.isEmpty()) "+ Escolher grupo" else "+ Adicionar outro grupo") },
                )
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    remaining.forEach { s ->
                        DropdownMenuItem(text = { Text(s.label) }, onClick = { open = false; onToggle(s) })
                    }
                }
            }
        }
    }
    if (selected.size > 1) {
        Text(
            "A página aparece em ${selected.joinToString(" e ") { it.label }}.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** Personagens de uma história: foto, nome e descrição (com @) de cada um. */
@Composable
private fun CharactersEditor(a: Article, articles: List<ArticleSummary>, vm: EditArticleViewModel) {
    var photoFor by remember { mutableStateOf<String?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = photoFor
        if (uri != null && id != null) vm.setCharacterPhoto(id, uri)
        photoFor = null
    }
    SectionTitle("Personagens")
    a.characters.forEachIndexed { i, c ->
        Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(88.dp).clip(CutCornerShape(6.dp)).clickable {
                        photoFor = c.id
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                ) {
                    WikiImage(c.imagePath, Icons.Filled.Face, Modifier.size(88.dp), contentDescription = "Foto do personagem ${i + 1}")
                }
                if (c.imagePath != null) TextButton(onClick = { vm.removeCharacterPhoto(c.id) }) { Text("Tirar foto") }
                else Text("Tocar: foto", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f)) {
                OutlinedTextField(
                    value = c.name,
                    onValueChange = { v -> vm.updateCharacter(c.id) { it.copy(name = v) } },
                    label = { Text("Nome do personagem ${i + 1}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth(),
                )
                MentionField(
                    "Descrição", c.description, { v -> vm.updateCharacter(c.id) { it.copy(description = v) } }, articles, a.id,
                    minLines = 2, showHint = i == 0,
                )
                TextButton(onClick = { vm.removeCharacter(c.id) }) { Text("Remover personagem") }
            }
        }
    }
    ArcadeOutlinedButton(onClick = vm::addCharacter) {
        Icon(Icons.Filled.Add, null)
        Spacer(Modifier.width(4.dp))
        Text("Adicionar personagem")
    }
}

/** Autoavaliação e favoritos da página de Paulo: todos com @menções. */
@Composable
private fun OwnerTextFields(a: Article, articles: List<ArticleSummary>, onChange: (String, String) -> Unit) {
    SectionTitle("Autoavaliação")
    OwnerFields.selfAssessment.forEach { f ->
        MentionField(f.label, a.extras[f.key].orEmpty(), { onChange(f.key, it) }, articles, a.id)
    }
    SectionTitle("Favoritos")
    MentionField(OwnerFields.favoritePeople.label, a.extras[OwnerFields.favoritePeople.key].orEmpty(), { onChange(OwnerFields.favoritePeople.key, it) }, articles, a.id)
    OwnerFields.favoriteMedia.forEach { f ->
        MentionField("${f.label} favoritos", a.extras[f.key].orEmpty(), { onChange(f.key, it) }, articles, a.id, minLines = 2, showHint = false)
    }
}

/**
 * Aniversário: teclado de texto (o numérico do Android não tem "/") e a barra entra sozinha
 * depois do dia e do mês, então dá para digitar só os números.
 */
@Composable
private fun BirthdayField(value: String, onChange: (String) -> Unit, error: String?) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    val current = if (field.text == value) field else TextFieldValue(value, TextRange(value.length)).also { field = it }
    OutlinedTextField(
        value = current,
        onValueChange = { v ->
            val formatted = Birthday.typed(current.text, v.text)
            field = if (formatted == v.text) v else TextFieldValue(formatted, TextRange(formatted.length))
            if (formatted != value) onChange(formatted)
        },
        label = { Text("Aniversário") },
        placeholder = { Text("dd/mm/aaaa") },
        isError = error != null,
        supportingText = { Text(error ?: "O ano é opcional. Digite só os números: a barra entra sozinha") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, autoCorrectEnabled = false),
        modifier = Modifier.fillMaxWidth().testTag("birthday_field"),
    )
}

@Composable
private fun WikiChip(selected: Boolean, label: String, onClick: () -> Unit) {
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditArticleScreen(
    vm: EditArticleViewModel,
    onCancel: () -> Unit,
    onSaved: (Long) -> Unit,
    onSearchCover: (() -> Unit)?,
    onAiFill: (() -> Unit)? = null,
    onAiCaption: ((path: String, index: Int) -> Unit)? = null,
) {
    val state = vm.ui
    val people by vm.people.collectAsStateWithLifecycle()
    val allArticles by vm.allArticles.collectAsStateWithLifecycle()
    val genresBySub by vm.genresBySub.collectAsStateWithLifecycle()
    val places by vm.places.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var confirmDiscard by remember { mutableStateOf(false) }
    var pickPeople by remember { mutableStateOf(false) }
    var pickPlace by remember { mutableStateOf(false) }

    val a = state.draft.article
    val category = a.category
    val sub = state.draft.subcategories.firstOrNull()
    val update: ((Article) -> Article) -> Unit = vm::update

    val profilePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::setProfileImage)
    }
    val galleryPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(30)) { uris ->
        if (uris.isNotEmpty()) vm.addGallery(uris)
    }
    val imageOnly = PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)

    val cancel = {
        if (state.dirty) confirmDiscard = true else { vm.discard(); onCancel() }
    }
    BackHandler(onBack = cancel)

    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(if (state.isNew) "Nova página" else "Editar página") },
                navigationIcon = {
                    IconButton(onClick = cancel) { Icon(Icons.Filled.Close, contentDescription = "Cancelar") }
                },
                actions = {
                    TextButton(
                        enabled = !state.busy && state.loaded,
                        onClick = { scope.launch { vm.save()?.let(onSaved) } },
                    ) { Text("Salvar", color = Color.White) }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = wikiHeaderColor(),
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                ),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

            Field(
                label = if (category == Category.PESSOA) "Nome (título da página)" else "Título",
                value = a.title,
                onChange = { v -> update { it.copy(title = v) } },
                error = state.errors["title"],
            )
            if (onAiFill != null) {
                ArcadeOutlinedButton(onClick = onAiFill, modifier = Modifier.fillMaxWidth()) { Text("✨ Preencher com IA") }
            }

            if (!a.isOwner && category.hasSubcategories) {
                Text(
                    if (category == Category.PESSOA) "Grupos" else "Tipo",
                    style = MaterialTheme.typography.titleMedium,
                )
                if (category.multipleSubcategories) {
                    GroupPicker(state.draft.subcategories, Subcategory.of(category), vm::toggleSub)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Subcategory.of(category).forEach { s ->
                            WikiChip(s in state.draft.subcategories, s.label) { vm.toggleSub(s) }
                        }
                    }
                }
                state.errors["subcategories"]?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }

            // Imagem principal (os pets usam a primeira foto do carrossel)
            if (category != Category.PET) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                WikiImage(
                    a.imagePath,
                    category.icon(),
                    Modifier.width(96.dp).aspectRatio(imageAspectFor(category)).clip(CutCornerShape(8.dp)),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    ArcadeOutlinedButton(onClick = { profilePicker.launch(imageOnly) }) {
                        Text(
                            when (category) {
                                Category.PESSOA -> "Escolher foto de perfil"
                                Category.MIDIA -> "Escolher da galeria"
                                Category.STORY -> "Escolher capa"
                                else -> "Escolher foto"
                            },
                        )
                    }
                    if (category == Category.MIDIA) {
                        ArcadeOutlinedButton(onClick = { onSearchCover?.invoke() }, enabled = onSearchCover != null) {
                            Icon(Icons.Filled.Search, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Buscar capa e dados")
                        }
                    }
                    if (a.imagePath != null) TextButton(onClick = vm::removeProfileImage) { Text("Remover imagem") }
                }
            }

            when (category) {
                Category.STORY -> {
                    SectionTitle("Informações")
                    Field("Gênero", a.genre, { v -> update { it.copy(genre = v) } }, placeholder = "fantasia, ficção científica…")
                    Field(StoryFields.since.label, a.extras[StoryFields.since.key].orEmpty(), { v -> update { it.copy(extras = it.extras + (StoryFields.since.key to v)) } }, placeholder = "ex.: desde 2019", hint = "Desde quando a história é desenvolvida")
                    Text(StoryFields.published.label, style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StoryFields.publishedOptions.forEach { opt ->
                            val selected = a.extras[StoryFields.published.key] == opt
                            WikiChip(selected, opt) {
                                update { it.copy(extras = it.extras + (StoryFields.published.key to if (selected) "" else opt)) }
                            }
                        }
                    }
                }
                Category.PET -> {
                    SectionTitle("Informações")
                    Field(PetFields.species.label, a.extras[PetFields.species.key].orEmpty(), { v -> update { it.copy(extras = it.extras + (PetFields.species.key to v)) } }, placeholder = "cachorro, gata, calopsita…")
                    Field("Apelido(s)", a.nicknames, { v -> update { it.copy(nicknames = v) } })
                    Field(PetFields.age.label, a.extras[PetFields.age.key].orEmpty(), { v -> update { it.copy(extras = it.extras + (PetFields.age.key to v)) } }, placeholder = "ex.: uns 3 anos")
                }
                Category.PESSOA -> {
                    SectionTitle("Informações básicas")
                    Field("Nome completo", a.fullName, { v -> update { it.copy(fullName = v) } })
                    Field("Apelido(s)", a.nicknames, { v -> update { it.copy(nicknames = v) } })
                    BirthdayField(a.birthday, { v -> update { it.copy(birthday = v) } }, error = state.errors["birthday"])
                    Field("Cidade natal", a.hometown, { v -> update { it.copy(hometown = v) } })
                    Field("Ocupação", a.occupation, { v -> update { it.copy(occupation = v) } })
                    if (!a.isOwner) {
                        Field("Relação comigo", a.relationship, { v -> update { it.copy(relationship = v) } }, placeholder = "amigo, prima, colega…")
                        Field("Primeira aparição", a.firstAppearance, { v -> update { it.copy(firstAppearance = v) } }, hint = "Quando e onde vocês se conheceram", singleLine = false)
                    }
                }
                Category.LUGAR -> {
                    SectionTitle("Informações")
                    Text("Localizado em", style = MaterialTheme.typography.titleMedium)
                    ArcadeOutlinedButton(onClick = { pickPlace = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(places.firstOrNull { it.id == a.parentId }?.title ?: "Nenhum")
                    }
                    Field("Endereço", a.address, { v -> update { it.copy(address = v) } }, hint = "Usado no botão “Abrir no Maps”")
                    Field("Primeira visita", a.firstVisit, { v -> update { it.copy(firstVisit = v) } })
                }
                Category.MIDIA -> {
                    SectionTitle("Informações")
                    Field("Título original", a.originalTitle, { v -> update { it.copy(originalTitle = v) } })
                    Field("Ano", a.year, { v -> update { it.copy(year = v) } }, keyboardType = KeyboardType.Number)
                    Field("Gênero", a.genre, { v -> update { it.copy(genre = v) } }, hint = if (Genres.appliesTo(sub)) "Separe por vírgula: cada gênero vira uma categoria" else null)
                    val usedGenres = genresBySub[sub].orEmpty().filterNot { Genres.matches(a.genre, it) }
                    if (Genres.appliesTo(sub) && usedGenres.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            usedGenres.forEach { g ->
                                AssistChip(onClick = { update { it.copy(genre = Genres.add(it.genre, g)) } }, label = { Text("+ $g") })
                            }
                        }
                    }
                    Field(sub?.let(MediaLabels::creator) ?: "Criador", a.creator, { v -> update { it.copy(creator = v) } })
                    if (sub != null && MediaLabels.hasPlatform(sub)) {
                        Field("Plataforma", a.platform, { v -> update { it.copy(platform = v) } }, hint = "Onde joguei")
                    }
                    Text("Status", style = MaterialTheme.typography.titleMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MediaStatus.entries.forEach { st ->
                            WikiChip(a.status == st, st.label) { update { it.copy(status = if (it.status == st) null else st) } }
                        }
                    }
                    Field("Consumido em", a.consumedAt, { v -> update { it.copy(consumedAt = v) } }, placeholder = "ex.: março de 2023")
                    Text("Nota", style = MaterialTheme.typography.titleMedium)
                    RatingInput(a.ratingTenths, onChange = { v -> update { it.copy(ratingTenths = v) } })
                }
            }

            if (a.isOwner) {
                SectionTitle("Quem eu sou")
                MentionField("Quem eu sou", a.description, { v -> update { it.copy(description = v) } }, allArticles, a.id)
                OwnerTextFields(a, allArticles) { key, v -> update { it.copy(extras = it.extras + (key to v)) } }
                SectionTitle("Anotações e curiosidades")
                MentionField(OwnerFields.notes.label, a.extras[OwnerFields.notes.key].orEmpty(), { v -> update { it.copy(extras = it.extras + (OwnerFields.notes.key to v)) } }, allArticles, a.id)
                MentionField("Curiosidades", a.trivia, { v -> update { it.copy(trivia = v) } }, allArticles, a.id, hint = "Uma curiosidade por linha")
            } else if (category == Category.STORY) {
                SectionTitle("A história")
                MentionField("Resumo da história", a.description, { v -> update { it.copy(description = v) } }, allArticles, a.id)
                CharactersEditor(a, allArticles, vm)
                StoryFields.texts.forEach { f ->
                    MentionField(
                        f.label, a.extras[f.key].orEmpty(), { v -> update { it.copy(extras = it.extras + (f.key to v)) } }, allArticles, a.id,
                        hint = if (f == StoryFields.seasons) "Se a história for uma saga" else null,
                    )
                }
            } else if (category == Category.PET) {
                SectionTitle("Sobre o bichinho")
                MentionField("Apresentação", a.description, { v -> update { it.copy(description = v) } }, allArticles, a.id)
                PetFields.texts.forEach { f ->
                    MentionField(f.label, a.extras[f.key].orEmpty(), { v -> update { it.copy(extras = it.extras + (f.key to v)) } }, allArticles, a.id)
                }
            } else {
            SectionTitle("Texto")
            if (category != Category.MIDIA || MediaLabels.hasSynopsis(sub)) {
                MentionField(
                    when (category) {
                        Category.PESSOA -> "Descrição"
                        Category.LUGAR -> "Descrição geral"
                        Category.MIDIA -> "Sinopse / descrição"
                        Category.PET -> "Apresentação"
                        Category.STORY -> "Resumo da história"
                    },
                    a.description, { v -> update { it.copy(description = v) } }, allArticles, a.id,
                )
            }
            MentionField("Sentimentos", a.feelings, { v -> update { it.copy(feelings = v) } }, allArticles, a.id)
            MentionField("Curiosidades", a.trivia, { v -> update { it.copy(trivia = v) } }, allArticles, a.id, hint = "Uma curiosidade por linha")
            }

            if (category == Category.MIDIA && sub != null) {
                SectionTitle("Minha experiência")
                MentionField(MediaLabels.favorites(sub), a.favorites, { v -> update { it.copy(favorites = v) } }, allArticles, a.id)
                if (MediaLabels.hasMoment(sub)) {
                    MentionField(MediaLabels.moment(sub), a.favoriteMoment, { v -> update { it.copy(favoriteMoment = v) } }, allArticles, a.id)
                }
                Text("Pessoas que me lembram", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.draft.linkedPeople.mapNotNull { id -> people.firstOrNull { it.id == id } }.forEach { p ->
                        AssistChip(
                            onClick = { vm.setLinkedPeople(state.draft.linkedPeople - p.id) },
                            label = { Text(p.title) },
                            leadingIcon = { WikiImage(p.imagePath, Category.PESSOA.icon(), Modifier.size(24.dp).clip(CircleShape)) },
                            trailingIcon = { Icon(Icons.Filled.Close, contentDescription = "Remover ${p.title}", Modifier.size(16.dp)) },
                        )
                    }
                    ArcadeOutlinedButton(onClick = { pickPeople = true }) {
                        Icon(Icons.Filled.Add, null)
                        Spacer(Modifier.width(4.dp))
                        Text("Escolher pessoas")
                    }
                }
            }

            if (category != Category.MIDIA && category != Category.STORY) {
                if (category == Category.PET) {
                    SectionTitle("Carrossel de fotos (${state.draft.gallery.size}/${PetFields.MAX_PHOTOS})")
                    Text(
                        "Até ${PetFields.MAX_PHOTOS} fotos. A primeira é a capa do bichinho.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    SectionTitle("Galeria")
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.draft.gallery.forEachIndexed { i, path ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box {
                                WikiImage(path, Icons.Filled.Face, Modifier.size(96.dp).clip(CutCornerShape(6.dp)))
                                IconButton(
                                    onClick = { vm.removeGallery(i) },
                                    modifier = Modifier.align(Alignment.TopEnd).size(28.dp).background(Color.Black.copy(alpha = 0.6f), CircleShape),
                                ) { Icon(Icons.Filled.Close, contentDescription = "Remover foto ${i + 1}", tint = Color.White, modifier = Modifier.size(16.dp)) }
                            }
                            Column(Modifier.weight(1f)) {
                                MentionField(
                                    "Legenda da foto ${i + 1}", state.draft.captions[path].orEmpty(), { vm.setCaption(path, it) },
                                    allArticles, a.id, minLines = 2, showHint = i == 0,
                                )
                                if (onAiCaption != null) {
                                    TextButton(onClick = { onAiCaption(path, i) }) { Text("✨ Legenda com IA") }
                                }
                            }
                        }
                    }
                }
                ArcadeOutlinedButton(
                    onClick = { galleryPicker.launch(imageOnly) },
                    enabled = category != Category.PET || state.draft.gallery.size < PetFields.MAX_PHOTOS,
                ) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Adicionar fotos")
                }
                if (category != Category.PET) Field(
                    "Álbum no Google Fotos", a.googlePhotosUrl.orEmpty(),
                    { v -> update { it.copy(googlePhotosUrl = v) } },
                    error = state.errors["googlePhotosUrl"],
                    hint = "Cole o link de um álbum compartilhado",
                    keyboardType = KeyboardType.Uri,
                )
            }
            Spacer(Modifier.size(48.dp))
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            title = { Text("Descartar alterações?") },
            text = { Text("O que você mudou nesta página será perdido.") },
            confirmButton = { TextButton(onClick = { confirmDiscard = false; vm.discard(); onCancel() }) { Text("Descartar") } },
            dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Continuar editando") } },
        )
    }
    if (pickPeople) {
        PersonPickerDialog(people, state.draft.linkedPeople, onConfirm = { vm.setLinkedPeople(it); pickPeople = false }, onDismiss = { pickPeople = false })
    }
    if (pickPlace) {
        PlacePickerDialog(
            places, state.excludedParentIds, a.parentId,
            onPick = { id -> update { it.copy(parentId = id) }; pickPlace = false },
            onDismiss = { pickPlace = false },
        )
    }
}
