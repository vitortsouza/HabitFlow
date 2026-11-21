package com.opencode.habitflow.util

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
import com.opencode.habitflow.MainActivity
import com.opencode.habitflow.R

object NotificationHelper {

    const val CHANNEL_REMINDERS = "lembretes"
    const val CHANNEL_TIMER = "timer"
    const val CHANNEL_DAILY = "resumo"

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_REMINDERS,
                "Lembretes de hábitos",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Avisos nos horários escolhidos para cada hábito"
                enableVibration(true)
            }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_TIMER,
                "Timer",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Fim do timer de foco" }
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_DAILY,
                "Resumo diário",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply { description = "Resumo dos hábitos do dia" }
        )
    }

    fun showReminder(context: Context, habitId: Long, name: String, emoji: String) {
        if (!canNotify(context)) return
        val contentIntent = PendingIntent.getActivity(
            context,
            habitId.toInt(),
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("habitId", habitId)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("$emoji  $name")
            .setContentText("Está na hora do seu hábito.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(habitId.toInt() + 10_000, notification)
        } catch (_: SecurityException) {
        }
    }

    fun showTimerDone(context: Context, habitName: String) {
        if (!canNotify(context)) return
        val contentIntent = PendingIntent.getActivity(
            context,
            900_001,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_TIMER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Timer concluído")
            .setContentText("Você completou o foco de $habitName.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(900_001, notification)
        } catch (_: SecurityException) {
        }
    }

    fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return true
    }
}
