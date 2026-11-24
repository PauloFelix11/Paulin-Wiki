package com.paulinwiki.covers

enum class TmdbKind(val path: String) { MOVIE("movie"), TV("tv") }

/** TMDB em pt-BR. Aceita a "API Key" (curta) ou o "Read Access Token" (longo). */
class TmdbSource(private val kind: TmdbKind, private val key: String) : SingleRequestSource() {
    companion object {
        /** Chave curta = "API Key" (parâmetro); longa = "Read Access Token" (cabeçalho Bearer). */
        fun authorize(url: String, key: String): CoverRequest =
            if (key.length > 40) CoverRequest(url, mapOf("Authorization" to "Bearer $key"))
            else CoverRequest("$url&api_key=${enc(key)}")
    }

    override val name = "TMDB"

    override fun request(query: String): CoverRequest =
        authorize("https://api.themoviedb.org/3/search/${kind.path}?query=${enc(query)}&language=pt-BR&include_adult=false", key)

    override fun parse(body: String): List<CoverResult> =
        parseJson(body)["results"].array().mapNotNull { r ->
            val poster = r["poster_path"].str() ?: return@mapNotNull null
            val isTv = kind == TmdbKind.TV
            CoverResult(
                imageUrl = "https://image.tmdb.org/t/p/w500$poster",
                title = (if (isTv) r["name"] else r["title"]).str() ?: return@mapNotNull null,
                year = yearOf((if (isTv) r["first_air_date"] else r["release_date"]).str()),
                originalTitle = (if (isTv) r["original_name"] else r["original_title"]).str(),
                creator = null,
                source = name,
                tmdbId = r["id"].long(),
                sourceId = r["id"].long()?.let { "${kind.path}:$it" },
            )
        }
}
