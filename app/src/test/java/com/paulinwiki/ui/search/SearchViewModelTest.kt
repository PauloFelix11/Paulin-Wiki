package com.paulinwiki.ui.search

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.MainDispatcherRule
import com.paulinwiki.ui.theme.PaulinWikiTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    @get:Rule val compose = createComposeRule()

    private fun s(id: Long, c: Category, title: String) = ArticleSummary(id, c, title, null, emptyList(), null, "", 0)
    private val calls = mutableListOf<String>()

    private fun vm(results: List<ArticleSummary>) = SearchViewModel { q -> calls += q; results }

    @Test fun blankQuery_empty() = runTest {
        val v = vm(listOf(s(1, Category.PESSOA, "Ana")))
        v.onQuery("   ")
        advanceTimeBy(500)
        assertTrue(v.results.value.isEmpty())
        assertTrue(calls.isEmpty())
    }

    @Test fun groupsByCategory_inCategoryOrder() = runTest {
        val v = vm(listOf(s(3, Category.MIDIA, "Filme"), s(1, Category.PESSOA, "Ana"), s(2, Category.LUGAR, "Uberaba")))
        v.onQuery("a")
        advanceTimeBy(500)
        assertEquals(listOf(Category.PESSOA, Category.LUGAR, Category.MIDIA), v.results.value.keys.toList())
    }

    @Test fun debounce_onlyLastQueryRuns() = runTest {
        val v = vm(emptyList())
        v.onQuery("a")
        advanceTimeBy(100)
        v.onQuery("ab")
        advanceTimeBy(100)
        v.onQuery("abc")
        advanceTimeBy(500)
        assertEquals(listOf("abc"), calls)
    }

    @Test fun noResultsMessage_andOpen() {
        var opened = -1L
        var query by mutableStateOf("zzz")
        var results by mutableStateOf<Map<Category, List<ArticleSummary>>>(emptyMap())
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                Surface { SearchContent(query = query, results = results, onOpen = { opened = it }) }
            }
        }
        compose.onNodeWithText("Nada encontrado para “zzz”").assertExists()
        query = "an"
        results = mapOf(Category.PESSOA to listOf(ArticleSummary(7, Category.PESSOA, "Ana", null, listOf(Subcategory.IFTM), null, "", 0)))
        compose.onNodeWithText("Ana").performClick()
        assertEquals(7L, opened)
    }
}
