package com.paulinwiki.covers

/** ISBN-10 ou ISBN-13 digitado na busca (com ou sem hífens). */
object Isbn {
    fun clean(text: String): String = text.filter { it.isDigit() || it == 'X' || it == 'x' }.uppercase()

    fun looksLike(text: String): Boolean {
        val t = text.trim()
        if (t.isEmpty() || t.any { !(it.isDigit() || it == '-' || it == ' ' || it == 'X' || it == 'x') }) return false
        return clean(t).length == 10 || clean(t).length == 13
    }
}

/**
 * BrasilAPI (brasilapi.com.br), sem chave: dados de livros publicados no Brasil, em português
 * (Câmara Brasileira do Livro, Mercado Editorial…). Só busca por ISBN.
 */
class BrasilApiIsbnSource : SingleRequestSource() {
    override val name = NAME

    override fun request(query: String) = CoverRequest("https://brasilapi.com.br/api/isbn/v1/${Isbn.clean(query)}")

    override suspend fun search(query: String, fetcher: HttpFetcher): List<CoverResult> = try {
        super.search(query, fetcher)
    } catch (e: HttpStatusException) {
        // ISBN que a base não conhece: só não há resultado.
        if (e.code == 404 || e.code == 400) emptyList() else throw e
    }

    override fun parse(body: String): List<CoverResult> {
        val j = parseJson(body)
        val isbn = j["isbn"].str() ?: return emptyList()
        val title = j["title"].str() ?: return emptyList()
        return listOf(
            CoverResult(
                imageUrl = j["cover_url"].str() ?: "https://covers.openlibrary.org/b/isbn/$isbn-L.jpg?default=false",
                title = listOfNotNull(title, j["subtitle"].str()).joinToString(": "),
                year = j["year"].str(),
                originalTitle = null,
                // A lista de autores inclui tradutores; o primeiro é o autor.
                creator = j["authors"].array().firstOrNull().str(),
                source = name,
                sourceId = isbn,
            ),
        )
    }

    companion object {
        const val NAME = "BrasilAPI"
    }
}
