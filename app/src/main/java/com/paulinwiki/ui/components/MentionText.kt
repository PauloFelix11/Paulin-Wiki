package com.paulinwiki.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import com.paulinwiki.domain.Mentions
import com.paulinwiki.domain.folded

/** Para onde levam as menções `@[Título]` da página aberta (título sem acento → id). */
class MentionLinks(private val byTitle: Map<String, Long>, val open: (Long) -> Unit) {
    fun idOf(title: String): Long? = byTitle[title.folded()]

    companion object {
        val None = MentionLinks(emptyMap()) {}
    }
}

val LocalMentionLinks = staticCompositionLocalOf { MentionLinks.None }

/** O texto com as menções trocadas pelo título: em verde e clicável se o artigo existe. */
@Composable
fun mentionAnnotated(text: String): AnnotatedString {
    val links = LocalMentionLinks.current
    val linkStyle = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    return buildAnnotatedString {
        for (seg in Mentions.segments(text)) when (seg) {
            is Mentions.Segment.Plain -> append(seg.text)
            is Mentions.Segment.Mention -> {
                val id = links.idOf(seg.title)
                if (id == null) {
                    append(seg.title)
                } else {
                    withLink(LinkAnnotation.Clickable("mention-$id", linkStyle) { links.open(id) }) { append(seg.title) }
                }
            }
        }
    }
}

@Composable
fun MentionText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    fontStyle: FontStyle? = null,
) {
    Text(mentionAnnotated(text), style = style, fontStyle = fontStyle, modifier = modifier)
}
