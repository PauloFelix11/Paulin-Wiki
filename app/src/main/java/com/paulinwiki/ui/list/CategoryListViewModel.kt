package com.paulinwiki.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.GroupIntro
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Genres
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.domain.folded
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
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
    /** Gêneros usados no tipo escolhido (só Jogos e Álbuns); vazio nos outros. */
    val genres: List<String> = emptyList(),
    val genre: String? = null,
    val favoritesOnly: Boolean = false,
    /** A página de Paulo (só em Pessoas): fica num cartão próprio, fora da grade. */
    val owner: ArticleSummary? = null,
    /** O grupo escolhido tem apresentação (IFTM, UFU, Obramax, Band)? */
    val introAvailable: Boolean = false,
    val intro: GroupIntro? = null,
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
    initialGenre: String? = null,
) : ViewModel() {
    private val sub = MutableStateFlow(initialSub)
    private val sort = MutableStateFlow(SortOrder.AZ)
    private val genre = MutableStateFlow(initialGenre?.takeIf { Genres.appliesTo(initialSub) })
    private val favoritesOnly = MutableStateFlow(false)

    private val owner = if (category == Category.PESSOA) {
        repo.observeCategory(Category.PESSOA, null).map { list -> list.firstOrNull { it.isOwner } }
    } else {
        flowOf(null)
    }

    private val intro = sub.flatMapLatest { s -> if (s?.hasIntro == true) repo.observeGroupIntro(s) else flowOf(null) }

    val state: StateFlow<ListState> = combine(
        sub.flatMapLatest { s -> repo.observeCategory(category, s).map { s to it } },
        combine(sort, genre, favoritesOnly) { o, g, f -> Triple(o, g, f) },
        owner,
        intro,
    ) { (s, all), (order, g, favs), ownerPage, groupIntro ->
        val items = all.filterNot { it.isOwner }
        val genres = if (Genres.appliesTo(s)) Genres.collect(items.map { it.genres.joinToString(", ") }) else emptyList()
        val chosen = g?.takeIf { Genres.appliesTo(s) }
        val shown = items
            .filter { chosen == null || it.genres.any { x -> x.folded() == chosen.folded() } }
            .filter { !favs || it.favorite }
        ListState(
            category, s, order, shown.sortedFor(order), SortOrder.optionsFor(category), loaded = true,
            genres = genres, genre = chosen, favoritesOnly = favs, owner = ownerPage,
            introAvailable = s?.hasIntro == true, intro = groupIntro?.takeIf { s?.hasIntro == true },
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        ListState(category, initialSub, SortOrder.AZ, emptyList(), SortOrder.optionsFor(category)),
    )

    fun selectSub(s: Subcategory?) {
        if (s != sub.value) genre.value = null
        sub.value = s
    }

    fun setFavoritesOnly(on: Boolean) { favoritesOnly.value = on }

    /** null = todos os gêneros. */
    fun selectGenre(g: String?) { genre.value = g }
    fun setSort(o: SortOrder) { sort.value = o }
}
