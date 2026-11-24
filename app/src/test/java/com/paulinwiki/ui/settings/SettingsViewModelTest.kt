package com.paulinwiki.ui.settings

import android.net.Uri
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.backup.BackupManager
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.data.settings.SettingsStore
import com.paulinwiki.testing.MainDispatcherRule
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.capture
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.ui.theme.PaulinWikiTheme
import java.io.File
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class SettingsViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    @get:Rule val tmp = TemporaryFolder()
    @get:Rule val compose = createComposeRule()
    private lateinit var db: WikiDatabase
    private lateinit var repo: WikiRepository
    private lateinit var filesDir: File
    private lateinit var settings: SettingsStore
    private val storeScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    @Before fun setUp() {
        db = inMemoryDb()
        filesDir = tmp.newFolder("files")
        repo = WikiRepository(db, { File(filesDir, it).delete() }) { 1_000L }
        settings = SettingsStore(PreferenceDataStoreFactory.create(scope = storeScope) { File(tmp.root, "s.preferences_pb") })
    }

    @After fun tearDown() = db.close()

    private val workScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private fun vm() = SettingsViewModel(
        settings,
        BackupManager(db, filesDir, tmp.newFolder()) { 5_000L },
        open = { File(it.path!!).inputStream() },
        create = { File(it.path!!).outputStream() },
        workScope = workScope,
        today = { LocalDate.of(2026, 11, 24) },
    )

    private fun uri(name: String) = Uri.fromFile(File(tmp.root, name))

    private suspend fun SettingsViewModel.idle() = state.first { !it.busy }

    @Test fun export_success_message() = runTest {
        SampleData.seed(repo, filesDir)
        val v = vm()
        v.export(uri("b.zip"))
        assertEquals("Backup salvo", v.state.first { it.message != null }.message)
        assertTrue(File(tmp.root, "b.zip").length() > 0)
    }

    @Test fun inspect_setsPendingImport() = runTest {
        SampleData.seed(repo, filesDir)
        val v = vm()
        v.export(uri("b.zip"))
        v.state.first { it.message != null }
        v.inspect(uri("b.zip"))
        val info = v.state.first { it.pendingImport != null }.pendingImport!!
        assertEquals(8, info.articles)
        assertEquals(5_000L, info.exportedAt)
    }

    @Test fun confirmImport_success_message() = runTest {
        SampleData.seed(repo, filesDir)
        val v = vm()
        v.export(uri("b.zip"))
        v.state.first { it.message == "Backup salvo" }
        db.articles().deleteAllArticles()
        v.inspect(uri("b.zip"))
        v.state.first { it.pendingImport != null }
        v.confirmImport()
        assertEquals("Backup restaurado: 8 páginas", v.state.first { it.message?.startsWith("Backup restaurado") == true }.message)
        assertEquals(8, db.articles().allArticles().size)
    }

    @Test fun import_failure_showsMessageAndKeepsData() = runTest {
        SampleData.seed(repo, filesDir)
        val v = vm()
        v.export(uri("b.zip"))
        v.state.first { it.message == "Backup salvo" }
        v.inspect(uri("b.zip"))
        v.state.first { it.pendingImport != null }
        File(tmp.root, "b.zip").writeText("corrompido")
        v.confirmImport()
        assertEquals("Arquivo de backup inválido", v.state.first { it.message == "Arquivo de backup inválido" }.message)
        assertEquals(8, db.articles().allArticles().size)
    }

    @Test fun import_survivesLeavingTheScreen() = runTest {
        SampleData.seed(repo, filesDir)
        val store = ViewModelStore()
        val v = ViewModelProvider.create(store, viewModelFactory { initializer { vm() } })[SettingsViewModel::class]
        v.export(uri("b.zip"))
        v.state.first { it.message == "Backup salvo" }
        db.articles().deleteAllArticles()
        v.inspect(uri("b.zip"))
        v.state.first { it.pendingImport != null }
        v.confirmImport()
        store.clear()
        withContext(Dispatchers.Default) {
            withTimeout(10_000) { while (db.articles().allArticles().size != 8) delay(50) }
        }
        assertEquals(8, db.articles().allArticles().size)
    }

    @Test fun inspect_invalidFile_showsMessage() = runTest {
        File(tmp.root, "x.zip").writeText("nada")
        val v = vm()
        v.inspect(uri("x.zip"))
        assertEquals("Arquivo de backup inválido", v.state.first { it.message != null }.message)
    }

    @Test fun tmdbKeyFlag() = runTest {
        val v = vm()
        assertEquals(false, v.state.first { !it.busy }.tmdbKeySet)
        v.saveKey("abc")
        assertEquals(true, v.state.first { it.tmdbKeySet }.tmdbKeySet)
    }

    @Test fun settings_screen() {
        compose.setContent {
            PaulinWikiTheme(darkTheme = false) {
                Surface {
                    SettingsContent(
                        state = SettingsState(tmdbKeySet = false, message = null, pendingImport = null, busy = false),
                        version = "1.0",
                        onSaveKey = {}, onExport = {}, onImport = {}, onConfirmImport = {}, onCancelImport = {}, onOpenUrl = {},
                    )
                }
            }
        }
        compose.onNodeWithText("Exportar backup").assertExists()
        compose.onNodeWithText("Importar backup").assertExists()
        compose.capture("settings")
    }

}
