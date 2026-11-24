package com.paulinwiki.covers

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsFetcherTest {
    private fun r(source: String, id: String?) = CoverResult("https://img", "T", null, null, null, source, sourceId = id)

    private val fetcher = FakeFetcher(emptyList())
    private suspend fun urlFor(result: CoverResult, key: String? = "abc123"): String? {
        val f = RecordingFetcher()
        DetailsFetcher(f) { key }.details(result)
        return f.urls.singleOrNull()
    }

    private class RecordingFetcher : HttpFetcher {
        val urls = mutableListOf<String>()
        val headers = mutableListOf<Map<String, String>>()
        override suspend fun get(request: CoverRequest): String {
            urls += request.url; headers += request.headers
            return "{}"
        }
    }

    @Test fun urls() = runTest {
        assertEquals("https://api.themoviedb.org/3/movie/598?language=pt-BR&append_to_response=credits&api_key=abc123", urlFor(r("TMDB", "movie:598")))
        assertEquals("https://api.themoviedb.org/3/tv/1396?language=pt-BR&append_to_response=credits&api_key=abc123", urlFor(r("TMDB", "tv:1396")))
        assertEquals("https://store.steampowered.com/api/appdetails?appids=367520&l=brazilian&cc=BR", urlFor(r("Steam", "367520")))
        assertEquals("https://itunes.apple.com/lookup?id=1473446573&country=BR", urlFor(r("iTunes", "1473446573")))
        assertEquals("https://www.googleapis.com/books/v1/volumes/abc", urlFor(r("Google Books", "abc")))
        assertEquals("https://openlibrary.org/works/OL1003040W.json", urlFor(r("Open Library", "/works/OL1003040W")))
        assertEquals("https://api.tvmaze.com/shows/169", urlFor(r("TVmaze", "169")))
        assertEquals("https://pt.wikipedia.org/api/rest_v1/page/summary/Guardi%C3%B5es_da_Gal%C3%A1xia_%28filme%29", urlFor(r("Wikipédia", "pt:Guardiões da Galáxia (filme)")))
    }

    @Test fun tmdbLongKey_usesBearer() = runTest {
        val f = RecordingFetcher()
        val key = "eyJ" + "x".repeat(60)
        DetailsFetcher(f) { key }.details(r("TMDB", "movie:598"))
        assertEquals("Bearer $key", f.headers.single()["Authorization"])
        assertTrue("api_key" !in f.urls.single())
    }

    @Test fun englishWikipedia_noRequest() = runTest {
        val f = RecordingFetcher()
        assertNull(DetailsFetcher(f) { null }.details(r("Wikipédia", "en:City of God (2002 film)")))
        assertTrue(f.urls.isEmpty())
    }

    @Test fun tmdbWithoutKey_null() = runTest {
        val f = RecordingFetcher()
        assertNull(DetailsFetcher(f) { null }.details(r("TMDB", "movie:598")))
        assertTrue(f.urls.isEmpty())
    }

    @Test fun missingSourceId_null() = runTest { assertNull(DetailsFetcher(fetcher) { null }.details(r("Steam", null))) }

    @Test fun parsesThroughFetcher() = runTest {
        val f = FakeFetcher(emptyList())
        val steam = DetailsFetcher(object : HttpFetcher {
            override suspend fun get(request: CoverRequest) = detailsFixture("steam_367520.json")
        }) { null }.details(r("Steam", "367520"))
        assertEquals("Team Cherry", steam!!.creator)
        f.requests.clear()
    }
}

class SourceIdTest {
    @Test fun eachSourceSetsSourceId() {
        assertEquals("movie:598", TmdbSource(TmdbKind.MOVIE, "k").parse(fixture("tmdb_movie.json")).first().sourceId)
        assertEquals("tv:1396", TmdbSource(TmdbKind.TV, "k").parse(fixture("tmdb_tv.json")).first().sourceId)
        assertEquals("367520", SteamSource().parse(fixture("steam.json")).first().sourceId)
        assertEquals("1473446573", ItunesSource().parse(fixture("itunes_album.json")).first().sourceId)
        assertEquals("abc", GoogleBooksSource().parse(fixture("googlebooks.json")).first().sourceId)
        assertEquals("/works/OL1003040W", OpenLibrarySource().parse(fixture("openlibrary.json")).first().sourceId)
        assertEquals("169", TvMazeSource().parse(fixture("tvmaze.json")).first().sourceId)
    }

    @Test fun openLibraryAsksForKey() =
        assertTrue("fields=key,title,author_name,first_publish_year,cover_i&limit=12" in OpenLibrarySource().request("x").url)
}
