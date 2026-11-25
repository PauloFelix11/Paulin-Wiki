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
import org.junit.Assert.assertFalse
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

    private fun vm(
        rules: List<Pair<String, String?>>,
        key: String? = null,
        download: suspend (String) -> ByteArray = { throw IOException() },
        error: (String) -> Throwable = { IOException("falha simulada") },
        online: Boolean = true,
        details: suspend (CoverResult) -> com.paulinwiki.covers.MediaDetails? = { null },
        ai: com.paulinwiki.ai.AiCoverFinder? = null,
    ) = CoverSearchViewModel(
        CoverSearch(FakeFetcher(rules, error), retryDelay = {}) { key },
        download, images(),
        hasTmdbKey = { key != null }, isOnline = { online }, details = details, aiCovers = ai,
    )

    private suspend fun CoverSearchViewModel.settled() = state.first { it !is CoverUiState.Loading && it !is CoverUiState.AiLoading && it !is CoverUiState.Idle }

    @Test fun query_showsResults() = runTest {
        val v = vm(wiki)
        v.query(Subcategory.FILME, "Interestelar")
        val s = v.settled() as CoverUiState.Results
        assertEquals("Interstellar", s.items.first().title)
        assertTrue(s.failures.isEmpty())
    }

    @Test fun offline_saysNoInternet() = runTest {
        val v = vm(emptyList(), error = { java.net.UnknownHostException() })
        v.query(Subcategory.LIVRO, "Dom Casmurro")
        assertEquals(CoverUiState.Error("Sem conexão com a internet."), v.settled())
    }

    @Test fun deviceOffline_saysNoInternet() = runTest {
        val v = vm(emptyList(), online = false)
        v.query(Subcategory.LIVRO, "Dom Casmurro")
        assertEquals(CoverUiState.Error("Sem conexão com a internet."), v.settled())
    }

    /** O bug relatado: nos dados móveis as fontes respondem 429 e o app dizia "sem conexão". */
    @Test fun allSourcesRateLimited_isNotReportedAsOffline() = runTest {
        val v = vm(emptyList(), error = { com.paulinwiki.covers.HttpStatusException(429, 30) })
        v.query(Subcategory.FILME, "Interestelar")
        val message = (v.settled() as CoverUiState.Error).message
        assertFalse(message, "Sem conexão" in message)
        assertTrue(message, "Wikipédia (limite de acesso)" in message)
    }

    @Test fun tmdbHint_forFilmsWithoutKey() = runTest {
        val noKey = vm(emptyList(), error = { com.paulinwiki.covers.HttpStatusException(429, 30) })
        noKey.query(Subcategory.FILME, "x")
        noKey.settled()
        assertTrue(noKey.tmdbHint.value)
        val withKey = vm(emptyList(), key = "k", error = { com.paulinwiki.covers.HttpStatusException(429, 30) })
        withKey.query(Subcategory.FILME, "x")
        withKey.settled()
        assertFalse(withKey.tmdbHint.value)
        val book = vm(emptyList(), error = { com.paulinwiki.covers.HttpStatusException(429, 30) })
        book.query(Subcategory.LIVRO, "x")
        book.settled()
        assertFalse(book.tmdbHint.value)
    }

    @Test fun partialFailure_keepsResultsAndListsFailed() = runTest {
        val v = vm(listOf("themoviedb" to null) + wiki, key = "k")
        v.query(Subcategory.FILME, "x")
        val s = v.settled() as CoverUiState.Results
        assertEquals(listOf("TMDB"), s.failures.map { it.source })
        assertTrue(s.items.isNotEmpty())
    }

    @Test fun emptyResults_showsNothingFound() = runTest {
        val v = vm(listOf("googleapis" to "googlebooks_empty.json", "wikipedia.org" to "wikipedia_empty.json", "openlibrary" to "openlibrary_empty.json"))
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
        val path = v.choose(CoverResult("https://x/y.jpg", "T", null, null, null, "Wikipédia"), useCover = true)!!.imagePath!!
        assertTrue(path, Regex("^images/[0-9a-f-]{36}\\.jpg$").matches(path))
    }

    @Test fun choose_failureReturnsNullWithMessage() = runTest {
        val v = vm(wiki)
        assertNull(v.choose(CoverResult("https://x/y.jpg", "T", null, null, null, "Wikipédia"), useCover = true))
        assertEquals(CoverUiState.Error("Não foi possível baixar a imagem"), v.state.value)
    }

    @Test fun choose_detailsFail_keepsCoverAndFlags() = runTest {
        val png = ByteArrayOutputStream().also {
            Bitmap.createBitmap(30, 45, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it)
        }.toByteArray()
        val v = vm(wiki, download = { png }, details = { throw IOException("fora do ar") })
        val chosen = v.choose(CoverResult("https://x/y.jpg", "T", null, null, null, "Steam", sourceId = "1"), useCover = true)!!
        assertTrue(chosen.imagePath != null)
        assertNull(chosen.details)
        assertTrue(chosen.detailsFailed)
    }

    @Test fun choose_withoutCover_skipsDownload() = runTest {
        var downloaded = false
        val v = vm(wiki, download = { downloaded = true; ByteArray(0) }, details = { com.paulinwiki.covers.MediaDetails(genre = "Ação") })
        val chosen = v.choose(CoverResult("https://x/y.jpg", "T", null, null, null, "Steam", sourceId = "1"), useCover = false)!!
        assertFalse(downloaded)
        assertNull(chosen.imagePath)
        assertEquals("Ação", chosen.details!!.genre)
        assertFalse(chosen.detailsFailed)
    }

    @Test fun queryWithAi_showsAiResults() = runTest {
        val covers = listOf(
            CoverResult("https://a/1.jpg", "Interstellar", "2014", null, null, "IA"),
            CoverResult("https://a/2.jpg", "Interestelar", null, null, null, "IA"),
        )
        val v = vm(wiki, ai = { _, _ -> com.paulinwiki.ai.AiCoverResult(covers, 0.001) })
        v.queryWithAi(Subcategory.FILME, "Interestelar")
        val s = v.settled() as CoverUiState.Results
        assertEquals(2, s.items.size)
        assertTrue(s.items.all { it.source == "IA" })
    }

    @Test fun queryWithAi_showsAiLoading_andCancelGoesBackToIdle() = runTest {
        val gate = kotlinx.coroutines.CompletableDeferred<com.paulinwiki.ai.AiCoverResult>()
        var cancelled = false
        val v = vm(wiki, ai = { _, _ ->
            try { gate.await() } catch (e: kotlinx.coroutines.CancellationException) { cancelled = true; throw e }
        })
        v.queryWithAi(Subcategory.FILME, "Interestelar")
        assertEquals(CoverUiState.AiLoading, v.state.value)
        v.cancelAi()
        assertTrue(cancelled)
        assertEquals(CoverUiState.Idle, v.state.value)
    }

    @Test fun queryWithAi_errorMessage() = runTest {
        val v = vm(wiki, ai = { _, _ -> throw com.paulinwiki.ai.AiError.RateLimited() })
        v.queryWithAi(Subcategory.FILME, "x")
        assertEquals(CoverUiState.Error("Limite de uso da sua conta Anthropic. Confira seus créditos"), v.settled())
    }

    @Test fun queryWithAi_withoutFinder_isNoop() = runTest {
        val v = vm(wiki)
        v.queryWithAi(Subcategory.FILME, "x")
        assertEquals(CoverUiState.Idle, v.state.value)
    }

    @Test fun queryWithAi_dedupesUrls() = runTest {
        val dup = CoverResult("https://a/1.jpg", "A", null, null, null, "IA")
        val v = vm(wiki, ai = { _, _ -> com.paulinwiki.ai.AiCoverResult(listOf(dup, dup.copy(title = "B")), 0.0) })
        v.queryWithAi(Subcategory.FILME, "x")
        assertEquals(1, (v.settled() as CoverUiState.Results).items.size)
    }

    @Test fun queryWithAi_unexpectedError_showsMessage() = runTest {
        val v = vm(wiki, ai = { _, _ -> throw IllegalStateException("bloco desconhecido") })
        v.queryWithAi(Subcategory.FILME, "x")
        assertTrue(v.settled() is CoverUiState.Error)
    }

    @Test fun cover_sheet_results() {
        var picked: CoverResult? = null
        val items = listOf(
            CoverResult("https://a", "Interstellar", "2014", null, "Christopher Nolan", "Wikipédia"),
            CoverResult("https://b", "Guardiões da Galáxia", "2014", null, null, "Wikipédia"),
            CoverResult("https://c", "City of God", "2002", null, null, "Wikipédia"),
        )
        compose.setContent {
            PaulinWikiTheme {
                Surface {
                    CoverSearchContent(
                        query = "Interestelar", onQueryChange = {}, onSearch = {},
                        state = CoverUiState.Results(items, listOf(com.paulinwiki.covers.SourceFailure("TMDB", com.paulinwiki.covers.FailureKind.LIMITE))),
                        onPick = { picked = it }, onImageSearch = {}, onGallery = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Algumas fontes não responderam: TMDB (limite de acesso)").assertExists()
        compose.capture("cover_sheet_results")
        compose.onNodeWithText("City of God").performClick()
        assertEquals("https://c", picked?.imageUrl)
    }
}
