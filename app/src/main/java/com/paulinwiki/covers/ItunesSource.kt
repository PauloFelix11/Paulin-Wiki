package com.paulinwiki.covers

/** Loja brasileira do iTunes: álbuns, sem chave. */
class ItunesSource : SingleRequestSource() {
    override val name = "iTunes"

    override fun request(query: String) =
        CoverRequest("https://itunes.apple.com/search?term=${enc(query)}&country=BR&media=music&entity=album&limit=12")

    override fun parse(body: String): List<CoverResult> =
        parseJson(body)["results"].array().mapNotNull { r ->
            val art = r["artworkUrl100"].str() ?: return@mapNotNull null
            CoverResult(
                imageUrl = art.replace("100x100bb", "600x600bb"),
                title = r["collectionName"].str() ?: return@mapNotNull null,
                year = yearOf(r["releaseDate"].str()),
                originalTitle = null,
                creator = r["artistName"].str(),
                source = name,
                sourceId = r["collectionId"].str(),
            )
        }
}
