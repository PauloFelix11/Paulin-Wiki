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
        assertEquals(listOf("Google Books", "Wikipédia", "Open Library"), s.sourcesFor(Subcategory.LIVRO, null).map { it.name })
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
        assertEquals(listOf("Google Books", "Wikipédia", "Open Library"), result.failedSources)
    }

    @Test fun rateLimitedThenOk_retriesOnce() = runTest {
        val delays = mutableListOf<Long>()
        val fetcher = ScriptedFetcher(
            mapOf(
                "pt.wikipedia.org" to mutableListOf<Any>(HttpStatusException(429, 2), "wikipedia_pt_film.json"),
                "titles=" to mutableListOf<Any>("wikipedia_en_titles.json"),
                "en.wikipedia.org" to mutableListOf<Any>(HttpStatusException(429, 2), "wikipedia_en_search.json"),
            ),
        )
        val result = CoverSearch(fetcher, retryDelay = { delays += it }) { null }.search(Subcategory.FILME, "x")
        assertTrue(result.results.isNotEmpty())
        assertTrue(result.failures.isEmpty())
        assertEquals(listOf(2L), delays)
    }

    @Test fun longRetryAfter_noRetry() = runTest {
        val fetcher = FakeFetcher(emptyList()) { HttpStatusException(429, 30) }
        val result = CoverSearch(fetcher, retryDelay = { error("não devia esperar") }) { null }.search(Subcategory.ALBUM, "x")
        assertEquals(listOf(FailureKind.LIMITE, FailureKind.LIMITE), result.failures.map { it.kind })
        assertEquals(1, fetcher.requests.count { "itunes" in it.url })
    }

    @Test fun timeout_retriesOnce() = runTest {
        val fetcher = ScriptedFetcher(mapOf("itunes" to mutableListOf<Any>(java.net.SocketTimeoutException(), "itunes_album.json")))
        val result = CoverSearch(fetcher, retryDelay = {}) { null }.search(Subcategory.ALBUM, "x")
        assertTrue(result.results.any { it.source == "iTunes" })
        assertEquals(2, fetcher.requests.count { "itunes" in it.url })
    }

    @Test fun offline_whenEverySourceIsOffline() = runTest {
        val result = CoverSearch(FakeFetcher(emptyList()) { java.net.UnknownHostException() }, retryDelay = {}) { null }.search(Subcategory.LIVRO, "x")
        assertTrue(result.offline)
    }
}
