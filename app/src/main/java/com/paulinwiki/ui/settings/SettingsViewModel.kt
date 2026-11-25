package com.paulinwiki.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.paulinwiki.ai.AiModel
import com.paulinwiki.data.backup.BackupException
import com.paulinwiki.data.backup.BackupInfo
import com.paulinwiki.data.backup.BackupManager
import com.paulinwiki.data.backup.backupFileName
import com.paulinwiki.data.settings.SettingsStore
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsState(
    val tmdbKeySet: Boolean,
    val message: String?,
    val pendingImport: BackupInfo?,
    val busy: Boolean,
    val anthropicKeySet: Boolean = false,
    val aiModel: AiModel = AiModel.DEFAULT,
    val rawgKeySet: Boolean = false,
)

class SettingsViewModel(
    private val settings: SettingsStore,
    private val backup: BackupManager,
    private val open: (Uri) -> InputStream,
    private val create: (Uri) -> OutputStream,
    /** Escopo que sobrevive à tela: sair de Configurações no meio não interrompe o backup. */
    private val workScope: CoroutineScope,
    private val today: () -> LocalDate = LocalDate::now,
) : ViewModel() {
    private data class Local(val message: String? = null, val pendingImport: BackupInfo? = null, val pendingUri: Uri? = null, val busy: Boolean = false)

    private val local = MutableStateFlow(Local())

    val state: StateFlow<SettingsState> = combine(settings.tmdbKey, settings.anthropicKey, settings.aiModel, settings.rawgKey, local) { tmdb, anthropic, model, rawg, l ->
        SettingsState(
            tmdbKeySet = tmdb != null, message = l.message, pendingImport = l.pendingImport, busy = l.busy,
            anthropicKeySet = anthropic != null, aiModel = model, rawgKeySet = rawg != null,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SettingsState(false, null, null, busy = true))

    fun saveAnthropicKey(key: String) = run {
        settings.setAnthropicKey(key)
        if (key.isBlank()) "Chave da Anthropic removida" else "Chave da Anthropic salva"
    }

    fun setAiModel(model: AiModel) = run {
        settings.setAiModel(model)
        null
    }

    fun suggestedFileName(): String = backupFileName(today())

    private fun run(block: suspend () -> String?) {
        local.update { it.copy(busy = true, message = null) }
        workScope.launch {
            val message = try {
                block()
            } catch (e: BackupException) {
                e.message
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                "Algo deu errado: ${e.message ?: e::class.simpleName}"
            }
            local.update { it.copy(busy = false, message = message) }
        }
    }

    fun saveKey(key: String) = run {
        settings.setTmdbKey(key)
        if (key.isBlank()) "Chave removida" else "Chave salva"
    }

    fun saveRawgKey(key: String) = run {
        settings.setRawgKey(key)
        if (key.isBlank()) "Chave da RAWG removida" else "Chave da RAWG salva"
    }

    fun export(uri: Uri) = run {
        create(uri).use { backup.export(it) }
        "Backup salvo"
    }

    fun inspect(uri: Uri) = run {
        val info = open(uri).use { backup.inspect(it) }
        local.update { it.copy(pendingImport = info, pendingUri = uri) }
        null
    }

    fun confirmImport() {
        val uri = local.value.pendingUri ?: return
        val info = local.value.pendingImport
        local.update { it.copy(pendingImport = null, pendingUri = null) }
        run {
            open(uri).use { backup.import(it) }
            "Backup restaurado: ${info?.articles ?: 0} páginas"
        }
    }

    fun cancelImport() = local.update { it.copy(pendingImport = null, pendingUri = null) }

    fun consumeMessage() = local.update { it.copy(message = null) }
}
