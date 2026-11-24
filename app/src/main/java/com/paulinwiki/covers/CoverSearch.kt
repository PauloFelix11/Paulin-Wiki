package com.paulinwiki.covers

import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

data class CoverSearchResult(
    val results: List<CoverResult>,
    val failedSources: List<String>,
    val sources: List<String> = emptyList(),
) {
    val allFailed: Boolean get() = sources.isNotEmpty() && failedSources.size == sources.size
}

/** Consulta, em paralelo, as fontes de capa do tipo de mídia. Uma fonte com erro não derruba as outras. */
class CoverSearch(
    private val fetcher: HttpFetcher,
    private val tmdbKey: suspend () -> String?,
) {
    fun sourcesFor(sub: Subcategory, tmdbKey: String?): List<CoverSource> {
        val key = tmdbKey?.trim()?.takeIf { it.isNotEmpty() }
        return when (sub) {
            Subcategory.FILME -> listOfNotNull(key?.let { TmdbSource(TmdbKind.MOVIE, it) }, WikipediaSource(WikiKind.FILM))
            Subcategory.SERIE -> listOfNotNull(key?.let { TmdbSource(TmdbKind.TV, it) }, TvMazeSource(), WikipediaSource(WikiKind.TV))
            Subcategory.JOGO -> listOf(WikipediaSource(WikiKind.GAME), SteamSource())
            Subcategory.ALBUM -> listOf(ItunesSource(), WikipediaSource(WikiKind.ALBUM))
            Subcategory.LIVRO -> listOf(GoogleBooksSource(), OpenLibrarySource())
            else -> emptyList()
        }
    }

    suspend fun search(sub: Subcategory, query: String): CoverSearchResult = coroutineScope {
        val sources = sourcesFor(sub, tmdbKey())
        val outcomes = sources.map { source ->
            async { source.name to runCatching { source.search(query, fetcher) } }
        }.awaitAll()
        val results = outcomes.flatMap { it.second.getOrDefault(emptyList()) }.distinctBy { it.imageUrl }
        val failed = outcomes.filter { it.second.isFailure }.map { it.first }
        CoverSearchResult(results, failed, sources.map { it.name })
    }
}
