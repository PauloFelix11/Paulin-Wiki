package com.paulinwiki.ui.article

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.capture
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.installSyncImageLoader
import com.paulinwiki.testing.testRepository
import com.paulinwiki.ui.theme.PaulinWikiTheme
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
@Config(qualifiers = "w411dp-h2600dp-xhdpi")
class ArticleScreenshotTest {
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val today = LocalDate.of(2026, 11, 24)
    private val urls = mutableListOf<String>()
    private val opened = mutableListOf<Long>()

    @Before fun setUp() = installSyncImageLoader(app)

    private fun render(pick: (SampleData.Ids) -> Long, dark: Boolean = false) {
        val state = runBlocking {
            val db = inMemoryDb()
            val repo = testRepository(db, app.filesDir)
            val ids = SampleData.seed(repo, app.filesDir)
            articleStateFlow(repo, pick(ids)).first { it != null }!!.also { db.close() }
        }
        compose.setContent {
            PaulinWikiTheme(darkTheme = dark) { Surface {
                ArticleScreen(
                    state = state, today = today, onBack = {}, onEdit = {}, onDelete = {},
                    onOpenArticle = { opened += it }, onOpenCategory = { _, _ -> }, onOpenUrl = { urls += it },
                )
            } }
        }
    }

    @Test fun person_full() {
        render({ it.ana })
        compose.onNodeWithText("Aniversário").assertExists()
        compose.onNodeWithText("12/03/2001 (25 anos)").assertExists()
        compose.onNodeWithText("Primeira aparição").assertExists()
        compose.onNodeWithText("Aparições").assertExists()
        compose.onNodeWithText("Categorias:").assertExists()
        compose.capture("article_person")
        compose.onNodeWithText("Abrir álbum no Google Fotos").performClick()
        assertEquals(listOf("https://photos.app.goo.gl/exemplo"), urls)
    }

    @Test fun person_dark() {
        render({ it.ana }, dark = true)
        compose.capture("article_person_dark")
    }

    @Test fun place_full() {
        render({ it.uberaba })
        compose.onNodeWithText("Brasil › Minas Gerais").assertExists()
        compose.onNodeWithText("Abrir no Maps").performClick()
        assertEquals(listOf("geo:0,0?q=Uberaba%2C+MG"), urls)
        compose.capture("article_place")
    }

    @Test fun place_withChildren() {
        render({ it.mg })
        compose.onNodeWithText("Lugares aqui").assertExists()
        compose.onNodeWithText("Uberaba").performClick()
        assertEquals(1, opened.size)
    }

    @Test fun media_full() {
        render({ it.filme })
        compose.onNodeWithText("Direção").assertExists()
        compose.onNodeWithText("8,7 / 10").assertExists()
        compose.onNodeWithText("Personagens favoritos").assertExists()
        compose.onNodeWithText("Pessoas que me lembram").assertExists()
        compose.onNodeWithText("Filmow").assertExists()
        compose.capture("article_media")
        compose.onNodeWithText("TMDB").performClick()
        assertEquals(listOf("https://www.themoviedb.org/movie/598?language=pt-BR"), urls)
    }

    @Test fun album_labels() {
        render({ it.album })
        compose.onNodeWithText("Artista").assertExists()
        compose.onNodeWithText("Faixas favoritas").assertExists()
        compose.onNodeWithText("Trecho favorito").assertExists()
        compose.capture("article_album")
    }
}
