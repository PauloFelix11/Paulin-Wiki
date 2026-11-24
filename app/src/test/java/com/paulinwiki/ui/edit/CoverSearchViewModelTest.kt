package com.paulinwiki.ui.edit

import android.graphics.Bitmap
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.covers.CoverSearch
import com.paulinwiki.covers.FakeFetcher
import com.paulinwiki.data.images.ImageStore
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.MainDispatcherRule
import com.paulinwiki.testing.capture
import com.paulinwiki.ui.theme.PaulinWikiTheme
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class CoverSearchViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    @get:Rule val tmp = TemporaryFolder()
    @get:Rule val compose = createComposeRule()

    private val wiki = listOf(
        "pt.wikipedia.org" to "wikipedia_pt_film.json",
        "titles=" to "wikipedia_en_titles.json",
        "en.wikipedia.org" to "wikipedia_en_search.json",
    )

    private fun images() = ImageStore(tmp.newFolder(), ApplicationProvider.getApplicationContext<android.app.Application>().contentResolver)

    private fun vm(rules: List<Pair<String, String?>>, key: String? = null, download: suspend (String) -> ByteArray = { throw IOException() }) =
        CoverSearchViewModel(CoverSearch(FakeFetcher(rules)) { key }, download, images())

    private suspend fun CoverSearchViewModel.settled() = state.first { it !is CoverUiState.Loading && it !is CoverUiState.Idle }

    @Test fun query_showsResults() = runTest {
        val v = vm(wiki)
        v.query(Subcategory.FILME, "Interestelar")
        val s = v.settled() as CoverUiState.Results
        assertEquals("Interstellar", s.items.first().title)
        assertTrue(s.failedSources.isEmpty())
    }

    @Test fun allSourcesFail_showsOfflineMessage() = runTest {
        val v = vm(emptyList())
        v.query(Subcategory.LIVRO, "Dom Casmurro")
        assertEquals(CoverUiState.Error("Sem conexão; tente de novo ou escolha da galeria"), v.settled())
    }

    @Test fun partialFailure_keepsResultsAndListsFailed() = runTest {
        val v = vm(listOf("themoviedb" to null) + wiki, key = "k")
        v.query(Subcategory.FILME, "x")
        val s = v.settled() as CoverUiState.Results
        assertEquals(listOf("TMDB"), s.failedSources)
        assertTrue(s.items.isNotEmpty())
    }

    @Test fun emptyResults_showsNothingFound() = runTest {
        val v = vm(listOf("googleapis" to "googlebooks_empty.json", "openlibrary" to "openlibrary_empty.json"))
        v.query(Subcategory.LIVRO, "xyz")
        assertEquals(CoverUiState.Results(emptyList(), emptyList()), v.settled())
    }

    @Test fun blankQuery_staysIdle() = runTest {
        val v = vm(wiki)
        v.query(Subcategory.FILME, "   ")
        assertEquals(CoverUiState.Idle, v.state.value)
    }

    @Test fun choose_downloadsAndStores() = runTest {
        val png = ByteArrayOutputStream().also {
            Bitmap.createBitmap(30, 45, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }.toByteArray()
        val v = vm(wiki, download = { png })
        val path = v.choose(CoverResult("https://x/y.jpg", "T", null, null, null, "Wikipédia"))
        assertTrue(path!!, Regex("^images/[0-9a-f-]{36}\\.jpg$").matches(path))
    }

    @Test fun choose_failureReturnsNullWithMessage() = runTest {
        val v = vm(wiki)
        assertNull(v.choose(CoverResult("https://x/y.jpg", "T", null, null, null, "Wikipédia")))
        assertEquals(CoverUiState.Error("Não foi possível baixar a imagem"), v.state.value)
    }

    @Test fun cover_sheet_results() {
        var picked: CoverResult? = null
        val items = listOf(
            CoverResult("https://a", "Interstellar", "2014", null, "Christopher Nolan", "Wikipédia"),
            CoverResult("https://b", "Guardiões da Galáxia", "2014", null, null, "Wikipédia"),
            CoverResult("https://c", "City of God", "2002", null, null, "Wikipédia"),
        )
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                Surface {
                    CoverSearchContent(
                        query = "Interestelar", onQueryChange = {}, onSearch = {},
                        state = CoverUiState.Results(items, listOf("TMDB")),
                        onPick = { picked = it }, onImageSearch = {}, onGallery = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Algumas fontes não responderam: TMDB").assertExists()
        compose.capture("cover_sheet_results")
        compose.onNodeWithText("City of God").performClick()
        assertEquals("https://c", picked?.imageUrl)
    }
}
