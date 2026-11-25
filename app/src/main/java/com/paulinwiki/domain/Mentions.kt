package com.paulinwiki.domain

/**
 * Menções a outros artigos dentro do texto: `@[Título do artigo]`.
 * Na leitura viram link com o título; ao salvar viram ligações (LinkKind.MENCIONA).
 */
object Mentions {
    private val TOKEN = Regex("""@\[([^\[\]\n]{1,120})]""")
    private const val MAX_QUERY = 30

    data class Query(val start: Int, val text: String)
    data class Inserted(val text: String, val cursor: Int)

    sealed interface Segment {
        data class Plain(val text: String) : Segment
        data class Mention(val title: String) : Segment
    }

    fun format(title: String): String = "@[${title.replace("[", "(").replace("]", ")").trim()}]"

    fun titles(text: String): List<String> = TOKEN.findAll(text).map { it.groupValues[1].trim() }.toList()

    fun plain(text: String): String = TOKEN.replace(text) { it.groupValues[1] }

    fun rename(text: String, old: String, new: String): String {
        val target = old.folded()
        return TOKEN.replace(text) { m -> if (m.groupValues[1].folded() == target) format(new) else m.value }
    }

    fun segments(text: String): List<Segment> {
        val out = mutableListOf<Segment>()
        var last = 0
        for (m in TOKEN.findAll(text)) {
            if (m.range.first > last) out += Segment.Plain(text.substring(last, m.range.first))
            out += Segment.Mention(m.groupValues[1].trim())
            last = m.range.last + 1
        }
        if (last < text.length) out += Segment.Plain(text.substring(last))
        return out
    }

    /** O "@algo" que está sendo digitado antes do cursor, ou null. E-mails e menções prontas não contam. */
    fun activeQuery(text: String, cursor: Int): Query? {
        if (cursor < 1 || cursor > text.length) return null
        val before = text.substring(0, cursor)
        val at = before.lastIndexOf('@')
        if (at < 0) return null
        if (at > 0 && !before[at - 1].isWhitespace() && before[at - 1] != '(') return null
        val query = before.substring(at + 1)
        if (query.length > MAX_QUERY || query.any { it == '[' || it == ']' || it == '\n' || it == '@' }) return null
        return Query(at, query)
    }

    /** Troca o "@algo" digitado pela menção ao artigo escolhido, com um espaço depois. */
    fun insert(text: String, query: Query, title: String): Inserted {
        val end = query.start + 1 + query.text.length
        val rest = text.substring(end)
        val token = format(title) + if (rest.startsWith(" ")) "" else " "
        val newText = text.substring(0, query.start) + token + rest
        val cursor = query.start + token.length + if (rest.startsWith(" ")) 1 else 0
        return Inserted(newText, cursor)
    }
}
