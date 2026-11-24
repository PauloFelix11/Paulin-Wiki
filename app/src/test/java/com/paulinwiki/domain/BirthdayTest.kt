package com.paulinwiki.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BirthdayTest {
    private val today = LocalDate.of(2026, 11, 24)

    @Test fun ageAfterBirthdayThisYear() = assertEquals(25, Birthday.age("12/03/2001", today))
    @Test fun ageBeforeBirthdayThisYear() = assertEquals(24, Birthday.age("25/11/2001", today))
    @Test fun ageOnBirthday() = assertEquals(25, Birthday.age("24/11/2001", today))
    @Test fun noYearMeansNoAge() = assertNull(Birthday.age("12/03", today))
    @Test fun impossibleDateMeansNoAge() = assertNull(Birthday.age("31/02/2001", today))
    @Test fun garbageMeansNoAge() = assertNull(Birthday.age("abc", today))
    @Test fun futureDateMeansNoAge() = assertNull(Birthday.age("01/01/2030", today))

    @Test fun validity() {
        assertTrue(Birthday.isValid("12/03"))
        assertTrue(Birthday.isValid("29/02"))
        assertTrue(Birthday.isValid(""))
        assertTrue(Birthday.isValid("12/03/2001"))
        assertFalse(Birthday.isValid("32/01/2000"))
        assertFalse(Birthday.isValid("12-03-2001"))
    }
}
