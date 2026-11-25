package com.paulinwiki.ui.edit

import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.onNodeWithTag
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
import org.junit.Assert.assertEquals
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

    private lateinit var vm: EditArticleViewModel

    private fun show(pick: (SampleData.Ids) -> Long, name: String, waitFor: String? = null) {
        val db = inMemoryDb()
        val images = ImageStore(app.filesDir, app.contentResolver)
        val repo = com.paulinwiki.data.WikiRepository(db, images) { 1_000L }
        val ids = runBlocking { SampleData.seed(repo, app.filesDir) }
        vm = EditArticleViewModel(repo, images, pick(ids), null, null)
        runBlocking { vm.state.first { it.loaded } }
        // Lugares chegam do banco de forma assíncrona: carrega antes de montar a tela.
        if (waitFor != null) runBlocking { kotlinx.coroutines.withTimeout(30_000) { vm.places.first { it.isNotEmpty() } } }
        compose.setContent {
            PaulinWikiTheme { Surface { EditArticleScreen(vm, onCancel = {}, onSaved = {}, onSearchCover = null) } }
        }
        // Lugares e pessoas chegam do banco de forma assíncrona: espera antes de capturar.
        waitFor?.let { text -> compose.waitUntil(30_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() } }
        compose.capture(name)
    }

    @Test fun edit_person() {
        show({ it.ana }, "edit_person")
        compose.onNodeWithText("Editar página").assertExists()
        compose.onNodeWithText("Uma curiosidade por linha", substring = true).assertExists()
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

    @Test fun birthday_digitsOnly_getSlashes_andKeyboardHasSlash() {
        show({ it.ana }, "edit_person_birthday")
        val field = compose.onNodeWithTag("birthday_field")
        field.performTextClearance()
        "05081999".forEach { field.performTextInput(it.toString()) }
        assertEquals("05/08/1999", vm.ui.draft.article.birthday)
        field.performTextClearance()
        field.performTextInput("1/2/2000")
        assertEquals("1/2/2000", vm.ui.draft.article.birthday)
    }

    @Test fun gallery_showsCaptionFields() {
        show({ it.ana }, "edit_person_captions")
        compose.onNodeWithText("Formatura do IFTM").assertExists()
        compose.onNodeWithText("Legenda da foto 2").assertExists()
    }

    @Test fun edit_owner_hasItsOwnFields() {
        val db = inMemoryDb()
        val images = ImageStore(app.filesDir, app.contentResolver)
        val repo = com.paulinwiki.data.WikiRepository(db, images) { 1_000L }
        val v = EditArticleViewModel(repo, images, 0, Category.PESSOA, null, owner = true)
        compose.setContent {
            PaulinWikiTheme { Surface { EditArticleScreen(v, onCancel = {}, onSaved = {}, onSearchCover = null) } }
        }
        compose.onNodeWithText("Paulo").assertExists()
        compose.onNodeWithText("Grupos").assertDoesNotExist()
        compose.onNodeWithText("Relação comigo").assertDoesNotExist()
        compose.onNodeWithText("Autoavaliação").assertExists()
        compose.onNodeWithText("Jogos favoritos").assertExists()
        compose.onNodeWithText("Anotações").assertExists()
        compose.capture("edit_owner")
    }

    @Test fun edit_pet_hasItsFields_andNoType() {
        val db = inMemoryDb()
        val images = ImageStore(app.filesDir, app.contentResolver)
        val repo = com.paulinwiki.data.WikiRepository(db, images) { 1_000L }
        val v = EditArticleViewModel(repo, images, 0, Category.PET, null)
        compose.setContent {
            PaulinWikiTheme { Surface { EditArticleScreen(v, onCancel = {}, onSaved = {}, onSearchCover = null) } }
        }
        compose.onNodeWithText("Tipo").assertDoesNotExist()
        compose.onNodeWithText("Espécie").assertExists()
        compose.onNodeWithText("Idade aproximada").assertExists()
        compose.onNodeWithText("História").assertExists()
        compose.onNodeWithText("Manias e particularidades").assertExists()
        compose.onNodeWithText("Carrossel de fotos (0/15)").assertExists()
        compose.capture("edit_pet")
    }

    @Test fun person_canJoinASecondGroup_fromTheEndOfTheSelection() {
        val db = inMemoryDb()
        val images = ImageStore(app.filesDir, app.contentResolver)
        val repo = com.paulinwiki.data.WikiRepository(db, images) { 1_000L }
        val v = EditArticleViewModel(repo, images, 0, Category.PESSOA, com.paulinwiki.domain.Subcategory.UFU)
        compose.setContent {
            PaulinWikiTheme { Surface { EditArticleScreen(v, onCancel = {}, onSaved = {}, onSearchCover = null) } }
        }
        compose.onNodeWithText("+ Adicionar outro grupo").performClick()
        compose.onNodeWithText("Band").performClick()
        assertEquals(setOf(com.paulinwiki.domain.Subcategory.UFU, com.paulinwiki.domain.Subcategory.BAND), v.ui.draft.subcategories)
        compose.onNodeWithText("A página aparece em UFU e Band.").assertExists()
        compose.capture("edit_person_two_groups")
        compose.onNodeWithContentDescription("Tirar do grupo UFU").performClick()
        assertEquals(setOf(com.paulinwiki.domain.Subcategory.BAND), v.ui.draft.subcategories)
    }

    @Test fun edit_story_fields_publishedChoice_andCharacters() {
        val db = inMemoryDb()
        val images = ImageStore(app.filesDir, app.contentResolver)
        val repo = com.paulinwiki.data.WikiRepository(db, images) { 1_000L }
        val v = EditArticleViewModel(repo, images, 0, Category.STORY, null)
        compose.setContent {
            PaulinWikiTheme { Surface { EditArticleScreen(v, onCancel = {}, onSaved = {}, onSearchCover = null) } }
        }
        compose.onNodeWithText("Tipo").assertDoesNotExist()
        compose.onNodeWithText("Escolher capa").assertExists()
        compose.onNodeWithText("Sim").performClick()
        assertEquals("Sim", v.ui.draft.article.extras["publicada"])
        compose.onNodeWithText("Não").performClick()
        assertEquals("Não", v.ui.draft.article.extras["publicada"])
        compose.onNodeWithText("Adicionar personagem").performClick()
        compose.onNodeWithText("Nome do personagem 1").performTextInput("Lia")
        assertEquals("Lia", v.ui.draft.article.characters.single().name)
        compose.onNodeWithText("Temporadas ou livros").assertExists()
        compose.onNodeWithText("Planos futuros").assertExists()
        compose.capture("edit_story")
    }
}
