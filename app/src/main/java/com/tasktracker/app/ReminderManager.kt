package com.tasktracker.app

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Locale

object ReminderManager {
    const val CHANNEL_ID = "kaizendo_reminders"
    const val EXTRA_TASK_ID = "open_task_id"
    const val EXTRA_TASK_TITLE = "task_title"
    const val EXTRA_TASK_GROUP = "task_group"
    const val ACTION_SHOW = "com.tasktracker.app.ACTION_REMINDER_SHOW"
    const val ACTION_SNOOZE = "com.tasktracker.app.ACTION_REMINDER_SNOOZE"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                "KaizenDO Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Scheduled task reminders"
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun parseIsoMillis(iso: String): Long? {
        if (iso.isBlank()) return null
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US)
            sdf.parse(iso.take(16))?.time
        } catch (_: Exception) {
            null
        }
    }

    fun schedule(context: Context, task: TaskItem) {
        cancel(context, task.id)
        if (task.status == "Готово" || task.status == "Архів") return
        val triggerAt = parseIsoMillis(task.remindAt) ?: return
        if (triggerAt <= System.currentTimeMillis()) return

        scheduleAt(context, task.id, task.title, task.group, triggerAt)
    }

    fun scheduleAt(context: Context, taskId: String, title: String, group: String, triggerAt: Long) {
        ensureChannel(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TASK_TITLE, title)
            putExtra(EXTRA_TASK_GROUP, group)
        }
        val reqCode = taskId.hashCode()
        val pi = PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
            }
        } catch (_: SecurityException) {
            am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi)
        }
    }

    fun cancel(context: Context, taskId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW
        }
        val pi = PendingIntent.getBroadcast(
            context,
            taskId.hashCode(),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) am.cancel(pi)
    }

    fun reconcileAll(context: Context, tasks: List<TaskItem>) {
        ensureChannel(context)
        tasks.forEach { schedule(context, it) }
    }
}
