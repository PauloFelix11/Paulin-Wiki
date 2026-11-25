package com.paulinwiki.notify

import java.time.Duration
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Test

class BirthdaySchedulerTest {
    @Test fun nextNotificationIsAt9am() {
        assertEquals(Duration.ofHours(1), BirthdayScheduler.delayUntilNext(LocalDateTime.of(2026, 11, 25, 8, 0)))
        assertEquals(Duration.ofHours(23), BirthdayScheduler.delayUntilNext(LocalDateTime.of(2026, 11, 25, 10, 0)))
        assertEquals(Duration.ofDays(1), BirthdayScheduler.delayUntilNext(LocalDateTime.of(2026, 11, 25, 9, 0)))
    }
}
