package com.paulinwiki.covers

/** TVmaze: séries, sem chave. */
class TvMazeSource : SingleRequestSource() {
    override val name = "TVmaze"

    override fun request(query: String) = CoverRequest("https://api.tvmaze.com/search/shows?q=${enc(query)}")

    override fun parse(body: String): List<CoverResult> =
        parseJson(body).array().mapNotNull { item ->
            val show = item["show"]
            val image = show["image"]["original"].str() ?: show["image"]["medium"].str() ?: return@mapNotNull null
            CoverResult(
                imageUrl = image,
                title = show["name"].str() ?: return@mapNotNull null,
                year = yearOf(show["premiered"].str()),
                originalTitle = null,
                creator = null,
                source = name,
                sourceId = show["id"].str(),
            )
        }
}
