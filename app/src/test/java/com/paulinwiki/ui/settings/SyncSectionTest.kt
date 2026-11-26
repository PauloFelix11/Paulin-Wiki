package com.paulinwiki.ui.settings

import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.paulinwiki.sync.Prefer
import com.paulinwiki.sync.SyncResult
import com.paulinwiki.sync.SyncStatus
import com.paulinwiki.ui.theme.PaulinWikiTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SyncSectionTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val calls = mutableListOf<String>()

    private fun show(status: SyncStatus) = compose.setContent {
        PaulinWikiTheme {
            Surface {
                SyncSection(SyncUi(status, { calls += "connect" }, { calls += "sync" }, { calls += "off" }, { calls += it.name }))
            }
        }
    }

    @Test fun desligadaOfereceConectar() {
        show(SyncStatus.Desligado)
        compose.onNodeWithText("Desligada.").assertExists()
        compose.onNodeWithText("Conectar ao Google Drive").performClick()
        assertEquals(listOf("connect"), calls)
    }

    @Test fun ligadaSincronizaEDesconecta() {
        show(SyncStatus.Ok(SyncResult.ENVIADO, 1000))
        compose.onNodeWithText("Enviado para o Drive ✓", substring = true).assertExists()
        compose.onNodeWithText("Sincronizar agora").performClick()
        compose.onNodeWithText("Desconectar").performClick()
        assertEquals(listOf("sync", "off"), calls)
    }

    @Test fun conflitoPedeEscolha() {
        show(SyncStatus.Conflito)
        compose.onNodeWithText("Manter a do Drive").performClick()
        compose.onNodeWithText("Manter a deste celular").performClick()
        assertEquals(listOf(Prefer.REMOTE.name, Prefer.LOCAL.name), calls)
    }
}
