package com.paulinwiki.covers

/** Google Books, sem chave. */
class GoogleBooksSource : SingleRequestSource() {
    override val name = "Google Books"

    override fun request(query: String) =
        CoverRequest("https://www.googleapis.com/books/v1/volumes?q=${enc(query)}&maxResults=12&printType=books")

    override fun parse(body: String): List<CoverResult> =
        parseJson(body)["items"].array().mapNotNull { item ->
            val info = item["volumeInfo"]
            val thumb = info["imageLinks"]["thumbnail"].str() ?: info["imageLinks"]["smallThumbnail"].str()
                ?: return@mapNotNull null
            CoverResult(
                imageUrl = thumb.replace("http://", "https://").replace("&edge=curl", ""),
                title = info["title"].str() ?: return@mapNotNull null,
                year = yearOf(info["publishedDate"].str()),
                originalTitle = null,
                creator = info["authors"].array().mapNotNull { it.str() }.joinToString(", ").ifBlank { null },
                source = name,
                sourceId = item["id"].str(),
            )
        }
}
