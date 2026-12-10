package com.paulinwiki.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paulinwiki.sync.Prefer
import com.paulinwiki.sync.SyncResult
import com.paulinwiki.sync.SyncStatus
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.theme.ArcadeButton
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

/** Ações da sincronização, separadas para a tela poder ser testada sem o Google. */
data class SyncUi(
    val status: SyncStatus,
    val onConnect: () -> Unit,
    val onSyncNow: () -> Unit,
    val onDisconnect: () -> Unit,
    val onChoose: (Prefer) -> Unit,
)

fun syncLabel(s: SyncStatus): String = when (s) {
    SyncStatus.Desligado -> "Desligada."
    is SyncStatus.PrecisaEntrar -> "Falta entrar na conta Google."
    SyncStatus.Sincronizando -> "Sincronizando…"
    SyncStatus.Conflito -> "O celular e o Drive mudaram ao mesmo tempo: escolha qual versão manter."
    is SyncStatus.Erro -> "Erro: ${s.message}"
    is SyncStatus.Ok -> when {
        s.at == 0L -> "Ligada."
        else -> when (s.result) {
            SyncResult.EM_DIA -> "Tudo em dia ✓"
            SyncResult.BAIXADO -> "Baixado do Drive ✓"
            SyncResult.ENVIADO -> "Enviado para o Drive ✓"
            SyncResult.CONFLITO -> ""
        } + " (" + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(s.at)) + ")"
    }
}

/** Liga a seção ao DriveSync real do app, incluindo a tela de login do Google. */
@Composable
fun rememberSyncUi(): SyncUi {
    val container = appContainer()
    val sync = container.driveSync
    val status by sync.status.collectAsStateWithLifecycle()
    val scope = container.appScope
    val login = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
        scope.launch { sync.onSignInResult(r.resultCode, r.data) }
    }
    // Só esta tela abre o login do Google, e uma vez por pedido.
    LaunchedEffect(status) {
        val s = status
        if (s is SyncStatus.PrecisaEntrar && s.fromUser) {
            sync.signInLaunched()
            login.launch(IntentSenderRequest.Builder(s.intent).build())
        }
    }
    return SyncUi(
        status = status,
        onConnect = {
            val s = status
            if (s is SyncStatus.PrecisaEntrar) login.launch(IntentSenderRequest.Builder(s.intent).build())
            else scope.launch { sync.connect() }
        },
        onSyncNow = { scope.launch { sync.run(fromUser = true) } },
        onDisconnect = { scope.launch { sync.disconnect() } },
        onChoose = { p -> scope.launch { sync.run(p) } },
    )
}

@Composable
fun SyncSection(ui: SyncUi) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "O celular e o site (PaulinWiki Web) guardam a wiki numa pasta “PaulinWiki” do seu Google Drive e se " +
                "mantêm atualizados sozinhos: ao abrir, alguns segundos depois de cada mudança e ao sair do app.",
            style = MaterialTheme.typography.bodyMedium,
        )
        Text(syncLabel(ui.status), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        if (ui.status == SyncStatus.Conflito) ConflictButtons(ui.onChoose)
        when (ui.status) {
            SyncStatus.Desligado -> ArcadeButton(onClick = ui.onConnect, modifier = Modifier.fillMaxWidth()) { Text("Conectar ao Google Drive") }
            is SyncStatus.PrecisaEntrar -> ArcadeButton(onClick = ui.onConnect, modifier = Modifier.fillMaxWidth()) { Text("Entrar e sincronizar") }
            else -> ArcadeButton(onClick = ui.onSyncNow, enabled = ui.status != SyncStatus.Sincronizando, modifier = Modifier.fillMaxWidth()) { Text("Sincronizar agora") }
        }
        if (ui.status != SyncStatus.Desligado) TextButton(onClick = ui.onDisconnect) { Text("Desconectar") }
        Text(
            "O app só enxerga os arquivos que o próprio PaulinWiki criou no Drive.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ConflictButtons(onChoose: (Prefer) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ArcadeButton(onClick = { onChoose(Prefer.REMOTE) }, modifier = Modifier.fillMaxWidth()) { Text("Manter a do Drive") }
        ArcadeOutlinedButton(onClick = { onChoose(Prefer.LOCAL) }, modifier = Modifier.fillMaxWidth()) { Text("Manter a deste celular") }
    }
}

/** Aviso que aparece em qualquer tela quando há conflito (até a pessoa decidir ou adiar). */
@Composable
fun SyncConflictDialog() {
    // Não usa rememberSyncUi: o login do Google é aberto só pela tela de Configurações.
    val container = appContainer()
    val sync = container.driveSync
    val status by sync.status.collectAsStateWithLifecycle()
    val choose = { p: Prefer -> container.appScope.launch { sync.run(p) }; Unit }
    var postponed by remember { mutableStateOf(false) }
    if (status != SyncStatus.Conflito) { postponed = false; return }
    if (postponed) return
    AlertDialog(
        onDismissRequest = { postponed = true },
        title = { Text("Qual versão fica?") },
        text = { Text("O celular e o Drive (site) têm mudanças diferentes. A versão escolhida substitui a outra.") },
        confirmButton = { TextButton(onClick = { choose(Prefer.REMOTE) }) { Text("A do Drive") } },
        dismissButton = {
            Column {
                TextButton(onClick = { choose(Prefer.LOCAL) }) { Text("A deste celular") }
                TextButton(onClick = { postponed = true }) { Text("Decidir depois") }
            }
        },
    )
}
