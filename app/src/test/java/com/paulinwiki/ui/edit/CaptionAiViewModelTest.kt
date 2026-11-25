package com.paulinwiki.ui.edit

import com.paulinwiki.ai.AiCaptionResult
import com.paulinwiki.ai.AiCaptioner
import com.paulinwiki.ai.AiError
import com.paulinwiki.ai.CaptionRequest
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.testing.MainDispatcherRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class CaptionAiViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val ana = Article(id = 7, category = Category.PESSOA, title = "Ana")
    private val requests = mutableListOf<CaptionRequest>()
    private fun vm(answer: suspend (CaptionRequest) -> AiCaptionResult) = CaptionAiViewModel(
        captioner = AiCaptioner { r -> requests += r; answer(r) },
        imageBytes = { byteArrayOf(9) },
    )

    @Test fun run_withPhoto_givesResult_andApplyReturnsText() = runTest {
        val v = vm { AiCaptionResult("Formatura", 0.001) }
        v.setInstruction("na formatura")
        v.run(ana, "images/a.jpg", titles = listOf("Bia"), otherCaptions = emptyList())
        assertEquals(CaptionAiState.Result("Formatura", 0.001), v.state.value)
        assertEquals(1, requests.single().image?.size)
        assertEquals("na formatura", requests.single().instruction)
        v.edit("Formatura no IFTM")
        assertEquals("Formatura no IFTM", v.take())
        assertTrue(v.state.value is CaptionAiState.Input)
    }

    @Test fun run_withoutPhoto_sendsNoImage() = runTest {
        val v = vm { AiCaptionResult("x", 0.0) }
        v.setUsePhoto(false)
        v.setInstruction("show do Milton")
        v.run(ana, "images/a.jpg", emptyList(), emptyList())
        assertNull(requests.single().image)
    }

    @Test fun error_keepsInstruction() = runTest {
        val v = vm { throw AiError.RateLimited() }
        v.setInstruction("abc")
        v.run(ana, "images/a.jpg", emptyList(), emptyList())
        val s = v.state.value as CaptionAiState.Input
        assertEquals("abc", s.instruction)
        assertEquals(AiError.RateLimited().message, s.error)
    }

    @Test fun cancel_returnsToInput_andIgnoresLateAnswer() = runTest {
        val gate = CompletableDeferred<AiCaptionResult>()
        var cancelled = false
        val v = vm { try { gate.await() } catch (e: CancellationException) { cancelled = true; throw e } }
        v.setInstruction("x")
        v.run(ana, "images/a.jpg", emptyList(), emptyList())
        assertEquals(CaptionAiState.Loading, v.state.value)
        v.cancel()
        assertTrue(cancelled)
        gate.complete(AiCaptionResult("tarde", 0.0))
        assertEquals("x", (v.state.value as CaptionAiState.Input).instruction)
    }
}
