package com.paulinwiki.sync

import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.data.ArticleDraft
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.backup.BackupManager
import com.paulinwiki.data.db.Article
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.testRepository
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Drive de mentira, compartilhado entre "aparelhos". */
class FakeDrive : DriveApi {
    var data: Pair<String, Int>? = null
    val images = linkedMapOf<String, ByteArray>()
    var uploads = 0
    override suspend fun ensureFolders() = "root" to "images"
    override suspend fun findData(folderId: String) = data?.let { DriveFile("data", it.second.toString()) }
    override suspend fun downloadText(fileId: String) = data!!.first
    override suspend fun uploadData(folderId: String, fileId: String?, json: String): DriveFile {
        val v = (data?.second ?: 0) + 1
        data = json to v
        return DriveFile("data", v.toString())
    }
    override suspend fun listImages(imagesId: String) = images.keys.associateWith { "img:$it" }
    override suspend fun downloadTo(fileId: String, target: File) { target.writeBytes(images.getValue(fileId.removePrefix("img:"))) }
    override suspend fun uploadImage(imagesId: String, name: String, file: File) { uploads++; images[name] = file.readBytes() }
    override suspend fun deleteFile(fileId: String) { images.remove(fileId.removePrefix("img:")) }
}

class MemoryState : SyncStateStore {
    var s = SyncState()
    override suspend fun syncState() = s
    override suspend fun saveSyncState(s: SyncState) { this.s = s }
}

@RunWith(RobolectricTestRunner::class)
class SyncEngineTest {
    private val app = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val drive = FakeDrive()
    private val devices = mutableListOf<Device>()

    inner class Device(name: String) {
        val files = File(app.filesDir, name).apply { deleteRecursively(); mkdirs() }
        val db: WikiDatabase = inMemoryDb()
        val repo: WikiRepository = testRepository(db, files)
        val backup = BackupManager(db, files, app.cacheDir) { 1L }
        val state = MemoryState()
        val engine = SyncEngine(drive, backup, state, files, app.cacheDir) { 9L }
        suspend fun titles() = repo.observeAll().first().map { it.title }.sorted()
        suspend fun add(title: String, image: String? = null) = repo.save(
            ArticleDraft(article = Article(category = Category.PESSOA, title = title, imagePath = image), subcategories = setOf(Subcategory.IFTM), gallery = emptyList(), linkedPeople = emptyList()),
        )
        init { devices += this }
    }

    @After fun close() = devices.forEach { it.db.close() }

    @Test fun primeiroEnvioDepoisBaixaNoOutroAparelho() = runBlocking {
        val phone = Device("phone")
        val ids = SampleData.seed(phone.repo, phone.files)
        assertEquals(SyncResult.ENVIADO, phone.engine.sync())
        assertTrue(drive.images.isNotEmpty())

        val other = Device("other")
        assertEquals(SyncResult.BAIXADO, other.engine.sync())
        assertEquals(phone.titles(), other.titles())
        val photos = other.backup.referencedImages(other.backup.snapshot())
        assertTrue(photos.all { File(other.files, it).isFile })
        assertEquals(SyncResult.EM_DIA, other.engine.sync())
        assertTrue(ids.filme > 0)
    }

    @Test fun mudancaDeUmLadoViajaParaOOutro() = runBlocking {
        val a = Device("a"); val b = Device("b")
        a.add("Ana")
        a.engine.sync(); b.engine.sync()
        b.add("Bia")
        assertEquals(SyncResult.ENVIADO, b.engine.sync())
        assertEquals(SyncResult.BAIXADO, a.engine.sync())
        assertEquals(listOf("Ana", "Bia"), a.titles())
        assertEquals(SyncResult.EM_DIA, a.engine.sync())
    }

    @Test fun conflitoEsperaEscolha() = runBlocking {
        val a = Device("a"); val b = Device("b")
        a.add("Ana")
        a.engine.sync(); b.engine.sync()
        a.add("Só no A"); b.add("Só no B")
        a.engine.sync()
        assertEquals(SyncResult.CONFLITO, b.engine.sync())
        assertTrue("Só no B" in b.titles())
        assertEquals(SyncResult.BAIXADO, b.engine.sync(Prefer.REMOTE))
        assertEquals(listOf("Ana", "Só no A"), b.titles())
    }

    @Test fun manterOLocalSobrescreveODrive() = runBlocking {
        val a = Device("a"); val b = Device("b")
        a.add("Ana"); a.engine.sync()
        b.add("Bia")
        assertEquals(SyncResult.CONFLITO, b.engine.sync())
        assertEquals(SyncResult.ENVIADO, b.engine.sync(Prefer.LOCAL))
        assertEquals(SyncResult.BAIXADO, a.engine.sync())
        assertEquals(listOf("Bia"), a.titles())
    }

    @Test fun fotosQueNinguemUsaSaemDoDrive() = runBlocking {
        val a = Device("a")
        val img = SampleData.image(a.files, "foto1", "F", 0, 0, 20, 20)
        val id = a.add("Ana", img)
        a.engine.sync()
        assertTrue("foto1.jpg" in drive.images)
        a.repo.delete(id)
        a.engine.sync()
        assertFalse("foto1.jpg" in drive.images)
    }

    @Test fun naoReenviaFotosQueJaEstaoNoDrive() = runBlocking {
        val a = Device("a")
        a.add("Ana", SampleData.image(a.files, "f", "F", 0, 0, 20, 20))
        a.engine.sync()
        a.add("Bia")
        a.engine.sync()
        assertEquals(1, drive.uploads)
    }

    @Test fun depoisDeImportarSoODataJsonAsFotosVoltamDoDrive() = runBlocking {
        val a = Device("a")
        a.add("Ana", SampleData.image(a.files, "foto", "F", 0, 0, 20, 20))
        a.engine.sync()
        val b = Device("b")
        b.engine.sync()
        File(b.files, "images/foto.jpg").delete()
        // Importa o data.json baixado do Drive (sem fotos).
        b.backup.import(drive.data!!.first.byteInputStream())
        assertFalse(File(b.files, "images/foto.jpg").isFile)
        b.engine.sync()
        assertTrue(File(b.files, "images/foto.jpg").isFile)
    }

    @Test fun leODataJsonFeitoPeloSite() = runBlocking {
        val text = javaClass.classLoader!!.getResource("web-data.json").readText()
        drive.data = text to 1
        val phone = Device("phone")
        assertEquals(SyncResult.BAIXADO, phone.engine.sync())
        assertEquals(listOf("Ana Web", "Rex", "Zelda"), phone.titles())
        val ana = phone.repo.observeAll().first().first { it.title == "Ana Web" }
        assertTrue(ana.favorite)
        assertEquals(setOf(Subcategory.IFTM, Subcategory.BAND), ana.subcategories.toSet())
    }
}
