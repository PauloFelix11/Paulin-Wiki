package com.paulinwiki.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.ai.AiCoverFinder
import com.paulinwiki.ai.AiError
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.covers.CoverSearch
import com.paulinwiki.covers.MediaDetails
import com.paulinwiki.covers.SourceFailure
import com.paulinwiki.covers.failureSummary
import com.paulinwiki.data.images.ImageStore
import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class Chosen(val imagePath: String?, val details: MediaDetails?, val detailsFailed: Boolean)

sealed interface CoverUiState {
    data object Idle : CoverUiState
    data object Loading : CoverUiState

    /** A IA está buscando capas (pode demorar; tem botão Cancelar). */
    data object AiLoading : CoverUiState
    data class Results(val items: List<CoverResult>, val failures: List<SourceFailure>) : CoverUiState
    data class Error(val message: String) : CoverUiState
}

class CoverSearchViewModel(
    private val search: CoverSearch,
    private val downloader: suspend (String) -> ByteArray,
    private val images: ImageStore,
    private val hasTmdbKey: suspend () -> Boolean = { false },
    private val isOnline: () -> Boolean = { true },
    private val details: suspend (CoverResult) -> MediaDetails? = { null },
    private val aiCovers: AiCoverFinder? = null,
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

    /** Busca capas com o Claude (busca na web nos servidores da Anthropic). Sem assistente, não faz nada. */
    fun queryWithAi(sub: Subcategory, text: String) {
        val finder = aiCovers ?: return
        if (text.isBlank()) return
        job?.cancel()
        _state.value = CoverUiState.AiLoading
        job = viewModelScope.launch {
            _state.value = try {
                CoverUiState.Results(finder.findCovers(sub, text.trim()).covers.distinctBy { it.imageUrl }, emptyList())
            } catch (e: AiError) {
                CoverUiState.Error(e.message ?: "Erro na busca com IA")
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                CoverUiState.Error("Erro na busca com IA: ${e.message ?: e::class.simpleName}")
            }
        }
    }

    /** Botão Cancelar da busca com IA: fecha a chamada e volta ao começo. */
    fun cancelAi() {
        if (_state.value !is CoverUiState.AiLoading) return
        job?.cancel()
        job = null
        _state.value = CoverUiState.Idle
    }

    /**
     * Baixa a capa (se `useCover`) e busca os detalhes do item. Devolve null só quando a capa
     * pedida não pôde ser baixada; uma falha nos detalhes vira `detailsFailed`.
     */
    suspend fun choose(result: CoverResult, useCover: Boolean): Chosen? {
        val path = if (useCover) {
            try {
                images.importBytes(downloader(result.imageUrl))
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                _state.value = CoverUiState.Error("Não foi possível baixar a imagem")
                return null
            }
        } else {
            null
        }
        var failed = false
        val d = try {
            details(result)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            failed = true
            null
        }
        return Chosen(path, d, failed)
    }

    companion object {
        const val OFFLINE = "Sem conexão com a internet."
        const val TMDB_HINT = "Dica: a chave grátis do TMDB (Configurações) deixa a busca de filmes e séries mais confiável."
    }
}
