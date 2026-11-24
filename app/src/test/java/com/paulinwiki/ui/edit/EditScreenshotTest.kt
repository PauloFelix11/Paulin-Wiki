package com.paulinwiki.ui.edit

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.data.images.ImageStore
import com.paulinwiki.domain.Category
import com.paulinwiki.testing.MainDispatcherRule
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.capture
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.installSyncImageLoader
import com.paulinwiki.ui.theme.PaulinWikiTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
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
class EditScreenshotTest {
    @get:Rule val main = MainDispatcherRule()
    @get:Rule val compose = createComposeRule()
    private val app get() = ApplicationProvider.getApplicationContext<android.app.Application>()

    @Before fun setUp() = installSyncImageLoader(app)

    private fun show(pick: (SampleData.Ids) -> Long, name: String, waitFor: String? = null) {
        val db = inMemoryDb()
        val images = ImageStore(app.filesDir, app.contentResolver)
        val repo = com.paulinwiki.data.WikiRepository(db, images) { 1_000L }
        val ids = runBlocking { SampleData.seed(repo, app.filesDir) }
        val vm = EditArticleViewModel(repo, images, pick(ids), null, null)
        runBlocking { vm.state.first { it.loaded } }
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) { Surface { EditArticleScreen(vm, onCancel = {}, onSaved = {}, onSearchCover = null) } }
        }
        // Lugares e pessoas chegam do banco de forma assíncrona: espera antes de capturar.
        waitFor?.let { text -> compose.waitUntil(10_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() } }
        compose.capture(name)
    }

    @Test fun edit_person() {
        show({ it.ana }, "edit_person")
        compose.onNodeWithText("Editar página").assertExists()
        compose.onNodeWithText("Uma curiosidade por linha").assertExists()
        compose.onNodeWithText("Adicionar fotos").assertExists()
    }

    @Test fun edit_media_film() {
        show({ it.filme }, "edit_media_film")
        compose.onNodeWithText("Direção").assertExists()
        compose.onNodeWithText("Personagens favoritos").assertExists()
        compose.onNodeWithText("Momento favorito").assertExists()
        compose.onNodeWithText("8,7").assertExists()
        compose.onNodeWithText("Buscar capa e dados").assertExists()
    }

    @Test fun edit_place() {
        show({ it.uberaba }, "edit_place", waitFor = "Minas Gerais")
        compose.onNodeWithText("Localizado em").assertExists()
        compose.onNodeWithText("Minas Gerais").assertExists()
    }

    @Suppress("unused") private val keep = Category.PESSOA
}
