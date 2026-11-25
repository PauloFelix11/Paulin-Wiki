package com.paulinwiki.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StoryFieldsTest {
    @Test fun storiesCategory() {
        assertEquals("Histórias", Category.STORY.label)
        assertFalse(Category.STORY.hasSubcategories)
        assertTrue(Category.STORY.aiNotesOnly)
        assertEquals(listOf("Sim", "Não"), StoryFields.publishedOptions)
        assertEquals(listOf("Temporadas ou livros", "Planos futuros"), StoryFields.texts.map { it.label })
    }
}
