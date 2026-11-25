package com.paulinwiki.ui.article

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.ArticleFull
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.MediaLabels
import com.paulinwiki.domain.OwnerFields
import com.paulinwiki.domain.PetFields
import com.paulinwiki.domain.StoryFields
import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.launch
import com.paulinwiki.ui.isHttpUrl
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class ArticleState(
    val full: ArticleFull,
    val linkedPeople: List<ArticleSummary>,
    val appearances: List<ArticleSummary>,
    val childPlaces: List<ArticleSummary>,
    val trail: List<ArticleSummary>,
    val sections: List<String>,
    val mentionTargets: List<ArticleSummary> = emptyList(),
    val mentionedIn: List<ArticleSummary> = emptyList(),
    /** Só na página de Paulo: mídias marcadas com ★, por tipo. */
    val favoriteMedia: Map<Subcategory, List<ArticleSummary>> = emptyMap(),
)

object Sections {
    const val DESCRICAO = "Descrição"
    const val DESCRICAO_GERAL = "Descrição geral"
    const val SINOPSE = "Sinopse"
    const val SENTIMENTOS = "Sentimentos"
    const val CURIOSIDADES = "Curiosidades"
    const val GALERIA = "Galeria"
    const val APARICOES = "Aparições"
    const val LUGARES_AQUI = "Lugares aqui"
    const val EXPERIENCIA = "Minha experiência"
    const val SAIBA_MAIS = "Saiba mais"
    const val MENCIONADO_EM = "Mencionado em"
    const val QUEM_EU_SOU = "Quem eu sou"
    const val AUTOAVALIACAO = "Autoavaliação"
    const val PESSOAS_FAVORITAS = "Pessoas favoritas"
    const val MIDIAS_FAVORITAS = "Mídias favoritas"
    const val ANOTACOES = "Anotações"
    const val APRESENTACAO = "Apresentação"
    const val RESUMO = "Resumo"
    const val PERSONAGENS = "Personagens"
}

/** Seções que aparecem na leitura, em ordem. Seções vazias ficam de fora. */
fun sectionsFor(
    full: ArticleFull,
    linkedPeople: List<ArticleSummary>,
    appearances: List<ArticleSummary>,
    childPlaces: List<ArticleSummary>,
    mentionedIn: List<ArticleSummary> = emptyList(),
    favoriteMedia: Map<Subcategory, List<ArticleSummary>> = emptyMap(),
): List<String> {
    val a = full.article
    val sub = full.subcategoryList.firstOrNull()
    val mentioned = listOfNotNull(Sections.MENCIONADO_EM.takeIf { mentionedIn.isNotEmpty() })
    val gallery = full.gallery.isNotEmpty() || isHttpUrl(a.googlePhotosUrl)
    val common = listOfNotNull(
        Sections.SENTIMENTOS.takeIf { a.feelings.isNotBlank() },
        Sections.CURIOSIDADES.takeIf { a.trivia.isNotBlank() },
    )
    if (a.isOwner) {
        val x = a.extras
        return listOfNotNull(
            Sections.QUEM_EU_SOU.takeIf { a.description.isNotBlank() },
            Sections.AUTOAVALIACAO.takeIf { OwnerFields.selfAssessment.any { !x[it.key].isNullOrBlank() } },
            Sections.PESSOAS_FAVORITAS.takeIf { !x[OwnerFields.favoritePeople.key].isNullOrBlank() },
            Sections.MIDIAS_FAVORITAS.takeIf {
                OwnerFields.favoriteMedia.any { !x[it.key].isNullOrBlank() } || favoriteMedia.values.any { it.isNotEmpty() }
            },
            Sections.ANOTACOES.takeIf { !x[OwnerFields.notes.key].isNullOrBlank() },
            Sections.CURIOSIDADES.takeIf { a.trivia.isNotBlank() },
            Sections.GALERIA.takeIf { gallery },
            Sections.MENCIONADO_EM.takeIf { mentionedIn.isNotEmpty() },
        )
    }
    if (a.category == Category.PET) {
        // A galeria dos pets é o carrossel do topo: não vira seção.
        return listOfNotNull(Sections.APRESENTACAO.takeIf { a.description.isNotBlank() }) +
            PetFields.texts.filter { !a.extras[it.key].isNullOrBlank() }.map { it.label } +
            listOfNotNull(Sections.MENCIONADO_EM.takeIf { mentionedIn.isNotEmpty() })
    }
    if (a.category == Category.STORY) {
        return listOfNotNull(
            Sections.RESUMO.takeIf { a.description.isNotBlank() },
            Sections.PERSONAGENS.takeIf { a.characters.any { it.name.isNotBlank() } },
        ) + StoryFields.texts.filter { !a.extras[it.key].isNullOrBlank() }.map { it.label } +
            listOfNotNull(Sections.MENCIONADO_EM.takeIf { mentionedIn.isNotEmpty() })
    }
    return when (a.category) {
        Category.PET, Category.STORY -> emptyList()
        Category.PESSOA -> listOfNotNull(Sections.DESCRICAO.takeIf { a.description.isNotBlank() }) + common + listOfNotNull(
            Sections.GALERIA.takeIf { gallery },
            Sections.APARICOES.takeIf { appearances.isNotEmpty() },
        ) + mentioned
        Category.LUGAR -> listOfNotNull(Sections.DESCRICAO_GERAL.takeIf { a.description.isNotBlank() }) + common + listOfNotNull(
            Sections.GALERIA.takeIf { gallery },
            Sections.LUGARES_AQUI.takeIf { childPlaces.isNotEmpty() },
        ) + mentioned
        Category.MIDIA -> listOfNotNull(
            Sections.SINOPSE.takeIf { a.description.isNotBlank() && MediaLabels.hasSynopsis(sub) },
        ) + common + listOfNotNull(
            Sections.EXPERIENCIA.takeIf {
                a.favorites.isNotBlank() || (a.favoriteMoment.isNotBlank() && MediaLabels.hasMoment(sub)) || linkedPeople.isNotEmpty()
            },
        ) + mentioned + Sections.SAIBA_MAIS
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
fun articleStateFlow(repo: WikiRepository, id: Long): Flow<ArticleState?> =
    repo.observeArticle(id).flatMapLatest { full ->
        if (full == null) {
            flowOf(null)
        } else {
            val favoriteMedia = if (full.article.isOwner) {
                repo.observeCategory(Category.MIDIA, null).map { list ->
                    OwnerFields.favoriteMedia.mapNotNull { f -> f.sub }.associateWith { s -> list.filter { it.favorite && s in it.subcategories } }
                }
            } else {
                flowOf(emptyMap())
            }
            combine(
                combine(repo.observeLinkedPeople(id), repo.observeAppearances(id), repo.observeChildPlaces(id)) { a, b, c -> Triple(a, b, c) },
                repo.observeMentionTargets(id),
                repo.observeMentionedIn(id),
                favoriteMedia,
            ) { (linked, appearances, children), targets, mentionedIn, favMedia ->
                val trail = if (full.article.category == Category.LUGAR) repo.placeTrail(id) else emptyList()
                ArticleState(
                    full, linked, appearances, children, trail,
                    sectionsFor(full, linked, appearances, children, mentionedIn, favMedia),
                    mentionTargets = targets,
                    mentionedIn = mentionedIn,
                    favoriteMedia = favMedia,
                )
            }
        }
    }

class ArticleViewModel(
    private val repo: WikiRepository,
    private val id: Long,
    val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    val state: StateFlow<ArticleState?> =
        articleStateFlow(repo, id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** true quando a página não existe (foi apagada, ou o link é antigo). */
    val missing: StateFlow<Boolean> =
        repo.observeArticle(id).map { it == null }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    suspend fun delete() = repo.delete(id)

    fun setFavorite(on: Boolean) {
        viewModelScope.launch { repo.setFavorite(id, on) }
    }
}
