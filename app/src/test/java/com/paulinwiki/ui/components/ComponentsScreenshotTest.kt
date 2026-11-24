package com.paulinwiki.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.capture
import com.paulinwiki.testing.installSyncImageLoader
import com.paulinwiki.ui.theme.PaulinWikiTheme
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ComponentsScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before fun setUp() = installSyncImageLoader(app)

    @Test fun infoboxPerson() {
        val photo = SampleData.image(app.filesDir, "ana", "AS", 0xFF19873A.toInt(), 0xFF111111.toInt())
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                Surface {
                    Infobox(
                        title = "Ana Souza",
                        image = photo,
                        placeholderIcon = Icons.Filled.Person,
                        rows = listOf(
                            InfoRow("Nome completo", "Ana Clara de Souza"),
                            InfoRow("Apelido(s)", "Aninha"),
                            InfoRow("Aniversário", "12/03/2001 (25 anos)"),
                            InfoRow("Ocupação", "  "),
                            InfoRow("Relação comigo", "Amiga"),
                        ),
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        }
        compose.onNodeWithText("Aniversário").assertExists()
        compose.onNodeWithText("Informações básicas").assertExists()
        compose.onAllNodesWithText("Ocupação").assertCountEquals(0)
        compose.capture("component_infobox")
    }

    @Test fun sectionAndToc() {
        var clicked = -1
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                Surface {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        TableOfContents(listOf("Descrição", "Sentimentos", "Curiosidades"), onClick = { clicked = it })
                        WikiSection("Descrição") { Text("Ana foi uma das primeiras amizades do IFTM.") }
                        CategoryFooter(listOf("Pessoas" to {}, "IFTM" to {}, "UFU" to {}))
                    }
                }
            }
        }
        compose.onNodeWithText("Conteúdo").assertExists()
        compose.onNodeWithText("2 Sentimentos").performClick()
        assertEquals(1, clicked)
        compose.onNodeWithText("Categorias:").assertExists()
        compose.capture("component_section_toc")
    }

    @Test fun articleCardWithRating() {
        val cover = SampleData.image(app.filesDir, "cdd", "CDD", 0xFFB45309.toInt(), 0xFF111111.toInt(), 400, 600)
        val media = ArticleSummary(1, Category.MIDIA, "Cidade de Deus", cover, listOf(Subcategory.FILME), 87, "", 0)
        val person = ArticleSummary(2, Category.PESSOA, "Pessoa sem foto", null, listOf(Subcategory.IFTM, Subcategory.UFU), null, "", 0)
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                Surface {
                    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        ArticleCard(media, onClick = {}, modifier = Modifier.width(170.dp))
                        ArticleCard(person, onClick = {}, modifier = Modifier.width(170.dp))
                    }
                }
            }
        }
        compose.onNodeWithText("8,7").assertExists()
        compose.onNodeWithText("IFTM · UFU").assertExists()
        compose.capture("component_cards")
    }

    @Test fun ratingBar() {
        compose.setContent { PaulinWikiTheme(darkTheme = false) { Surface { RatingBar(87, Modifier.padding(16.dp)) } } }
        compose.onNodeWithText("8,7 / 10").assertExists()
    }
}
