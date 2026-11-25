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

    fun fill(category: Category, fields: List<AiField>, owner: Boolean = false): String {
        val personal = fields.filter { it.personal }.joinToString(", ") { it.key }
        val rules = when {
            owner ->
                "Esta é a página do próprio Paulin (Paulo): autoavaliação, pessoas e mídias favoritas, anotações. " +
                    "Use apenas o que está nas anotações dele, escrevendo sobre ele em terceira pessoa. " +
                    "Não invente nem deduza nada. Campo sem informação nas anotações = \"\" (string vazia)."
            category == Category.STORY ->
                "Esta é uma história de ficção escrita por Paulin. Use apenas o que está nas anotações dele " +
                    "(enredo, personagens, andamento). Não invente nada da história. Personagens: um por linha, " +
                    "no formato Nome: descrição. Campo sem informação nas anotações = \"\" (string vazia)."
            category == Category.PET ->
                "Este é um bichinho de estimação da vida de Paulin. Use apenas o que está nas anotações. " +
                    "Não invente nem deduza nada sobre o animal. Campo sem informação nas anotações = \"\" (string vazia)."
            category == Category.PESSOA ->
                "Esta é uma pessoa real da vida de Paulin. Use apenas o que está nas anotações. " +
                    "Não invente nem deduza nada sobre a pessoa. Campo sem informação nas anotações = \"\" (string vazia)."
            else ->
                "Campos pessoais ($personal) só podem vir das anotações de Paulin; sem informação, \"\" (string vazia). " +
                    "Campos públicos: pesquise na web quando não tiver certeza; se não conseguir confirmar, \"\" (string vazia)."
        }
        return """
            Você ajuda a preencher uma página da PaulinWiki, a wiki pessoal de Paulin.
            $OWNER
            $rules
            Escreva em português do Brasil, em tom de enciclopédia, sem markdown.
            Datas no formato dd/mm/aaaa. Curiosidades: uma por linha, sem marcadores.
            Para citar um artigo da wiki num texto, escreva exatamente @[Título] usando só os títulos da lista enviada; cite apenas o que as anotações ou a pesquisa mencionarem.
            Ao terminar, chame a ferramenta preencher_campos exatamente uma vez.
        """.trimIndent()
    }

    fun fillUser(article: Article, sub: Subcategory?, notes: String, fields: List<AiField>, mentionTitles: List<String> = emptyList()): String = buildString {
        append("Página: ${article.category.label}")
        sub?.let { append(" · ${it.label}") }
        append("\nTítulo: ${article.title}\n")
        val current = fields.mapNotNull { f -> f.get(article).takeIf { it.isNotBlank() }?.let { "- ${f.label}: $it" } }
        if (current.isNotEmpty()) append("Valores atuais:\n${current.joinToString("\n")}\n")
        if (mentionTitles.isNotEmpty()) append("Artigos que podem ser citados: ${mentionTitles.take(300).joinToString(", ") { "@[$it]" }}\n")
        append("Anotações de Paulin:\n${notes.trim().ifEmpty { "(nenhuma)" }}")
    }

    fun covers(): String = """
        Você encontra imagens de capa para a PaulinWiki.
        Use a busca na web e devolva até 6 imagens: URL direta do arquivo de imagem (jpg, png ou webp),
        de preferência de upload.wikimedia.org, image.tmdb.org, m.media-amazon.com ou do site oficial.
        Títulos em português do Brasil quando existirem. Ao terminar, chame a ferramenta propor_capas exatamente uma vez.
    """.trimIndent()

    fun coversUser(sub: Subcategory, title: String): String = "Tipo: ${sub.label}\nNome: $title"

    fun caption(withPhoto: Boolean): String = """
        Você escreve legendas para fotos da galeria da PaulinWiki, a wiki pessoal de Paulin.
        $OWNER
        ${if (withPhoto) "Olhe a foto e descreva o momento (lugar, ocasião, o que acontece). Não tente reconhecer pessoas pelo rosto: nomes só se vierem da instrução, da página ou de outras legendas." else "Você não vê a foto: escreva a legenda a partir da instrução e do contexto da página."}
        Siga a instrução de Paulin, se houver.
        Legenda curta (até 140 caracteres), em português do Brasil, sem aspas, sem hashtags, sem emoji.
        Para citar um artigo da wiki, escreva exatamente @[Título] usando só os títulos da lista; cite apenas quando o artigo fizer parte da cena.
        Ao terminar, chame a ferramenta propor_legenda exatamente uma vez.
    """.trimIndent()

    fun captionUser(r: CaptionRequest): String = buildString {
        append("Página: ${r.article.category.label} · ${r.article.title}\n")
        com.paulinwiki.domain.Mentions.plain(r.article.description).take(600).takeIf { it.isNotBlank() }?.let { append("Sobre a página: $it\n") }
        r.otherCaptions.filter { it.isNotBlank() }.takeIf { it.isNotEmpty() }?.let { append("Outras legendas desta galeria: ${it.joinToString(" | ")}\n") }
        if (r.mentionTitles.isNotEmpty()) append("Artigos que podem ser citados: ${r.mentionTitles.take(300).joinToString(", ") { "@[$it]" }}\n")
        append("Instrução de Paulin: ${r.instruction.trim().ifEmpty { "(nenhuma)" }}")
    }

    /** Fotos largas do lugar de um grupo (escola, faculdade, empresa…). */
    fun placePhotos(): String = """
        Você encontra fotos do lugar ligado a um grupo de pessoas da vida de Paulin (escola, faculdade, empresa ou outro).
        Use a busca na web e devolva até 6 fotos: URL direta do arquivo de imagem (jpg, png ou webp), de preferência
        paisagem (horizontal) mostrando a fachada, o campus ou a sede, de upload.wikimedia.org ou do site oficial.
        Use a instrução de Paulin para saber exatamente qual lugar é (cidade, unidade). Não devolva logotipos.
        Ao terminar, chame a ferramenta propor_capas exatamente uma vez.
    """.trimIndent()

    fun groupDescription(): String = """
        Você escreve a apresentação breve de um grupo de pessoas da vida de Paulin, na wiki pessoal dele (PaulinWiki).
        $OWNER
        O grupo tem o nome de um lugar (escola, faculdade, empresa ou outro). Use a instrução de Paulin para saber
        exatamente qual é, e a busca na web para os fatos públicos (o que é, onde fica). Se não tiver certeza de algo, deixe de fora.
        De 2 a 4 frases, em português do Brasil, tom de enciclopédia, sem markdown.
        Para citar um artigo da wiki, escreva exatamente @[Título] usando só os títulos da lista; cite apenas o que fizer parte do lugar.
        Ao terminar, chame a ferramenta propor_descricao exatamente uma vez.
    """.trimIndent()

    fun groupUser(group: String, instruction: String, mentionTitles: List<String>): String = buildString {
        append("Grupo: $group\n")
        if (mentionTitles.isNotEmpty()) append("Artigos que podem ser citados: ${mentionTitles.take(300).joinToString(", ") { "@[$it]" }}\n")
        append("Instrução de Paulin: ${instruction.trim().ifEmpty { "(nenhuma)" }}")
    }
}
