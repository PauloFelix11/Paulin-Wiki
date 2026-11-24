package com.paulinwiki.data.backup

import androidx.room.withTransaction
import com.paulinwiki.data.db.WikiDatabase
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Backup completo em .zip: `data.json` + `images/`.
 * A importação monta tudo num diretório temporário e só troca os dados no final;
 * se algo estiver errado, nada do que existe é apagado.
 */
class BackupManager(
    private val db: WikiDatabase,
    private val filesDir: File,
    private val cacheDir: File,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.articles()
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun export(out: OutputStream) = withContext(Dispatchers.IO) {
        val data = BackupData(
            exportedAt = clock(),
            articles = dao.allArticles(),
            subcategories = dao.allSubcategories(),
            gallery = dao.allGallery(),
            links = dao.allLinks(),
        )
        val images = (data.articles.mapNotNull { it.imagePath } + data.gallery.map { it.path }).distinct()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(DATA_JSON))
            zip.write(json.encodeToString(BackupData.serializer(), data).toByteArray())
            zip.closeEntry()
            for (path in images) {
                val file = File(filesDir, path)
                if (!file.isFile || !IMAGE_ENTRY.matches(path)) continue
                zip.putNextEntry(ZipEntry(path))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    suspend fun inspect(input: InputStream): BackupInfo = withContext(Dispatchers.IO) {
        var data: BackupData? = null
        var images = 0
        readZip(input) { name, zip ->
            when {
                name == DATA_JSON -> data = decode(zip.readBytes())
                else -> images++
            }
        }
        val d = data ?: throw BackupException(INVALID)
        BackupInfo(d.articles.size, images, d.exportedAt)
    }

    suspend fun import(input: InputStream) = withContext(Dispatchers.IO) {
        val staging = File(cacheDir, "import-${clock()}-${System.nanoTime()}")
        try {
            val stagedImages = File(staging, IMAGES).apply { mkdirs() }
            var data: BackupData? = null
            readZip(input) { name, zip ->
                if (name == DATA_JSON) {
                    data = decode(zip.readBytes())
                } else {
                    val target = File(staging, name)
                    if (!target.canonicalPath.startsWith(stagedImages.canonicalPath + File.separator)) {
                        throw BackupException(INVALID)
                    }
                    target.outputStream().use { zip.copyTo(it) }
                }
            }
            val d = data ?: throw BackupException(INVALID)

            db.withTransaction {
                dao.deleteAllArticles()
                dao.insertArticles(d.articles)
                dao.insertAllSubcategories(d.subcategories)
                dao.insertAllGallery(d.gallery)
                dao.insertAllLinks(d.links)
            }
            swapImages(stagedImages)
        } finally {
            staging.deleteRecursively()
        }
    }

    private fun swapImages(staged: File) {
        val current = File(filesDir, IMAGES)
        val old = File(filesDir, "$IMAGES-old-${System.nanoTime()}")
        if (current.exists() && !current.renameTo(old)) throw IOException("Não foi possível substituir as imagens")
        if (!staged.renameTo(current)) {
            staged.copyRecursively(current, overwrite = true)
        }
        old.deleteRecursively()
    }

    private fun decode(bytes: ByteArray): BackupData {
        val data = try {
            json.decodeFromString(BackupData.serializer(), bytes.decodeToString())
        } catch (_: SerializationException) {
            throw BackupException(INVALID)
        } catch (_: IllegalArgumentException) {
            throw BackupException(INVALID)
        }
        if (data.version != BACKUP_VERSION) throw BackupException("Versão de backup não suportada (${data.version})")
        return data
    }

    /** Lê as entradas do zip aceitando apenas `data.json` e `images/<nome>`. */
    private inline fun readZip(input: InputStream, onEntry: (String, ZipInputStream) -> Unit) {
        var sawEntry = false
        try {
            ZipInputStream(input).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    sawEntry = true
                    val name = entry.name
                    if (entry.isDirectory) {
                        if (name != "$IMAGES/") throw BackupException(INVALID)
                        continue
                    }
                    if (name != DATA_JSON && !IMAGE_ENTRY.matches(name)) throw BackupException(INVALID)
                    onEntry(name, zip)
                }
            }
        } catch (e: IOException) {
            throw BackupException(INVALID)
        }
        if (!sawEntry) throw BackupException(INVALID)
    }

    companion object {
        const val DATA_JSON = "data.json"
        const val IMAGES = "images"
        const val INVALID = "Arquivo de backup inválido"
        private val IMAGE_ENTRY = Regex("""^images/[A-Za-z0-9][A-Za-z0-9._-]*$""")
    }
}
