package com.paulinwiki.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.paulinwiki.MainActivity
import com.paulinwiki.R
import com.paulinwiki.domain.BirthdayEntry

/** Os avisos de aniversário no Android: um canal para as pessoas e outro, especial, para Paulo. */
class AndroidBirthdayNotifier(private val context: Context) : BirthdayNotifications {

    init {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_BIRTHDAYS, "Aniversários", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Avisa no dia do aniversário das pessoas da wiki"
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_OWNER, "Seu aniversário", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "O aviso extraespecial do seu aniversário"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 200, 120, 200, 120, 600)
                enableLights(true)
                lightColor = NEON
            },
        )
    }

    private fun canNotify(): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun openArticle(id: Long): PendingIntent = PendingIntent.getActivity(
        context, id.toInt(),
        Intent(context, MainActivity::class.java).putExtra(MainActivity.EXTRA_ARTICLE_ID, id).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    private fun post(id: Long, n: android.app.Notification): Boolean {
        if (!canNotify()) return false
        return try {
            NotificationManagerCompat.from(context).notify(TAG, id.toInt(), n)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    override fun person(entry: BirthdayEntry): Boolean {
        val p = entry.person
        val text = entry.upcoming.turning?.let { "${p.title} faz $it anos hoje. Que tal mandar uma mensagem? 🎈" }
            ?: "Que tal mandar uma mensagem? 🎈"
        return post(
            p.id,
            NotificationCompat.Builder(context, CHANNEL_BIRTHDAYS)
                .setSmallIcon(R.drawable.ic_stat_cake)
                .setColor(NEON)
                .setContentTitle("🎂 Hoje é aniversário de ${p.title}!")
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setContentIntent(openArticle(p.id))
                .setAutoCancel(true)
                .build(),
        )
    }

    override fun owner(entry: BirthdayEntry): Boolean {
        val p = entry.person
        val years = entry.upcoming.turning?.let { "$it anos de uma história que a PaulinWiki tem orgulho de contar. " }.orEmpty()
        val text = "Hoje o dia é todo seu! ${years}Que este novo ano venha cheio de coisas boas, " +
            "pessoas queridas e páginas novas. Aproveite cada momento. 🎂✨🎮"
        return post(
            p.id,
            NotificationCompat.Builder(context, CHANNEL_OWNER)
                .setSmallIcon(R.drawable.ic_stat_cake)
                .setColor(NEON)
                .setContentTitle("🎉 FELIZ ANIVERSÁRIO, ${p.title.uppercase()}! 🎉")
                .setContentText("Hoje o dia é todo seu! 🎂")
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_EVENT)
                .setContentIntent(openArticle(p.id))
                .setAutoCancel(true)
                .build(),
        )
    }

    companion object {
        const val CHANNEL_BIRTHDAYS = "aniversarios"
        const val CHANNEL_OWNER = "seu_aniversario"
        private const val TAG = "aniversario"
        private const val NEON = 0xFF39FF7A.toInt()
    }
}
