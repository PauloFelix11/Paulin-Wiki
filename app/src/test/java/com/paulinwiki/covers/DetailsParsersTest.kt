package com.paulinwiki.covers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailsParsersTest {
    @Test fun tmdb_movie() {
        val d = DetailsParsers.tmdb(detailsFixture("tmdb_movie_598.json"), tv = false)
        assertEquals("Fernando Meirelles", d.creator)
        assertEquals("Drama, Crime", d.genre)
        assertTrue(d.description!!.startsWith("Buscapé é um jovem"))
        assertEquals("Cidade de Deus", d.originalTitle)
        assertEquals("2002", d.year)
    }

    @Test fun tmdb_tv() {
        val d = DetailsParsers.tmdb(detailsFixture("tmdb_tv_1396.json"), tv = true)
        assertEquals("Vince Gilligan", d.creator)
        assertEquals("2008", d.year)
        assertEquals("Breaking Bad", d.originalTitle)
    }

    @Test fun steam() {
        val d = DetailsParsers.steam(detailsFixture("steam_367520.json"), "367520")
        assertEquals("Team Cherry", d.creator)
        assertEquals("Ação, Aventura, Indie", d.genre)
        assertEquals("Windows, Mac, Linux", d.platform)
        assertEquals("2017", d.year)
        assertTrue(d.description!!.startsWith("Forje seu caminho"))
        assertFalse("<" in d.description!! || "&quot;" in d.description!!)
    }

    @Test fun itunes() {
        val d = DetailsParsers.itunes(detailsFixture("itunes_lookup.json"))
        assertEquals("MPB", d.genre)
        assertEquals("Milton Nascimento & Lô Borges", d.creator)
        assertEquals("1972", d.year)
    }

    @Test fun googleBooks_stripsHtml() {
        val d = DetailsParsers.googleBooks(detailsFixture("googlebooks_volume.json"))
        assertEquals("Um clássico da literatura brasileira.\nBentinho & Capitu.", d.description)
        assertEquals("Fiction / Classics, Fiction / Literary", d.genre)
        assertEquals("Machado de Assis", d.creator)
        assertEquals("1899", d.year)
    }

    @Test fun openLibraryWork_descriptionObjectAndMarkdown() {
        val d = DetailsParsers.openLibraryWork(detailsFixture("openlibrary_work.json"))
        assertTrue(d.description!!, d.description!!.startsWith("Dom Casmurro, publicado pela primeira vez em 1899"))
        assertNull(d.genre)
        assertEquals("plain", DetailsParsers.openLibraryWork("""{"description":"plain"}""").description)
    }

    @Test fun tvmaze_noEnglishSynopsis() {
        val d = DetailsParsers.tvmaze(detailsFixture("tvmaze_show_169.json"))
        assertEquals("Drama, Crime, Thriller", d.genre)
        assertEquals("2008", d.year)
        assertNull(d.description)
    }

    @Test fun wikipediaSummary() =
        assertTrue(DetailsParsers.wikipediaSummary(detailsFixture("wikipedia_summary_pt.json")).description!!.startsWith("Interstellar (no Brasil, Interestelar)"))

    @Test fun plainText() {
        assertEquals("A&B\nC", DetailsParsers.plainText("A&amp;B<br>C"))
        assertEquals("\"x\" y", DetailsParsers.plainText("&quot;x&quot;&nbsp;y"))
    }
}
