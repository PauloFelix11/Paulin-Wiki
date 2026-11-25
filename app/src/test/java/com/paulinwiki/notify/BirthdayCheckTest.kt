package com.paulinwiki.notify

import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.paulinwiki.domain.ArticleSummary
import com.paulinwiki.domain.Birthday
import com.paulinwiki.domain.BirthdayEntry
import com.paulinwiki.domain.Category
import java.time.LocalDate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BirthdayCheckTest {
    private val today = LocalDate.of(2026, 11, 25)
    private fun p(id: Long, name: String, b: String, owner: Boolean = false) =
        ArticleSummary(id, Category.PESSOA, name, null, emptyList(), null, "", 0, isOwner = owner, birthday = b)

    private class FakeStore : NotifiedStore {
        var date: LocalDate? = null
        var ids = emptySet<Long>()
        override suspend fun notified(date: LocalDate) = if (date == this.date) ids else emptySet()
        override suspend fun markNotified(date: LocalDate, ids: Set<Long>) { this.date = date; this.ids = ids }
    }

    private class FakeNotifier(var enabled: Boolean = true) : BirthdayNotifications {
        val sent = mutableListOf<String>()
        override fun person(entry: BirthdayEntry) = enabled.also { if (it) sent += "pessoa:${entry.person.title}" }
        override fun owner(entry: BirthdayEntry) = enabled.also { if (it) sent += "dono:${entry.person.title}" }
    }

    @Test fun notifiesOnlyToday_ownerSpecially_andOncePerDay() = runTest {
        val people = listOf(p(1, "Ana", "25/11/2001"), p(2, "Bia", "26/11"), p(3, "Paulo", "25/11/2000", owner = true))
        val store = FakeStore()
        val notifier = FakeNotifier()
        val check = BirthdayCheck({ people }, store, notifier) { today }
        assertEquals(listOf("Ana", "Paulo"), check.run().map { it.person.title })
        assertEquals(listOf("pessoa:Ana", "dono:Paulo"), notifier.sent)
        assertEquals(emptyList<BirthdayEntry>(), check.run())
        assertEquals(2, notifier.sent.size)
    }

    @Test fun whenNotificationsAreOff_triesAgainLater() = runTest {
        val store = FakeStore()
        val notifier = FakeNotifier(enabled = false)
        val check = BirthdayCheck({ listOf(p(1, "Ana", "25/11")) }, store, notifier) { today }
        check.run()
        notifier.enabled = true
        assertEquals(listOf("Ana"), check.run().map { it.person.title })
    }

    @Test fun androidNotifications_personAndExtraSpecialOwner() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        shadowOf(context).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val n = AndroidBirthdayNotifier(context)
        val ana = BirthdayEntry(p(1, "Ana Souza", "25/11/2001"), Birthday.upcoming("25/11/2001", today)!!)
        val paulo = BirthdayEntry(p(9, "Paulo", "25/11/2000", owner = true), Birthday.upcoming("25/11/2000", today)!!)
        assertTrue(n.person(ana))
        assertTrue(n.owner(paulo))
        val shadow = shadowOf(context.getSystemService(NotificationManager::class.java))
        val posted = shadow.allNotifications
        assertEquals(2, posted.size)
        val texts = posted.map { it.extras.getCharSequence("android.title").toString() to it.channelId }
        assertTrue(texts.toString(), ("🎂 Hoje é aniversário de Ana Souza!" to AndroidBirthdayNotifier.CHANNEL_BIRTHDAYS) in texts)
        assertTrue(texts.toString(), ("🎉 FELIZ ANIVERSÁRIO, PAULO! 🎉" to AndroidBirthdayNotifier.CHANNEL_OWNER) in texts)
        val ownerText = posted.first { it.channelId == AndroidBirthdayNotifier.CHANNEL_OWNER }.extras.getCharSequence("android.bigText").toString()
        assertTrue(ownerText, "26 anos" in ownerText)
    }
}
