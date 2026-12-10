package com.paulinwiki.sync

import java.io.File
import java.io.IOException
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody

class DriveAuthException(message: String) : IOException(message)

/** Explica em português uma resposta de erro da API do Drive. */
fun driveErrorMessage(code: Int, body: String): String {
    val reasons = Regex("\"(reason|status)\"\\s*:\\s*\"([A-Za-z_]+)\"").findAll(body).map { it.groupValues[2] }.toSet()
    return when {
        "accessNotConfigured" in reasons || "SERVICE_DISABLED" in reasons ->
            "A Google Drive API não está ativada no projeto do Google Cloud (APIs e serviços → Biblioteca → Google Drive API → Ativar)."
        "insufficientPermissions" in reasons || "ACCESS_TOKEN_SCOPE_INSUFFICIENT" in reasons || "PERMISSION_DENIED" in reasons && code == 403 ->
            "O Google não deu acesso ao Drive. Toque em Desconectar, conecte de novo e marque a permissão do Google Drive."
        "storageQuotaExceeded" in reasons -> "Seu Google Drive está cheio."
        code == 429 || "rateLimitExceeded" in reasons || "userRateLimitExceeded" in reasons ->
            "O Drive pediu uma pausa. A sincronização tenta de novo daqui a pouco."
        code >= 500 -> "O Google Drive está com problemas agora (erro $code). Tenta de novo mais tarde."
        else -> "O Drive recusou o pedido (erro $code)."
    }
}

/**
 * API REST v3 do Drive com o escopo drive.file (só o que o próprio PaulinWiki criou).
 * O site e o app usam o mesmo projeto do Google Cloud, então veem a mesma pasta.
 */
class DriveRest(
    private val token: suspend () -> String,
    private val http: OkHttpClient = OkHttpClient(),
    private val base: String = "https://www.googleapis.com",
) : DriveApi {
    private val api get() = "$base/drive/v3/files"
    private val upload get() = "$base/upload/drive/v3/files"
    private val json = Json { ignoreUnknownKeys = true }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private suspend fun call(build: Request.Builder.() -> Unit): String = withContext(Dispatchers.IO) {
        val t = token()
        val req = Request.Builder().header("Authorization", "Bearer $t").apply(build).build()
        http.newCall(req).execute().use { r ->
            check(r)
            r.body.string()
        }
    }

    private fun check(r: okhttp3.Response) {
        if (r.code == 401) throw DriveAuthException("Entre de novo na conta Google")
        if (!r.isSuccessful) throw IOException(driveErrorMessage(r.code, runCatching { r.body.string() }.getOrDefault("")))
    }

    private fun obj(text: String): JsonObject = json.parseToJsonElement(text).jsonObject
    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.content

    private suspend fun list(q: String): List<JsonObject> {
        val out = mutableListOf<JsonObject>()
        var page: String? = null
        do {
            val url = "$api?q=${enc(q)}&spaces=drive&pageSize=1000&fields=nextPageToken,files(id,name,version)" + (page?.let { "&pageToken=$it" } ?: "")
            val j = obj(call { url(url) })
            out += (j["files"] as? JsonArray)?.map { it.jsonObject }.orEmpty()
            page = j.str("nextPageToken")
        } while (page != null)
        return out
    }

    private suspend fun folder(name: String, parent: String?): String {
        val q = "name='$name' and mimeType='$FOLDER' and trashed=false" + (parent?.let { " and '$it' in parents" } ?: "")
        list(q).firstOrNull()?.str("id")?.let { return it }
        val meta = buildJsonObject {
            put("name", name)
            put("mimeType", FOLDER)
            if (parent != null) put("parents", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(parent))))
        }
        return obj(call { url("$api?fields=id").post(meta.toString().toRequestBody(JSON)) }).str("id")!!
    }

    override suspend fun ensureFolders(): Pair<String, String> {
        val root = folder(FOLDER_NAME, null)
        return root to folder(IMAGES_FOLDER, root)
    }

    override suspend fun findData(folderId: String): DriveFile? =
        list("name='$DATA_NAME' and '$folderId' in parents and trashed=false").firstOrNull()?.let { DriveFile(it.str("id")!!, it.str("version")!!) }

    override suspend fun downloadText(fileId: String): String = call { url("$api/$fileId?alt=media") }

    override suspend fun downloadTo(fileId: String, target: File) = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("$api/$fileId?alt=media").header("Authorization", "Bearer ${token()}").build()
        http.newCall(req).execute().use { r ->
            check(r)
            target.outputStream().use { out -> r.body.byteStream().copyTo(out) }
        }
        Unit
    }

    private suspend fun multipart(meta: JsonObject, body: RequestBody): JsonObject {
        val multi = MultipartBody.Builder().setType("multipart/related".toMediaType())
            .addPart(meta.toString().toRequestBody(JSON))
            .addPart(body)
            .build()
        return obj(call { url("$upload?uploadType=multipart&fields=id,version").post(multi) })
    }

    override suspend fun uploadData(folderId: String, fileId: String?, json: String): DriveFile {
        val body = json.toRequestBody(JSON)
        val j = if (fileId != null) {
            obj(call { url("$upload/$fileId?uploadType=media&fields=id,version").patch(body) })
        } else {
            multipart(buildJsonObject { put("name", DATA_NAME); put("mimeType", "application/json"); put("parents", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(folderId)))) }, body)
        }
        return DriveFile(j.str("id")!!, j.str("version")!!)
    }

    override suspend fun listImages(imagesId: String): Map<String, String> =
        list("'$imagesId' in parents and trashed=false").associate { it.str("name")!! to it.str("id")!! }

    override suspend fun uploadImage(imagesId: String, name: String, file: File) {
        multipart(
            buildJsonObject { put("name", name); put("parents", JsonArray(listOf(kotlinx.serialization.json.JsonPrimitive(imagesId)))) },
            file.asRequestBody("image/jpeg".toMediaType()),
        )
    }

    override suspend fun deleteFile(fileId: String) { call { url("$api/$fileId").delete() } }

    companion object {
        const val SCOPE = "https://www.googleapis.com/auth/drive.file"
        const val FOLDER = "application/vnd.google-apps.folder"
        const val FOLDER_NAME = "PaulinWiki"
        const val IMAGES_FOLDER = "images"
        const val DATA_NAME = "data.json"
        private val JSON = "application/json; charset=UTF-8".toMediaType()
    }
}
