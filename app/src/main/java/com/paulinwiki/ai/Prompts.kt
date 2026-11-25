package com.paulinwiki.ai

import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.Subcategory

object Prompts {
    /** Paulin disse que é homem: a IA estava se referindo a ele no feminino. */
    private const val OWNER =
        "Paulin, o dono da wiki, é homem: sempre que se referir a ele, use o masculino " +
            "(ex.: \"amigo de Paulin\", \"ele conheceu\", \"o autor\"). As anotações estão em primeira pessoa: " +
            "\"eu\" é Paulin. Não deduza o gênero das outras pessoas pelo nome; use o que as anotações disserem " +
            "ou uma forma neutra."

    fun fill(category: Category, fields: List<AiField>): String {
        val personal = fields.filter { it.personal }.joinToString(", ") { it.key }
        val rules = when (category) {
            Category.PESSOA ->
                "Esta é uma pessoa real da vida de Paulin. Use apenas o que está nas anotações. " +
                    "Não invente nem deduza nada sobre a pessoa. Campo sem informação nas anotações = null."
            else ->
                "Campos pessoais ($personal) só podem vir das anotações de Paulin; sem informação, null. " +
                    "Campos públicos: pesquise na web quando não tiver certeza; se não conseguir confirmar, null."
        }
        return """
            Você ajuda a preencher uma página da PaulinWiki, a wiki pessoal de Paulin.
            $OWNER
            $rules
            Escreva em português do Brasil, em tom de enciclopédia, sem markdown.
            Datas no formato dd/mm/aaaa. Curiosidades: uma por linha, sem marcadores.
            Ao terminar, chame a ferramenta preencher_campos exatamente uma vez.
        """.trimIndent()
    }

    fun fillUser(article: Article, sub: Subcategory?, notes: String, fields: List<AiField>): String = buildString {
        append("Página: ${article.category.label}")
        sub?.let { append(" · ${it.label}") }
        append("\nTítulo: ${article.title}\n")
        val current = fields.mapNotNull { f -> f.get(article).takeIf { it.isNotBlank() }?.let { "- ${f.label}: $it" } }
        if (current.isNotEmpty()) append("Valores atuais:\n${current.joinToString("\n")}\n")
        append("Anotações de Paulin:\n${notes.trim().ifEmpty { "(nenhuma)" }}")
    }

    fun covers(): String = """
        Você encontra imagens de capa para a PaulinWiki.
        Use a busca na web e devolva até 6 imagens: URL direta do arquivo de imagem (jpg, png ou webp),
        de preferência de upload.wikimedia.org, image.tmdb.org, m.media-amazon.com ou do site oficial.
        Títulos em português do Brasil quando existirem. Ao terminar, chame a ferramenta propor_capas exatamente uma vez.
    """.trimIndent()

    fun coversUser(sub: Subcategory, title: String): String = "Tipo: ${sub.label}\nNome: $title"
}
