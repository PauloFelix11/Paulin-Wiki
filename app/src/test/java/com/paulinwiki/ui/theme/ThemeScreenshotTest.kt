package com.paulinwiki.ui.theme

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.paulinwiki.ui.components.RatingBar
import com.paulinwiki.ui.navigation.WikiLogo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ThemeScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private fun contrast(a: Color, b: Color): Double {
        val la = a.luminance() + 0.05
        val lb = b.luminance() + 0.05
        return (maxOf(la, lb) / minOf(la, lb)).toDouble()
    }

    private val s = ArcadeColors
    private val surfaces = mapOf(
        "background" to s.background,
        "surface" to s.surface,
        "surfaceVariant" to s.surfaceVariant,
        "surfaceContainerLow" to s.surfaceContainerLow,
        "surfaceContainer" to s.surfaceContainer,
        "surfaceContainerHigh" to s.surfaceContainerHigh,
        "surfaceContainerHighest" to s.surfaceContainerHighest,
    )

    @Test
    fun textColorsMeetAaOnEverySurface() {
        val texts = mapOf("primary" to s.primary, "onSurface" to s.onSurface, "onSurfaceVariant" to s.onSurfaceVariant, "error" to s.error)
        for ((textName, fg) in texts) for ((surfaceName, bg) in surfaces) {
            val c = contrast(fg, bg)
            assertTrue("$textName sobre $surfaceName = $c", c >= 4.5)
        }
        assertTrue(contrast(s.onPrimary, s.primary) >= 4.5)
        assertTrue(contrast(s.onPrimaryContainer, s.primaryContainer) >= 4.5)
        assertTrue(contrast(s.onError, s.error) >= 4.5)
    }

    @Test
    fun bordersAreVisible() {
        for ((surfaceName, bg) in surfaces) {
            val c = contrast(s.outline, bg)
            assertTrue("outline sobre $surfaceName = $c", c >= 3.0)
        }
    }

    @Test
    fun arcadeFontsAreUsed() {
        assertEquals(Orbitron, WikiTypography.headlineLarge.fontFamily)
        assertEquals(Orbitron, WikiTypography.labelLarge.fontFamily)
        assertEquals(Exo2, WikiTypography.bodyLarge.fontFamily)
        assertEquals(Exo2, WikiTypography.titleSmall.fontFamily)
    }

    @Test
    fun paletteSample() {
        var primary = Color.Unspecified
        compose.setContent {
            PaulinWikiTheme {
                primary = MaterialTheme.colorScheme.primary
                Surface {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.fillMaxWidth().scanlines().padding(12.dp)) { WikiLogo() }
                        Text("Bem-vindo à PaulinWiki", style = MaterialTheme.typography.headlineMedium)
                        Text("Texto comum da wiki, com acentos: ação, coração, você.", style = MaterialTheme.typography.bodyLarge)
                        Text("Link verde", color = MaterialTheme.colorScheme.primary)
                        RatingBar(87)
                        ArcadeButton(onClick = {}) { Text("Preencher") }
                        ArcadeOutlinedButton(onClick = {}) { Text("Cancelar") }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/theme_arcade.png")
        assertEquals(WikiColors.neon, primary)
    }
}
