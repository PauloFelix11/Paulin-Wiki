package com.paulinwiki.ui.navigation

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.compose.rememberNavController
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
class WikiScaffoldTest {
    @get:Rule val compose = createComposeRule()

    private fun tab(label: String) =
        compose.onNode(hasText(label) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))

    @Test fun bottomBarSwitchesTabs_andSearchHidesBars() {
        compose.setContent { PaulinWikiTheme { WikiScaffold(rememberNavController()) } }
        tab("Início").assertIsSelected()
        compose.capture("scaffold_home")
        tab("Lugares").performClick()
        tab("Lugares").assertIsSelected()
        tab("Pets").performClick()
        tab("Pets").assertIsSelected()
        compose.onNodeWithText("Nenhuma página aqui ainda", substring = true).assertExists()
        compose.onNodeWithContentDescription("Buscar").performClick()
        compose.onNodeWithText("Buscar na PaulinWiki").assertExists()
        tab("Pessoas").assertDoesNotExist()
    }
}
