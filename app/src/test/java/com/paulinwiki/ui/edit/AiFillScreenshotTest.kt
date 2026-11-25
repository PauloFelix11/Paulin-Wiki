package com.paulinwiki.ui.edit

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import com.paulinwiki.ai.AiFields
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.capture
import com.paulinwiki.ui.theme.PaulinWikiTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class AiFillScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun show(state: AiFillState, category: Category = Category.PESSOA, onCancel: () -> Unit = {}) = compose.setContent {
        PaulinWikiTheme {
            Surface {
                AiFillContent(
                    state = state, category = category,
                    onNotes = {}, onRun = {}, onToggle = {}, onReplaceFilled = {}, onApply = {}, onBack = {}, onCancel = onCancel,
                )
            }
        }
    }

    @Test fun ai_fill_input() {
        show(AiFillState.Input("Conheci a Ana no 1º ano do IFTM, em 2016. Ela é engenheira civil e torce para o Cruzeiro."))
        compose.onNodeWithText("Preencher").assertExists()
        compose.capture("ai_fill_input")
    }

    @Test fun ai_fill_preview() {
        val f = AiFields.forArticle(Category.PESSOA, Subcategory.IFTM).associateBy { it.key }
        show(
            AiFillState.Preview(
                items = listOf(
                    PreviewItem(f.getValue("ocupacao"), "Engenheira", "Engenheira civil", false),
                    PreviewItem(f.getValue("primeira_aparicao"), "", "1º ano do IFTM, 2016", true),
                    PreviewItem(f.getValue("curiosidades"), "", "Torce para o Cruzeiro", true),
                ),
                replaceFilled = false,
                costUsd = 0.0003,
            ),
        )
        compose.onNodeWithText("Também substituir campos já preenchidos").assertExists()
        compose.onNodeWithText("Aplicar").assertExists()
        compose.onNodeWithText("Custo desta chamada: US$ 0,0003").assertExists()
        compose.capture("ai_fill_preview")
    }

    @Test fun ai_fill_loading_hasCancel() {
        var cancelled = false
        show(AiFillState.Loading, onCancel = { cancelled = true })
        compose.onNodeWithText(AI_CANCEL_COST_NOTE).assertExists()
        compose.capture("ai_fill_loading")
        compose.onNodeWithText("Cancelar").performClick()
        org.junit.Assert.assertTrue(cancelled)
    }

    @Test fun caption_ai_input_andResult() {
        var state by androidx.compose.runtime.mutableStateOf<CaptionAiState>(CaptionAiState.Input("foi na formatura"))
        var used = false
        compose.setContent {
            PaulinWikiTheme {
                Surface {
                    CaptionAiContent(
                        state = state, path = "images/x.jpg", index = 0, articles = emptyList(), excludeId = 0,
                        onInstruction = {}, onUsePhoto = {}, onRun = {}, onCancel = {}, onEdit = {}, onUse = { used = true }, onBack = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Deixar a IA ver a foto").assertExists()
        compose.capture("caption_ai_input")
        state = CaptionAiState.Result("Formatura no IFTM com @[Ana Souza]", 0.0012)
        compose.onNodeWithText("Usar legenda").performClick()
        org.junit.Assert.assertTrue(used)
    }
}
