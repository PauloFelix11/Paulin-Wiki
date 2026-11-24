package com.paulinwiki.ui.edit

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import com.paulinwiki.ui.theme.PaulinWikiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RatingInputTest {
    @get:Rule val compose = createComposeRule()
    private var value by mutableStateOf<Int?>(null)

    private fun show(initial: Int?) {
        value = initial
        compose.setContent { PaulinWikiTheme(darkTheme = false) { RatingInput(value, onChange = { value = it }) } }
    }

    @Test fun startsWithoutRating() {
        show(null)
        compose.onNodeWithText("Sem nota").assertExists()
        compose.onNodeWithText("Dar nota").performClick()
        assertEquals(50, value)
    }

    @Test fun plusAndMinusAdjustByTenth() {
        show(87)
        compose.onNodeWithContentDescription("Aumentar nota").performClick()
        assertEquals(88, value)
        compose.onNodeWithContentDescription("Diminuir nota").performClick()
        compose.onNodeWithContentDescription("Diminuir nota").performClick()
        assertEquals(86, value)
        compose.onNodeWithText("8,6").assertExists()
    }

    @Test fun clampsAtBounds() {
        show(100)
        compose.onNodeWithContentDescription("Aumentar nota").performClick()
        assertEquals(100, value)
        value = 0
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Diminuir nota").performClick()
        assertEquals(0, value)
    }

    @Test fun sliderAtZeroIsZeroNotNull() {
        show(40)
        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress)).performSemanticsAction(SemanticsActions.SetProgress) { it(0f) }
        assertEquals(0, value)
    }

    @Test fun removeRating() {
        show(70)
        compose.onNodeWithText("Remover nota").performClick()
        assertNull(value)
    }
}
