package com.paulinwiki.covers

import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoverSearchTest {
    private fun search(fetcher: HttpFetcher, key: String? = null) = CoverSearch(fetcher) { key }

    @Test fun sourcesPerType() {
        val s = search(FakeFetcher(emptyList()))
        assertEquals(listOf("Wikipédia"), s.sourcesFor(Subcategory.FILME, null).map { it.name })
        assertEquals(listOf("TMDB", "Wikipédia"), s.sourcesFor(Subcategory.FILME, "k").map { it.name })
        assertEquals(listOf("TVmaze", "Wikipédia"), s.sourcesFor(Subcategory.SERIE, null).map { it.name })
        assertEquals(listOf("TMDB", "TVmaze", "Wikipédia"), s.sourcesFor(Subcategory.SERIE, "k").map { it.name })
        assertEquals(listOf("Wikipédia", "Steam"), s.sourcesFor(Subcategory.JOGO, null).map { it.name })
        assertEquals(listOf("iTunes", "Wikipédia"), s.sourcesFor(Subcategory.ALBUM, null).map { it.name })
        assertEquals(listOf("Google Books", "Open Library"), s.sourcesFor(Subcategory.LIVRO, null).map { it.name })
        assertEquals(emptyList<String>(), s.sourcesFor(Subcategory.IFTM, null).map { it.name })
    }

    @Test fun blankKeyMeansNoTmdb() =
        assertEquals(listOf("Wikipédia"), search(FakeFetcher(emptyList())).sourcesFor(Subcategory.FILME, "  ").map { it.name })

    @Test fun oneSourceFails_othersStillReturned() = runTest {
        val fetcher = FakeFetcher(
            listOf(
                "themoviedb" to null,
                "pt.wikipedia.org" to "wikipedia_pt_film.json",
                "titles=" to "wikipedia_en_titles.json",
                "en.wikipedia.org" to "wikipedia_en_search.json",
            ),
        )
        val result = search(fetcher, "k").search(Subcategory.FILME, "Interestelar")
        assertEquals(listOf("TMDB"), result.failedSources)
        assertTrue(result.results.isNotEmpty())
    }

    @Test fun resultsKeepSourceOrder_andDedupeByImageUrl() = runTest {
        val fetcher = FakeFetcher(
            listOf(
                "themoviedb" to "tmdb_movie.json",
                "pt.wikipedia.org" to "wikipedia_pt_film.json",
                "titles=" to "wikipedia_en_titles.json",
                "en.wikipedia.org" to "wikipedia_en_search.json",
            ),
        )
        val result = search(fetcher, "k").search(Subcategory.FILME, "x")
        assertEquals(listOf("TMDB", "Wikipédia", "Wikipédia", "Wikipédia"), result.results.map { it.source })
        assertEquals(result.results.size, result.results.map { it.imageUrl }.toSet().size)
        assertTrue(result.failedSources.isEmpty())
    }

    @Test fun allFailing_listsEverySource() = runTest {
        val result = search(FakeFetcher(emptyList())).search(Subcategory.LIVRO, "x")
        assertTrue(result.results.isEmpty())
        assertEquals(listOf("Google Books", "Open Library"), result.failedSources)
    }
}
