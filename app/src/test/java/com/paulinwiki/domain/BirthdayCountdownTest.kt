package com.paulinwiki.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BirthdayCountdownTest {
    private val today = LocalDate.of(2026, 11, 25)

    @Test fun today_isZero_andTellsTheNewAge() {
        val u = Birthday.upcoming("25/11/2000", today)!!
        assertEquals(0, u.daysUntil)
        assertEquals(26, u.turning)
        assertEquals(today, u.date)
    }

    @Test fun laterThisYear_andNextYear() {
        assertEquals(5, Birthday.upcoming("30/11", today)!!.daysUntil)
        val next = Birthday.upcoming("24/11/1990", today)!!
        assertEquals(LocalDate.of(2027, 11, 24), next.date)
        assertEquals(364, next.daysUntil)
        assertEquals(37, next.turning)
        assertNull(Birthday.upcoming("12/03", today)!!.turning)
    }

    @Test fun leapDay_isCelebratedOnFeb28InCommonYears() {
        assertEquals(LocalDate.of(2027, 2, 28), Birthday.upcoming("29/02/2004", today)!!.date)
        assertEquals(LocalDate.of(2028, 2, 29), Birthday.upcoming("29/02/2004", LocalDate.of(2027, 3, 1))!!.date)
    }

    @Test fun invalidOrBlank_isNull() {
        assertNull(Birthday.upcoming("", today))
        assertNull(Birthday.upcoming("31/02", today))
        assertNull(Birthday.upcoming("ontem", today))
    }

    @Test fun list_sortedByDays_ownerFlagged_andOnlyWithDates() {
        fun p(id: Long, name: String, b: String, owner: Boolean = false) =
            ArticleSummary(id, Category.PESSOA, name, null, emptyList(), null, "", 0, isOwner = owner, birthday = b)
        val list = Birthdays.upcoming(
            listOf(p(1, "Bia", "01/12"), p(2, "Ana", "25/11/2001"), p(3, "Sem data", ""), p(4, "Paulo", "26/11/1999", owner = true)),
            today,
        )
        assertEquals(listOf("Ana", "Paulo", "Bia"), list.map { it.person.title })
        assertEquals(listOf(0, 1, 6), list.map { it.upcoming.daysUntil })
        assertEquals(listOf(false, true, false), list.map { it.person.isOwner })
    }

    @Test fun countdownLabels() {
        assertEquals("Hoje!", Birthdays.countdown(0))
        assertEquals("Amanhã", Birthdays.countdown(1))
        assertEquals("em 12 dias", Birthdays.countdown(12))
    }
}
