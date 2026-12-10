package com.paulinwiki.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import com.paulinwiki.ui.theme.ArcadeButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.paulinwiki.BuildConfig
import com.paulinwiki.ai.AiModel
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.RadioButton
import androidx.compose.ui.semantics.Role
import com.paulinwiki.ui.appContainer
import com.paulinwiki.ui.openExternal
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsRouteScreen() {
    val container = appContainer()
    val context = LocalContext.current
    val resolver = context.contentResolver
    val vm = viewModel {
        SettingsViewModel(
            container.settings,
            container.backup,
            open = { requireNotNull(resolver.openInputStream(it)) { "Não foi possível abrir o arquivo" } },
            create = { requireNotNull(resolver.openOutputStream(it, "w")) { "Não foi possível criar o arquivo" } },
            workScope = container.appScope,
        )
    }
    val state by vm.state.collectAsStateWithLifecycle()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri?.let(vm::export)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::inspect)
    }
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(state.message) {
        state.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() }
    }
    Box(Modifier.fillMaxSize()) {
        SettingsContent(
            state = state,
            version = BuildConfig.VERSION_NAME,
            onSaveKey = vm::saveKey,
            onExport = { exportLauncher.launch(vm.suggestedFileName()) },
            onImport = { importLauncher.launch(IMPORT_TYPES) },
            onConfirmImport = vm::confirmImport,
            onCancelImport = vm::cancelImport,
            onOpenUrl = { openExternal(context, it) },
            onSaveAnthropicKey = vm::saveAnthropicKey,
            onSelectModel = vm::setAiModel,
            onSaveRawgKey = vm::saveRawgKey,
            sync = rememberSyncUi(),
        )
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
    }
}

/** Backup .zip do app/site ou só o data.json (ex.: baixado da pasta PaulinWiki do Drive). */
val IMPORT_TYPES = arrayOf(
    "application/zip", "application/x-zip-compressed", "application/octet-stream",
    "application/json", "text/json", "text/plain",
)

fun importQuestion(info: com.paulinwiki.data.backup.BackupInfo, date: String): String =
    if (info.onlyData) {
        "Substituir todos os dados atuais pelos deste arquivo? (${info.articles} páginas, de $date)\n\n" +
            "O arquivo .json traz só os textos, sem fotos. " +
            (if (info.missingImages == 0) "Todas as fotos que ele usa já estão neste celular."
            else "${info.missingImages} fotos não estão neste celular: elas voltam do Google Drive na próxima sincronização (se ela estiver ligada).") +
            "\n\nIsso não pode ser desfeito."
    } else {
        "Substituir todos os dados atuais por este backup? (${info.articles} páginas, ${info.images} fotos, de $date)\n\nIsso não pode ser desfeito."
    }

@Composable
private fun Heading(text: String) {
    Column(Modifier.padding(top = 8.dp)) {
        Text(text, style = MaterialTheme.typography.headlineSmall)
        HorizontalDivider(thickness = 2.dp, color = MaterialTheme.colorScheme.primary)
    }
}

@Composable
fun SettingsContent(
    state: SettingsState,
    version: String,
    onSaveKey: (String) -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onSaveAnthropicKey: (String) -> Unit = {},
    onSelectModel: (AiModel) -> Unit = {},
    onSaveRawgKey: (String) -> Unit = {},
    sync: SyncUi? = null,
) {
    var key by remember { mutableStateOf("") }
    var rawgKey by remember { mutableStateOf("") }
    var anthropicKey by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Configurações", style = MaterialTheme.typography.headlineMedium)
        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())

        if (sync != null) {
            Heading("Sincronizar com o Google Drive")
            SyncSection(sync)
        }

        Heading("Busca de capas")
        Text(
            if (state.tmdbKeySet) "Chave do TMDB configurada ✓ Filmes e séries usam o TMDB em português."
            else "Sem chave do TMDB: filmes usam a Wikipédia e séries usam TVmaze e Wikipédia. " +
                "Com uma chave grátis do TMDB, a busca entende melhor os títulos em português.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("Chave da API do TMDB") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        ArcadeButton(onClick = { onSaveKey(key); key = "" }, enabled = key.isNotBlank()) { Text("Salvar chave") }
        if (state.tmdbKeySet) TextButton(onClick = { onSaveKey("") }) { Text("Remover chave") }
        TextButton(onClick = { onOpenUrl("https://www.themoviedb.org/settings/api") }) { Text("Como conseguir uma chave") }

        Text(
            if (state.rawgKeySet) "Chave da RAWG configurada ✓ Jogos usam a RAWG (no lugar da Steam) e a Wikipédia."
            else "Sem chave da RAWG: jogos usam a Wikipédia e a Steam. Com uma chave grátis da RAWG " +
                "(mais de 500 mil jogos), a busca de jogos fica mais rápida e completa.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = rawgKey,
            onValueChange = { rawgKey = it },
            label = { Text("Chave da API da RAWG") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        ArcadeButton(onClick = { onSaveRawgKey(rawgKey); rawgKey = "" }, enabled = rawgKey.isNotBlank()) { Text("Salvar chave da RAWG") }
        if (state.rawgKeySet) TextButton(onClick = { onSaveRawgKey("") }) { Text("Remover chave da RAWG") }
        TextButton(onClick = { onOpenUrl("https://rawg.io/apidocs") }) { Text("Como conseguir a chave da RAWG") }

        Heading("Assistente de IA (Claude)")
        Text(
            if (state.anthropicKeySet) "Chave da Anthropic configurada ✓ O botão “✨ Preencher com IA” está disponível na edição."
            else "Com uma chave da API da Anthropic, o botão “✨ Preencher com IA” ajuda a preencher as páginas.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            value = anthropicKey,
            onValueChange = { anthropicKey = it },
            label = { Text("Chave da API da Anthropic") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        ArcadeButton(onClick = { onSaveAnthropicKey(anthropicKey); anthropicKey = "" }, enabled = anthropicKey.isNotBlank()) { Text("Salvar chave da Anthropic") }
        if (state.anthropicKeySet) TextButton(onClick = { onSaveAnthropicKey("") }) { Text("Remover chave da Anthropic") }
        TextButton(onClick = { onOpenUrl("https://platform.claude.com/settings/keys") }) { Text("Como conseguir uma chave da Anthropic") }
        Text("Modelo", style = MaterialTheme.typography.titleMedium)
        AiModel.entries.forEach { m ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().selectable(selected = state.aiModel == m, onClick = { onSelectModel(m) }, role = Role.RadioButton),
            ) {
                RadioButton(selected = state.aiModel == m, onClick = null)
                Text(m.label, modifier = Modifier.padding(start = 8.dp))
            }
        }
        Text(
            "Cada preenchimento custa cerca de US$ 0,04 a US$ 0,15 com o Opus 5.5 e menos de US$ 0,01 com o Haiku 5.5. " +
                "A API é paga à parte da assinatura do Claude (créditos no Console).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "Ao usar a IA, o texto da página e suas anotações são enviados à Anthropic.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Heading("Backup")
        Text(
            "Além da sincronização, você pode exportar um arquivo de backup com todas as páginas e fotos. " +
                "O mesmo arquivo abre no site. A importação aceita o backup .zip ou o data.json da pasta PaulinWiki do Drive.",
            style = MaterialTheme.typography.bodyMedium,
        )
        ArcadeButton(onClick = onExport, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Exportar backup") }
        ArcadeOutlinedButton(onClick = onImport, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) { Text("Importar backup") }

        Heading("Sobre")
        Text("PaulinWiki versão $version", style = MaterialTheme.typography.bodyMedium)
    }

    state.pendingImport?.let { info ->
        val date = DateTimeFormatter.ofPattern("dd/MM/yyyy").format(Instant.ofEpochMilli(info.exportedAt).atZone(ZoneId.systemDefault()))
        AlertDialog(
            onDismissRequest = onCancelImport,
            title = { Text("Restaurar backup?") },
            text = {
                Text(importQuestion(info, date))
            },
            confirmButton = { TextButton(onClick = onConfirmImport) { Text("Substituir") } },
            dismissButton = { TextButton(onClick = onCancelImport) { Text("Cancelar") } },
        )
    }
}
