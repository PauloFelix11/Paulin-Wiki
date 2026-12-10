package com.paulinwiki.data.backup

import android.database.sqlite.SQLiteException
import androidx.room.withTransaction
import com.paulinwiki.data.db.WikiDatabase
import java.io.BufferedInputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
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

    /** Os dados atuais, no formato do backup (usado também pela sincronização com o Drive). */
    suspend fun snapshot(): BackupData = BackupData(
        exportedAt = clock(),
        articles = dao.allArticles(),
        subcategories = dao.allSubcategories(),
        gallery = dao.allGallery(),
        links = dao.allLinks(),
        groupIntros = dao.allGroupIntros(),
    )

    fun encode(data: BackupData): String = json.encodeToString(BackupData.serializer(), data)

    /** Lê e valida um data.json (as mesmas regras do backup). */
    fun decode(text: String): BackupData = decode(text.toByteArray())

    /** Todas as fotos que os dados usam ("images/<nome>"). */
    fun referencedImages(d: BackupData): Set<String> = (
        d.articles.mapNotNull { it.imagePath } + d.gallery.map { it.path } + d.groupIntros.mapNotNull { it.imagePath } +
            d.articles.flatMap { a -> a.characters.mapNotNull { it.imagePath } }
        ).toSet()

    /**
     * Troca tudo pelos dados recebidos. As fotos que faltam já devem estar em `stagedImages`
     * (copiadas antes, sem apagar nada); as que ninguém usa mais são apagadas no fim.
     */
    suspend fun replaceAll(d: BackupData, stagedImages: File?) = withContext(Dispatchers.IO + NonCancellable) {
        val imagesDir = File(filesDir, IMAGES).apply { mkdirs() }
        stagedImages?.listFiles()?.forEach { it.copyTo(File(imagesDir, it.name), overwrite = true) }
        try {
            db.withTransaction {
                dao.deleteAllArticles()
                dao.insertArticles(d.articles)
                dao.insertAllSubcategories(d.subcategories)
                dao.insertAllGallery(d.gallery)
                dao.insertAllLinks(d.links)
                dao.deleteAllGroupIntros()
                dao.insertAllGroupIntros(d.groupIntros)
            }
        } catch (e: SQLiteException) {
            removeUnreferencedImages()
            throw BackupException(INVALID)
        }
        removeUnreferencedImages()
    }

    suspend fun export(out: OutputStream) = withContext(Dispatchers.IO) {
        val data = snapshot()
        val images = (
            data.articles.mapNotNull { it.imagePath } + data.gallery.map { it.path } + data.groupIntros.mapNotNull { it.imagePath } +
                data.articles.flatMap { a -> a.characters.mapNotNull { it.imagePath } }
            ).distinct()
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
        val buffered = BufferedInputStream(input)
        if (!isZip(buffered)) {
            // Só o data.json (por exemplo, baixado da pasta PaulinWiki do Drive): sem fotos dentro.
            val d = decode(readJson(buffered))
            val missing = referencedImages(d).count { !File(filesDir, it).isFile }
            return@withContext BackupInfo(d.articles.size, 0, d.exportedAt, onlyData = true, missingImages = missing)
        }
        var data: BackupData? = null
        var images = 0
        readZip(buffered) { name, zip ->
            when {
                name == DATA_JSON -> data = decode(zip.readBytes())
                else -> images++
            }
        }
        val d = data ?: throw BackupException(INVALID)
        BackupInfo(d.articles.size, images, d.exportedAt)
    }

    /** Backup .zip começa com "PK"; o resto é tratado como o data.json sozinho. */
    private fun isZip(input: BufferedInputStream): Boolean {
        input.mark(4)
        val head = ByteArray(2)
        val n = input.read(head)
        input.reset()
        return n == 2 && head[0] == 'P'.code.toByte() && head[1] == 'K'.code.toByte()
    }

    private fun readJson(input: InputStream): ByteArray {
        val bytes = input.readBytes()
        if (bytes.size > MAX_JSON) throw BackupException(INVALID)
        // Alguns apps salvam com BOM no começo.
        return if (bytes.size >= 3 && bytes[0] == 0xEF.toByte() && bytes[1] == 0xBB.toByte() && bytes[2] == 0xBF.toByte()) bytes.copyOfRange(3, bytes.size) else bytes
    }

    suspend fun import(input: InputStream) = withContext(Dispatchers.IO) {
        val staging = File(cacheDir, "import-${clock()}-${System.nanoTime()}")
        try {
            val stagedImages = File(staging, IMAGES).apply { mkdirs() }
            var data: BackupData? = null
            val buffered = BufferedInputStream(input)
            if (!isZip(buffered)) {
                // Só o data.json: as fotos que já estão no aparelho continuam; as que faltam
                // voltam do Drive na próxima sincronização.
                data = decode(readJson(buffered))
            } else readZip(buffered) { name, zip ->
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

            // Daqui em diante não pode parar no meio: fotos primeiro (nomes únicos, não apagam nada),
            // depois o banco numa transação, e só então a limpeza das fotos que ficaram sem uso.
            withContext(NonCancellable) {
                val imagesDir = File(filesDir, IMAGES).apply { mkdirs() }
                stagedImages.listFiles()?.forEach { it.copyTo(File(imagesDir, it.name), overwrite = true) }
                try {
                    db.withTransaction {
                        dao.deleteAllArticles()
                        dao.insertArticles(d.articles)
                        dao.insertAllSubcategories(d.subcategories)
                        dao.insertAllGallery(d.gallery)
                        dao.insertAllLinks(d.links)
                        dao.deleteAllGroupIntros()
                        dao.insertAllGroupIntros(d.groupIntros)
                    }
                } catch (e: SQLiteException) {
                    removeUnreferencedImages()
                    throw BackupException(INVALID)
                }
                removeUnreferencedImages()
            }
        } finally {
            staging.deleteRecursively()
        }
    }

    /** Apaga de images/ tudo o que o banco atual não usa. */
    private suspend fun removeUnreferencedImages() {
        val articles = dao.allArticles()
        val used = (
            articles.mapNotNull { it.imagePath } + dao.allGallery().map { it.path } + dao.allGroupIntros().mapNotNull { it.imagePath } +
                articles.flatMap { a -> a.characters.mapNotNull { it.imagePath } }
            )
            .map { it.removePrefix("$IMAGES/") }.toSet()
        File(filesDir, IMAGES).listFiles()?.forEach { if (it.name !in used) it.deleteRecursively() }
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
        validate(data)
        return data
    }

    /** Recusa backups com referências quebradas ou caminhos de imagem fora de images/. */
    private fun validate(d: BackupData) {
        val ids = d.articles.map { it.id }
        val idSet = ids.toSet()
        val ok = ids.size == idSet.size &&
            d.articles.all { a -> a.parentId == null || a.parentId in idSet } &&
            d.subcategories.all { it.articleId in idSet } &&
            d.gallery.all { it.articleId in idSet } &&
            d.links.all { it.fromId in idSet && it.toId in idSet } &&
            d.articles.all { a -> a.imagePath == null || IMAGE_ENTRY.matches(a.imagePath) } &&
            d.gallery.all { IMAGE_ENTRY.matches(it.path) } &&
            d.groupIntros.all { g -> g.imagePath == null || IMAGE_ENTRY.matches(g.imagePath) } &&
            d.articles.all { a -> a.characters.all { c -> c.imagePath == null || IMAGE_ENTRY.matches(c.imagePath) } } &&
            d.groupIntros.map { it.subcategory }.let { it.size == it.toSet().size }
        if (!ok) throw BackupException(INVALID)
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
        private const val MAX_JSON = 50 * 1024 * 1024
        const val IMAGES = "images"
        const val INVALID = "Arquivo de backup inválido"
        private val IMAGE_ENTRY = Regex("""^images/[A-Za-z0-9][A-Za-z0-9._-]*$""")
    }
}
