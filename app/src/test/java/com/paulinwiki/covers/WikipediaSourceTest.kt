package com.paulinwiki.covers

import java.io.IOException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WikipediaSourceTest {
    private val ok = FakeFetcher(
        listOf(
            "pt.wikipedia.org" to "wikipedia_pt_film.json",
            "titles=" to "wikipedia_en_titles.json",
            "en.wikipedia.org" to "wikipedia_en_search.json",
        ),
    )

    @Test fun requestsUseTemplatesAndNonFreeImages() = runTest {
        WikipediaSource(WikiKind.FILM).search("Interestelar", ok)
        val pt = ok.requests.first { "pt.wikipedia.org" in it.url }.url
        assertTrue(pt, "generator=search" in pt && "prop=langlinks" in pt && "lllang=en" in pt)
        assertTrue(pt, "hastemplate%3A%22Info%2FFilme%22+Interestelar" in pt)
        val enSearch = ok.requests.first { "en.wikipedia.org" in it.url && "generator=search" in it.url }.url
        assertTrue(enSearch, "hastemplate%3A%22Infobox+film%22+Interestelar" in enSearch)
        assertTrue(enSearch, "pilicense=any" in enSearch && "piprop=original" in enSearch)
        val titles = ok.requests.first { "titles=" in it.url }.url
        assertTrue(titles, "Interstellar+%28film%29" in titles)
    }

    @Test fun portugueseMatchesComeFirstWithPortugueseTitles() = runTest {
        val results = WikipediaSource(WikiKind.FILM).search("Interestelar", ok)
        assertEquals(listOf("Interstellar", "Guardiões da Galáxia", "City of God", "Interstellar"), results.map { it.title })
        val first = results[0]
        assertEquals("https://upload.wikimedia.org/wikipedia/en/b/bc/Interstellar_film_poster.jpg", first.imageUrl)
        assertEquals("2014", first.year)
        assertEquals("Christopher Nolan", first.creator)
        assertEquals("2002", results[2].year)
        assertEquals("Fernando Meirelles", results[2].creator)
        assertTrue(results.all { it.source == "Wikipédia" })
        assertEquals("pt:Interstellar", first.sourceId)
        assertEquals("en:City of God (2002 film)", results[2].sourceId)
    }

    @Test fun portugueseFailureStillReturnsEnglishResults() = runTest {
        val fetcher = FakeFetcher(listOf("pt.wikipedia.org" to null, "en.wikipedia.org" to "wikipedia_en_search.json"))
        assertEquals(listOf("City of God", "Interstellar"), WikipediaSource(WikiKind.FILM).search("x", fetcher).map { it.title })
    }

    @Test(expected = IOException::class)
    fun everythingFailingThrows() = runTest {
        WikipediaSource(WikiKind.GAME).search("x", FakeFetcher(emptyList()))
    }

    @Test fun descriptionParsing() {
        assertEquals("1972" to "Milton Nascimento and Lô Borges", WikipediaSource.yearAndCreator("1972 studio album by Milton Nascimento and Lô Borges"))
        assertEquals("2017" to null, WikipediaSource.yearAndCreator("2017 video game"))
        assertEquals(null to null, WikipediaSource.yearAndCreator(null))
    }

    @Test fun stripsDisambiguation() {
        assertEquals("City of God", WikipediaSource.cleanTitle("City of God (2002 film)"))
        assertEquals("Guardiões da Galáxia", WikipediaSource.cleanTitle("Guardiões da Galáxia (filme)"))
        assertEquals("Hades", WikipediaSource.cleanTitle("Hades"))
    }
}
