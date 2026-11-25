package com.paulinwiki.domain

import com.paulinwiki.domain.Subcategory.ALBUM
import com.paulinwiki.domain.Subcategory.FILME
import com.paulinwiki.domain.Subcategory.JOGO
import com.paulinwiki.domain.Subcategory.LIVRO
import com.paulinwiki.domain.Subcategory.SERIE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InfoLinksTest {
    @Test fun filmSites() = assertEquals(
        listOf("TMDB", "Filmow", "AdoroCinema", "Letterboxd", "Wikipédia"),
        InfoLinks.forMedia(FILME, "Cidade de Deus", null).map { it.site },
    )

    @Test fun tmdbSearchUrlInPortuguese() = assertEquals(
        "https://www.themoviedb.org/search/movie?query=Cidade+de+Deus&language=pt-BR",
        InfoLinks.forMedia(FILME, "Cidade de Deus", null)[0].url,
    )

    @Test fun tmdbDirectLinkWhenIdKnown() {
        assertEquals("https://www.themoviedb.org/movie/598?language=pt-BR", InfoLinks.forMedia(FILME, "Cidade de Deus", 598)[0].url)
        assertEquals("https://www.themoviedb.org/tv/1399?language=pt-BR", InfoLinks.forMedia(SERIE, "x", 1399)[0].url)
    }

    @Test fun otherTypesSites() {
        assertEquals(listOf("TMDB", "Filmow", "AdoroCinema", "Wikipédia"), InfoLinks.forMedia(SERIE, "x", null).map { it.site })
        assertEquals(listOf("RAWG", "Wikipédia", "Metacritic", "HowLongToBeat", "IGDB"), InfoLinks.forMedia(JOGO, "x", null).map { it.site })
        assertEquals(listOf("Last.fm", "Wikipédia", "Discogs", "Genius"), InfoLinks.forMedia(ALBUM, "x", null).map { it.site })
        assertEquals(listOf("Skoob", "Goodreads", "Google Livros", "Wikipédia"), InfoLinks.forMedia(LIVRO, "x", null).map { it.site })
    }

    @Test fun titleIsUrlEncodedEverywhere() {
        val encodedPlus = "A%C3%A7%C3%A3o+%26+Rea%C3%A7%C3%A3o"
        val encodedSpace = "A%C3%A7%C3%A3o%20%26%20Rea%C3%A7%C3%A3o"
        for (sub in Subcategory.of(Category.MIDIA)) {
            InfoLinks.forMedia(sub, "Ação & Reação", null).forEach {
                assertTrue("${it.site}: ${it.url}", encodedPlus in it.url || encodedSpace in it.url)
            }
        }
    }

    @Test fun allUrlsAreHttps() {
        for (sub in Subcategory.of(Category.MIDIA)) {
            assertTrue(InfoLinks.forMedia(sub, "x", null).all { it.url.startsWith("https://") })
        }
    }

    @Test fun imageSearchForBook() = assertEquals(
        "https://www.google.com/search?tbm=isch&q=Dom+Casmurro+capa+do+livro",
        InfoLinks.imageSearch(LIVRO, "Dom Casmurro"),
    )

    @Test fun imageSearchForFilm() = assertEquals(
        "https://www.google.com/search?tbm=isch&q=Cidade+de+Deus+poster",
        InfoLinks.imageSearch(FILME, "Cidade de Deus"),
    )

    @Test fun mapsUsesGeoQuery() = assertEquals(
        "geo:0,0?q=Rua+A%2C+10%2C+Uberaba",
        InfoLinks.maps("Rua A, 10, Uberaba"),
    )
}
