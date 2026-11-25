package com.paulinwiki.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.domain.ArticleOfTheDay
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.BirthdayEntry
import com.paulinwiki.domain.Birthdays
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.DailyPick
import com.paulinwiki.domain.DailyPickStore
import com.paulinwiki.domain.MemoryDailyPickStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeState(
    val loaded: Boolean = false,
    val total: Int = 0,
    val counts: Map<Category, Int> = emptyMap(),
    val articleOfTheDay: ArticleSummary? = null,
    val recent: List<ArticleSummary> = emptyList(),
    val now: Long = 0,
    /** Aba "Aniversários": pessoas com data, do mais próximo ao mais distante. */
    val birthdays: List<BirthdayEntry> = emptyList(),
) {
    /** Hoje é o aniversário de Paulo (dono da wiki)? */
    val ownerBirthdayToday: BirthdayEntry? get() = birthdays.firstOrNull { it.person.isOwner && it.upcoming.daysUntil == 0 }
}

class HomeViewModel(
    repo: WikiRepository,
    private val dailyPick: DailyPickStore = MemoryDailyPickStore(),
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private val pickLock = Mutex()

    /** Artigo do dia: o guardado de hoje; se não houver (ou foi apagado), sorteia e guarda. */
    private suspend fun articleOfTheDay(all: List<ArticleSummary>): ArticleSummary? = pickLock.withLock {
        val date = today()
        val saved = dailyPick.load()
        ArticleOfTheDay.resolve(all, date, saved)?.also { chosen ->
            if (saved != DailyPick(date, chosen.id)) dailyPick.save(DailyPick(date, chosen.id))
        }
    }

    val state: StateFlow<HomeState> = combine(
        repo.observeAll(),
        repo.observeCounts(),
        repo.observeRecent(RECENT_LIMIT),
    ) { all, counts, recent ->
        HomeState(
            loaded = true,
            total = all.size,
            counts = counts,
            articleOfTheDay = articleOfTheDay(all),
            recent = recent,
            now = System.currentTimeMillis(),
            birthdays = Birthdays.upcoming(all.filter { it.category == Category.PESSOA }, today()),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    companion object {
        const val RECENT_LIMIT = 5
    }
}

/** "hoje", "ontem", "há 2 dias", "há 1 mês", "há 3 anos". */
fun relativeTime(then: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): String {
    val a = Instant.ofEpochMilli(then).atZone(zone).toLocalDate()
    val b = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
    val days = ChronoUnit.DAYS.between(a, b)
    val months = ChronoUnit.MONTHS.between(a, b)
    val years = ChronoUnit.YEARS.between(a, b)
    return when {
        days <= 0 -> "hoje"
        days == 1L -> "ontem"
        months < 1 -> "há $days dias"
        years < 1 -> if (months == 1L) "há 1 mês" else "há $months meses"
        else -> if (years == 1L) "há 1 ano" else "há $years anos"
    }
}
