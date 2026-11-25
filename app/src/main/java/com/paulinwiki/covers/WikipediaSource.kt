package com.paulinwiki.covers

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

enum class WikiKind(val ptTemplate: String, val enTemplate: String) {
    FILM("Info/Filme", "Infobox film"),
    TV("Info/Televisão", "Infobox television"),
    GAME("Info/Jogo eletrônico", "Infobox video game"),
    ALBUM("Info/Álbum", "Infobox album"),
    BOOK("Info/Livro", "Infobox book"),
}

/**
 * Wikipédia, sem chave. Busca o título em português na Wikipédia pt (que não hospeda pôsteres),
 * segue o link para a página em inglês e pega a imagem principal de lá (pilicense=any inclui
 * pôsteres e capas). Em paralelo, busca o mesmo texto direto na Wikipédia em inglês.
 */
class WikipediaSource(private val kind: WikiKind) : CoverSource {
    override val name = "Wikipédia"

    private data class EnPage(val title: String, val image: String?, val description: String?, val index: Int)

    private fun ptSearch(q: String) = CoverRequest(
        "https://pt.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search" +
            "&gsrsearch=${enc("hastemplate:\"${kind.ptTemplate}\" $q")}&gsrlimit=6&prop=langlinks&lllang=en",
    )

    private fun enSearch(q: String) = CoverRequest(
        "https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2&generator=search" +
            "&gsrsearch=${enc("hastemplate:\"${kind.enTemplate}\" $q")}&gsrlimit=6" +
            "&prop=pageimages%7Cdescription&piprop=original&pilicense=any",
    )

    private fun enTitles(titles: List<String>) = CoverRequest(
        "https://en.wikipedia.org/w/api.php?action=query&format=json&formatversion=2" +
            "&titles=${enc(titles.joinToString("|"))}&prop=pageimages%7Cdescription&piprop=original&pilicense=any",
    )

    private fun pages(body: String) = parseJson(body)["query"]["pages"].array()

    private fun parseEn(body: String): List<EnPage> = pages(body).mapIndexedNotNull { i, p ->
        val title = p["title"].str() ?: return@mapIndexedNotNull null
        EnPage(title, p["original"]["source"].str(), p["description"].str(), p["index"].str()?.toIntOrNull() ?: i)
    }.sortedBy { it.index }

    private fun EnPage.toResult(displayTitle: String, sourceId: String): CoverResult? {
        val img = image ?: return null
        val (year, creator) = yearAndCreator(description)
        return CoverResult(img, cleanTitle(displayTitle), year, null, creator, name, sourceId = sourceId)
    }

    override suspend fun search(query: String, fetcher: HttpFetcher): List<CoverResult> = coroutineScope {
        val ptMatches = async {
            runCatching {
                val matches = pages(fetcher.get(ptSearch(query)))
                    .sortedBy { it["index"].str()?.toIntOrNull() ?: Int.MAX_VALUE }
                    .mapNotNull { p ->
                        val pt = p["title"].str() ?: return@mapNotNull null
                        val en = p["langlinks"].array().firstOrNull()?.get("title").str() ?: return@mapNotNull null
                        pt to en
                    }
                if (matches.isEmpty()) return@runCatching emptyList()
                val byTitle = parseEn(fetcher.get(enTitles(matches.map { it.second }))).associateBy { it.title }
                matches.mapNotNull { (pt, en) -> byTitle[en]?.toResult(pt, "pt:$pt") }
            }
        }
        val enMatches = async {
            runCatching { parseEn(fetcher.get(enSearch(query))).mapNotNull { it.toResult(it.title, "en:${it.title}") } }
        }
        val a = ptMatches.await()
        val b = enMatches.await()
        if (a.isFailure && b.isFailure) throw a.exceptionOrNull()!!
        a.getOrDefault(emptyList()) + b.getOrDefault(emptyList())
    }

    companion object {
        private val yearRegex = Regex("""\b(1[89]\d{2}|20\d{2})\b""")
        private val disambiguation = Regex("""\s*\([^)]*\)$""")

        fun yearAndCreator(description: String?): Pair<String?, String?> {
            if (description == null) return null to null
            val year = yearRegex.find(description)?.value
            val creator = description.substringAfter(" by ", "").trim().ifBlank { null }
            return year to creator
        }

        fun cleanTitle(title: String): String = title.replace(disambiguation, "").trim()
    }
}
