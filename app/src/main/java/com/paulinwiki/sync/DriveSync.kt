package com.paulinwiki.sync

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.ClearTokenRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.auth.api.identity.RevokeAccessRequest
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.paulinwiki.PaulinWikiApp
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

sealed interface SyncStatus {
    data object Desligado : SyncStatus
    /** Precisa entrar na conta Google. `fromUser`: a pessoa pediu (abre a tela de login sozinho). */
    data class PrecisaEntrar(val intent: PendingIntent, val fromUser: Boolean) : SyncStatus
    data object Sincronizando : SyncStatus
    data object Conflito : SyncStatus
    data class Erro(val message: String) : SyncStatus
    data class Ok(val result: SyncResult, val at: Long) : SyncStatus
}

class NeedsSignIn(val intent: PendingIntent) : IOException("Entre na conta Google")

/** Erro do login do Google com uma explicação que dá para entender (e o código, para diagnóstico). */
class GoogleSignInException(message: String) : IOException(message)

private const val SETUP_HINT =
    "Confira no Google Cloud: a Google Drive API ativada, o seu e-mail em \"Usuários de teste\" da tela de consentimento " +
        "e um ID de cliente Android com o pacote com.paulinwiki e o SHA-1 D4:14:88:18:83:02:D0:02:CA:FD:43:83:0F:AD:9E:55:3E:B6:1F:7A " +
        "(tudo no mesmo projeto)."

const val NO_DRIVE_SCOPE =
    "O Google não deu acesso ao Drive: na tela do Google, deixe marcada a permissão do Google Drive. Toque em \"Sincronizar agora\" para tentar de novo."

/** Texto para um código de erro do Google Play Services (CommonStatusCodes / GoogleSignInStatusCodes). */
fun googleErrorMessage(code: Int?): String = when (code) {
    null -> "Login cancelado. Se você não fechou a janela do Google, ela foi recusada. $SETUP_HINT"
    7 -> "Sem conexão com o Google. Confira a internet e tente de novo."
    10 -> "O Google recusou o app (erro 10: configuração). $SETUP_HINT"
    16, 12501 -> "Login cancelado."
    else -> "O Google recusou o login (erro $code). $SETUP_HINT"
}

/** Login do Google só com acesso aos arquivos que o próprio PaulinWiki criar no Drive. */
class GoogleDriveAuth(private val context: Context) {
    private val client get() = Identity.getAuthorizationClient(context)
    private val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DriveRest.SCOPE))).build()
    @Volatile private var cached: String? = null

    suspend fun token(): String {
        cached?.let { return it }
        val r = try {
            client.authorize(request).await()
        } catch (e: ApiException) {
            throw GoogleSignInException(googleErrorMessage(e.statusCode))
        }
        if (r.hasResolution()) throw NeedsSignIn(r.pendingIntent!!)
        requireDriveScope(r.grantedScopes)
        return requireNotNull(r.accessToken) { "Sem token do Google" }.also { cached = it }
    }

    /** Na tela do Google dá para desmarcar o acesso ao Drive: sem ele, nada funciona. */
    private fun requireDriveScope(granted: List<String>?) {
        if (granted != null && granted.isNotEmpty() && DriveRest.SCOPE !in granted) throw GoogleSignInException(NO_DRIVE_SCOPE)
    }

    /** O token venceu: esquece e pede outro. */
    suspend fun refresh() {
        cached?.let { runCatching { client.clearToken(ClearTokenRequest.builder().setToken(it).build()).await() } }
        cached = null
    }

    /** Lê o resultado da tela de login. Lança [GoogleSignInException] com o motivo, se não deu certo. */
    fun fromIntent(resultCode: Int, data: Intent?) {
        if (data == null) throw GoogleSignInException(googleErrorMessage(if (resultCode == Activity.RESULT_OK) 13 else null))
        val result = try {
            client.getAuthorizationResultFromIntent(data)
        } catch (e: ApiException) {
            throw GoogleSignInException(googleErrorMessage(e.statusCode))
        }
        requireDriveScope(result.grantedScopes)
        val token = result.accessToken
        cached = token ?: throw GoogleSignInException(googleErrorMessage(if (resultCode == Activity.RESULT_OK) 13 else null))
    }

    suspend fun signOut() {
        refresh()
        runCatching { client.revokeAccess(RevokeAccessRequest.builder().setScopes(listOf(Scope(DriveRest.SCOPE))).build()).await() }
    }
}

/** Liga a sincronização ao app: estado na tela, login, e quando rodar (ao abrir, ao sair e após mudanças). */
class DriveSync(
    private val context: Context,
    private val auth: GoogleDriveAuth,
    private val prefs: SyncPrefs,
    private val engine: () -> SyncEngine,
) {
    private val mutex = Mutex()
    private val _status = MutableStateFlow<SyncStatus>(SyncStatus.Desligado)
    val status: StateFlow<SyncStatus> = _status.asStateFlow()

    suspend fun init() { if (prefs.syncEnabled()) _status.value = prefs.lastSyncAt()?.let { SyncStatus.Ok(SyncResult.EM_DIA, it) } ?: SyncStatus.Ok(SyncResult.EM_DIA, 0) }

    suspend fun connect() {
        prefs.setSyncEnabled(true)
        run(fromUser = true)
    }

    suspend fun onSignInResult(resultCode: Int, data: Intent?) {
        try {
            auth.fromIntent(resultCode, data)
        } catch (e: GoogleSignInException) {
            _status.value = SyncStatus.Erro(e.message ?: "Login cancelado")
            return
        }
        run()
    }

    /** A tela de login foi aberta: não abre de novo sozinha (só se a pessoa tocar no botão). */
    fun signInLaunched() {
        val s = _status.value
        if (s is SyncStatus.PrecisaEntrar && s.fromUser) _status.value = s.copy(fromUser = false)
    }

    suspend fun disconnect() {
        prefs.setSyncEnabled(false)
        prefs.saveSyncState(SyncState())
        auth.signOut()
        _status.value = SyncStatus.Desligado
    }

    suspend fun run(prefer: Prefer? = null, fromUser: Boolean = false) {
        if (!prefs.syncEnabled()) return
        mutex.withLock {
            _status.value = SyncStatus.Sincronizando
            _status.value = try {
                val r = try {
                    engine().sync(prefer)
                } catch (e: DriveAuthException) {
                    auth.refresh()
                    engine().sync(prefer)
                }
                if (r == SyncResult.CONFLITO) SyncStatus.Conflito else SyncStatus.Ok(r, System.currentTimeMillis())
            } catch (e: CancellationException) {
                throw e
            } catch (e: NeedsSignIn) {
                SyncStatus.PrecisaEntrar(e.intent, fromUser)
            } catch (e: Exception) {
                SyncStatus.Erro(e.message ?: e::class.simpleName ?: "erro")
            }
        }
    }

    /** Agenda uma sincronização (com internet), alguns segundos depois da última mudança. */
    fun soon(delaySeconds: Long = 5) = runCatching {
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK,
            ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<DriveSyncWorker>()
                .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build(),
        )
    }.let { }

    companion object { const val WORK = "drive-sync" }
}

interface SyncPrefs : SyncStateStore {
    suspend fun syncEnabled(): Boolean
    suspend fun setSyncEnabled(enabled: Boolean)
    suspend fun lastSyncAt(): Long? = syncState().lastSyncAt
}

class DriveSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val sync = (applicationContext as PaulinWikiApp).container.driveSync
        sync.run()
        return if (sync.status.value is SyncStatus.Erro && runAttemptCount < 3) Result.retry() else Result.success()
    }
}
