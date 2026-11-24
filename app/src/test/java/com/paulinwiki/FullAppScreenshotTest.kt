package com.paulinwiki

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.capture
import com.paulinwiki.testing.installSyncImageLoader
import com.paulinwiki.testing.withRole
import com.paulinwiki.ui.navigation.WikiScaffold
import com.paulinwiki.ui.theme.PaulinWikiTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Sobe o app de verdade (banco do app + navegação) e percorre as telas principais por cliques. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class FullAppScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<PaulinWikiApp>()

    private fun waitForText(text: String) =
        compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test fun walkThroughMainScreens() {
        installSyncImageLoader(app)
        runBlocking { SampleData.seed(app.container.repository, app.filesDir) }
        compose.setContent { PaulinWikiTheme(darkTheme = false) { WikiScaffold(rememberNavController()) } }

        waitForText("ARTIGO DO DIA")
        compose.capture("app_1_home")

        compose.withRole("Pessoas", Role.Tab).performClick()
        waitForText("Ana Souza")
        compose.capture("app_2_people")

        compose.onNodeWithText("Ana Souza").performClick()
        waitForText("Informações básicas")
        compose.capture("app_3_person")

        compose.withRole("Mídias", Role.Tab).performClick()
        waitForText("Cidade de Deus")
        compose.onNodeWithText("Cidade de Deus").performClick()
        waitForText("Minha nota")
        compose.capture("app_4_media")

        compose.onNodeWithContentDescription("Editar").performClick()
        waitForText("Editar página")
        compose.capture("app_5_edit")
    }

    @Test fun launcherIcon() {
        compose.setContent {
            Box(Modifier.size(216.dp).clip(CircleShape).background(Color(0xFF111111))) {
                Image(painterResource(R.drawable.ic_launcher_foreground), contentDescription = null, modifier = Modifier.size(216.dp))
            }
        }
        compose.capture("launcher_icon")
    }
}
