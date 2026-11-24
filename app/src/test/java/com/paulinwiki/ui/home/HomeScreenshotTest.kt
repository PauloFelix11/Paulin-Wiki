package com.paulinwiki.ui.home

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
            PaulinWikiTheme(darkTheme = false) {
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
            PaulinWikiTheme(darkTheme = false) {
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
}
