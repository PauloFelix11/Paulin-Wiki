package com.paulinwiki.ui.edit

import com.paulinwiki.ai.AiError
import com.paulinwiki.ai.AiFillResult
import com.paulinwiki.ai.AiFiller
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.MainDispatcherRule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test

class AiFillViewModelTest {
    @get:Rule val main = MainDispatcherRule()

    private val ana = Article(
        id = 7, category = Category.PESSOA, title = "Ana", occupation = "Engenheira",
        parentId = 3, imagePath = "images/a.jpg", tmdbId = 9,
    )

    private fun vm(values: Map<String, String>, cost: Double = 0.0003) =
        AiFillViewModel { _, _, _, _ -> AiFillResult(values, cost) }

    private suspend fun AiFillViewModel.preview() = state.first { it is AiFillState.Preview } as AiFillState.Preview

    @Test fun preview_selectsOnlyEmptyFields() = runTest {
        val v = vm(mapOf("ocupacao" to "Arquiteta", "curiosidades" to "Ama gatos"))
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        val items = v.preview().items.associateBy { it.field.key }
        assertFalse(items.getValue("ocupacao").selected)
        assertEquals("Engenheira", items.getValue("ocupacao").current)
        assertTrue(items.getValue("curiosidades").selected)
    }

    @Test fun preview_omitsBlankAndUnchangedProposals() = runTest {
        val v = vm(mapOf("ocupacao" to "Engenheira", "apelidos" to "  ", "cidade_natal" to "Uberaba"))
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        assertEquals(listOf("cidade_natal"), v.preview().items.map { it.field.key })
    }

    @Test fun replaceFilled_selectsAll() = runTest {
        val v = vm(mapOf("ocupacao" to "Arquiteta", "curiosidades" to "Ama gatos"))
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        v.preview()
        v.setReplaceFilled(true)
        assertTrue(v.preview().items.all { it.selected })
        v.setReplaceFilled(false)
        assertFalse(v.preview().items.single { it.field.key == "ocupacao" }.selected)
    }

    @Test fun applyTo_changesOnlySelectedFields_andNeverLinksOrPhoto() = runTest {
        val v = vm(mapOf("ocupacao" to "Arquiteta", "curiosidades" to "Ama gatos"))
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        v.preview()
        v.toggle("ocupacao")
        val out = v.applyTo(ana)
        assertEquals("Arquiteta", out.occupation)
        assertEquals("Ama gatos", out.trivia)
        assertEquals(3L, out.parentId)
        assertEquals("images/a.jpg", out.imagePath)
        assertEquals(9L, out.tmdbId)
    }

    @Test fun error_keepsNotes() = runTest {
        val v = AiFillViewModel { _, _, _, _ -> throw AiError.Network() }
        v.setNotes("minhas notas")
        v.run(ana, Subcategory.IFTM)
        assertEquals(AiFillState.Input("minhas notas", "Sem conexão com a internet"), v.state.first { it is AiFillState.Input && it.error != null })
    }

    @Test fun missingNotes_message_withoutCallingAi() = runTest {
        val v = AiFillViewModel { _, _, _, _ -> fail("não devia chamar a IA"); error("x") }
        v.run(ana, Subcategory.IFTM)
        assertEquals(com.paulinwiki.ai.AiError.MissingNotes().message, (v.state.value as AiFillState.Input).error)
    }

    @Test fun costIsKept() = runTest {
        val v = vm(mapOf("cidade_natal" to "Uberaba"), cost = 0.0021)
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        assertEquals(0.0021, v.preview().costUsd, 1e-9)
    }

    /** Revisão #2: a prévia antiga não pode sobrescrever o que Paulin digitou depois. */
    @Test fun applyTo_skipsFieldsChangedSinceRun() = runTest {
        val v = vm(mapOf("curiosidades" to "Ama gatos", "cidade_natal" to "Uberaba"))
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        v.preview()
        val edited = ana.copy(trivia = "Escrito à mão")
        val out = v.applyTo(edited)
        assertEquals("Escrito à mão", out.trivia)
        assertEquals("Uberaba", out.hometown)
    }

    @Test fun applyTo_resetsToNotes() = runTest {
        val v = vm(mapOf("curiosidades" to "Ama gatos"))
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        v.preview()
        v.applyTo(ana)
        assertEquals(AiFillState.Input("notas"), v.state.value)
    }

    /** Revisão #3: valores que não podem ser aplicados não aparecem na prévia. */
    @Test fun preview_omitsValuesThatCannotBeApplied() = runTest {
        val filme = Article(category = Category.MIDIA, title = "X")
        val v = vm(mapOf("status" to "Assistido", "nota" to "9/10", "genero" to "Drama"))
        v.run(filme, Subcategory.FILME)
        assertEquals(listOf("genero"), v.preview().items.map { it.field.key })
    }

    private class SlowFiller : AiFiller {
        val gate = CompletableDeferred<AiFillResult>()
        var calls = 0
        var cancelled = false
        override suspend fun fill(article: Article, sub: Subcategory?, notes: String, mentionTitles: List<String>): AiFillResult {
            calls++
            return try { gate.await() } catch (e: CancellationException) { cancelled = true; throw e }
        }
    }

    @Test fun cancel_stopsTheCall_andReturnsToNotes() = runTest {
        val filler = SlowFiller()
        val v = AiFillViewModel(filler)
        v.setNotes("minhas notas")
        v.run(ana, Subcategory.IFTM)
        assertEquals(AiFillState.Loading, v.state.value)
        v.cancel()
        assertTrue(filler.cancelled)
        assertEquals(AiFillState.Input("minhas notas"), v.state.value)
        filler.gate.complete(AiFillResult(mapOf("ocupacao" to "Professora"), 0.0))
        assertEquals(AiFillState.Input("minhas notas"), v.state.value)
    }

    @Test fun cancel_thenRunAgain_works() = runTest {
        val filler = SlowFiller()
        val v = AiFillViewModel(filler)
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        v.cancel()
        v.run(ana, Subcategory.IFTM)
        assertEquals(2, filler.calls)
        assertEquals(AiFillState.Loading, v.state.value)
    }

    @Test fun backToNotes_whileLoading_keepsTheCallRunning() = runTest {
        val filler = SlowFiller()
        val v = AiFillViewModel(filler)
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        v.backToNotes()
        assertEquals(AiFillState.Loading, v.state.value)
        assertFalse(filler.cancelled)
        filler.gate.complete(AiFillResult(mapOf("ocupacao" to "Professora"), 0.0))
        assertTrue(v.state.value is AiFillState.Preview)
    }
}
