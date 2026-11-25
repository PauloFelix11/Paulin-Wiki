package com.paulinwiki.ui.home

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.paulinwiki.domain.BirthdayEntry
import com.paulinwiki.domain.Birthdays
import com.paulinwiki.domain.Category
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.components.icon
import com.paulinwiki.ui.theme.ArcadeButton
import com.paulinwiki.ui.theme.NeonGlow
import java.time.format.DateTimeFormatter

private val dayMonth = DateTimeFormatter.ofPattern("dd/MM")

/** Pede a permissão de notificações (Android 13+) para os avisos de aniversário. */
@Composable
private fun rememberNotificationPermission(): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    fun granted() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var ok by remember { mutableStateOf(granted()) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok = it }
    return ok to { if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
}

@Composable
fun BirthdaysTab(entries: List<BirthdayEntry>, onOpenArticle: (Long) -> Unit, notificationsGranted: Boolean? = null) {
    val (permissionOk, askPermission) = rememberNotificationPermission()
    val granted = notificationsGranted ?: permissionOk
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("birthdays_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (!granted) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Avisos de aniversário", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Permita as notificações para receber um aviso no dia do aniversário de cada pessoa (e um bem especial no seu).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ArcadeButton(onClick = askPermission) { Text("Ativar avisos") }
                    }
                }
            }
        }
        if (entries.isEmpty()) {
            item {
                Text(
                    "Nenhum aniversário registrado ainda. Preencha o campo Aniversário nas páginas de Pessoas.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }
        items(entries, key = { it.person.id }) { e -> BirthdayRow(e) { onOpenArticle(e.person.id) } }
    }
}

@Composable
private fun BirthdayRow(e: BirthdayEntry, onClick: () -> Unit) {
    val today = e.upcoming.daysUntil == 0
    val highlight = today || e.person.isOwner
    Surface(
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(if (today) 2.dp else 1.dp, if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            WikiImage(e.person.imagePath, Category.PESSOA.icon(), Modifier.size(52.dp).clip(CutCornerShape(6.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (e.person.isOwner) Text("★ VOCÊ", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                Text(e.person.title, style = MaterialTheme.typography.titleMedium)
                val age = e.upcoming.turning?.let { " · faz $it anos" }.orEmpty()
                Text(
                    e.upcoming.date.format(dayMonth) + age,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    if (today) "🎂" else e.upcoming.daysUntil.toString(),
                    style = MaterialTheme.typography.headlineMedium.copy(shadow = NeonGlow),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    if (today) Birthdays.countdown(0) else if (e.upcoming.daysUntil == 1) "dia" else "dias",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** No dia do aniversário de Paulo, o Início abre com esta faixa de fliperama. */
@Composable
fun OwnerBirthdayBanner(e: BirthdayEntry, onClick: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("🎉🎂🎮", style = MaterialTheme.typography.headlineMedium)
            Text(
                "FELIZ ANIVERSÁRIO, ${e.person.title.uppercase()}!",
                style = MaterialTheme.typography.headlineSmall.copy(shadow = NeonGlow),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center,
            )
            Text(
                listOfNotNull(e.upcoming.turning?.let { "LEVEL $it DESBLOQUEADO" }, "Hoje o dia é todo seu!").joinToString(" · "),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                textAlign = TextAlign.Center,
            )
        }
    }
}
