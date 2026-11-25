package com.paulinwiki.ui.list

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.ai.AiError
import com.paulinwiki.ai.AiGroupWriter
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.GroupIntro
import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PhotoSearch {
    data object Idle : PhotoSearch
    data object Loading : PhotoSearch
    data class Results(val items: List<CoverResult>) : PhotoSearch
}

data class GroupIntroUi(
    val loaded: Boolean = false,
    val imagePath: String? = null,
    val description: String = "",
    val instruction: String = "",
    val photos: PhotoSearch = PhotoSearch.Idle,
    /** A IA está escrevendo a descrição. */
    val describing: Boolean = false,
    val error: String? = null,
    val costUsd: Double? = null,
    val aiAvailable: Boolean = false,
    val saving: Boolean = false,
) {
    val aiBusy: Boolean get() = describing || photos == PhotoSearch.Loading
}

/** Edição da apresentação de um grupo: foto larga (galeria, Google ou IA) e descrição breve (com @). */
class GroupIntroViewModel(
    private val repo: WikiRepository,
    val sub: Subcategory,
    private val writer: AiGroupWriter?,
    private val download: suspend (String) -> ByteArray,
    private val importBytes: suspend (ByteArray) -> String,
    private val importUri: suspend (Uri) -> String,
    private val deleteImage: (String) -> Unit,
) : ViewModel() {
    private val _state = MutableStateFlow(GroupIntroUi(aiAvailable = writer != null))
    val state: StateFlow<GroupIntroUi> = _state.asStateFlow()

    /** Fotos trazidas nesta edição e ainda não salvas. */
    private val unsaved = mutableSetOf<String>()
    private var aiJob: Job? = null

    init {
        viewModelScope.launch {
            val saved = repo.observeGroupIntro(sub).first()
            _state.update { it.copy(loaded = true, imagePath = saved?.imagePath, description = saved?.description.orEmpty()) }
        }
    }

    fun setDescription(text: String) = _state.update { it.copy(description = text) }
    fun setInstruction(text: String) = _state.update { it.copy(instruction = text) }

    private fun useImage(path: String?) {
        val old = _state.value.imagePath
        _state.update { it.copy(imagePath = path) }
        if (old != null && old != path && unsaved.remove(old)) deleteImage(old)
    }

    fun removeImage() = useImage(null)

    suspend fun setImageFromUri(uri: Uri): Boolean = importing { importUri(uri) }

    /** Baixa a foto escolhida na busca com IA. */
    suspend fun choosePhoto(result: CoverResult): Boolean = importing { importBytes(download(result.imageUrl)) }

    private suspend fun importing(block: suspend () -> String): Boolean = try {
        val path = block()
        unsaved += path
        useImage(path)
        _state.update { it.copy(photos = PhotoSearch.Idle, error = null) }
        true
    } catch (e: Exception) {
        if (e is CancellationException) throw e
        _state.update { it.copy(error = "Não foi possível usar esta foto") }
        false
    }

    private fun ai(start: (GroupIntroUi) -> GroupIntroUi, stop: (GroupIntroUi) -> GroupIntroUi, block: suspend (AiGroupWriter) -> (GroupIntroUi) -> GroupIntroUi) {
        val w = writer ?: return
        if (_state.value.aiBusy) return
        _state.update { start(it).copy(error = null) }
        aiJob = viewModelScope.launch {
            val apply: (GroupIntroUi) -> GroupIntroUi = try {
                block(w)
            } catch (e: AiError) {
                { s -> stop(s).copy(error = e.message) }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                { s -> stop(s).copy(error = "Algo deu errado: ${e.message ?: e::class.simpleName}") }
            }
            ensureActive()
            _state.update { stop(apply(it)) }
        }
    }

    fun findPhotos() = ai(
        start = { it.copy(photos = PhotoSearch.Loading) },
        stop = { if (it.photos == PhotoSearch.Loading) it.copy(photos = PhotoSearch.Idle) else it },
    ) { w ->
        val r = w.findPlacePhotos(sub.label, _state.value.instruction)
        val next: (GroupIntroUi) -> GroupIntroUi = { s ->
            s.copy(
                photos = PhotoSearch.Results(r.covers),
                costUsd = r.costUsd,
                error = if (r.covers.isEmpty()) "A IA não encontrou fotos. Tente uma instrução mais específica." else null,
            )
        }
        next
    }

    fun describe(mentionTitles: List<String>) = ai(
        start = { it.copy(describing = true) },
        stop = { it.copy(describing = false) },
    ) { w ->
        val r = w.describeGroup(sub.label, _state.value.instruction, mentionTitles)
        val next: (GroupIntroUi) -> GroupIntroUi = { s -> s.copy(description = r.caption, costUsd = r.costUsd) }
        next
    }

    fun cancelAi() {
        aiJob?.cancel()
        aiJob = null
        _state.update { it.copy(describing = false, photos = if (it.photos == PhotoSearch.Loading) PhotoSearch.Idle else it.photos) }
    }

    suspend fun save(): Boolean {
        val s = _state.value
        if (s.saving || !s.loaded) return false
        _state.update { it.copy(saving = true) }
        return try {
            repo.saveGroupIntro(GroupIntro(sub, s.imagePath, s.description))
            unsaved.filter { it != s.imagePath }.forEach(deleteImage)
            unsaved.clear()
            true
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            _state.update { it.copy(error = "Não foi possível salvar: ${e.message ?: e::class.simpleName}") }
            false
        } finally {
            _state.update { it.copy(saving = false) }
        }
    }

    /** Fechou sem salvar: as fotos trazidas agora são apagadas. */
    fun discard() {
        cancelAi()
        unsaved.forEach(deleteImage)
        unsaved.clear()
    }

    override fun onCleared() {
        unsaved.forEach(deleteImage)
        unsaved.clear()
    }
}
