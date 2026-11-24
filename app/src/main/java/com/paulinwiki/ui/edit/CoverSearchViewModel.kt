package com.paulinwiki.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.covers.CoverSearch
import com.paulinwiki.data.images.ImageStore
import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CoverUiState {
    data object Idle : CoverUiState
    data object Loading : CoverUiState
    data class Results(val items: List<CoverResult>, val failedSources: List<String>) : CoverUiState
    data class Error(val message: String) : CoverUiState
}

class CoverSearchViewModel(
    private val search: CoverSearch,
    private val downloader: suspend (String) -> ByteArray,
    private val images: ImageStore,
) : ViewModel() {
    private val _state = MutableStateFlow<CoverUiState>(CoverUiState.Idle)
    val state: StateFlow<CoverUiState> = _state.asStateFlow()
    private var job: Job? = null

    fun query(sub: Subcategory, text: String) {
        job?.cancel()
        if (text.isBlank()) {
            _state.value = CoverUiState.Idle
            return
        }
        _state.value = CoverUiState.Loading
        job = viewModelScope.launch {
            val result = search.search(sub, text.trim())
            _state.value = if (result.results.isEmpty() && result.allFailed) {
                CoverUiState.Error(OFFLINE)
            } else {
                CoverUiState.Results(result.results, result.failedSources)
            }
        }
    }

    /** Baixa a imagem escolhida e guarda no app. Devolve o caminho, ou null se falhar. */
    suspend fun choose(result: CoverResult): String? = try {
        images.importBytes(downloader(result.imageUrl))
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        _state.value = CoverUiState.Error("Não foi possível baixar a imagem")
        null
    }

    companion object {
        const val OFFLINE = "Sem conexão; tente de novo ou escolha da galeria"
    }
}
