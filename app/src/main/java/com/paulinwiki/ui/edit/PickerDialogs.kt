package com.paulinwiki.ui.edit

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.ui.breadcrumb
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.components.icon

private fun List<ArticleSummary>.matching(query: String): List<ArticleSummary> {
    val q = WikiRepository.normalize(query)
    return filter { q.isBlank() || WikiRepository.normalize(it.title).contains(q) }
        .sortedBy { WikiRepository.normalize(it.title) }
}

@Composable
private fun PickerRow(item: ArticleSummary, onClick: () -> Unit, control: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
    ) {
        control()
        WikiImage(item.imagePath, item.category.icon(), Modifier.size(36.dp).clip(CircleShape))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge)
            Text(item.breadcrumb(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Escolher várias pessoas (para "Pessoas que me lembram"). */
@Composable
fun PersonPickerDialog(
    people: List<ArticleSummary>,
    selected: List<Long>,
    onConfirm: (List<Long>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var chosen by remember { mutableStateOf(selected.toSet()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pessoas que me lembram") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(query, { query = it }, label = { Text("Buscar pessoa") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                if (people.isEmpty()) {
                    Text("Nenhuma pessoa cadastrada ainda.")
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(people.matching(query), key = { it.id }) { p ->
                        val toggle = { chosen = if (p.id in chosen) chosen - p.id else chosen + p.id }
                        PickerRow(p, toggle) { Checkbox(checked = p.id in chosen, onCheckedChange = { toggle() }) }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(selected.filter { it in chosen } + (chosen - selected.toSet())) }) { Text("Pronto") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}

/** Escolher o lugar "pai" (Localizado em). */
@Composable
fun PlacePickerDialog(
    places: List<ArticleSummary>,
    excluded: Set<Long>,
    current: Long?,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Localizado em") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(query, { query = it }, label = { Text("Buscar lugar") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { onPick(null) },
                ) {
                    RadioButton(selected = current == null, onClick = { onPick(null) })
                    Text("Nenhum")
                }
                LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(places.filter { it.id !in excluded }.matching(query), key = { it.id }) { p ->
                        PickerRow(p, { onPick(p.id) }) { RadioButton(selected = current == p.id, onClick = { onPick(p.id) }) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } },
    )
}
