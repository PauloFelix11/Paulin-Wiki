package com.paulinwiki.domain

import com.paulinwiki.domain.Subcategory.ALBUM
import com.paulinwiki.domain.Subcategory.FILME
import com.paulinwiki.domain.Subcategory.JOGO
import com.paulinwiki.domain.Subcategory.LIVRO
import com.paulinwiki.domain.Subcategory.SERIE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaLabelsTest {
    @Test fun creatorLabelPerType() =
        assertEquals(
            listOf("Direção", "Criação", "Desenvolvedora", "Artista", "Autor(a)"),
            listOf(FILME, SERIE, JOGO, ALBUM, LIVRO).map(MediaLabels::creator),
        )

    @Test fun favoritesLabel() {
        assertEquals("Faixas favoritas", MediaLabels.favorites(ALBUM))
        assertEquals("Personagens favoritos", MediaLabels.favorites(LIVRO))
        assertEquals("Personagens favoritos", MediaLabels.favorites(FILME))
    }

    @Test fun momentLabel() {
        assertEquals("Trecho favorito", MediaLabels.moment(LIVRO))
        assertEquals("Trecho favorito", MediaLabels.moment(ALBUM))
        assertEquals("Momento favorito", MediaLabels.moment(JOGO))
        assertEquals("Momento favorito", MediaLabels.moment(SERIE))
    }

    @Test fun platformOnlyForGames() {
        assertTrue(MediaLabels.hasPlatform(JOGO))
        assertFalse(MediaLabels.hasPlatform(FILME))
    }

    @Test fun favoritesForAllMedia() {
        assertTrue(listOf(FILME, SERIE, JOGO, ALBUM, LIVRO).all(MediaLabels::hasFavorites))
        assertFalse(MediaLabels.hasFavorites(Subcategory.IFTM))
    }
}
