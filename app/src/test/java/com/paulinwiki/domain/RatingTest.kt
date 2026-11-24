package com.paulinwiki.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RatingTest {
    @Test fun formatUsesCommaAndOneDecimal() {
        assertEquals("8,7", Rating.format(87))
        assertEquals("10,0", Rating.format(100))
        assertEquals("0,0", Rating.format(0))
        assertEquals("7,0", Rating.format(70))
    }

    @Test fun parseAcceptsCommaOrDot() {
        assertEquals(87, Rating.parse("8,7"))
        assertEquals(87, Rating.parse("8.7"))
        assertEquals(100, Rating.parse("10"))
        assertEquals(0, Rating.parse("0"))
    }

    @Test fun parseRoundsHalfUp() = assertEquals(88, Rating.parse("8,75"))

    @Test fun parseRejectsOutOfRangeAndGarbage() {
        assertNull(Rating.parse("10,1"))
        assertNull(Rating.parse("-1"))
        assertNull(Rating.parse("abc"))
        assertNull(Rating.parse(""))
    }

    @Test fun clampKeepsWithinZeroToHundred() {
        assertEquals(100, Rating.clamp(130))
        assertEquals(0, Rating.clamp(-5))
        assertEquals(55, Rating.clamp(55))
    }
}
