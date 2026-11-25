package com.paulinwiki.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BirthdayTypingTest {
    /** Simula digitar caractere por caractere, como no teclado. */
    private fun type(keys: String): String = keys.fold("") { acc, c -> Birthday.typed(acc, acc + c) }

    @Test fun digitsOnly_getSlashesAutomatically() = assertEquals("12/03/2001", type("12032001"))
    @Test fun withoutYear() = assertEquals("12/03/", type("1203"))
    @Test fun typedSlashes_areNotDoubled() = assertEquals("12/03/2001", type("12/03/2001"))
    @Test fun singleDigitDayAndMonth() = assertEquals("1/3/2001", type("1/3/2001"))
    @Test fun lettersAreIgnored_andMaxLength() = assertEquals("12/03/2001", type("12a03b20019999"))

    @Test fun deleting_doesNotReAddTheSlash() {
        assertEquals("12", Birthday.typed("12/", "12"))
        assertEquals("12/0", Birthday.typed("12/03", "12/0"))
    }

    @Test fun pastedOrFilledText_isKept() = assertEquals("12/03/2001", Birthday.typed("", "12/03/2001"))

    @Test fun digitsArrivingTogether_areFormatted() = assertEquals("12/03/2001", Birthday.typed("", "12032001"))
    @Test fun typingAfterDeletingTheSlash_putsItBack() = assertEquals("12/3", Birthday.typed("12", "123"))
}
