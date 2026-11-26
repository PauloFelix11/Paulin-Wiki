package com.paulinwiki.sync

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

/** Login do Google só com acesso aos arquivos que o próprio PaulinWiki criar no Drive. */
class GoogleDriveAuth(private val context: Context) {
    private val client get() = Identity.getAuthorizationClient(context)
    private val request = AuthorizationRequest.builder().setRequestedScopes(listOf(Scope(DriveRest.SCOPE))).build()
    @Volatile private var cached: String? = null

    suspend fun token(): String {
        cached?.let { return it }
        val r = client.authorize(request).await()
        if (r.hasResolution()) throw NeedsSignIn(r.pendingIntent!!)
        return requireNotNull(r.accessToken) { "Sem token do Google" }.also { cached = it }
    }

    /** O token venceu: esquece e pede outro. */
    suspend fun refresh() {
        cached?.let { runCatching { client.clearToken(ClearTokenRequest.builder().setToken(it).build()).await() } }
        cached = null
    }

    fun fromIntent(data: Intent?): Boolean = runCatching { client.getAuthorizationResultFromIntent(data).accessToken }
        .getOrNull()?.also { cached = it } != null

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

    suspend fun onSignInResult(data: Intent?) {
        if (auth.fromIntent(data)) run() else _status.value = SyncStatus.Erro("Login cancelado")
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
