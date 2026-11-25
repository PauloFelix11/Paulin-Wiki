package com.paulinwiki.ui.home

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.capture
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.installSyncImageLoader
import com.paulinwiki.testing.testRepository
import com.paulinwiki.ui.theme.PaulinWikiTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class HomeScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    private fun stateWithData(): HomeState = runBlocking {
        val db = inMemoryDb()
        val repo = testRepository(db, app.filesDir)
        SampleData.seed(repo, app.filesDir)
        val all = repo.observeAll().first()
        HomeState(
            loaded = true,
            total = all.size,
            counts = repo.observeCounts().first(),
            articleOfTheDay = all.first { it.title == "Ana Souza" },
            recent = repo.observeRecent(5).first(),
            now = 1_000L,
        ).also { db.close() }
    }

    @Test fun home_withData() {
        installSyncImageLoader(app)
        val state = stateWithData()
        var opened: Pair<Category, Subcategory?>? = null
        compose.setContent {
            PaulinWikiTheme {
                HomeScreen(state, onOpenArticle = {}, onOpenCategory = { c, s -> opened = c to s }, onCreate = {})
            }
        }
        compose.onNodeWithText("Bem-vindo à PaulinWiki").assertExists()
        compose.onNodeWithText("ARTIGO DO DIA", substring = true).assertExists()
        compose.onNodeWithText("Pessoas › IFTM · UFU").assertExists()
        compose.capture("home_with_data")
        compose.onNodeWithTag("home_list").performScrollToNode(hasText("Família"))
        compose.onNodeWithText("NAVEGAR").assertExists()
        compose.onNodeWithText("Família").performClick()
        assertEquals(Category.PESSOA to Subcategory.FAMILIA, opened)
        compose.onNodeWithTag("home_list").performScrollToNode(hasText("EDITADOS RECENTEMENTE"))
        compose.capture("home_with_data_scrolled")
    }

    @Test fun home_empty() {
        var created = false
        compose.setContent {
            PaulinWikiTheme {
                HomeScreen(
                    HomeState(loaded = true, total = 0, counts = Category.entries.associateWith { 0 }, articleOfTheDay = null, recent = emptyList(), now = 0),
                    onOpenArticle = {}, onOpenCategory = { _, _ -> }, onCreate = { created = true },
                )
            }
        }
        compose.onNodeWithText("Crie sua primeira página").performClick()
        assertEquals(true, created)
        compose.capture("home_empty")
    }

    private fun entry(id: Long, name: String, b: String, owner: Boolean = false): com.paulinwiki.domain.BirthdayEntry {
        val today = java.time.LocalDate.of(2026, 11, 25)
        val p = com.paulinwiki.domain.ArticleSummary(id, Category.PESSOA, name, null, emptyList(), null, "", 0, isOwner = owner, birthday = b)
        return com.paulinwiki.domain.BirthdayEntry(p, com.paulinwiki.domain.Birthday.upcoming(b, today)!!)
    }

    @Test fun birthdaysTab_countdown_andOwnerBanner() {
        val birthdays = listOf(entry(9, "Paulo", "25/11/2000", owner = true), entry(1, "Ana Souza", "26/11/2001"), entry(2, "Bruno Lima", "12/03"))
        val state = HomeState(loaded = true, total = 3, counts = Category.entries.associateWith { 0 }, birthdays = birthdays)
        var tab by androidx.compose.runtime.mutableIntStateOf(0)
        val opened = mutableListOf<Long>()
        compose.setContent {
            PaulinWikiTheme {
                HomeTabs(state, tab, { tab = it }, onOpenArticle = { opened += it }, onOpenCategory = { _, _ -> }, onCreate = {}, notificationsGranted = false)
            }
        }
        compose.onNodeWithText("FELIZ ANIVERSÁRIO, PAULO!").assertExists()
        compose.onNodeWithText("LEVEL 26 DESBLOQUEADO · Hoje o dia é todo seu!").assertExists()
        compose.capture("home_owner_birthday")
        compose.onNodeWithText("🎂 Aniversários (1 hoje)").performClick()
        compose.onNodeWithText("Ativar avisos").assertExists()
        compose.onNodeWithText("★ VOCÊ").assertExists()
        compose.onNodeWithText("26/11 · faz 25 anos").assertExists()
        compose.onNodeWithText("Hoje!").assertExists()
        compose.capture("home_birthdays")
        compose.onNodeWithText("Ana Souza").performClick()
        assertEquals(listOf(1L), opened)
    }
}
