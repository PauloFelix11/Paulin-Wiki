package com.paulinwiki.domain

import java.time.LocalDate

/** Uma pessoa com aniversário registrado e quanto falta para ele. */
data class BirthdayEntry(val person: ArticleSummary, val upcoming: Birthday.Upcoming)

/** A aba "Aniversários" do Início e os avisos do dia. */
object Birthdays {
    /** Pessoas com data válida, do aniversário mais próximo ao mais distante. */
    fun upcoming(people: List<ArticleSummary>, today: LocalDate): List<BirthdayEntry> =
        people.mapNotNull { p -> Birthday.upcoming(p.birthday, today)?.let { BirthdayEntry(p, it) } }
            .sortedWith(compareBy<BirthdayEntry> { it.upcoming.daysUntil }.thenBy { it.person.title.folded() })

    fun countdown(days: Int): String = when (days) {
        0 -> "Hoje!"
        1 -> "Amanhã"
        else -> "em $days dias"
    }
}
