package com.paulinwiki.ui.edit

import com.paulinwiki.ai.AiError
import com.paulinwiki.ai.AiFillResult
import com.paulinwiki.ai.AiFiller
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.MainDispatcherRule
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
        AiFillViewModel { _, _, _ -> AiFillResult(values, cost) }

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
        val out = v.applyTo(ana)
        assertEquals("Engenheira", out.occupation)
        assertEquals("Ama gatos", out.trivia)
        assertEquals(3L, out.parentId)
        assertEquals("images/a.jpg", out.imagePath)
        assertEquals(9L, out.tmdbId)
        v.toggle("ocupacao")
        assertEquals("Arquiteta", v.applyTo(ana).occupation)
    }

    @Test fun error_keepsNotes() = runTest {
        val v = AiFillViewModel { _, _, _ -> throw AiError.Network() }
        v.setNotes("minhas notas")
        v.run(ana, Subcategory.IFTM)
        assertEquals(AiFillState.Input("minhas notas", "Sem conexão com a internet"), v.state.first { it is AiFillState.Input && it.error != null })
    }

    @Test fun missingNotes_message_withoutCallingAi() = runTest {
        val v = AiFillViewModel { _, _, _ -> fail("não devia chamar a IA"); error("x") }
        v.run(ana, Subcategory.IFTM)
        assertEquals("Escreva suas anotações sobre a pessoa", (v.state.value as AiFillState.Input).error)
    }

    @Test fun costIsKept() = runTest {
        val v = vm(mapOf("cidade_natal" to "Uberaba"), cost = 0.0021)
        v.setNotes("notas")
        v.run(ana, Subcategory.IFTM)
        assertEquals(0.0021, v.preview().costUsd, 1e-9)
    }
}
