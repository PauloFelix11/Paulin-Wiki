package com.paulinwiki.covers

import com.paulinwiki.domain.Subcategory
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BrasilApiSourceTest {
    @Test fun isbn_detection() {
        assertTrue(Isbn.looksLike("978-85-359-1484-9"))
        assertTrue(Isbn.looksLike("853591484X"))
        assertFalse(Isbn.looksLike("1984"))
        assertFalse(Isbn.looksLike("Dom Casmurro"))
        assertEquals("9788535914849", Isbn.clean(" 978-85-359-1484-9 "))
    }

    @Test fun url_and_parse_withOpenLibraryCoverFallback() {
        val s = BrasilApiIsbnSource()
        assertEquals("https://brasilapi.com.br/api/isbn/v1/9788535914849", s.request("978-85-359-1484-9").url)
        val r = s.parse(fixture("brasilapi_isbn.json")).single()
        assertEquals("1984", r.title)
        assertEquals("2009", r.year)
        assertEquals("George Orwell", r.creator)
        assertEquals("BrasilAPI", r.source)
        assertEquals("9788535914849", r.sourceId)
        assertEquals("https://covers.openlibrary.org/b/isbn/9788535914849-L.jpg?default=false", r.imageUrl)
    }

    @Test fun unknownIsbn_isEmpty_notAFailure() = runTest {
        val f = HttpFetcher { throw HttpStatusException(404, null) }
        assertEquals(emptyList<CoverResult>(), BrasilApiIsbnSource().search("9780000000000", f))
    }

    @Test fun details_inPortuguese() {
        val d = DetailsParsers.brasilApi(detailsFixture("brasilapi_isbn.json"))
        assertTrue(d.description!!.startsWith("Publicada originalmente em 1949"))
        assertEquals("George Orwell", d.creator)
        assertEquals("2009", d.year)
        assertEquals("Literatura", d.genre)
    }

    @Test fun books_useWikipediaPt_andBrasilApiForIsbn() {
        val s = CoverSearch(FakeFetcher(emptyList()), retryDelay = {}) { null }
        assertEquals(listOf("Google Books", "Wikipédia", "Open Library"), s.sourcesFor(Subcategory.LIVRO, null, query = "Dom Casmurro").map { it.name })
        assertEquals(listOf("BrasilAPI", "Google Books", "Open Library"), s.sourcesFor(Subcategory.LIVRO, null, query = "9788535914849").map { it.name })
        assertEquals(WikiKind.BOOK.ptTemplate, "Info/Livro")
    }
}
