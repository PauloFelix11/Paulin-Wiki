package com.paulinwiki.covers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TmdbSourceTest {
    private val shortKey = "abc123"
    private val longKey = "eyJ" + "x".repeat(60)

    @Test fun movieUrl() = assertEquals(
        "https://api.themoviedb.org/3/search/movie?query=Cidade+de+Deus&language=pt-BR&include_adult=false&api_key=abc123",
        TmdbSource(TmdbKind.MOVIE, shortKey).request("Cidade de Deus").url,
    )

    @Test fun longKeyUsesBearerHeader() {
        val r = TmdbSource(TmdbKind.MOVIE, longKey).request("x")
        assertEquals("Bearer $longKey", r.headers["Authorization"])
        assertFalse("api_key" in r.url)
    }

    @Test fun shortKeyUsesQueryParam() {
        val r = TmdbSource(TmdbKind.TV, shortKey).request("x")
        assertTrue(r.url.startsWith("https://api.themoviedb.org/3/search/tv?"))
        assertTrue(r.url.endsWith("&api_key=abc123"))
        assertTrue(r.headers.isEmpty())
    }

    @Test fun parsesMovies() {
        val results = TmdbSource(TmdbKind.MOVIE, shortKey).parse(fixture("tmdb_movie.json"))
        assertEquals(1, results.size)
        val r = results[0]
        assertEquals("Cidade de Deus", r.title)
        assertEquals("Cidade de Deus", r.originalTitle)
        assertEquals("2002", r.year)
        assertTrue(r.imageUrl.startsWith("https://image.tmdb.org/t/p/w500/"))
        assertEquals(598L, r.tmdbId)
        assertEquals("TMDB", r.source)
    }

    @Test fun parsesTv() {
        val r = TmdbSource(TmdbKind.TV, shortKey).parse(fixture("tmdb_tv.json")).single()
        assertEquals("Breaking Bad", r.title)
        assertEquals("2008", r.year)
        assertEquals(1396L, r.tmdbId)
    }
}

class TvMazeSourceTest {
    @Test fun url() = assertEquals(
        "https://api.tvmaze.com/search/shows?q=Breaking+Bad",
        TvMazeSource().request("Breaking Bad").url,
    )

    @Test fun parsesShowsAndDropsWithoutImage() {
        val r = TvMazeSource().parse(fixture("tvmaze.json")).single()
        assertEquals("Breaking Bad", r.title)
        assertEquals("2008", r.year)
        assertEquals("https://static.tvmaze.com/uploads/images/original_untouched/501/1253519.jpg", r.imageUrl)
    }
}

class ItunesSourceTest {
    @Test fun url() = assertEquals(
        "https://itunes.apple.com/search?term=Clube+da+Esquina&country=BR&media=music&entity=album&limit=12",
        ItunesSource().request("Clube da Esquina").url,
    )

    @Test fun parsesAlbumWithBigArtwork() {
        val r = ItunesSource().parse(fixture("itunes_album.json")).first()
        assertEquals("Clube da Esquina", r.title)
        assertEquals("Milton Nascimento & Lô Borges", r.creator)
        assertEquals("1972", r.year)
        assertTrue(r.imageUrl.endsWith("/600x600bb.jpg"))
        assertFalse("100x100bb" in r.imageUrl)
    }
}

class SteamSourceTest {
    @Test fun url() = assertEquals(
        "https://store.steampowered.com/api/storesearch/?term=Hollow+Knight&l=brazilian&cc=BR",
        SteamSource().request("Hollow Knight").url,
    )

    @Test fun parsesVerticalCapsule() {
        val r = SteamSource().parse(fixture("steam.json")).first()
        assertEquals("Hollow Knight", r.title)
        assertEquals("https://cdn.cloudflare.steamstatic.com/steam/apps/367520/library_600x900.jpg", r.imageUrl)
    }
}

class GoogleBooksSourceTest {
    @Test fun url() = assertEquals(
        "https://www.googleapis.com/books/v1/volumes?q=Dom+Casmurro&maxResults=12&printType=books",
        GoogleBooksSource().request("Dom Casmurro").url,
    )

    @Test fun parsesHttpsWithoutCurlAndJoinsAuthors() {
        val r = GoogleBooksSource().parse(fixture("googlebooks.json")).single()
        assertEquals("Dom Casmurro", r.title)
        assertEquals("Machado de Assis, Outro Autor", r.creator)
        assertEquals("1899", r.year)
        assertTrue(r.imageUrl.startsWith("https://"))
        assertFalse("edge=curl" in r.imageUrl)
    }
}

class OpenLibrarySourceTest {
    @Test fun url() {
        val url = OpenLibrarySource().request("Dom Casmurro").url
        assertTrue(url.startsWith("https://openlibrary.org/search.json?q=Dom+Casmurro"))
        assertTrue("fields=key,title,author_name,first_publish_year,cover_i&limit=12" in url)
    }

    @Test fun parsesCoversAndDropsDocsWithoutCover() {
        val results = OpenLibrarySource().parse(fixture("openlibrary.json"))
        assertTrue(results.isNotEmpty())
        val r = results.first()
        assertEquals("Dom Casmurro", r.title)
        assertEquals("Machado de Assis", r.creator)
        assertEquals("1899", r.year)
        assertEquals("https://covers.openlibrary.org/b/id/647501-L.jpg", r.imageUrl)
        assertTrue(results.all { it.imageUrl.startsWith("https://covers.openlibrary.org/b/id/") })
        assertNull(r.tmdbId)
    }
}
