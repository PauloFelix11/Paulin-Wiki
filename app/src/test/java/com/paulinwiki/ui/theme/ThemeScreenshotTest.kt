package com.paulinwiki.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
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

    @Test
    fun greensMeetAaContrastOnWhiteAndBlack() {
        assertTrue(contrast(WikiColors.green, Color.White) >= 4.5)
        assertTrue(contrast(WikiColors.greenBright, WikiColors.black) >= 4.5)
    }

    @Test
    fun primaryReadableOnEverySurfaceOfBothThemes() {
        for ((name, scheme) in listOf("claro" to LightColors, "escuro" to DarkColors)) {
            val surfaces = mapOf(
                "background" to scheme.background,
                "surface" to scheme.surface,
                "surfaceVariant" to scheme.surfaceVariant,
                "surfaceContainer" to scheme.surfaceContainer,
            )
            for ((surfaceName, bg) in surfaces) {
                val c = contrast(scheme.primary, bg)
                assertTrue("tema $name: primary sobre $surfaceName = $c", c >= 4.5)
            }
            val onPrimary = contrast(scheme.onPrimary, scheme.primary)
            assertTrue("tema $name: onPrimary sobre primary = $onPrimary", onPrimary >= 4.5)
        }
    }

    @Test
    fun paletteSampleLight() = paletteSample(dark = false, name = "theme_light")

    @Test
    fun paletteSampleDark() = paletteSample(dark = true, name = "theme_dark")

    private fun paletteSample(dark: Boolean, name: String) {
        var primary = Color.Unspecified
        compose.setContent {
            PaulinWikiTheme(darkTheme = dark) {
                primary = MaterialTheme.colorScheme.primary
                Surface {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(Modifier.fillMaxWidth().background(WikiColors.black).padding(12.dp)) {
                            Text("PaulinWiki", color = Color.White, style = MaterialTheme.typography.titleLarge)
                        }
                        Text("Texto comum da wiki", style = MaterialTheme.typography.bodyLarge)
                        Text("Link verde", color = MaterialTheme.colorScheme.primary)
                        Button(onClick = {}) { Text("Botão") }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("build/outputs/roborazzi/$name.png")
        assertEquals(if (dark) WikiColors.greenBright else WikiColors.green, primary)
    }
}
