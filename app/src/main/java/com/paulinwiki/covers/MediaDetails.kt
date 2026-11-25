package com.paulinwiki.covers

import java.net.URLEncoder

/** Dados públicos de uma mídia, para preencher campos vazios. */
data class MediaDetails(
    val description: String? = null,
    val genre: String? = null,
    val creator: String? = null,
    val originalTitle: String? = null,
    val year: String? = null,
    val platform: String? = null,
)

private val yearRegex = Regex("""\d{4}""")
private fun yearIn(text: String?): String? = text?.let { yearRegex.find(it)?.value }

object DetailsParsers {
    private val entities = mapOf(
        "&amp;" to "&", "&quot;" to "\"", "&#39;" to "'", "&apos;" to "'",
        "&lt;" to "<", "&gt;" to ">", "&nbsp;" to " ",
    )

    /** HTML simples → texto: quebras de linha em <br> e </p>, sem tags, entidades decodificadas. */
    fun plainText(html: String): String {
        var t = html.replace(Regex("(?i)<br\\s*/?>|</p>"), "\n").replace(Regex("<[^>]+>"), "")
        entities.forEach { (k, v) -> t = t.replace(k, v) }
        return t.lines().map { it.replace(Regex("[ \\t]+"), " ").trim() }.filter { it.isNotEmpty() }.joinToString("\n")
    }

    private fun names(list: List<kotlinx.serialization.json.JsonElement>, key: String? = null): String? =
        list.mapNotNull { if (key == null) it.str() else it[key].str() }.joinToString(", ").ifBlank { null }

    fun tmdb(body: String, tv: Boolean): MediaDetails {
        val j = parseJson(body)
        val creator = if (tv) {
            names(j["created_by"].array(), "name")
        } else {
            names(j["credits"]["crew"].array().filter { it["job"].str() == "Director" }, "name")
        }
        return MediaDetails(
            description = j["overview"].str()?.let(::plainText),
            genre = names(j["genres"].array(), "name"),
            creator = creator,
            originalTitle = (if (tv) j["original_name"] else j["original_title"]).str(),
            year = yearIn((if (tv) j["first_air_date"] else j["release_date"]).str()),
        )
    }

    fun steam(body: String, appId: String): MediaDetails {
        val d = parseJson(body)[appId]["data"]
        val p = d["platforms"]
        val platforms = listOfNotNull(
            "Windows".takeIf { p["windows"].str() == "true" },
            "Mac".takeIf { p["mac"].str() == "true" },
            "Linux".takeIf { p["linux"].str() == "true" },
        ).joinToString(", ").ifBlank { null }
        return MediaDetails(
            description = d["short_description"].str()?.let(::plainText),
            genre = names(d["genres"].array(), "description"),
            creator = names(d["developers"].array()),
            year = yearIn(d["release_date"]["date"].str()),
            platform = platforms,
        )
    }

    /** RAWG: gêneros em português; a descrição é em inglês e fica de fora (como no TVmaze). */
    fun rawg(body: String): MediaDetails {
        val j = parseJson(body)
        return MediaDetails(
            originalTitle = j["name_original"].str() ?: j["name"].str(),
            genre = j["genres"].array().mapNotNull { it["name"].str()?.let(RawgSource::genrePt) }.joinToString(", ").ifBlank { null },
            creator = names(j["developers"].array(), "name"),
            year = yearIn(j["released"].str()),
            platform = j["platforms"].array().mapNotNull { it["platform"]["name"].str() }.joinToString(", ").ifBlank { null },
        )
    }

    /** BrasilAPI: sinopse da edição brasileira, em português. */
    fun brasilApi(body: String): MediaDetails {
        val j = parseJson(body)
        return MediaDetails(
            description = j["synopsis"].str()?.trim()?.let(::plainText),
            creator = j["authors"].array().firstOrNull().str(),
            year = yearIn(j["year"].str()),
            genre = j["subjects"].array().mapNotNull { it.str()?.trim() }.distinct().joinToString(", ").ifBlank { null },
        )
    }

    fun itunes(body: String): MediaDetails {
        val r = parseJson(body)["results"].array().firstOrNull()
        return MediaDetails(genre = r["primaryGenreName"].str(), creator = r["artistName"].str(), year = yearIn(r["releaseDate"].str()))
    }

    fun googleBooks(body: String): MediaDetails {
        val v = parseJson(body)["volumeInfo"]
        return MediaDetails(
            description = v["description"].str()?.let(::plainText),
            genre = names(v["categories"].array()),
            creator = names(v["authors"].array()),
            year = yearIn(v["publishedDate"].str()),
        )
    }

    fun openLibraryWork(body: String): MediaDetails {
        val j = parseJson(body)
        val raw = j["description"].str() ?: j["description"]["value"].str()
        return MediaDetails(description = raw?.replace("**", "")?.let(::plainText))
    }

    fun tvmaze(body: String): MediaDetails {
        val j = parseJson(body)
        // A sinopse do TVmaze é em inglês: fica de fora.
        return MediaDetails(genre = names(j["genres"].array()), year = yearIn(j["premiered"].str()))
    }

    fun wikipediaSummary(body: String): MediaDetails = MediaDetails(description = parseJson(body)["extract"].str())
}

/** Busca os detalhes do item escolhido na mesma fonte de onde ele veio. */
class DetailsFetcher(
    private val fetcher: HttpFetcher,
    private val rawgKey: suspend () -> String? = { null },
    private val tmdbKey: suspend () -> String?,
) {
    suspend fun details(result: CoverResult): MediaDetails? {
        val id = result.sourceId ?: return null
        return when (result.source) {
            "TMDB" -> {
                val key = tmdbKey()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
                val (kind, tmdbId) = id.split(":", limit = 2).takeIf { it.size == 2 } ?: return null
                val url = "https://api.themoviedb.org/3/$kind/$tmdbId?language=pt-BR&append_to_response=credits"
                DetailsParsers.tmdb(fetcher.get(TmdbSource.authorize(url, key)), tv = kind == "tv")
            }
            "Steam" -> DetailsParsers.steam(
                fetcher.get(CoverRequest("https://store.steampowered.com/api/appdetails?appids=$id&l=brazilian&cc=BR")), id,
            )
            RawgSource.NAME -> {
                val key = rawgKey()?.trim()?.takeIf { it.isNotEmpty() } ?: return null
                DetailsParsers.rawg(fetcher.get(CoverRequest("https://api.rawg.io/api/games/${enc(id)}?key=${enc(key)}")))
            }
            BrasilApiIsbnSource.NAME -> DetailsParsers.brasilApi(fetcher.get(CoverRequest("https://brasilapi.com.br/api/isbn/v1/${enc(id)}")))
            "iTunes" -> DetailsParsers.itunes(fetcher.get(CoverRequest("https://itunes.apple.com/lookup?id=$id&country=BR")))
            "Google Books" -> DetailsParsers.googleBooks(fetcher.get(CoverRequest("https://www.googleapis.com/books/v1/volumes/$id")))
            "Open Library" -> DetailsParsers.openLibraryWork(fetcher.get(CoverRequest("https://openlibrary.org$id.json")))
            "TVmaze" -> DetailsParsers.tvmaze(fetcher.get(CoverRequest("https://api.tvmaze.com/shows/$id")))
            "Wikipédia" -> {
                if (!id.startsWith("pt:")) return null
                val title = URLEncoder.encode(id.removePrefix("pt:").replace(' ', '_'), "UTF-8")
                DetailsParsers.wikipediaSummary(fetcher.get(CoverRequest("https://pt.wikipedia.org/api/rest_v1/page/summary/$title")))
            }
            else -> null
        }
    }
}
