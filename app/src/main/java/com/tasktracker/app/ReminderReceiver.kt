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
        val remindAt = intent.getStringExtra(ReminderManager.EXTRA_REMIND_AT) ?: ""
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val storage = StorageManager(context)
        val nId = ReminderManager.notifId(taskId)

        if (intent.action == ReminderManager.ACTION_SNOOZE) {
            nm.cancel(nId)
            val snoozeAt = System.currentTimeMillis() + 3_600_000L
            storage.setSnoozeUntil(taskId, snoozeAt)
            ReminderManager.scheduleAt(context, taskId, title, group, snoozeAt, remindAt)
            return
        }

        storage.clearSnooze(taskId)
        if (remindAt.isNotBlank()) storage.markReminderShown(taskId, remindAt)

        ReminderManager.ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(ReminderManager.EXTRA_TASK_ID, taskId)
        }
        val openPi = PendingIntent.getActivity(
            context,
            ReminderManager.showRequestCode(taskId),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderManager.ACTION_SNOOZE
            putExtra(ReminderManager.EXTRA_TASK_ID, taskId)
            putExtra(ReminderManager.EXTRA_TASK_TITLE, title)
            putExtra(ReminderManager.EXTRA_TASK_GROUP, group)
            if (remindAt.isNotBlank()) putExtra(ReminderManager.EXTRA_REMIND_AT, remindAt)
        }
        val snoozePi = PendingIntent.getBroadcast(
            context,
            ReminderManager.snoozeRequestCode(taskId),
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
            .addAction(0, KaizenStrings(storage.lang).quick1h, snoozePi)
            .build()

        nm.notify(nId, notif)
    }
}
