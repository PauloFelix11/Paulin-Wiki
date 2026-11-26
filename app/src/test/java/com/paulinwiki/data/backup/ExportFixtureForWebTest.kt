package com.paulinwiki.data.backup

import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.testing.SampleData
import com.paulinwiki.testing.inMemoryDb
import com.paulinwiki.testing.testRepository
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Gera o data.json de um backup real do app para os testes do site (web/src/__fixtures__). */
@RunWith(RobolectricTestRunner::class)
class ExportFixtureForWebTest {
    @Test fun writeFixture() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<android.app.Application>()
        val db = inMemoryDb()
        val repo = testRepository(db, app.filesDir)
        val ids = SampleData.seed(repo, app.filesDir)
        repo.setFavorite(ids.filme, true)
        val out = ByteArrayOutputStream()
        BackupManager(db, app.filesDir, app.cacheDir) { 5_000L }.export(out)
        ZipInputStream(out.toByteArray().inputStream()).use { z ->
            while (true) {
                val e = z.nextEntry ?: break
                if (e.name == "data.json") {
                    val target = File(System.getProperty("user.dir"), "../web/src/__fixtures__/android-data.json")
                    if (target.parentFile!!.isDirectory) target.writeBytes(z.readBytes())
                }
            }
        }
        db.close()
    }
}
