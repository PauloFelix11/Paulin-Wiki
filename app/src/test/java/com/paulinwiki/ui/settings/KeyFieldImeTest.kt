package com.paulinwiki.ui.settings

import android.text.InputType
import android.view.inputmethod.EditorInfo
import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.paulinwiki.ui.theme.PaulinWikiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Os campos de chave abrem o teclado como senha: o teclado não aprende nem sugere a chave. */
@RunWith(RobolectricTestRunner::class)
class KeyFieldImeTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun inputTypeOf(label: String): Int {
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                Surface {
                    SettingsContent(
                        state = SettingsState(tmdbKeySet = false, message = null, pendingImport = null, busy = false),
                        version = "1.1.0",
                        onSaveKey = {}, onExport = {}, onImport = {}, onConfirmImport = {}, onCancelImport = {}, onOpenUrl = {},
                    )
                }
            }
        }
        compose.onNodeWithText(label).performScrollTo().performClick()
        val info = EditorInfo()
        compose.runOnIdle {
            val focused = requireNotNull(compose.activity.window.decorView.findFocus()) { "nenhum campo focado" }
            focused.onCreateInputConnection(info)
        }
        return info.inputType and InputType.TYPE_MASK_VARIATION
    }

    @Test fun anthropicKeyField_isPassword() =
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, inputTypeOf("Chave da API da Anthropic"))

    @Test fun tmdbKeyField_isPassword() =
        assertEquals(InputType.TYPE_TEXT_VARIATION_PASSWORD, inputTypeOf("Chave da API do TMDB"))
}
