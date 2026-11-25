package com.paulinwiki.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OwnerFieldsTest {
    @Test fun sections_haveSelfAssessmentFavoritesAndNotes() {
        assertEquals(listOf("Qualidades", "Pontos a melhorar", "Sonhos e objetivos", "Fase atual"), OwnerFields.selfAssessment.map { it.label })
        assertEquals(listOf("Filmes", "Séries", "Jogos", "Álbuns musicais", "Livros"), OwnerFields.favoriteMedia.map { it.label })
        assertEquals(Subcategory.JOGO, OwnerFields.favoriteMedia[2].sub)
        assertEquals("Pessoas favoritas", OwnerFields.favoritePeople.label)
        assertEquals("Anotações", OwnerFields.notes.label)
        assertTrue(OwnerFields.all.map { it.key }.let { it.size == it.toSet().size })
    }
}
