package com.paulinwiki.ai

import com.paulinwiki.domain.Category
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptsTest {
    @Test fun fillPrompt_saysTheOwnerIsAMan_inEveryCategory() {
        for (c in Category.entries) {
            val p = Prompts.fill(c, AiFields.forArticle(c, null))
            assertTrue(p, "homem" in p && "masculino" in p)
            assertTrue(p, "primeira pessoa" in p)
        }
    }
}
