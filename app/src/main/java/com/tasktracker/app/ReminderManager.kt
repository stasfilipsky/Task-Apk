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
    const val EXTRA_REMIND_AT = "remind_at"
    const val ACTION_SHOW = "com.tasktracker.app.ACTION_REMINDER_SHOW"
    const val ACTION_SNOOZE = "com.tasktracker.app.ACTION_REMINDER_SNOOZE"

    fun showRequestCode(taskId: String): Int =
        ("show:$taskId").hashCode() and 0x3FFFFFFF

    fun snoozeRequestCode(taskId: String): Int =
        (("snooze:$taskId").hashCode() and 0x3FFFFFFF) or 0x40000000

    fun notifId(taskId: String): Int = showRequestCode(taskId)

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val s = KaizenStrings(StorageManager(context).lang)
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val ch = NotificationChannel(
                CHANNEL_ID,
                s.reminderChannelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = s.reminderChannelDesc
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
        val storage = StorageManager(context)
        if (task.status == TaskStatus.DONE.serverValue || task.status == TaskStatus.ARCHIVE.serverValue) {
            cancel(context, task.id)
            return
        }

        val lastRemindAt = storage.getLastScheduledRemindAt(task.id)
        if (lastRemindAt != null && lastRemindAt != task.remindAt) {
            storage.clearSnooze(task.id)
            storage.clearShownReminder(task.id)
        }
        storage.setLastScheduledRemindAt(task.id, task.remindAt)

        val now = System.currentTimeMillis()
        val snoozeUntil = storage.getSnoozeUntil(task.id)
        if (snoozeUntil > now) {
            scheduleAt(context, task.id, task.title, task.group, snoozeUntil, task.remindAt)
            return
        } else if (snoozeUntil > 0L) {
            storage.clearSnooze(task.id)
        }

        val triggerAt = parseIsoMillis(task.remindAt) ?: run {
            cancelAlarmOnly(context, task.id)
            return
        }

        if (triggerAt <= now) {
            cancelAlarmOnly(context, task.id)
            if (storage.getShownReminder(task.id) != task.remindAt) {
                storage.markReminderShown(task.id, task.remindAt)
                val showIntent = Intent(context, ReminderReceiver::class.java).apply {
                    action = ACTION_SHOW
                    putExtra(EXTRA_TASK_ID, task.id)
                    putExtra(EXTRA_TASK_TITLE, task.title)
                    putExtra(EXTRA_TASK_GROUP, task.group)
                    putExtra(EXTRA_REMIND_AT, task.remindAt)
                }
                context.sendBroadcast(showIntent)
            }
            return
        }

        scheduleAt(context, task.id, task.title, task.group, triggerAt, task.remindAt)
    }

    fun scheduleAt(
        context: Context,
        taskId: String,
        title: String,
        group: String,
        triggerAt: Long,
        remindAt: String = ""
    ) {
        ensureChannel(context)
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW
            putExtra(EXTRA_TASK_ID, taskId)
            putExtra(EXTRA_TASK_TITLE, title)
            putExtra(EXTRA_TASK_GROUP, group)
            if (remindAt.isNotBlank()) putExtra(EXTRA_REMIND_AT, remindAt)
        }
        val reqCode = showRequestCode(taskId)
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
        } catch (_: Throwable) {
            try { am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi) } catch (_: Throwable) {}
        }
    }

    private fun cancelAlarmOnly(context: Context, taskId: String) {
        val am = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ACTION_SHOW
        }
        val pi = PendingIntent.getBroadcast(
            context,
            showRequestCode(taskId),
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pi != null) am.cancel(pi)
    }

    fun cancel(context: Context, taskId: String) {
        cancelAlarmOnly(context, taskId)
        val storage = StorageManager(context)
        storage.clearSnooze(taskId)
        storage.clearShownReminder(taskId)
        storage.clearLastScheduledRemindAt(taskId)
    }

    fun reconcileAll(context: Context, tasks: List<TaskItem>) {
        try {
            ensureChannel(context)
            tasks.forEach {
                try { schedule(context, it) } catch (_: Throwable) {}
            }
        } catch (_: Throwable) {}
    }
}
