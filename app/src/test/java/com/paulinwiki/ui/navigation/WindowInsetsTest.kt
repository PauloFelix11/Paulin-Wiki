package com.paulinwiki.ui.navigation

import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.compose.rememberNavController
import com.paulinwiki.ui.theme.PaulinWikiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Com as barras do sistema por cima (edge-to-edge), as telas cheias não podem somar o espaço da barra de status duas vezes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class WindowInsetsTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun searchTopBar_appliesStatusBarOnce_andIsDarkBehindIt() {
        val statusBarPx = 72
        compose.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(compose.activity.window, false) }
        compose.setContent { PaulinWikiTheme(darkTheme = false) { WikiScaffold(rememberNavController()) } }
        compose.runOnUiThread {
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBarPx, 0, 0))
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, 48))
                .build()
            ViewCompat.dispatchApplyWindowInsets(compose.activity.window.decorView, insets)
        }
        compose.onNodeWithContentDescription("Buscar").performClick()
        compose.waitForIdle()

        val backTopPx = with(compose.density) { compose.onNodeWithContentDescription("Voltar").getBoundsInRoot().top.toPx() }
        assertTrue("botão Voltar em y=$backTopPx px (barra de status = $statusBarPx px)", backTopPx < statusBarPx * 1.6f)

        val pixel = compose.onRoot().captureToImage().toPixelMap()[20, statusBarPx / 2]
        assertTrue("faixa da barra de status deveria ser escura, luminância=${pixel.luminance()}", pixel.luminance() < 0.2f)
    }

}
