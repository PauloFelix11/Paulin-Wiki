package com.paulinwiki.ui.list

import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.ai.AiCaptionResult
import com.paulinwiki.ai.AiCoverResult
import com.paulinwiki.ai.AiError
import com.paulinwiki.ai.AiGroupWriter
import com.paulinwiki.covers.CoverResult
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.GroupIntro
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.MainDispatcherRule
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.testRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class GroupIntroViewModelTest {
    @get:Rule val main = MainDispatcherRule()
    private lateinit var db: WikiDatabase
    private lateinit var repo: WikiRepository
    private val deleted = mutableListOf<String>()
    private var imported = 0
    private val requests = mutableListOf<String>()

    @Before fun setUp() {
        db = inMemoryDb()
        repo = testRepository(db, ApplicationProvider.getApplicationContext<android.app.Application>().filesDir)
    }

    @After fun tearDown() = db.close()

    private val photo = CoverResult("https://x/campus.jpg", "Campus", null, null, null, "IA")

    private fun writer(describe: suspend () -> AiCaptionResult = { AiCaptionResult("O IFTM é um instituto federal em @[Uberaba].", 0.002) }) =
        object : AiGroupWriter {
            override suspend fun findPlacePhotos(group: String, instruction: String): AiCoverResult {
                requests += "fotos:$group:$instruction"
                return AiCoverResult(listOf(photo), 0.01)
            }

            override suspend fun describeGroup(group: String, instruction: String, mentionTitles: List<String>): AiCaptionResult {
                requests += "descricao:$group:$instruction:${mentionTitles.joinToString()}"
                return describe()
            }
        }

    private fun vm(w: AiGroupWriter? = writer()) = GroupIntroViewModel(
        repo, Subcategory.IFTM, w,
        download = { url -> requests += "baixar:$url"; byteArrayOf(1) },
        importBytes = { "images/novo${++imported}.jpg" },
        importUri = { "images/galeria${++imported}.jpg" },
        deleteImage = { deleted += it },
    )

    @Test fun loadsSavedIntro() = runTest {
        repo.saveGroupIntro(GroupIntro(Subcategory.IFTM, "images/old.jpg", "Instituto"))
        val v = vm()
        val s = v.state.first { it.loaded }
        assertEquals("images/old.jpg", s.imagePath)
        assertEquals("Instituto", s.description)
    }

    @Test fun aiPhoto_thenChoose_thenSave() = runTest {
        val v = vm()
        v.state.first { it.loaded }
        v.setInstruction("campus Uberaba")
        v.findPhotos()
        assertEquals(listOf(photo), (v.state.value.photos as PhotoSearch.Results).items)
        assertTrue(v.choosePhoto(photo))
        assertEquals("images/novo1.jpg", v.state.value.imagePath)
        assertTrue(v.save())
        assertEquals("images/novo1.jpg", repo.observeGroupIntro(Subcategory.IFTM).first()!!.imagePath)
        assertEquals(listOf("fotos:IFTM:campus Uberaba", "baixar:https://x/campus.jpg"), requests)
        assertEquals(emptyList<String>(), deleted)
    }

    @Test fun replacingAnUnsavedPhoto_deletesIt_andDiscardCleansUp() = runTest {
        val v = vm()
        v.state.first { it.loaded }
        v.choosePhoto(photo)
        v.choosePhoto(photo)
        assertEquals(listOf("images/novo1.jpg"), deleted)
        v.discard()
        assertEquals(listOf("images/novo1.jpg", "images/novo2.jpg"), deleted)
        assertNull(repo.observeGroupIntro(Subcategory.IFTM).first())
    }

    @Test fun describe_fillsDescription_withMentionTitles() = runTest {
        val v = vm()
        v.state.first { it.loaded }
        v.setInstruction("campus de Uberaba")
        v.describe(listOf("Uberaba"))
        assertEquals("O IFTM é um instituto federal em @[Uberaba].", v.state.value.description)
        assertEquals("descricao:IFTM:campus de Uberaba:Uberaba", requests.single())
    }

    @Test fun describe_error_isShown_andCancelStops() = runTest {
        val err = vm(writer { throw AiError.RateLimited() })
        err.state.first { it.loaded }
        err.describe(emptyList())
        assertEquals(AiError.RateLimited().message, err.state.value.error)

        val gate = CompletableDeferred<AiCaptionResult>()
        var cancelled = false
        val slow = vm(writer { try { gate.await() } catch (e: CancellationException) { cancelled = true; throw e } })
        slow.state.first { it.loaded }
        slow.describe(emptyList())
        assertTrue(slow.state.value.aiBusy)
        slow.cancelAi()
        assertTrue(cancelled)
        assertEquals(false, slow.state.value.aiBusy)
    }

    @Test fun withoutAi_aiActionsAreOff() = runTest {
        val v = vm(null)
        assertEquals(false, v.state.first { it.loaded }.aiAvailable)
    }
}
