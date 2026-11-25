package com.paulinwiki.ui.edit

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.testing.capture
import com.paulinwiki.ui.theme.PaulinWikiTheme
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
class MentionFieldTest {
    @get:Rule val compose = createComposeRule()

    private fun s(id: Long, c: Category, title: String) = ArticleSummary(id, c, title, null, emptyList(), null, "", 0)
    private val articles = listOf(s(1, Category.PESSOA, "Ana Souza"), s(2, Category.LUGAR, "Uberaba"), s(3, Category.PESSOA, "Bruno"), s(9, Category.MIDIA, "Anastácia"))

    @Test fun typingAt_showsSuggestions_andPickingInsertsMention() {
        var text by mutableStateOf("")
        compose.setContent {
            PaulinWikiTheme { Surface { MentionField("Sentimentos", text, { text = it }, articles, excludeId = 9) } }
        }
        compose.onNode(hasSetTextAction()).performTextInput("Lembrei da @an")
        compose.onNodeWithTag("mention_suggestions").assertExists()
        compose.onNodeWithText("@Anastácia").assertDoesNotExist()
        compose.capture("mention_suggestions")
        compose.onNodeWithText("@Ana Souza").performClick()
        assertEquals("Lembrei da @[Ana Souza] ", text)
        compose.onNodeWithTag("mention_suggestions").assertDoesNotExist()
    }

    @Test fun suggestions_preferPrefixMatches() {
        val r = mentionSuggestions(articles + s(4, Category.PESSOA, "Joana"), "an", excludeId = 0)
        assertEquals(listOf("Ana Souza", "Anastácia", "Joana"), r.map { it.title })
    }
}
