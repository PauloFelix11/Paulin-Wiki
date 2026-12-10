package com.paulinwiki.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.data.ArticleDraft
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.Article
import com.paulinwiki.data.db.WikiDatabase
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.LocalDate
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BackupManagerTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var db: WikiDatabase
    private lateinit var repo: WikiRepository
    private lateinit var backup: BackupManager
    private lateinit var filesDir: File
    private lateinit var cacheDir: File

    @Before fun setUp() {
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), WikiDatabase::class.java)
            .allowMainThreadQueries().build()
        filesDir = tmp.newFolder("files")
        cacheDir = tmp.newFolder("cache")
        repo = WikiRepository(db, { File(filesDir, it).delete() }) { 1_000L }
        backup = BackupManager(db, filesDir, cacheDir) { 5_000L }
    }

    @After fun tearDown() = db.close()

    private fun image(name: String, content: String): String {
        val f = File(filesDir, "images/$name").apply { parentFile!!.mkdirs(); writeText(content) }
        return "images/${f.name}"
    }

    private suspend fun seed() {
        val p = repo.save(
            ArticleDraft(
                Article(category = Category.PESSOA, title = "Ana", imagePath = image("ana.jpg", "ANA"), birthday = "12/03/2001"),
                setOf(Subcategory.IFTM, Subcategory.UFU), listOf(image("g1.jpg", "G1"), image("g2.jpg", "G2")), emptyList(),
                captions = mapOf("images/g1.jpg" to "Formatura no IFTM"),
            ),
        )
        val br = repo.save(ArticleDraft(Article(category = Category.LUGAR, title = "Brasil"), setOf(Subcategory.PAIS), emptyList(), emptyList()))
        repo.save(ArticleDraft(Article(category = Category.LUGAR, title = "Minas", parentId = br), setOf(Subcategory.ESTADO), emptyList(), emptyList()))
        repo.save(
            ArticleDraft(
                Article(category = Category.MIDIA, title = "Filme", ratingTenths = 87, imagePath = image("capa.jpg", "CAPA")),
                setOf(Subcategory.FILME), emptyList(), listOf(p),
            ),
        )
        repo.setFavorite(p, true)
        repo.save(ArticleDraft(Article(category = Category.PESSOA, title = "Paulo", isOwner = true, extras = mapOf("qualidades" to "Calmo")), emptySet(), emptyList(), emptyList()))
        repo.save(ArticleDraft(Article(category = Category.STORY, title = "Crônicas", characters = listOf(com.paulinwiki.data.db.StoryCharacter("c1", "Lia", "", image("lia.jpg", "LIA")))), emptySet(), emptyList(), emptyList()))
        db.articles().upsertGroupIntro(com.paulinwiki.data.db.GroupIntro(Subcategory.IFTM, image("iftm.jpg", "FOTO IFTM"), "Campus", 5))
    }

    private suspend fun snapshot(): List<Any> = listOf(
        db.articles().allGroupIntros(),
        db.articles().allArticles(), db.articles().allSubcategories().sortedBy { it.articleId * 100 + it.subcategory.ordinal },
        db.articles().allGallery(), db.articles().allLinks(),
    )

    private suspend fun exportBytes() = ByteArrayOutputStream().also { backup.export(it) }.toByteArray()

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { z -> entries.forEach { (n, c) -> z.putNextEntry(ZipEntry(n)); z.write(c.toByteArray()); z.closeEntry() } }
        return out.toByteArray()
    }

    private suspend fun assertRejected(bytes: ByteArray) {
        val before = snapshot()
        try {
            backup.import(ByteArrayInputStream(bytes))
            fail("esperava BackupException")
        } catch (_: BackupException) {
        }
        assertEquals(before, snapshot())
        assertEquals(listOf("Formatura no IFTM", ""), db.articles().allGallery().map { it.caption })
        assertEquals(listOf(com.paulinwiki.data.db.GroupIntro(Subcategory.IFTM, "images/iftm.jpg", "Campus", 5)), db.articles().allGroupIntros())
        assertEquals("FOTO IFTM", File(filesDir, "images/iftm.jpg").readText())
        assertEquals("LIA", File(filesDir, "images/lia.jpg").readText())
        assertEquals(mapOf("qualidades" to "Calmo"), db.articles().allArticles().single { it.isOwner }.extras)
        assertEquals(true, db.articles().allArticles().single { it.title == "Ana" }.favorite)
        assertEquals("ANA", File(filesDir, "images/ana.jpg").readText())
    }

    private suspend fun dataJson(): ByteArray {
        java.util.zip.ZipInputStream(ByteArrayInputStream(exportBytes())).use { z ->
            while (true) { val e = z.nextEntry ?: break; if (e.name == "data.json") return z.readBytes() }
        }
        error("sem data.json")
    }

    @Test fun importaSoODataJson_doDrive() = runTest {
        seed()
        val before = snapshot()
        val json = dataJson()
        File(filesDir, "images/lia.jpg").delete()
        val info = backup.inspect(ByteArrayInputStream(json))
        assertEquals(true, info.onlyData)
        assertEquals(6, info.articles)
        assertEquals(1, info.missingImages)
        // Com BOM no começo, como alguns apps salvam.
        backup.import(ByteArrayInputStream(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + json))
        assertEquals(before, snapshot())
        assertEquals("ANA", File(filesDir, "images/ana.jpg").readText())
    }

    @Test fun jsonQuebradoERecusado() = runTest {
        seed()
        assertRejected("{\"version\": 1, \"articles\": [".toByteArray())
        assertRejected("isto não é um backup".toByteArray())
    }

    @Test fun exportThenImport_roundTripsEverything() = runTest {
        seed()
        val before = snapshot()
        val bytes = exportBytes()
        db.articles().deleteAllArticles()
        File(filesDir, "images").deleteRecursively()
        backup.import(ByteArrayInputStream(bytes))
        assertEquals(before, snapshot())
        assertEquals("ANA", File(filesDir, "images/ana.jpg").readText())
        assertEquals("G2", File(filesDir, "images/g2.jpg").readText())
        assertArrayEquals("CAPA".toByteArray(), File(filesDir, "images/capa.jpg").readBytes())
    }

    @Test fun import_replacesExistingData() = runTest {
        seed()
        val bytes = exportBytes()
        repo.save(ArticleDraft(Article(category = Category.PESSOA, title = "Extra", imagePath = image("extra.jpg", "X")), setOf(Subcategory.OUTROS), emptyList(), emptyList()))
        backup.import(ByteArrayInputStream(bytes))
        assertFalse(db.articles().allArticles().any { it.title == "Extra" })
        assertFalse(File(filesDir, "images/extra.jpg").exists())
        assertEquals(6, db.articles().allArticles().size)
    }

    @Test fun inspect_countsArticlesAndImages() = runTest {
        seed()
        assertEquals(BackupInfo(articles = 6, images = 6, exportedAt = 5_000L), backup.inspect(ByteArrayInputStream(exportBytes())))
    }

    @Test fun import_rejectsZipSlip() = runTest {
        seed()
        val json = String(exportBytes().let { b -> java.util.zip.ZipInputStream(ByteArrayInputStream(b)).use { z -> z.nextEntry; z.readBytes() } })
        assertRejected(zip("data.json" to json, "../evil.jpg" to "EVIL"))
        assertFalse(File(cacheDir.parentFile, "evil.jpg").exists())
        assertFalse(File(filesDir.parentFile, "evil.jpg").exists())
        assertRejected(zip("data.json" to json, "images/../../evil.jpg" to "EVIL"))
    }

    @Test fun import_rejectsUnknownVersion() = runTest {
        seed()
        assertRejected(zip("data.json" to """{"version":2,"exportedAt":1,"articles":[],"subcategories":[],"gallery":[],"links":[]}"""))
    }

    @Test fun import_rejectsMissingDataJson() = runTest {
        seed()
        assertRejected(zip("images/a.jpg" to "A"))
    }

    @Test fun import_rejectsInvalidJson() = runTest {
        seed()
        assertRejected(zip("data.json" to "{ isto não é json"))
    }

    @Test fun import_rejectsNonZip() = runTest {
        seed()
        assertRejected("não é zip".toByteArray())
    }

    @Test fun import_childBeforeParent_ok() = runTest {
        val json = """{"version":1,"exportedAt":1,"articles":[
            {"id":2,"category":"LUGAR","title":"Minas","parentId":1},
            {"id":1,"category":"LUGAR","title":"Brasil"}],
            "subcategories":[{"articleId":2,"subcategory":"ESTADO"},{"articleId":1,"subcategory":"PAIS"}],
            "gallery":[],"links":[]}"""
        backup.import(ByteArrayInputStream(zip("data.json" to json)))
        assertEquals(1L, db.articles().getArticle(2)!!.parentId)
    }

    @Test fun stagingIsCleanedUp() = runTest {
        seed()
        backup.import(ByteArrayInputStream(exportBytes()))
        assertTrue(cacheDir.listFiles()!!.none { it.name.startsWith("import-") })
    }

    @Test fun import_rejectsDanglingReference_andDatabaseStillUsable() = runTest {
        seed()
        val json = """{"version":1,"exportedAt":1,"articles":[{"id":1,"category":"PESSOA","title":"Ana"}],
            "subcategories":[{"articleId":1,"subcategory":"IFTM"}],
            "gallery":[{"id":1,"articleId":99,"path":"images/x.jpg","position":0}],"links":[]}"""
        assertRejected(zip("data.json" to json))
        val id = repo.save(ArticleDraft(Article(category = Category.PESSOA, title = "Depois"), setOf(Subcategory.IFTM), emptyList(), emptyList()))
        assertTrue(id > 0)
    }

    @Test fun import_rejectsDanglingParent() = runTest {
        seed()
        assertRejected(zip("data.json" to """{"version":1,"exportedAt":1,"articles":[{"id":1,"category":"LUGAR","title":"MG","parentId":7}],"subcategories":[],"gallery":[],"links":[]}"""))
    }

    @Test fun import_rejectsImagePathOutsideImages() = runTest {
        seed()
        assertRejected(zip("data.json" to """{"version":1,"exportedAt":1,"articles":[{"id":1,"category":"PESSOA","title":"X","imagePath":"../outside.txt"}],"subcategories":[],"gallery":[],"links":[]}"""))
        assertRejected(zip("data.json" to """{"version":1,"exportedAt":1,"articles":[{"id":1,"category":"PESSOA","title":"X"}],"subcategories":[],"gallery":[{"id":1,"articleId":1,"path":"images/../../databases/x.db","position":0}],"links":[]}"""))
    }

    @Test fun backupFileName_format() =
        assertEquals("paulinwiki-backup-2026-11-24.zip", backupFileName(LocalDate.of(2026, 11, 24)))
}
