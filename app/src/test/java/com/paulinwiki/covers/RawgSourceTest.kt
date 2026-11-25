package com.paulinwiki.covers

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RawgSourceTest {
    @Test fun url_hasKeySearchAndPageSize() = assertEquals(
        "https://api.rawg.io/api/games?key=abc123&search=Zelda+breath&page_size=12&search_precise=true",
        RawgSource("abc123").request("Zelda breath").url,
    )

    @Test fun parses_skipsGamesWithoutImage() {
        val r = RawgSource("k").parse(fixture("rawg_search.json"))
        assertEquals(listOf("The Legend of Zelda: Breath of the Wild", "Red Dead Redemption 2"), r.map { it.title })
        val zelda = r.first()
        assertEquals("2017", zelda.year)
        assertEquals("RAWG", zelda.source)
        assertEquals("22511", zelda.sourceId)
        assertEquals("https://media.rawg.io/media/games/cc1/cc196a5ad763955d6532cdba236f730c.jpg", zelda.imageUrl)
    }

    @Test fun details_translatesGenres_andSkipsEnglishSynopsis() {
        val d = DetailsParsers.rawg(com.paulinwiki.covers.detailsFixture("rawg_game_22511.json"))
        assertEquals("Ação, Aventura, RPG, Plataforma, Something New", d.genre)
        assertEquals("Nintendo, Monolith Soft", d.creator)
        assertEquals("Nintendo Switch, Wii U", d.platform)
        assertEquals("2017", d.year)
        assertEquals("The Legend of Zelda: Breath of the Wild", d.originalTitle)
        assertNull(d.description)
    }

    @Test fun detailsUrl_usesKey() = runTest {
        val f = FakeFetcher(listOf("api.rawg.io/api/games/22511" to null))
        val result = CoverResult("https://img", "Zelda", null, null, null, "RAWG", sourceId = "22511")
        runCatching { DetailsFetcher(f, rawgKey = { "abc123" }) { null }.details(result) }
        assertEquals("https://api.rawg.io/api/games/22511?key=abc123", f.requests.single().url)
    }

    @Test fun details_withoutKey_isNull() = runTest {
        val result = CoverResult("https://img", "Zelda", null, null, null, "RAWG", sourceId = "22511")
        assertNull(DetailsFetcher(FakeFetcher(emptyList()), rawgKey = { null }) { null }.details(result))
    }

    @Test fun gamesUseRawgInsteadOfSteam_whenKeyIsSet() {
        val s = CoverSearch(FakeFetcher(emptyList()), retryDelay = {}) { null }
        assertEquals(listOf("RAWG", "Wikipédia"), s.sourcesFor(com.paulinwiki.domain.Subcategory.JOGO, null, rawgKey = "k").map { it.name })
        assertEquals(listOf("Wikipédia", "Steam"), s.sourcesFor(com.paulinwiki.domain.Subcategory.JOGO, null, rawgKey = " ").map { it.name })
        assertTrue(s.sourcesFor(com.paulinwiki.domain.Subcategory.FILME, null, rawgKey = "k").none { it.name == "RAWG" })
    }
}
