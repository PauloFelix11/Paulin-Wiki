package com.paulinwiki.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

enum class SortOrder(val label: String) {
    AZ("A–Z"),
    NOTA("Maior nota"),
    RECENTES("Recentes");

    companion object {
        fun optionsFor(c: Category): List<SortOrder> = if (c == Category.MIDIA) entries.toList() else listOf(AZ)
    }
}

data class ListState(
    val category: Category,
    val sub: Subcategory?,
    val sort: SortOrder,
    val items: List<ArticleSummary>,
    val sortOptions: List<SortOrder>,
    val loaded: Boolean = false,
)

fun List<ArticleSummary>.sortedFor(order: SortOrder): List<ArticleSummary> {
    val byTitle = compareBy<ArticleSummary> { WikiRepository.normalize(it.title) }
    return when (order) {
        SortOrder.AZ -> sortedWith(byTitle)
        SortOrder.NOTA -> sortedWith(compareBy<ArticleSummary> { it.ratingTenths == null }.thenByDescending { it.ratingTenths ?: 0 }.then(byTitle))
        SortOrder.RECENTES -> sortedWith(compareByDescending<ArticleSummary> { it.updatedAt }.then(byTitle))
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CategoryListViewModel(
    repo: WikiRepository,
    private val category: Category,
    initialSub: Subcategory?,
) : ViewModel() {
    private val sub = MutableStateFlow(initialSub)
    private val sort = MutableStateFlow(SortOrder.AZ)

    val state: StateFlow<ListState> = combine(
        sub.flatMapLatest { s -> repo.observeCategory(category, s).map { s to it } },
        sort,
    ) { (s, items), order ->
        ListState(category, s, order, items.sortedFor(order), SortOrder.optionsFor(category), loaded = true)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ListState(category, initialSub, SortOrder.AZ, emptyList(), SortOrder.optionsFor(category)),
    )

    fun selectSub(s: Subcategory?) { sub.value = s }
    fun setSort(o: SortOrder) { sort.value = o }
}
