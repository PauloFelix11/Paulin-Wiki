package com.paulinwiki.domain

import java.net.URLEncoder

data class InfoLink(val site: String, val url: String)

/** Links para sites de informação, busca de imagens e mapas. */
object InfoLinks {
    private fun enc(text: String): String = URLEncoder.encode(text.trim(), "UTF-8")

    private fun wikipedia(q: String) = InfoLink("Wikipédia", "https://pt.wikipedia.org/w/index.php?search=$q")

    private fun tmdb(kind: String, q: String, id: Long?) = InfoLink(
        "TMDB",
        if (id != null) "https://www.themoviedb.org/$kind/$id?language=pt-BR"
        else "https://www.themoviedb.org/search/$kind?query=$q&language=pt-BR",
    )

    fun forMedia(s: Subcategory, title: String, tmdbId: Long?): List<InfoLink> {
        val q = enc(title)
        return when (s) {
            Subcategory.FILME -> listOf(
                tmdb("movie", q, tmdbId),
                InfoLink("Filmow", "https://filmow.com/buscar/?q=$q"),
                InfoLink("AdoroCinema", "https://www.adorocinema.com/pesquisar/?q=$q"),
                InfoLink("Letterboxd", "https://letterboxd.com/search/films/$q/"),
                wikipedia(q),
            )
            Subcategory.SERIE -> listOf(
                tmdb("tv", q, tmdbId),
                InfoLink("Filmow", "https://filmow.com/buscar/?q=$q"),
                InfoLink("AdoroCinema", "https://www.adorocinema.com/pesquisar/?q=$q"),
                wikipedia(q),
            )
            Subcategory.JOGO -> listOf(
                InfoLink("RAWG", "https://rawg.io/search?query=$q"),
                wikipedia(q),
                InfoLink("Metacritic", "https://www.metacritic.com/search/$q/?category=13"),
                InfoLink("HowLongToBeat", "https://howlongtobeat.com/?q=$q"),
                InfoLink("IGDB", "https://www.igdb.com/search?q=$q"),
            )
            Subcategory.ALBUM -> listOf(
                InfoLink("Last.fm", "https://www.last.fm/pt/search/albums?q=$q"),
                wikipedia(q),
                InfoLink("Discogs", "https://www.discogs.com/search/?q=$q&type=master"),
                InfoLink("Genius", "https://genius.com/search?q=$q"),
            )
            Subcategory.LIVRO -> listOf(
                InfoLink("Skoob", "https://www.google.com/search?q=site%3Askoob.com.br+$q"),
                InfoLink("Goodreads", "https://www.goodreads.com/search?q=$q"),
                InfoLink("Google Livros", "https://www.google.com/search?tbm=bks&q=$q"),
                wikipedia(q),
            )
            else -> emptyList()
        }
    }

    /** Fotos do lugar de um grupo (ex.: "IFTM campus Uberaba"). */
    fun groupImageSearch(group: String, extra: String): String =
        "https://www.google.com/search?tbm=isch&q=" + enc("$group ${extra.trim().ifEmpty { "fachada" }}")

    fun imageSearch(s: Subcategory, title: String): String {
        val suffix = when (s) {
            Subcategory.FILME -> "poster"
            Subcategory.SERIE -> "poster série"
            Subcategory.JOGO -> "capa jogo"
            Subcategory.ALBUM -> "capa do álbum"
            Subcategory.LIVRO -> "capa do livro"
            else -> ""
        }
        return "https://www.google.com/search?tbm=isch&q=" + enc("${title.trim()} $suffix")
    }

    fun maps(address: String): String = "geo:0,0?q=" + enc(address)
}
