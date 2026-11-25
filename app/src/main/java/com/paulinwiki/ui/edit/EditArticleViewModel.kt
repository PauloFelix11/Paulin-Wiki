package com.paulinwiki.ui.edit

import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.covers.MediaDetails
import com.paulinwiki.data.ArticleDraft
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.Article
import com.paulinwiki.data.db.StoryCharacter
import com.paulinwiki.data.images.ImageStore
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Birthday
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Genres
import com.paulinwiki.domain.OwnerFields
import com.paulinwiki.domain.PetFields
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.isHttpUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditState(
    val draft: ArticleDraft,
    val dirty: Boolean = false,
    val errors: Map<String, String> = emptyMap(),
    val busy: Boolean = false,
    val excludedParentIds: Set<Long> = emptySet(),
    val loaded: Boolean = false,
    val message: String? = null,
) {
    val category: Category get() = draft.article.category
    val isNew: Boolean get() = draft.article.id == 0L
}

/** O que precisa sobreviver se o Android fechar o app no meio da edição (ex.: no seletor de fotos). */
@Serializable
private data class DraftSnapshot(
    val article: Article,
    val subcategories: List<Subcategory>,
    val gallery: List<String>,
    val linkedPeople: List<Long>,
    val dirty: Boolean,
    val unsavedImports: List<String>,
    val captions: Map<String, String> = emptyMap(),
)

private val snapshotJson = Json { ignoreUnknownKeys = true }

class EditArticleViewModel(
    private val repo: WikiRepository,
    private val images: ImageStore,
    private val id: Long,
    category: Category?,
    initialSub: Subcategory?,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    /** Nova página de Paulo (a página especial em Pessoas). */
    owner: Boolean = false,
) : ViewModel() {
    private val _state = MutableStateFlow(
        EditState(
            ArticleDraft(
                if (owner) {
                    Article(category = Category.PESSOA, title = OwnerFields.DEFAULT_TITLE, isOwner = true)
                } else {
                    Article(category = category ?: Category.PESSOA, title = "")
                },
                setOfNotNull(initialSub),
                emptyList(),
                emptyList(),
            ),
            loaded = id == 0L,
        ),
    )
    val state: StateFlow<EditState> = _state.asStateFlow()

    /**
     * O mesmo estado, como estado do Compose: a tela lê daqui para que os campos de texto
     * vejam cada letra digitada no mesmo quadro (um StateFlow chegaria atrasado e o teclado
     * poderia perder letras ou pular o cursor).
     */
    var ui: EditState by mutableStateOf(_state.value)
        private set

    private fun setState(transform: (EditState) -> EditState) {
        _state.update(transform)
        ui = _state.value
    }

    val people: StateFlow<List<ArticleSummary>> =
        repo.observeCategory(Category.PESSOA, null).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    /** Todos os artigos, para as menções com @. */
    val allArticles: StateFlow<List<ArticleSummary>> =
        repo.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Gêneros já usados em cada tipo de mídia (sugestões abaixo do campo Gênero). */
    val genresBySub: StateFlow<Map<Subcategory, List<String>>> =
        repo.observeCategory(Category.MIDIA, null).map { list ->
            Subcategory.of(Category.MIDIA).filter(Genres::appliesTo).associateWith { s ->
                Genres.collect(list.filter { s in it.subcategories }.map { it.genres.joinToString(", ") })
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val places: StateFlow<List<ArticleSummary>> =
        repo.observeCategory(Category.LUGAR, null).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Imagens importadas nesta edição e ainda não salvas: apagadas se forem trocadas ou descartadas. */
    private val unsavedImports = mutableSetOf<String>()

    init {
        val restored = savedState.get<String>(KEY_DRAFT)?.let {
            runCatching { snapshotJson.decodeFromString(DraftSnapshot.serializer(), it) }.getOrNull()
        }
        if (restored != null) {
            unsavedImports += restored.unsavedImports
            setState {
                EditState(
                    ArticleDraft(restored.article, restored.subcategories.toSet(), restored.gallery, restored.linkedPeople, restored.captions),
                    dirty = restored.dirty,
                    loaded = true,
                )
            }
            if (id != 0L && restored.article.category == Category.LUGAR) {
                viewModelScope.launch {
                    val excluded = repo.descendantPlaceIds(id) + id
                    setState { it.copy(excludedParentIds = excluded) }
                }
            }
        } else if (id != 0L) {
            viewModelScope.launch {
                val draft = repo.loadDraft(id)
                if (draft == null) {
                    setState { it.copy(loaded = true, message = "Página não encontrada") }
                } else {
                    val excluded = if (draft.article.category == Category.LUGAR) repo.descendantPlaceIds(id) + id else emptySet()
                    setState { it.copy(draft = draft, loaded = true, excludedParentIds = excluded) }
                }
            }
        }
    }

    private fun persist() {
        val s = _state.value
        savedState[KEY_DRAFT] = snapshotJson.encodeToString(
            DraftSnapshot.serializer(),
            DraftSnapshot(
                s.draft.article, s.draft.subcategories.toList(), s.draft.gallery, s.draft.linkedPeople,
                s.dirty, unsavedImports.toList(), s.draft.captions,
            ),
        )
    }

    private fun mutate(clearErrors: Set<String> = emptySet(), transform: (ArticleDraft) -> ArticleDraft) {
        setState { it.copy(draft = transform(it.draft), dirty = true, errors = it.errors - clearErrors) }
        persist()
    }

    fun update(transform: (Article) -> Article) =
        mutate(setOf("title", "birthday", "googlePhotosUrl")) { it.copy(article = transform(it.article)) }

    fun toggleSub(s: Subcategory) = mutate(setOf("subcategories")) { d ->
        val subs = if (d.article.category.multipleSubcategories) {
            if (s in d.subcategories) d.subcategories - s else d.subcategories + s
        } else {
            setOf(s)
        }
        d.copy(subcategories = subs)
    }

    private fun dropIfUnsaved(path: String?) {
        if (path != null && unsavedImports.remove(path)) images.delete(path)
    }

    private fun importing(block: suspend () -> Unit) {
        setState { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: IllegalArgumentException) {
                setState { it.copy(message = e.message ?: "Formato de imagem não suportado") }
            } catch (e: java.io.IOException) {
                setState { it.copy(message = "Não foi possível ler a imagem") }
            } finally {
                setState { it.copy(busy = false) }
            }
        }
    }

    fun setProfileImage(uri: Uri) = importing {
        val path = images.importUri(uri)
        unsavedImports += path
        val old = _state.value.draft.article.imagePath
        mutate { it.copy(article = it.article.copy(imagePath = path)) }
        dropIfUnsaved(old)
    }

    fun removeProfileImage() {
        val old = _state.value.draft.article.imagePath
        mutate { it.copy(article = it.article.copy(imagePath = null)) }
        dropIfUnsaved(old)
    }

    /** Quantas fotos ainda cabem (pets: carrossel de até 15; os outros não têm limite). */
    private fun galleryRoom(): Int =
        if (_state.value.draft.article.category == Category.PET) (PetFields.MAX_PHOTOS - _state.value.draft.gallery.size).coerceAtLeast(0) else Int.MAX_VALUE

    fun addGallery(uris: List<Uri>) = importing {
        val room = galleryRoom()
        val paths = uris.take(room).map { images.importUri(it) }
        addGalleryPaths(paths, skipped = (uris.size - room).coerceAtLeast(0))
    }

    /** Põe fotos já importadas na galeria, respeitando o limite do carrossel dos pets. */
    internal fun addGalleryPaths(paths: List<String>, skipped: Int = 0) {
        val room = galleryRoom()
        val accepted = paths.take(room)
        unsavedImports += accepted
        mutate { it.copy(gallery = it.gallery + accepted) }
        val left = skipped + (paths.size - accepted.size)
        if (left > 0) setState { it.copy(message = "Limite de ${PetFields.MAX_PHOTOS} fotos no carrossel: $left ficaram de fora") }
    }

    fun removeGallery(index: Int) {
        val path = _state.value.draft.gallery.getOrNull(index) ?: return
        mutate { d -> d.copy(gallery = d.gallery.filterIndexed { i, _ -> i != index }, captions = d.captions - path) }
        dropIfUnsaved(path)
    }

    // Personagens (Histórias)

    fun addCharacter() = mutate { d -> d.copy(article = d.article.copy(characters = d.article.characters + StoryCharacter())) }

    fun updateCharacter(id: String, transform: (StoryCharacter) -> StoryCharacter) = mutate { d ->
        d.copy(article = d.article.copy(characters = d.article.characters.map { if (it.id == id) transform(it) else it }))
    }

    fun removeCharacter(id: String) {
        val photo = _state.value.draft.article.characters.firstOrNull { it.id == id }?.imagePath
        mutate { d -> d.copy(article = d.article.copy(characters = d.article.characters.filterNot { it.id == id })) }
        dropIfUnsaved(photo)
    }

    fun setCharacterPhoto(id: String, uri: Uri) = importing {
        val path = images.importUri(uri)
        unsavedImports += path
        val old = _state.value.draft.article.characters.firstOrNull { it.id == id }?.imagePath
        updateCharacter(id) { it.copy(imagePath = path) }
        if (old != path) dropIfUnsaved(old)
    }

    fun removeCharacterPhoto(id: String) {
        val old = _state.value.draft.article.characters.firstOrNull { it.id == id }?.imagePath
        updateCharacter(id) { it.copy(imagePath = null) }
        dropIfUnsaved(old)
    }

    /** Legenda de uma foto da galeria (vazia = sem legenda). */
    fun setCaption(path: String, caption: String) = mutate { d ->
        d.copy(captions = if (caption.isEmpty()) d.captions - path else d.captions + (path to caption))
    }

    fun setLinkedPeople(ids: List<Long>) = mutate { it.copy(linkedPeople = ids) }

    /** Usa a capa escolhida e preenche só os campos que ainda estão vazios. */
    fun applyCover(result: CoverResult, imagePath: String) = applyChoice(result, imagePath, null)

    /**
     * Aplica o item escolhido na busca: troca a imagem (se veio uma) e preenche só os campos
     * públicos vazios, primeiro com os detalhes da fonte e depois com o que veio na lista.
     * Campos pessoais nunca são tocados.
     */
    fun applyChoice(result: CoverResult, imagePath: String?, details: MediaDetails?) {
        if (imagePath != null) unsavedImports += imagePath
        val old = _state.value.draft.article.imagePath
        mutate { d ->
            val a = d.article
            val isGame = Subcategory.JOGO in d.subcategories
            fun fill(current: String, vararg candidates: String?): String =
                current.ifBlank { candidates.firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty() }
            d.copy(
                article = a.copy(
                    // O nome do artigo vem do item escolhido (em português quando a fonte tem).
                    title = result.title.trim().ifEmpty { a.title },
                    imagePath = imagePath ?: a.imagePath,
                    originalTitle = fill(a.originalTitle, details?.originalTitle, result.originalTitle),
                    year = fill(a.year, details?.year, result.year),
                    genre = fill(a.genre, details?.genre),
                    creator = fill(a.creator, details?.creator, result.creator),
                    platform = if (isGame) fill(a.platform, details?.platform) else a.platform,
                    description = if (Subcategory.ALBUM in d.subcategories) a.description else fill(a.description, details?.description),
                    tmdbId = result.tmdbId ?: a.tmdbId,
                ),
            )
        }
        if (imagePath != null && old != imagePath) dropIfUnsaved(old)
    }

    private fun validate(s: EditState): Map<String, String> {
        val a = s.draft.article
        val errors = mutableMapOf<String, String>()
        if (a.title.isBlank()) errors["title"] = "Dê um título à página"
        if (s.draft.subcategories.isEmpty() && !a.isOwner && a.category.hasSubcategories) {
            errors["subcategories"] = if (a.category.multipleSubcategories) "Escolha pelo menos um grupo" else "Escolha o tipo"
        }
        if (!Birthday.isValid(a.birthday)) errors["birthday"] = "Use dd/mm/aaaa ou dd/mm"
        if (!a.googlePhotosUrl.isNullOrBlank() && !isHttpUrl(a.googlePhotosUrl)) {
            errors["googlePhotosUrl"] = "Cole o link do álbum (começa com https://)"
        }
        return errors
    }

    /** Salva e devolve o id, ou null se houver erros (em `state.errors`/`state.message`) ou se já estiver salvando. */
    suspend fun save(): Long? {
        val s = _state.value
        if (s.busy || !s.loaded) return null
        val errors = validate(s)
        if (errors.isNotEmpty()) {
            setState { it.copy(errors = errors) }
            return null
        }
        setState { it.copy(busy = true, message = null) }
        val clean = s.draft.copy(
            article = s.draft.article.copy(
                title = s.draft.article.title.trim(),
                googlePhotosUrl = s.draft.article.googlePhotosUrl?.trim()?.ifBlank { null },
            ),
        )
        val savedId = try {
            repo.save(clean)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            setState { it.copy(busy = false, message = "Não foi possível salvar: ${e.message ?: e::class.simpleName}") }
            return null
        }
        unsavedImports.clear()
        setState { it.copy(busy = false, dirty = false, draft = clean.copy(article = clean.article.copy(id = savedId))) }
        savedState.remove<String>(KEY_DRAFT)
        return savedId
    }

    /** Cancelar: apaga as imagens importadas que não foram salvas. */
    fun discard() {
        unsavedImports.forEach(images::delete)
        unsavedImports.clear()
        savedState.remove<String>(KEY_DRAFT)
    }

    override fun onCleared() {
        discard()
    }

    private companion object {
        const val KEY_DRAFT = "draft"
    }
}
