package com.paulinwiki.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.covers.CoverSearch
import com.paulinwiki.covers.SourceFailure
import com.paulinwiki.covers.failureSummary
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
    data class Results(val items: List<CoverResult>, val failures: List<SourceFailure>) : CoverUiState
    data class Error(val message: String) : CoverUiState
}

class CoverSearchViewModel(
    private val search: CoverSearch,
    private val downloader: suspend (String) -> ByteArray,
    private val images: ImageStore,
    private val hasTmdbKey: suspend () -> Boolean = { false },
    private val isOnline: () -> Boolean = { true },
) : ViewModel() {
    private val _state = MutableStateFlow<CoverUiState>(CoverUiState.Idle)
    val state: StateFlow<CoverUiState> = _state.asStateFlow()

    private val _tmdbHint = MutableStateFlow(false)
    /** Mostrar a dica da chave do TMDB (filmes/séries com fontes falhando e sem chave). */
    val tmdbHint: StateFlow<Boolean> = _tmdbHint.asStateFlow()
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
            _tmdbHint.value = (sub == Subcategory.FILME || sub == Subcategory.SERIE) &&
                result.failures.isNotEmpty() && !hasTmdbKey()
            _state.value = if (result.results.isEmpty() && result.allFailed) {
                if (result.offline || !isOnline()) {
                    CoverUiState.Error(OFFLINE)
                } else {
                    CoverUiState.Error("As fontes não responderam agora: ${failureSummary(result.failures)}. Tente de novo em alguns segundos.")
                }
            } else {
                CoverUiState.Results(result.results, result.failures)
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
        const val OFFLINE = "Sem conexão com a internet."
        const val TMDB_HINT = "Dica: a chave grátis do TMDB (Configurações) deixa a busca de filmes e séries mais confiável."
    }
}
