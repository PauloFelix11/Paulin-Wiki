package com.paulinwiki.covers

/** Loja Steam (jogos de PC), sem chave. Usa a capa vertical da biblioteca. */
class SteamSource : SingleRequestSource() {
    override val name = "Steam"

    override fun request(query: String) =
        CoverRequest("https://store.steampowered.com/api/storesearch/?term=${enc(query)}&l=brazilian&cc=BR")

    override fun parse(body: String): List<CoverResult> =
        parseJson(body)["items"].array().mapNotNull { item ->
            val id = item["id"].long() ?: return@mapNotNull null
            CoverResult(
                imageUrl = "https://cdn.cloudflare.steamstatic.com/steam/apps/$id/library_600x900.jpg",
                title = item["name"].str() ?: return@mapNotNull null,
                year = null,
                originalTitle = null,
                creator = null,
                source = name,
                sourceId = id.toString(),
            )
        }
}
