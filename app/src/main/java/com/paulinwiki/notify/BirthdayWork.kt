package com.paulinwiki.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.paulinwiki.PaulinWikiApp
import com.paulinwiki.domain.Category
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.first

/** Roda a checagem de aniversários (uma vez por dia, perto das 9h, e quando o app abre). */
class BirthdayWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = (applicationContext as PaulinWikiApp).container
        BirthdayCheck(
            people = { container.repository.observeCategory(Category.PESSOA, null).first() },
            store = container.settings,
            notifications = AndroidBirthdayNotifier(applicationContext),
        ).run()
        return Result.success()
    }
}

object BirthdayScheduler {
    private const val DAILY = "aniversarios-diario"
    private const val NOW = "aniversarios-agora"
    private val NOTIFY_AT: LocalTime = LocalTime.of(9, 0)

    /** Tempo até o próximo horário de aviso (9h de hoje, ou de amanhã se já passou). */
    fun delayUntilNext(now: LocalDateTime): Duration {
        var next = now.toLocalDate().atTime(NOTIFY_AT)
        if (!next.isAfter(now)) next = next.plusDays(1)
        return Duration.between(now, next)
    }

    fun schedule(context: Context, now: LocalDateTime = LocalDateTime.now()) {
        val wm = WorkManager.getInstance(context)
        wm.enqueueUniquePeriodicWork(
            DAILY,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<BirthdayWorker>(1, TimeUnit.DAYS)
                .setInitialDelay(delayUntilNext(now).toMinutes(), TimeUnit.MINUTES)
                .build(),
        )
        // Ao abrir o app: se hoje é aniversário de alguém e ainda não avisou, avisa já.
        wm.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<BirthdayWorker>().build())
    }
}
