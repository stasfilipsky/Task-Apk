package com.tasktracker.app

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(ReminderManager.EXTRA_TASK_ID) ?: return
        val title = intent.getStringExtra(ReminderManager.EXTRA_TASK_TITLE) ?: "KaizenDO"
        val group = intent.getStringExtra(ReminderManager.EXTRA_TASK_GROUP) ?: ""
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (intent.action == ReminderManager.ACTION_SNOOZE) {
            nm.cancel(taskId.hashCode())
            ReminderManager.scheduleAt(
                context,
                taskId,
                title,
                group,
                System.currentTimeMillis() + 3_600_000L
            )
            return
        }

        ReminderManager.ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderManager.EXTRA_TASK_ID, taskId)
        }
        val openPi = PendingIntent.getActivity(
            context,
            taskId.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderManager.ACTION_SNOOZE
            putExtra(ReminderManager.EXTRA_TASK_ID, taskId)
            putExtra(ReminderManager.EXTRA_TASK_TITLE, title)
            putExtra(ReminderManager.EXTRA_TASK_GROUP, group)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            taskId.hashCode() + 99,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val subtitle = if (group.isNotBlank()) "KaizenDO • $group" else "KaizenDO"
        val notif = NotificationCompat.Builder(context, ReminderManager.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFF4F46E5.toInt())
            .setContentTitle(title)
            .setContentText(subtitle)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(openPi)
            .addAction(0, "+1 год", snoozePi)
            .build()

        nm.notify(taskId.hashCode(), notif)
    }
}
