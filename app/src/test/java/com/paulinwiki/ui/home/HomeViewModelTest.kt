package com.paulinwiki.ui.home

import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.domain.ArticleOfTheDay
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.MemoryDailyPickStore
import com.paulinwiki.testing.MainDispatcherRule
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.testRepository
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HomeViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private lateinit var db: WikiDatabase
    private lateinit var repo: WikiRepository
    private val today = LocalDate.of(2026, 11, 24)
    private val filesDir get() = ApplicationProvider.getApplicationContext<android.app.Application>().filesDir

    @Before fun setUp() { db = inMemoryDb(); repo = testRepository(db, filesDir) }
    @After fun tearDown() = db.close()

    @Test fun state_reflectsCountsAndRecent() = runTest {
        SampleData.seed(repo, filesDir)
        val vm = HomeViewModel(repo, MemoryDailyPickStore()) { today }
        val s = vm.state.first { it.total > 0 }
        assertEquals(8, s.total)
        assertEquals(mapOf(Category.PESSOA to 2, Category.LUGAR to 3, Category.MIDIA to 3, Category.PET to 0, Category.STORY to 0), s.counts)
        assertEquals(5, s.recent.size)
    }

    @Test fun articleOfTheDay_matchesDomainPick() = runTest {
        SampleData.seed(repo, filesDir)
        val vm = HomeViewModel(repo, MemoryDailyPickStore()) { today }
        val s = vm.state.first { it.total > 0 }
        assertEquals(ArticleOfTheDay.pick(repo.observeAll().first(), today), s.articleOfTheDay)
    }

    @Test fun emptyWiki_hasNullArticleOfTheDay() = runTest {
        val vm = HomeViewModel(repo, MemoryDailyPickStore()) { today }
        val s = vm.state.first { it.loaded }
        assertEquals(0, s.total)
        assertNull(s.articleOfTheDay)
    }

    @Test fun articleOfTheDay_doesNotChangeWhenANewArticleIsCreated() = runTest {
        SampleData.seed(repo, filesDir)
        val store = MemoryDailyPickStore()
        val vm = HomeViewModel(repo, store) { today }
        val before = vm.state.first { it.total == 8 }.articleOfTheDay!!
        repeat(10) { i ->
            repo.save(com.paulinwiki.data.ArticleDraft(com.paulinwiki.data.db.Article(category = Category.LUGAR, title = "Novo $i"), setOf(com.paulinwiki.domain.Subcategory.LOCAL), emptyList(), emptyList()))
        }
        assertEquals(before.id, vm.state.first { it.total == 18 }.articleOfTheDay!!.id)
        // Abrir o app de novo no mesmo dia (novo ViewModel) mantém o artigo.
        assertEquals(before.id, HomeViewModel(repo, store) { today }.state.first { it.total == 18 }.articleOfTheDay!!.id)
    }

    @Test fun birthdays_tab_andOwnerBirthdayToday() = runTest {
        SampleData.seed(repo, filesDir)
        repo.save(com.paulinwiki.data.ArticleDraft(com.paulinwiki.data.db.Article(category = Category.PESSOA, title = "Paulo", isOwner = true, birthday = "24/11/2000"), emptySet(), emptyList(), emptyList()))
        val s = HomeViewModel(repo, MemoryDailyPickStore()) { today }.state.first { it.total == 9 }
        assertEquals("Paulo", s.birthdays.first().person.title)
        assertEquals(0, s.birthdays.first().upcoming.daysUntil)
        assertEquals(26, s.ownerBirthdayToday!!.upcoming.turning)
        assertEquals(listOf("Paulo", "Ana Souza"), s.birthdays.map { it.person.title }.take(2))
    }
}

class RelativeTimeTest {
    private val zone = ZoneId.of("America/Sao_Paulo")
    private val now = LocalDate.of(2026, 11, 24).atTime(15, 0).atZone(zone).toInstant().toEpochMilli()
    private fun daysAgo(d: Long) = LocalDate.of(2026, 11, 24).minusDays(d).atTime(10, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun labels() {
        assertEquals("hoje", relativeTime(daysAgo(0), now, zone))
        assertEquals("ontem", relativeTime(daysAgo(1), now, zone))
        assertEquals("há 2 dias", relativeTime(daysAgo(2), now, zone))
        assertEquals("há 1 mês", relativeTime(daysAgo(35), now, zone))
        assertEquals("há 3 meses", relativeTime(daysAgo(95), now, zone))
        assertEquals("há 1 ano", relativeTime(daysAgo(400), now, zone))
        assertEquals("há 2 anos", relativeTime(daysAgo(800), now, zone))
    }
}
