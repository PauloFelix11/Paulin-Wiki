package com.paulinwiki.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFieldsTest {
    @Test fun albumsHaveNoSynopsisNorFavoriteMoment() {
        assertFalse(MediaLabels.hasSynopsis(Subcategory.ALBUM))
        assertFalse(MediaLabels.hasMoment(Subcategory.ALBUM))
        for (s in listOf(Subcategory.FILME, Subcategory.SERIE, Subcategory.JOGO, Subcategory.LIVRO)) {
            assertTrue(MediaLabels.hasSynopsis(s))
            assertTrue(MediaLabels.hasMoment(s))
        }
    }
}
