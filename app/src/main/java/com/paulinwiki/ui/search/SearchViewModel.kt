package com.paulinwiki.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(private val search: suspend (String) -> List<ArticleSummary>) : ViewModel() {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    val results: StateFlow<Map<Category, List<ArticleSummary>>> = _query
        .debounce(DEBOUNCE_MS)
        .mapLatest { q ->
            if (q.isBlank()) {
                emptyMap()
            } else {
                val found = search(q)
                Category.entries.associateWith { c -> found.filter { it.category == c } }.filterValues { it.isNotEmpty() }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    fun onQuery(text: String) { _query.value = text }

    companion object {
        const val DEBOUNCE_MS = 250L
    }
}
