package com.paulinwiki.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GenresTest {
    @Test fun split_onCommaSemicolonSlash_trims_andDedupesIgnoringCaseAndAccents() {
        assertEquals(listOf("RPG", "Ação", "Mundo aberto"), Genres.split(" RPG, Ação; acao / Mundo aberto ,, "))
    }

    @Test fun split_blank_isEmpty() = assertEquals(emptyList<String>(), Genres.split("  "))

    @Test fun onlyGamesAndAlbumsHaveGenreCategories() {
        assertTrue(Genres.appliesTo(Subcategory.JOGO))
        assertTrue(Genres.appliesTo(Subcategory.ALBUM))
        assertFalse(Genres.appliesTo(Subcategory.FILME))
        assertFalse(Genres.appliesTo(null))
    }

    @Test fun collect_sortsAndKeepsFirstSpelling() {
        assertEquals(listOf("Ação", "MPB", "Rock"), Genres.collect(listOf("Rock, MPB", "rock", "Ação")))
    }

    @Test fun matches_ignoresCaseAndAccents() {
        assertTrue(Genres.matches("RPG, Acao", "ação"))
        assertFalse(Genres.matches("RPG", "Rock"))
    }

    @Test fun add_appendsOnlyWhenMissing() {
        assertEquals("RPG", Genres.add("", "RPG"))
        assertEquals("RPG, Ação", Genres.add("RPG", "Ação"))
        assertEquals("RPG, ação", Genres.add("RPG, ação", "Ação"))
        assertEquals("RPG, Ação", Genres.add("RPG, ", "Ação"))
    }
}
