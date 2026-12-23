package com.example.adarchenkoexam

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

// приёмник срабатывает по будильнику от AlarmManager и показывает уведомление
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val master = intent.getStringExtra("master") ?: "Специалист"

        // системный сервис для управления уведомлениями
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // начиная с Android 8.0 (API 26) нужно создавать канал уведомлений
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "booking_channel",
                "Напоминания",
                NotificationManager.IMPORTANCE_HIGH
            )
            nm.createNotificationChannel(channel)
        }

        // интент для открытия главного экрана при тапе по уведомлению
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val contentIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // само уведомление
        val notification = NotificationCompat.Builder(context, "booking_channel")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Напоминание о записи")
            .setContentText("Вы записаны к: $master")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .build()

        // уведомление с уникальным ID, чтобы новые не перезаписывали старые
        nm.notify(System.currentTimeMillis().toInt(), notification)
    }
}