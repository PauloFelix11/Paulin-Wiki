package com.paulinwiki.ai

import com.paulinwiki.data.db.Article
import com.paulinwiki.domain.Category
import com.paulinwiki.domain.MediaStatus
import com.paulinwiki.domain.Subcategory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiFieldsTest {
    private fun field(c: Category, sub: Subcategory?, key: String) = AiFields.forArticle(c, sub).single { it.key == key }

    @Test fun personKeys_allPersonal() {
        val fields = AiFields.forArticle(Category.PESSOA, Subcategory.IFTM)
        assertEquals(
            listOf("nome_completo", "apelidos", "aniversario", "cidade_natal", "ocupacao", "relacao", "primeira_aparicao", "descricao", "sentimentos", "curiosidades"),
            fields.map { it.key },
        )
        assertTrue(fields.all { it.personal })
    }

    @Test fun placeFields() {
        val fields = AiFields.forArticle(Category.LUGAR, Subcategory.CIDADE)
        assertEquals(setOf("descricao", "curiosidades", "endereco"), fields.filter { !it.personal }.map { it.key }.toSet())
        assertEquals(setOf("primeira_visita", "sentimentos"), fields.filter { it.personal }.map { it.key }.toSet())
    }

    @Test fun platformOnlyForGames() {
        assertTrue(AiFields.forArticle(Category.MIDIA, Subcategory.JOGO).any { it.key == "plataforma" })
        assertFalse(AiFields.forArticle(Category.MIDIA, Subcategory.FILME).any { it.key == "plataforma" })
    }

    @Test fun creatorLabelFollowsType() = assertEquals("Autor(a)", field(Category.MIDIA, Subcategory.LIVRO, "criador").label)

    @Test fun statusAcceptsOnlyKnownLabels() {
        val a = Article(category = Category.MIDIA, title = "X")
        val status = field(Category.MIDIA, Subcategory.FILME, "status")
        assertEquals(MediaStatus.CONCLUIDO, status.set(a, "concluído").status)
        assertEquals(a, status.set(a, "talvez"))
    }

    @Test fun ratingUsesRatingParse() {
        val a = Article(category = Category.MIDIA, title = "X")
        val nota = field(Category.MIDIA, Subcategory.FILME, "nota")
        assertEquals(87, nota.set(a, "8,7").ratingTenths)
        assertEquals(a, nota.set(a, "11"))
        assertEquals("8,7", nota.get(a.copy(ratingTenths = 87)))
    }

    @Test fun getAndSetRoundTrip() {
        val a = Article(category = Category.PESSOA, title = "Ana")
        val f = field(Category.PESSOA, Subcategory.IFTM, "ocupacao")
        assertEquals("Engenheira", f.get(f.set(a, "Engenheira")))
    }

    @Test fun album_hasNoSynopsisNorMoment() {
        val keys = AiFields.forArticle(com.paulinwiki.domain.Category.MIDIA, com.paulinwiki.domain.Subcategory.ALBUM).map { it.key }
        org.junit.Assert.assertFalse("descricao" in keys)
        org.junit.Assert.assertFalse("momento_favorito" in keys)
        org.junit.Assert.assertTrue("favoritos" in keys)
        val game = AiFields.forArticle(com.paulinwiki.domain.Category.MIDIA, com.paulinwiki.domain.Subcategory.JOGO).map { it.key }
        org.junit.Assert.assertTrue("descricao" in game && "momento_favorito" in game && "favoritos" in game)
    }

    @Test fun owner_coversEveryOwnerField_andSetsExtras() {
        val keys = AiFields.forOwner().map { it.key }
        for (f in com.paulinwiki.domain.OwnerFields.all) org.junit.Assert.assertTrue(f.key, f.key in keys)
        org.junit.Assert.assertTrue("descricao" in keys && "curiosidades" in keys && "aniversario" in keys)
        org.junit.Assert.assertFalse("relacao" in keys || "primeira_aparicao" in keys || "sentimentos" in keys)
        val a = com.paulinwiki.data.db.Article(category = com.paulinwiki.domain.Category.PESSOA, title = "Paulo", isOwner = true)
        val f = AiFields.forOwner().first { it.key == "qualidades" }
        org.junit.Assert.assertEquals("Paciente", f.get(f.set(a, "Paciente")))
        org.junit.Assert.assertEquals(AiFields.forOwner().map { it.key }, AiFields.forArticle(a).map { it.key })
    }

    @Test fun pet_everyFieldIsFillable_andPersonal() {
        val fields = AiFields.forArticle(com.paulinwiki.domain.Category.PET, null)
        org.junit.Assert.assertEquals(listOf("especie", "apelidos", "idade", "apresentacao", "historia", "gostos", "manias"), fields.map { it.key })
        org.junit.Assert.assertTrue(fields.all { it.personal })
        val a = com.paulinwiki.data.db.Article(category = com.paulinwiki.domain.Category.PET, title = "Mel")
        val f = fields.first { it.key == "manias" }
        org.junit.Assert.assertEquals("Dorme de barriga pra cima", f.get(f.set(a, "Dorme de barriga pra cima")))
    }
}
