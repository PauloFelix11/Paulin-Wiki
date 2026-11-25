package com.paulinwiki.ui.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.ai.AiError
import com.paulinwiki.ai.AiField
import com.paulinwiki.ai.AiFields
import com.paulinwiki.ai.AiFiller
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PreviewItem(val field: AiField, val current: String, val proposed: String, val selected: Boolean)

sealed interface AiFillState {
    data class Input(val notes: String, val error: String? = null) : AiFillState
    data object Loading : AiFillState
    data class Preview(val items: List<PreviewItem>, val replaceFilled: Boolean, val costUsd: Double) : AiFillState
}

/** Janela "Preencher com IA": anotações → chamada → prévia campo a campo → aplicar no formulário. */
class AiFillViewModel(private val filler: AiFiller) : ViewModel() {
    private val _state = MutableStateFlow<AiFillState>(AiFillState.Input(""))
    val state: StateFlow<AiFillState> = _state.asStateFlow()
    private var notes = ""
    private var job: Job? = null

    fun setNotes(text: String) {
        notes = text
        _state.value = AiFillState.Input(text)
    }

    fun run(article: Article, sub: Subcategory?, mentionTitles: List<String> = emptyList()) {
        if (_state.value is AiFillState.Loading) return
        if (article.category == Category.PESSOA && notes.isBlank()) {
            _state.value = AiFillState.Input(notes, AiError.MissingNotes().message)
            return
        }
        _state.value = AiFillState.Loading
        job = viewModelScope.launch {
            val next = try {
                val result = filler.fill(article, sub, notes, mentionTitles)
                val items = AiFields.forArticle(article, sub).mapNotNull { f ->
                    val proposed = result.values[f.key]?.trim().orEmpty()
                    val current = f.get(article)
                    when {
                        proposed.isEmpty() || proposed == current.trim() -> null
                        // Valor que o campo não aceita (ex.: status fora da lista, nota "11"): não aparece.
                        f.set(article, proposed) == article -> null
                        else -> PreviewItem(f, current, proposed, selected = current.isBlank())
                    }
                }
                AiFillState.Preview(items, replaceFilled = false, costUsd = result.costUsd)
            } catch (e: AiError) {
                AiFillState.Input(notes, e.message)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                AiFillState.Input(notes, "Algo deu errado: ${e.message ?: e::class.simpleName}")
            }
            // Cancelado no meio do caminho: o resultado (ou o erro) que chegar depois é ignorado.
            ensureActive()
            _state.value = next
        }
    }

    /** Botão Cancelar: fecha a chamada em andamento e volta para as anotações, sem perdê-las. */
    fun cancel() {
        job?.cancel()
        job = null
        if (_state.value is AiFillState.Loading) _state.value = AiFillState.Input(notes)
    }

    private fun updatePreview(transform: (AiFillState.Preview) -> AiFillState.Preview) =
        _state.update { if (it is AiFillState.Preview) transform(it) else it }

    fun toggle(key: String) = updatePreview { p ->
        p.copy(items = p.items.map { if (it.field.key == key) it.copy(selected = !it.selected) else it })
    }

    fun setReplaceFilled(on: Boolean) = updatePreview { p ->
        p.copy(replaceFilled = on, items = p.items.map { it.copy(selected = on || it.current.isBlank()) })
    }

    /**
     * Aplica os valores marcados e volta para as anotações (a prévia não fica velha).
     * Campos que mudaram no formulário depois da consulta são mantidos como estão.
     * Só campos de texto: nunca ligações, foto nem grupos.
     */
    fun applyTo(article: Article): Article {
        val p = _state.value as? AiFillState.Preview ?: return article
        _state.value = AiFillState.Input(notes)
        return p.items
            .filter { it.selected && it.field.get(article) == it.current }
            .fold(article) { a, item -> item.field.set(a, item.proposed) }
    }

    /** Fechar a janela ou tocar em Voltar. Enquanto a IA trabalha, a chamada continua (só o Cancelar para). */
    fun backToNotes() {
        if (_state.value is AiFillState.Loading) return
        _state.value = AiFillState.Input(notes)
    }
}
