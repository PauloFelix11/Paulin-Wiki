package com.paulinwiki.ai

import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.MediaLabels
import com.paulinwiki.domain.MediaStatus
import com.paulinwiki.domain.OwnerFields
import com.paulinwiki.domain.PetFields
import com.paulinwiki.domain.StoryFields
import com.paulinwiki.domain.folded
import com.paulinwiki.data.db.StoryCharacter
import com.paulinwiki.domain.Rating
import com.paulinwiki.domain.Subcategory

/**
 * Um campo de texto do artigo que a IA pode propor. `personal` = só pode sair das anotações
 * de Paulin (nunca da busca na web).
 */
data class AiField(
    val key: String,
    val label: String,
    val personal: Boolean,
    val get: (Article) -> String,
    val set: (Article, String) -> Article,
    /** Descrição enviada à IA no esquema da ferramenta (padrão: o rótulo). */
    val hint: String = label,
)

object AiFields {
    private fun text(key: String, label: String, personal: Boolean, get: (Article) -> String, set: (Article, String) -> Article) =
        AiField(key, label, personal, get, set)

    private val status = AiField(
        "status", "Status", true, { it.status?.label.orEmpty() },
        { a, v -> MediaStatus.entries.firstOrNull { it.label.equals(v.trim(), ignoreCase = true) }?.let { a.copy(status = it) } ?: a },
        hint = "Status: exatamente um destes: " + MediaStatus.entries.joinToString(", ") { it.label },
    )

    private val rating = AiField(
        "nota", "Nota (0 a 10)", true, { a -> a.ratingTenths?.let(Rating::format).orEmpty() },
        { a, v -> Rating.parse(v)?.let { a.copy(ratingTenths = it) } ?: a },
        hint = "Nota de 0 a 10 com no máximo uma casa decimal, só o número (ex.: 8,5)",
    )

    /** Campos da página de Paulo: infobox sem "relação"/"primeira aparição", textos e todos os extras. */
    fun forOwner(): List<AiField> = listOf(
        text("nome_completo", "Nome completo", true, { it.fullName }) { a, v -> a.copy(fullName = v) },
        text("apelidos", "Apelido(s)", true, { it.nicknames }) { a, v -> a.copy(nicknames = v) },
        text("aniversario", "Aniversário (dd/mm/aaaa ou dd/mm)", true, { it.birthday }) { a, v -> a.copy(birthday = v) },
        text("cidade_natal", "Cidade natal", true, { it.hometown }) { a, v -> a.copy(hometown = v) },
        text("ocupacao", "Ocupação", true, { it.occupation }) { a, v -> a.copy(occupation = v) },
        text("descricao", "Quem eu sou", true, { it.description }) { a, v -> a.copy(description = v) },
    ) + OwnerFields.all.map { f ->
        val label = if (f.sub != null) "${f.label} favoritos" else f.label
        text(f.key, label, true, { it.extras[f.key].orEmpty() }) { a, v -> a.copy(extras = a.extras + (f.key to v)) }
    } + text("curiosidades", "Curiosidades (uma por linha)", true, { it.trivia }) { a, v -> a.copy(trivia = v) }

    /** Os campos certos para o artigo (a página de Paulo tem os seus). */
    fun forArticle(article: Article, sub: Subcategory? = null): List<AiField> =
        if (article.isOwner) forOwner() else forArticle(article.category, sub)

    private fun extra(f: com.paulinwiki.domain.OwnerField, key: String = f.key, label: String = f.label) =
        text(key, label, true, { it.extras[f.key].orEmpty() }) { a, v -> a.copy(extras = a.extras + (f.key to v)) }

    /** Personagens como texto: uma linha "Nome: descrição" por personagem. */
    private val characters = AiField(
        "personagens", "Personagens", true,
        { a -> a.characters.filter { it.name.isNotBlank() }.joinToString("\n") { c -> if (c.description.isBlank()) c.name else "${c.name}: ${c.description}" } },
        { a, v -> a.copy(characters = mergeCharacters(a.characters, v)) },
        hint = "Personagens, um por linha, no formato Nome: descrição",
    )

    private val published = AiField(
        "publicada", StoryFields.published.label, true, { it.extras[StoryFields.published.key].orEmpty() },
        { a, v ->
            StoryFields.publishedOptions.firstOrNull { it.equals(v.trim(), ignoreCase = true) || (it == "Não" && v.trim().equals("nao", true)) }
                ?.let { a.copy(extras = a.extras + (StoryFields.published.key to it)) } ?: a
        },
        hint = "Já foi publicada? Exatamente Sim ou Não",
    )

    /**
     * Junta os personagens propostos aos que existem: mesmo nome (sem acento/maiúsculas) atualiza a
     * descrição e mantém a foto; nome novo vira personagem novo; ninguém é apagado.
     */
    fun mergeCharacters(current: List<StoryCharacter>, text: String): List<StoryCharacter> {
        val result = current.toMutableList()
        for (line in text.lines().map { it.trim().removePrefix("-").removePrefix("•").trim() }.filter { it.isNotEmpty() }) {
            val sep = Regex("""\s*(:|—|–|\s-\s)\s*""").find(line)
            val name = (if (sep != null) line.substring(0, sep.range.first) else line).trim()
            val desc = if (sep != null) line.substring(sep.range.last + 1).trim() else ""
            if (name.isEmpty()) continue
            val i = result.indexOfFirst { it.name.folded() == name.folded() }
            if (i >= 0) {
                if (desc.isNotEmpty()) result[i] = result[i].copy(description = desc)
            } else {
                result += StoryCharacter(name = name, description = desc)
            }
        }
        return result
    }

    fun forArticle(category: Category, sub: Subcategory?): List<AiField> = when (category) {
        Category.STORY -> listOf(
            text("genero", "Gênero", true, { it.genre }) { a, v -> a.copy(genre = v) },
            extra(StoryFields.since),
            published,
            text("resumo", "Resumo da história", true, { it.description }) { a, v -> a.copy(description = v) },
            characters,
        ) + StoryFields.texts.map { extra(it) }
        Category.PET -> listOf(
            extra(PetFields.species),
            text("apelidos", "Apelido(s)", true, { it.nicknames }) { a, v -> a.copy(nicknames = v) },
            extra(PetFields.age),
            text("apresentacao", "Apresentação do bichinho", true, { it.description }) { a, v -> a.copy(description = v) },
        ) + PetFields.texts.map { extra(it) }
        Category.PESSOA -> listOf(
            text("nome_completo", "Nome completo", true, { it.fullName }) { a, v -> a.copy(fullName = v) },
            text("apelidos", "Apelido(s)", true, { it.nicknames }) { a, v -> a.copy(nicknames = v) },
            text("aniversario", "Aniversário (dd/mm/aaaa ou dd/mm)", true, { it.birthday }) { a, v -> a.copy(birthday = v) },
            text("cidade_natal", "Cidade natal", true, { it.hometown }) { a, v -> a.copy(hometown = v) },
            text("ocupacao", "Ocupação", true, { it.occupation }) { a, v -> a.copy(occupation = v) },
            text("relacao", "Relação comigo", true, { it.relationship }) { a, v -> a.copy(relationship = v) },
            text("primeira_aparicao", "Primeira aparição", true, { it.firstAppearance }) { a, v -> a.copy(firstAppearance = v) },
            text("descricao", "Descrição", true, { it.description }) { a, v -> a.copy(description = v) },
            text("sentimentos", "Sentimentos", true, { it.feelings }) { a, v -> a.copy(feelings = v) },
            text("curiosidades", "Curiosidades (uma por linha)", true, { it.trivia }) { a, v -> a.copy(trivia = v) },
        )
        Category.LUGAR -> listOf(
            text("descricao", "Descrição geral", false, { it.description }) { a, v -> a.copy(description = v) },
            text("curiosidades", "Curiosidades (uma por linha)", false, { it.trivia }) { a, v -> a.copy(trivia = v) },
            text("endereco", "Endereço", false, { it.address }) { a, v -> a.copy(address = v) },
            text("primeira_visita", "Primeira visita", true, { it.firstVisit }) { a, v -> a.copy(firstVisit = v) },
            text("sentimentos", "Sentimentos", true, { it.feelings }) { a, v -> a.copy(feelings = v) },
        )
        Category.MIDIA -> {
            val s = sub ?: Subcategory.FILME
            listOfNotNull(
                text("titulo_original", "Título original", false, { it.originalTitle }) { a, v -> a.copy(originalTitle = v) },
                text("ano", "Ano", false, { it.year }) { a, v -> a.copy(year = v) },
                text("genero", "Gênero", false, { it.genre }) { a, v -> a.copy(genre = v) },
                text("criador", MediaLabels.creator(s), false, { it.creator }) { a, v -> a.copy(creator = v) },
                if (MediaLabels.hasPlatform(s)) text("plataforma", "Plataforma", false, { it.platform }) { a, v -> a.copy(platform = v) } else null,
                if (MediaLabels.hasSynopsis(s)) text("descricao", "Sinopse / descrição", false, { it.description }) { a, v -> a.copy(description = v) } else null,
                text("curiosidades", "Curiosidades (uma por linha)", false, { it.trivia }) { a, v -> a.copy(trivia = v) },
                text("favoritos", MediaLabels.favorites(s), true, { it.favorites }) { a, v -> a.copy(favorites = v) },
                if (MediaLabels.hasMoment(s)) text("momento_favorito", MediaLabels.moment(s), true, { it.favoriteMoment }) { a, v -> a.copy(favoriteMoment = v) } else null,
                text("sentimentos", "Sentimentos", true, { it.feelings }) { a, v -> a.copy(feelings = v) },
                text("consumido_em", "Consumido em", true, { it.consumedAt }) { a, v -> a.copy(consumedAt = v) },
                status,
                rating,
            )
        }
    }
}
