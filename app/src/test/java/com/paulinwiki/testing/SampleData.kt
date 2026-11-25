package com.paulinwiki.testing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import com.paulinwiki.data.ArticleDraft
import com.paulinwiki.data.WikiRepository
import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.MediaStatus
import com.paulinwiki.domain.Subcategory
import java.io.File

/** Dados fictícios e imagens geradas para testes e capturas de tela. */
object SampleData {
    /** Cria uma imagem com degradê e iniciais em filesDir/images e devolve o caminho relativo. */
    fun image(filesDir: File, name: String, label: String, from: Int, to: Int, w: Int = 600, h: Int = 600): String {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val bg = Paint().apply { shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), from, to, Shader.TileMode.CLAMP) }
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textSize = minOf(w, h) / 3.2f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(label, w / 2f, h / 2f - (text.descent() + text.ascent()) / 2, text)
        val file = File(filesDir, "images/$name.jpg").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return "images/$name.jpg"
    }

    private const val GREEN = 0xFF19873A.toInt()
    private const val DARK = 0xFF111111.toInt()
    private const val TEAL = 0xFF0F766E.toInt()
    private const val AMBER = 0xFFB45309.toInt()
    private const val INDIGO = 0xFF3730A3.toInt()

    data class Ids(val ana: Long, val bruno: Long, val brasil: Long, val mg: Long, val uberaba: Long, val filme: Long, val album: Long, val livro: Long)

    suspend fun seed(repo: WikiRepository, filesDir: File): Ids {
        val ana = repo.save(
            ArticleDraft(
                Article(
                    category = Category.PESSOA, title = "Ana Souza",
                    imagePath = image(filesDir, "ana", "AS", GREEN, DARK),
                    fullName = "Ana Clara de Souza", nicknames = "Aninha, Clarinha", birthday = "12/03/2001",
                    hometown = "Uberaba (MG)", occupation = "Engenheira civil", relationship = "Amiga",
                    firstAppearance = "Primeiro dia de aula no IFTM, 2016",
                    description = "Ana foi uma das primeiras amizades do IFTM. Sempre organizada, salvava a turma nas vésperas de prova e tinha a risada mais alta do laboratório.",
                    feelings = "Gratidão e saudade dos intervalos no corredor do bloco B.",
                    trivia = "Torce para o Cruzeiro\nNunca perdeu uma festa junina\nTem medo de galinha",
                    googlePhotosUrl = "https://photos.app.goo.gl/exemplo",
                ),
                setOf(Subcategory.IFTM, Subcategory.UFU),
                listOf(image(filesDir, "ana_g1", "1", TEAL, DARK), image(filesDir, "ana_g2", "2", AMBER, DARK), image(filesDir, "ana_g3", "3", INDIGO, DARK)),
                emptyList(),
            ).let { d -> d.copy(captions = mapOf(d.gallery[0] to "Formatura do IFTM", d.gallery[2] to "Festa junina de 2018 em @[Uberaba]")) },
        )
        val bruno = repo.save(
            ArticleDraft(
                Article(category = Category.PESSOA, title = "Bruno Lima", imagePath = image(filesDir, "bruno", "BL", TEAL, DARK), relationship = "Primo", description = "Primo mais velho, parceiro de videogame."),
                setOf(Subcategory.FAMILIA), emptyList(), emptyList(),
            ),
        )
        val brasil = repo.save(ArticleDraft(Article(category = Category.LUGAR, title = "Brasil", imagePath = image(filesDir, "brasil", "BR", GREEN, 0xFFF2C200.toInt())), setOf(Subcategory.PAIS), emptyList(), emptyList()))
        val mg = repo.save(ArticleDraft(Article(category = Category.LUGAR, title = "Minas Gerais", parentId = brasil, imagePath = image(filesDir, "mg", "MG", 0xFFB91C1C.toInt(), DARK)), setOf(Subcategory.ESTADO), emptyList(), emptyList()))
        val uberaba = repo.save(
            ArticleDraft(
                Article(
                    category = Category.LUGAR, title = "Uberaba", parentId = mg, imagePath = image(filesDir, "uberaba", "UB", AMBER, DARK),
                    address = "Uberaba, MG", firstVisit = "Desde sempre",
                    description = "Cidade onde cresci, terra do zebu e do pão de queijo da esquina.",
                    feelings = "Casa.", trivia = "Tem dinossauros em Peirópolis",
                ),
                setOf(Subcategory.CIDADE), listOf(image(filesDir, "ub_g1", "1", GREEN, DARK)), emptyList(),
            ),
        )
        val filme = repo.save(
            ArticleDraft(
                Article(
                    category = Category.MIDIA, title = "Cidade de Deus", imagePath = image(filesDir, "cdd", "CDD", AMBER, DARK, 400, 600),
                    originalTitle = "Cidade de Deus", year = "2002", genre = "Drama, Crime", creator = "Fernando Meirelles",
                    status = MediaStatus.CONCLUIDO, consumedAt = "Março de 2019", ratingTenths = 87,
                    favorites = "Buscapé, Bené", favoriteMoment = "A cena da galinha fugindo no começo.",
                    description = "A história de Buscapé crescendo na Cidade de Deus, no Rio de Janeiro.",
                    feelings = "Impacto. Fiquei pensando no filme por dias.", trivia = "Muitos atores eram moradores da comunidade",
                    tmdbId = 598,
                ),
                setOf(Subcategory.FILME), emptyList(), listOf(ana),
            ),
        )
        val album = repo.save(
            ArticleDraft(
                Article(category = Category.MIDIA, title = "Clube da Esquina", imagePath = image(filesDir, "clube", "CE", INDIGO, DARK), creator = "Milton Nascimento & Lô Borges", year = "1972", genre = "MPB, Rock", ratingTenths = 100, favorites = "Tudo Que Você Podia Ser", favoriteMoment = "\"Porque se chamava moço, também se chamava estrada\""),
                setOf(Subcategory.ALBUM), emptyList(), listOf(bruno),
            ),
        )
        val livro = repo.save(
            ArticleDraft(
                Article(category = Category.MIDIA, title = "Dom Casmurro", imagePath = image(filesDir, "dom", "DC", DARK, GREEN, 400, 600), creator = "Machado de Assis", year = "1899", status = MediaStatus.EM_ANDAMENTO, description = "Li por indicação de @[Ana Souza] no IFTM."),
                setOf(Subcategory.LIVRO), emptyList(), emptyList(),
            ),
        )
        return Ids(ana, bruno, brasil, mg, uberaba, filme, album, livro)
    }
}
