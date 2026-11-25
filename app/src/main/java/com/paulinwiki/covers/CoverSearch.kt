package com.paulinwiki.covers

import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay

data class CoverSearchResult(
    val results: List<CoverResult>,
    val failures: List<SourceFailure>,
    val sources: List<String> = emptyList(),
) {
    val failedSources: List<String> get() = failures.map { it.source }
    val allFailed: Boolean get() = sources.isNotEmpty() && failures.size == sources.size
    val offline: Boolean get() = failures.isNotEmpty() && failures.all { it.kind == FailureKind.OFFLINE }
}

/** Consulta, em paralelo, as fontes de capa do tipo de mídia. Uma fonte com erro não derruba as outras. */
class CoverSearch(
    private val fetcher: HttpFetcher,
    private val retryDelay: suspend (Long) -> Unit = { delay(it * 1000) },
    private val rawgKey: suspend () -> String? = { null },
    private val tmdbKey: suspend () -> String?,
) {
    /**
     * Jogos: com a chave da RAWG, ela substitui a Steam. A busca só mostra os resultados quando
     * todas as fontes respondem, e a Steam pode demorar muito em algumas redes.
     */
    fun sourcesFor(sub: Subcategory, tmdbKey: String?, rawgKey: String? = null, query: String = ""): List<CoverSource> {
        val key = tmdbKey?.trim()?.takeIf { it.isNotEmpty() }
        val rawg = rawgKey?.trim()?.takeIf { it.isNotEmpty() }
        return when (sub) {
            Subcategory.FILME -> listOfNotNull(key?.let { TmdbSource(TmdbKind.MOVIE, it) }, WikipediaSource(WikiKind.FILM))
            Subcategory.SERIE -> listOfNotNull(key?.let { TmdbSource(TmdbKind.TV, it) }, TvMazeSource(), WikipediaSource(WikiKind.TV))
            Subcategory.JOGO ->
                if (rawg != null) listOf(RawgSource(rawg), WikipediaSource(WikiKind.GAME)) else listOf(WikipediaSource(WikiKind.GAME), SteamSource())
            Subcategory.ALBUM -> listOf(ItunesSource(), WikipediaSource(WikiKind.ALBUM))
            // Livros: a Wikipédia em português traz resumos em português; com um ISBN, a BrasilAPI
            // traz os dados da edição brasileira (e a busca por nome na Wikipédia não ajudaria).
            Subcategory.LIVRO ->
                if (Isbn.looksLike(query)) listOf(BrasilApiIsbnSource(), GoogleBooksSource(), OpenLibrarySource())
                else listOf(GoogleBooksSource(), WikipediaSource(WikiKind.BOOK), OpenLibrarySource())
            else -> emptyList()
        }
    }

    suspend fun search(sub: Subcategory, query: String): CoverSearchResult = coroutineScope {
        val sources = sourcesFor(sub, tmdbKey(), if (sub == Subcategory.JOGO) rawgKey() else null, query)
        val outcomes = sources.map { source -> async { searchWithRetry(source, query) } }.awaitAll()
        val results = outcomes.flatMap { it.first }.distinctBy { it.imageUrl }
        val failures = outcomes.mapNotNull { it.second }
        CoverSearchResult(results, failures, sources.map { it.name })
    }

    /** Tenta a fonte; se ela demorou ou pediu para esperar pouco (≤ 3 s), tenta mais uma vez. */
    private suspend fun searchWithRetry(source: CoverSource, query: String): Pair<List<CoverResult>, SourceFailure?> {
        var lastFailure: SourceFailure? = null
        repeat(2) { attempt ->
            try {
                return source.search(query, fetcher) to null
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val failure = classify(source.name, e)
                lastFailure = failure
                val wait = when {
                    failure.kind == FailureKind.DEMOROU -> 1L
                    failure.kind == FailureKind.LIMITE && (failure.retryAfterSeconds ?: Long.MAX_VALUE) <= 3 -> failure.retryAfterSeconds!!
                    else -> return emptyList<CoverResult>() to failure
                }
                if (attempt == 0) retryDelay(wait)
            }
        }
        return emptyList<CoverResult>() to lastFailure
    }
}
