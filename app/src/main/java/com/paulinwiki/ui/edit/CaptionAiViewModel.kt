package com.paulinwiki.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.ai.AiCaptioner
import com.paulinwiki.ai.AiError
import com.paulinwiki.ai.CaptionRequest
import com.paulinwiki.data.db.Article
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface CaptionAiState {
    data class Input(val instruction: String, val usePhoto: Boolean = true, val error: String? = null) : CaptionAiState
    data object Loading : CaptionAiState
    data class Result(val caption: String, val costUsd: Double) : CaptionAiState
}

/** Janela "Legenda com IA" de uma foto: instrução (opcional) e/ou a própria foto → legenda editável. */
class CaptionAiViewModel(
    private val captioner: AiCaptioner,
    private val imageBytes: suspend (String) -> ByteArray,
) : ViewModel() {
    private val _state = MutableStateFlow<CaptionAiState>(CaptionAiState.Input(""))
    val state: StateFlow<CaptionAiState> = _state.asStateFlow()
    private var instruction = ""
    private var usePhoto = true
    private var job: Job? = null

    private fun input(error: String? = null) = CaptionAiState.Input(instruction, usePhoto, error)

    fun setInstruction(text: String) {
        instruction = text
        if (_state.value is CaptionAiState.Input) _state.value = input()
    }

    fun setUsePhoto(on: Boolean) {
        usePhoto = on
        if (_state.value is CaptionAiState.Input) _state.value = input()
    }

    fun run(article: Article, path: String, titles: List<String>, otherCaptions: List<String>) {
        if (_state.value is CaptionAiState.Loading) return
        if (!usePhoto && instruction.isBlank()) {
            _state.value = input(AiError.MissingCaptionInput().message)
            return
        }
        _state.value = CaptionAiState.Loading
        job = viewModelScope.launch {
            val next = try {
                val image = if (usePhoto) imageBytes(path) else null
                val r = captioner.caption(CaptionRequest(article, image, instruction, titles, otherCaptions))
                CaptionAiState.Result(r.caption, r.costUsd)
            } catch (e: AiError) {
                input(e.message)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                input("Algo deu errado: ${e.message ?: e::class.simpleName}")
            }
            ensureActive()
            _state.value = next
        }
    }

    /** Ajuste do texto proposto antes de usar. */
    fun edit(text: String) {
        val r = _state.value as? CaptionAiState.Result ?: return
        _state.value = r.copy(caption = text)
    }

    /** Pega a legenda proposta e volta ao começo (para a próxima foto). */
    fun take(): String? {
        val r = _state.value as? CaptionAiState.Result ?: return null
        _state.value = input()
        return r.caption
    }

    fun cancel() {
        job?.cancel()
        job = null
        if (_state.value is CaptionAiState.Loading) _state.value = input()
    }

    fun back() {
        if (_state.value is CaptionAiState.Result) _state.value = input()
    }
}
