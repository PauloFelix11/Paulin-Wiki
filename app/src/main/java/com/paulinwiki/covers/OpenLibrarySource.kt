package com.paulinwiki.covers

/** Open Library, sem chave. */
class OpenLibrarySource : SingleRequestSource() {
    override val name = "Open Library"

    override fun request(query: String) = CoverRequest(
        "https://openlibrary.org/search.json?q=${enc(query)}&fields=key,title,author_name,first_publish_year,cover_i&limit=12",
    )

    override fun parse(body: String): List<CoverResult> =
        parseJson(body)["docs"].array().mapNotNull { doc ->
            val cover = doc["cover_i"].long() ?: return@mapNotNull null
            CoverResult(
                imageUrl = "https://covers.openlibrary.org/b/id/$cover-L.jpg",
                title = doc["title"].str() ?: return@mapNotNull null,
                year = doc["first_publish_year"].str(),
                originalTitle = null,
                creator = doc["author_name"].array().mapNotNull { it.str() }.joinToString(", ").ifBlank { null },
                source = name,
                sourceId = doc["key"].str(),
            )
        }
}
