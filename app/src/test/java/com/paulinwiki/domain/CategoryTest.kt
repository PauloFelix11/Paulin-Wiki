package com.paulinwiki.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryTest {
    @Test fun peopleSubcategoriesInOrder() =
        assertEquals(listOf("IFTM", "Família", "UFU", "Band", "Obramax", "Outros"), Subcategory.of(Category.PESSOA).map { it.label })

    @Test fun placeSubcategoriesInOrder() =
        assertEquals(listOf("Lugar", "Bairro", "Cidade", "Estado", "País"), Subcategory.of(Category.LUGAR).map { it.label })

    @Test fun mediaSubcategoriesInOrder() =
        assertEquals(listOf("Filmes", "Séries", "Jogos", "Álbuns musicais", "Livros"), Subcategory.of(Category.MIDIA).map { it.label })

    @Test fun onlyPeopleAllowMultipleSubcategories() {
        assertTrue(Category.PESSOA.multipleSubcategories)
        assertFalse(Category.LUGAR.multipleSubcategories)
        assertFalse(Category.MIDIA.multipleSubcategories)
    }

    @Test fun categoryLabels() =
        assertEquals(listOf("Pessoas", "Lugares", "Mídias", "Pets", "Histórias"), Category.entries.map { it.label })

    @Test fun mediaStatusLabels() =
        assertEquals(listOf("Quero ver", "Em andamento", "Concluído", "Abandonado"), MediaStatus.entries.map { it.label })
}
