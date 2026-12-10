package com.paulinwiki.sync

import com.paulinwiki.data.backup.BackupData
import com.paulinwiki.data.backup.BackupManager
import java.io.File
import java.security.MessageDigest

data class DriveFile(val id: String, val version: String)

/** O que a sincronização precisa do Drive (a versão real é a API REST; os testes usam uma falsa). */
interface DriveApi {
    suspend fun ensureFolders(): Pair<String, String>
    suspend fun findData(folderId: String): DriveFile?
    suspend fun downloadText(fileId: String): String
    suspend fun uploadData(folderId: String, fileId: String?, json: String): DriveFile
    /** nome do arquivo → id */
    suspend fun listImages(imagesId: String): Map<String, String>
    suspend fun downloadTo(fileId: String, target: File)
    suspend fun uploadImage(imagesId: String, name: String, file: File)
    suspend fun deleteFile(fileId: String)
}

data class SyncState(val lastVersion: String? = null, val lastHash: String? = null, val lastSyncAt: Long? = null)

interface SyncStateStore {
    suspend fun syncState(): SyncState
    suspend fun saveSyncState(s: SyncState)
}

enum class SyncResult { EM_DIA, BAIXADO, ENVIADO, CONFLITO }
enum class Prefer { LOCAL, REMOTE }

/**
 * Sincronização com o Drive. O mesmo algoritmo do site:
 * - só o Drive mudou → baixa; só este aparelho mudou → envia; nada mudou → nada;
 * - os dois mudaram (ou primeira vez com dados dos dois lados) → CONFLITO, até a pessoa escolher.
 * No Drive: pasta "PaulinWiki" com data.json e a subpasta "images".
 */
class SyncEngine(
    private val drive: DriveApi,
    private val backup: BackupManager,
    private val state: SyncStateStore,
    private val filesDir: File,
    private val cacheDir: File,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private fun hash(d: BackupData): String {
        val text = backup.encode(d.copy(exportedAt = 0))
        return MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    suspend fun sync(prefer: Prefer? = null): SyncResult {
        val (folderId, imagesId) = drive.ensureFolders()
        val result = round(prefer, folderId, imagesId)
        if (result == SyncResult.EM_DIA || result == SyncResult.ENVIADO) fetchMissingImages(imagesId)
        return result
    }

    /**
     * Fotos que os dados usam mas não estão neste aparelho (ex.: depois de importar só o data.json)
     * e que existem no Drive: baixa.
     */
    private suspend fun fetchMissingImages(imagesId: String) {
        val missing = backup.referencedImages(backup.snapshot()).filter { !File(filesDir, it).isFile }
        if (missing.isEmpty()) return
        val remoteImages = drive.listImages(imagesId)
        val dir = File(filesDir, "images").apply { mkdirs() }
        for (path in missing) {
            val name = path.removePrefix("images/")
            val id = remoteImages[name] ?: continue
            val tmp = File(cacheDir, "sync-img-${System.nanoTime()}")
            try {
                drive.downloadTo(id, tmp)
                tmp.copyTo(File(dir, name), overwrite = true)
            } finally {
                tmp.delete()
            }
        }
    }

    private suspend fun round(prefer: Prefer?, folderId: String, imagesId: String): SyncResult {
        val st = state.syncState()
        val remote = drive.findData(folderId)
        val local = backup.snapshot()
        val localHash = hash(local)

        if (remote == null) return push(folderId, imagesId, null, local, localHash)
        val remoteChanged = remote.version != st.lastVersion
        val localChanged = localHash != st.lastHash

        if (st.lastVersion == null) {
            if (prefer == Prefer.LOCAL) return push(folderId, imagesId, remote.id, local, localHash)
            if (prefer == Prefer.REMOTE || local.articles.isEmpty()) return pull(imagesId, remote)
            val remoteData = backup.decode(drive.downloadText(remote.id))
            if (remoteData.articles.isEmpty()) return push(folderId, imagesId, remote.id, local, localHash)
            if (hash(remoteData) == localHash) { mark(remote.version, localHash); return SyncResult.EM_DIA }
            return SyncResult.CONFLITO
        }
        return when {
            !remoteChanged && !localChanged -> SyncResult.EM_DIA
            remoteChanged && !localChanged -> pull(imagesId, remote)
            !remoteChanged -> push(folderId, imagesId, remote.id, local, localHash)
            prefer == Prefer.LOCAL -> push(folderId, imagesId, remote.id, local, localHash)
            prefer == Prefer.REMOTE -> pull(imagesId, remote)
            else -> SyncResult.CONFLITO
        }
    }

    private suspend fun mark(version: String, hash: String) =
        state.saveSyncState(SyncState(version, hash, now()))

    private suspend fun pull(imagesId: String, remote: DriveFile): SyncResult {
        val data = backup.decode(drive.downloadText(remote.id))
        val staged = File(cacheDir, "sync-${now()}-${System.nanoTime()}").apply { mkdirs() }
        try {
            val remoteImages = drive.listImages(imagesId)
            for (path in backup.referencedImages(data)) {
                val name = path.removePrefix("images/")
                if (File(filesDir, path).isFile) continue
                remoteImages[name]?.let { drive.downloadTo(it, File(staged, name)) }
            }
            backup.replaceAll(data, staged)
        } finally {
            staged.deleteRecursively()
        }
        mark(remote.version, hash(backup.snapshot()))
        return SyncResult.BAIXADO
    }

    private suspend fun push(folderId: String, imagesId: String, fileId: String?, local: BackupData, localHash: String): SyncResult {
        val used = backup.referencedImages(local)
        val remoteImages = drive.listImages(imagesId)
        for (path in used) {
            val name = path.removePrefix("images/")
            val file = File(filesDir, path)
            if (name !in remoteImages && file.isFile) drive.uploadImage(imagesId, name, file)
        }
        val saved = drive.uploadData(folderId, fileId, backup.encode(local.copy(exportedAt = now())))
        // Fotos no Drive que nenhum dado usa mais.
        for ((name, id) in remoteImages) if ("images/$name" !in used) drive.deleteFile(id)
        mark(saved.version, localHash)
        return SyncResult.ENVIADO
    }
}
