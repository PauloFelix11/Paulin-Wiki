package com.paulinwiki.ui.article

import com.paulinwiki.ui.components.MentionText

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.MaterialTheme
import com.paulinwiki.ui.theme.ArcadeOutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Birthday
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.InfoLinks
import com.paulinwiki.domain.MediaLabels
import com.paulinwiki.domain.Subcategory
import com.paulinwiki.ui.components.InfoRow
import com.paulinwiki.ui.components.WikiImage
import com.paulinwiki.ui.components.icon
import com.paulinwiki.domain.PetFields
import com.paulinwiki.domain.StoryFields
import java.time.LocalDate

/** Linhas da infobox de cada categoria. */
fun infoRowsFor(state: ArticleState, today: LocalDate, onOpenArticle: (Long) -> Unit): List<InfoRow> {
    val a = state.full.article
    val subs = state.full.subcategoryList
    val sub = subs.firstOrNull()
    return when (a.category) {
        Category.PESSOA -> listOf(
            InfoRow("Nome completo", a.fullName),
            InfoRow("Apelido(s)", a.nicknames),
            InfoRow("Aniversário", a.birthday.let { b -> Birthday.age(b, today)?.let { "$b ($it anos)" } ?: b }),
            InfoRow("Cidade natal", a.hometown),
            InfoRow("Ocupação", a.occupation),
            InfoRow("Relação comigo", a.relationship),
            InfoRow("Primeira aparição", a.firstAppearance),
        )
        Category.LUGAR -> listOf(
            InfoRow("Tipo", subs.joinToString(", ") { it.label }),
            InfoRow(
                "Localizado em",
                state.trail.joinToString(" › ") { it.title },
                state.trail.lastOrNull()?.let { parent -> { onOpenArticle(parent.id) } },
            ),
            InfoRow("Endereço", a.address),
            InfoRow("Primeira visita", a.firstVisit),
        )
        Category.MIDIA -> listOf(
            InfoRow("Tipo", subs.joinToString(", ") { it.label }),
            InfoRow("Título original", a.originalTitle.takeIf { it.trim() != a.title.trim() } ?: ""),
            InfoRow("Ano", a.year),
            InfoRow("Gênero", a.genre),
            InfoRow(sub?.let(MediaLabels::creator) ?: "Criador", a.creator),
            InfoRow("Plataforma", if (sub != null && MediaLabels.hasPlatform(sub)) a.platform else ""),
            InfoRow("Status", a.status?.label ?: ""),
            InfoRow("Consumido em", a.consumedAt),
        )
        Category.STORY -> listOf(
            InfoRow("Gênero", a.genre),
            InfoRow(StoryFields.since.label, a.extras[StoryFields.since.key].orEmpty()),
            InfoRow("Publicada", a.extras[StoryFields.published.key].orEmpty()),
        )
        Category.PET -> listOf(
            InfoRow("Nome", a.title),
            InfoRow(PetFields.species.label, a.extras[PetFields.species.key].orEmpty()),
            InfoRow("Apelido(s)", a.nicknames),
            InfoRow(PetFields.age.label, a.extras[PetFields.age.key].orEmpty()),
        )
    }
}

@Composable
fun SubHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp, bottom = 2.dp))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaExperience(a: Article, sub: Subcategory?, linkedPeople: List<com.paulinwiki.domain.ArticleSummary>, onOpenArticle: (Long) -> Unit) {
    Column {
        if (a.favorites.isNotBlank() && sub != null) {
            SubHeading(MediaLabels.favorites(sub))
            MentionText(a.favorites.trim())
        }
        if (a.favoriteMoment.isNotBlank() && sub != null && MediaLabels.hasMoment(sub)) {
            SubHeading(MediaLabels.moment(sub))
            MentionText(a.favoriteMoment.trim(), fontStyle = FontStyle.Italic)
        }
        if (linkedPeople.isNotEmpty()) {
            SubHeading("Pessoas que me lembram")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                linkedPeople.forEach { p ->
                    AssistChip(
                        onClick = { onOpenArticle(p.id) },
                        label = { Text(p.title) },
                        leadingIcon = {
                            WikiImage(p.imagePath, Category.PESSOA.icon(), Modifier.size(24.dp).clip(CircleShape))
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MoreInfoLinks(a: Article, sub: Subcategory?, onOpenUrl: (String) -> Unit) {
    if (sub == null) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Abrir “${a.title}” em:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            InfoLinks.forMedia(sub, a.title, a.tmdbId).forEach { link ->
                ArcadeOutlinedButton(onClick = { onOpenUrl(link.url) }) { Text(link.site) }
            }
        }
    }
}
