package com.paulinwiki.ui.edit

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Mentions
import com.paulinwiki.domain.folded
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.breadcrumb
import com.paulinwiki.ui.components.icon

const val MENTION_HINT = "Digite @ para citar outro artigo"

/** Pinta as menções `@[Título]` de verde no editor, sem mudar o texto. */
private class MentionHighlight(private val color: Color) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = buildAnnotatedString {
            append(text)
            Regex("""@\[[^\[\]\n]{1,120}]""").findAll(text.text).forEach { m ->
                addStyle(SpanStyle(color = color), m.range.first, m.range.last + 1)
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

/** Artigos que combinam com o que foi digitado depois do @: começa com antes de contém. */
fun mentionSuggestions(articles: List<ArticleSummary>, query: String, excludeId: Long, max: Int = 5): List<ArticleSummary> {
    val q = query.folded()
    return articles.asSequence()
        .filter { it.id != excludeId && it.title.isNotBlank() && it.title.folded().contains(q) }
        .sortedWith(compareBy({ !it.title.folded().startsWith(q) }, { it.title.folded() }))
        .take(max)
        .toList()
}

/** Campo de texto longo em que dá para citar artigos: "@" abre sugestões. */
@Composable
fun MentionField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    articles: List<ArticleSummary>,
    excludeId: Long,
    hint: String? = null,
    minLines: Int = 3,
    showHint: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    // O texto pode mudar de fora (IA, rascunho restaurado): o cursor vai para o fim.
    val current = if (field.text == value) field else TextFieldValue(value, TextRange(value.length)).also { field = it }
    val query = if (current.selection.collapsed) Mentions.activeQuery(current.text, current.selection.end) else null
    val suggestions = query?.let { mentionSuggestions(articles, it.text, excludeId) }.orEmpty()
    val highlight = MaterialTheme.colorScheme.primary

    Column(modifier) {
        OutlinedTextField(
            value = current,
            onValueChange = { v ->
                field = v
                if (v.text != value) onChange(v.text)
            },
            label = { Text(label) },
            supportingText = listOfNotNull(hint, MENTION_HINT.takeIf { showHint }).takeIf { it.isNotEmpty() }?.let { parts -> { Text(parts.joinToString(" · ")) } },
            visualTransformation = remember(highlight) { MentionHighlight(highlight) },
            minLines = minLines,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = Modifier.fillMaxWidth(),
        )
        if (query != null && suggestions.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.small,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().testTag("mention_suggestions"),
            ) {
                Column {
                    suggestions.forEach { a ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                                .clickable {
                                    val r = Mentions.insert(current.text, query, a.title)
                                    field = TextFieldValue(r.text, TextRange(r.cursor))
                                    onChange(r.text)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            WikiImage(a.imagePath, a.category.icon(), Modifier.size(32.dp).clip(CutCornerShape(4.dp)))
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("@${a.title}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge)
                                Text(a.breadcrumb(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
