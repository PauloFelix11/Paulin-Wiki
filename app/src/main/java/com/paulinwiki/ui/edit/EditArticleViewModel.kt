package com.paulinwiki.ui.edit

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.data.ArticleDraft
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.Article
import com.paulinwiki.data.images.ImageStore
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Birthday
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.isHttpUrl
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

class EditArticleViewModel(
    private val repo: WikiRepository,
    private val images: ImageStore,
    private val id: Long,
    category: Category?,
    initialSub: Subcategory?,
) : ViewModel() {
    private val _state = MutableStateFlow(
        EditState(
            ArticleDraft(
                Article(category = category ?: Category.PESSOA, title = ""),
                setOfNotNull(initialSub),
                emptyList(),
                emptyList(),
            ),
            loaded = id == 0L,
        ),
    )
    val state: StateFlow<EditState> = _state.asStateFlow()

    val people: StateFlow<List<ArticleSummary>> =
        repo.observeCategory(Category.PESSOA, null).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val places: StateFlow<List<ArticleSummary>> =
        repo.observeCategory(Category.LUGAR, null).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Imagens importadas nesta edição e ainda não salvas: apagadas se forem trocadas ou descartadas. */
    private val unsavedImports = mutableSetOf<String>()

    init {
        if (id != 0L) {
            viewModelScope.launch {
                val draft = repo.loadDraft(id)
                if (draft == null) {
                    _state.update { it.copy(loaded = true, message = "Página não encontrada") }
                } else {
                    val excluded = if (draft.article.category == Category.LUGAR) repo.descendantPlaceIds(id) + id else emptySet()
                    _state.update { it.copy(draft = draft, loaded = true, excludedParentIds = excluded) }
                }
            }
        }
    }

    private fun mutate(clearErrors: Set<String> = emptySet(), transform: (ArticleDraft) -> ArticleDraft) {
        _state.update { it.copy(draft = transform(it.draft), dirty = true, errors = it.errors - clearErrors) }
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
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                block()
            } catch (e: IllegalArgumentException) {
                _state.update { it.copy(message = e.message ?: "Formato de imagem não suportado") }
            } catch (e: java.io.IOException) {
                _state.update { it.copy(message = "Não foi possível ler a imagem") }
            } finally {
                _state.update { it.copy(busy = false) }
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

    fun addGallery(uris: List<Uri>) = importing {
        val paths = uris.map { images.importUri(it) }
        unsavedImports += paths
        mutate { it.copy(gallery = it.gallery + paths) }
    }

    fun removeGallery(index: Int) {
        val path = _state.value.draft.gallery.getOrNull(index) ?: return
        mutate { d -> d.copy(gallery = d.gallery.filterIndexed { i, _ -> i != index }) }
        dropIfUnsaved(path)
    }

    fun setLinkedPeople(ids: List<Long>) = mutate { it.copy(linkedPeople = ids) }

    /** Usa a capa escolhida e preenche só os campos que ainda estão vazios. */
    fun applyCover(result: CoverResult, imagePath: String) {
        unsavedImports += imagePath
        val old = _state.value.draft.article.imagePath
        mutate { d ->
            val a = d.article
            d.copy(
                article = a.copy(
                    imagePath = imagePath,
                    originalTitle = a.originalTitle.ifBlank { result.originalTitle.orEmpty() },
                    year = a.year.ifBlank { result.year.orEmpty() },
                    creator = a.creator.ifBlank { result.creator.orEmpty() },
                    tmdbId = result.tmdbId,
                ),
            )
        }
        if (old != imagePath) dropIfUnsaved(old)
    }

    private fun validate(s: EditState): Map<String, String> {
        val a = s.draft.article
        val errors = mutableMapOf<String, String>()
        if (a.title.isBlank()) errors["title"] = "Dê um título à página"
        if (s.draft.subcategories.isEmpty()) {
            errors["subcategories"] = if (a.category.multipleSubcategories) "Escolha pelo menos um grupo" else "Escolha o tipo"
        }
        if (!Birthday.isValid(a.birthday)) errors["birthday"] = "Use dd/mm/aaaa ou dd/mm"
        if (!a.googlePhotosUrl.isNullOrBlank() && !isHttpUrl(a.googlePhotosUrl)) {
            errors["googlePhotosUrl"] = "Cole o link do álbum (começa com https://)"
        }
        return errors
    }

    /** Salva e devolve o id, ou null se houver erros (que ficam em `state.errors`). */
    suspend fun save(): Long? {
        val s = _state.value
        val errors = validate(s)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return null
        }
        _state.update { it.copy(busy = true) }
        val clean = s.draft.copy(
            article = s.draft.article.copy(
                title = s.draft.article.title.trim(),
                googlePhotosUrl = s.draft.article.googlePhotosUrl?.trim()?.ifBlank { null },
            ),
        )
        val savedId = repo.save(clean)
        unsavedImports.clear()
        _state.update { it.copy(busy = false, dirty = false, draft = clean.copy(article = clean.article.copy(id = savedId))) }
        return savedId
    }

    /** Cancelar: apaga as imagens importadas que não foram salvas. */
    fun discard() {
        unsavedImports.forEach(images::delete)
        unsavedImports.clear()
    }

    override fun onCleared() {
        discard()
    }
}
