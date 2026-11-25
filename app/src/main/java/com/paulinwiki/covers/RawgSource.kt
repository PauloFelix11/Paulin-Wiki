package com.paulinwiki.covers

/**
 * RAWG (rawg.io): base aberta com mais de 500 mil jogos. Precisa de uma chave grátis
 * (Configurações). Os termos pedem citar a RAWG com link onde os dados aparecem.
 * A imagem é a arte principal do jogo (larga), recortada como capa no app.
 */
class RawgSource(private val key: String) : SingleRequestSource() {
    override val name = NAME

    override fun request(query: String) =
        CoverRequest("https://api.rawg.io/api/games?key=${enc(key)}&search=${enc(query)}&page_size=12&search_precise=true")

    override fun parse(body: String): List<CoverResult> =
        parseJson(body)["results"].array().mapNotNull { g ->
            CoverResult(
                imageUrl = g["background_image"].str() ?: return@mapNotNull null,
                title = g["name"].str() ?: return@mapNotNull null,
                year = yearOf(g["released"].str()),
                originalTitle = null,
                creator = null,
                source = name,
                sourceId = g["id"].long()?.toString(),
            )
        }

    companion object {
        const val NAME = "RAWG"
        const val SITE = "https://rawg.io"

        /** Os 19 gêneros da RAWG em português. Um gênero novo fica como veio. */
        private val GENRES_PT = mapOf(
            "action" to "Ação", "adventure" to "Aventura", "rpg" to "RPG", "shooter" to "Tiro",
            "strategy" to "Estratégia", "puzzle" to "Quebra-cabeça", "racing" to "Corrida", "sports" to "Esportes",
            "simulation" to "Simulação", "platformer" to "Plataforma", "fighting" to "Luta", "family" to "Família",
            "board games" to "Jogos de tabuleiro", "educational" to "Educativo", "card" to "Cartas", "casual" to "Casual",
            "indie" to "Indie", "arcade" to "Arcade", "massively multiplayer" to "MMO",
        )

        fun genrePt(name: String): String = GENRES_PT[name.trim().lowercase()] ?: name.trim()
    }
}
