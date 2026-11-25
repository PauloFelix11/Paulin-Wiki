package com.paulinwiki.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PetFieldsTest {
    @Test fun petsCategory_hasNoSubcategories_andUsesOnlyNotes() {
        assertEquals("Pets", Category.PET.label)
        assertEquals(emptyList<Subcategory>(), Subcategory.of(Category.PET))
        assertFalse(Category.PET.hasSubcategories)
        assertTrue(Category.PET.aiNotesOnly)
        assertEquals(15, PetFields.MAX_PHOTOS)
        assertEquals(listOf("História", "Gostos", "Manias e particularidades"), PetFields.texts.map { it.label })
    }
}
