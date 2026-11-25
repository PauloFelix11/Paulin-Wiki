package com.paulinwiki.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MentionsTest {
    @Test fun titles_findsEveryMention() {
        assertEquals(listOf("Ana Souza", "Uberaba"), Mentions.titles("Conheci @[Ana Souza] em @[Uberaba]. e-mail a@b.com"))
    }

    @Test fun plain_dropsTheMarkers() {
        assertEquals("Conheci Ana Souza em Uberaba.", Mentions.plain("Conheci @[Ana Souza] em @[Uberaba]."))
    }

    @Test fun rename_changesOnlyThatTitle_ignoringCaseAndAccents() {
        assertEquals(
            "Vi @[Ana S.] e @[Anaconda]",
            Mentions.rename("Vi @[ana souza] e @[Anaconda]", old = "Ana Souza", new = "Ana S."),
        )
    }

    @Test fun activeQuery_afterAtSign() {
        assertEquals(Mentions.Query(start = 8, text = "An"), Mentions.activeQuery("Conheci @An", 11))
        assertEquals(Mentions.Query(start = 0, text = ""), Mentions.activeQuery("@", 1))
        assertEquals(Mentions.Query(start = 4, text = "Ana S"), Mentions.activeQuery("foi @Ana S", 10))
    }

    @Test fun activeQuery_ignoresEmailsFinishedMentionsAndNewLines() {
        assertNull(Mentions.activeQuery("a@b", 3))
        assertNull(Mentions.activeQuery("@[Ana] ", 7))
        assertNull(Mentions.activeQuery("@Ana\nx", 6))
        assertNull(Mentions.activeQuery("sem nada", 8))
    }

    @Test fun insert_replacesTheQueryAndPutsCursorAfter() {
        val r = Mentions.insert("Conheci @An hoje", Mentions.Query(8, "An"), "Ana Souza")
        assertEquals("Conheci @[Ana Souza] hoje", r.text)
        assertEquals("Conheci @[Ana Souza] ".length, r.cursor)
    }

    @Test fun insert_atEnd_addsSpace() {
        val r = Mentions.insert("@An", Mentions.Query(0, "An"), "Ana")
        assertEquals("@[Ana] ", r.text)
        assertEquals(7, r.cursor)
    }

    @Test fun segments_splitTextAndMentions() {
        assertEquals(
            listOf(Mentions.Segment.Plain("Vi "), Mentions.Segment.Mention("Ana"), Mentions.Segment.Plain(" ontem")),
            Mentions.segments("Vi @[Ana] ontem"),
        )
    }
}
