package com.tasktracker.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews

object WidgetUpdater {
    fun refreshAll(context: Context) {
        try {
            val mgr = AppWidgetManager.getInstance(context)
            val listIds = mgr.getAppWidgetIds(ComponentName(context, TaskWidgetProvider::class.java))
            if (listIds.isNotEmpty()) TaskWidgetProvider.updateWidgets(context, mgr, listIds)

            val progIds = mgr.getAppWidgetIds(ComponentName(context, ProgressWidgetProvider::class.java))
            if (progIds.isNotEmpty()) ProgressWidgetProvider.updateWidgets(context, mgr, progIds)

            val chkIds = mgr.getAppWidgetIds(ComponentName(context, ChecklistWidgetProvider::class.java))
            if (chkIds.isNotEmpty()) ChecklistWidgetProvider.updateWidgets(context, mgr, chkIds)
        } catch (_: Throwable) {}
    }

    fun openAppPendingIntent(context: Context, reqCode: Int, taskId: String? = null, openNew: Boolean = false): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (taskId != null) putExtra(ReminderManager.EXTRA_TASK_ID, taskId)
            if (openNew) putExtra("open_new_task", true)
        }
        return PendingIntent.getActivity(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class TaskWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val storage = StorageManager(context)
            val s = KaizenStrings(storage.lang)
            val tasks = storage.loadTasks()
            val active = tasks.filter { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue }
            val allSubs = tasks.flatMap { it.subtasks }
            val totalPct = if (allSubs.isEmpty()) 0 else ((allSubs.count { it.done }.toFloat() / allSubs.size) * 100).toInt()
            val rowIds = listOf(R.id.widget_task_1, R.id.widget_task_2, R.id.widget_task_3)

            for (id in ids) {
                val rv = RemoteViews(context.packageName, R.layout.widget_task_list)
                rv.setTextViewText(R.id.widget_total_pct, "$totalPct%")
                rv.setProgressBar(R.id.widget_progress, 100, totalPct, false)
                rv.setTextViewText(R.id.widget_btn_new, if (s.isEn) "+ Task" else "+ Задача")
                rv.setOnClickPendingIntent(R.id.widget_root, WidgetUpdater.openAppPendingIntent(context, 10))
                rv.setOnClickPendingIntent(R.id.widget_btn_new, WidgetUpdater.openAppPendingIntent(context, 11, openNew = true))

                for (i in rowIds.indices) {
                    val t = active.getOrNull(i)
                    if (t != null) {
                        val grp = if (t.group.isNotBlank()) " [${t.group}]" else ""
                        rv.setViewVisibility(rowIds[i], View.VISIBLE)
                        rv.setTextViewText(rowIds[i], "• ${t.title}$grp  •  ${t.progressPercent()}%")
                        rv.setOnClickPendingIntent(rowIds[i], WidgetUpdater.openAppPendingIntent(context, 20 + i, taskId = t.id))
                    } else {
                        rv.setViewVisibility(rowIds[i], View.GONE)
                    }
                }
                mgr.updateAppWidget(id, rv)
            }
        }
    }
}

class ProgressWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val storage = StorageManager(context)
            val s = KaizenStrings(storage.lang)
            val tasks = storage.loadTasks()
            val allSubs = tasks.flatMap { it.subtasks }
            val done = allSubs.count { it.done }
            val totalPct = if (allSubs.isEmpty()) 0 else ((done.toFloat() / allSubs.size) * 100).toInt()

            for (id in ids) {
                val rv = RemoteViews(context.packageName, R.layout.widget_progress)
                rv.setTextViewText(R.id.wp_pct, "$totalPct%")
                rv.setProgressBar(R.id.wp_bar, 100, totalPct, false)
                rv.setTextViewText(R.id.wp_sub, s.subtasksCount(done, allSubs.size))
                rv.setOnClickPendingIntent(R.id.wp_root, WidgetUpdater.openAppPendingIntent(context, 40))
                mgr.updateAppWidget(id, rv)
            }
        }
    }
}

class ChecklistWidgetProvider : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val storage = StorageManager(context)
        val active = storage.loadTasks().filter { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue }
        if (active.isEmpty()) return
        when (intent.action) {
            "com.tasktracker.app.WIDGET_NEXT_TASK" -> {
                storage.widgetFocusIndex = (storage.widgetFocusIndex + 1) % active.size
                val mgr = AppWidgetManager.getInstance(context)
                updateWidgets(context, mgr, mgr.getAppWidgetIds(ComponentName(context, ChecklistWidgetProvider::class.java)))
            }
            "com.tasktracker.app.WIDGET_PREV_TASK" -> {
                storage.widgetFocusIndex = (storage.widgetFocusIndex - 1 + active.size) % active.size
                val mgr = AppWidgetManager.getInstance(context)
                updateWidgets(context, mgr, mgr.getAppWidgetIds(ComponentName(context, ChecklistWidgetProvider::class.java)))
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        updateWidgets(context, appWidgetManager, appWidgetIds)
    }

    companion object {
        fun updateWidgets(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val storage = StorageManager(context)
            val s = KaizenStrings(storage.lang)
            val active = storage.loadTasks().filter { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue }
            val subIds = listOf(R.id.wc_sub_1, R.id.wc_sub_2, R.id.wc_sub_3)

            for (id in ids) {
                val rv = RemoteViews(context.packageName, R.layout.widget_checklist)
                val prevIntent = Intent(context, ChecklistWidgetProvider::class.java).apply { action = "com.tasktracker.app.WIDGET_PREV_TASK" }
                val nextIntent = Intent(context, ChecklistWidgetProvider::class.java).apply { action = "com.tasktracker.app.WIDGET_NEXT_TASK" }
                rv.setOnClickPendingIntent(R.id.wc_prev, PendingIntent.getBroadcast(context, 60, prevIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
                rv.setOnClickPendingIntent(R.id.wc_next, PendingIntent.getBroadcast(context, 61, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))

                if (active.isEmpty()) {
                    rv.setTextViewText(R.id.wc_group, "KaizenDO")
                    rv.setTextViewText(R.id.wc_title, s.noTasks)
                    rv.setTextViewText(R.id.wc_pct, "100%")
                    rv.setProgressBar(R.id.wc_bar, 100, 100, false)
                    subIds.forEach { rv.setViewVisibility(it, View.GONE) }
                    rv.setOnClickPendingIntent(R.id.wc_root, WidgetUpdater.openAppPendingIntent(context, 62))
                } else {
                    val idx = storage.widgetFocusIndex.coerceIn(0, active.lastIndex)
                    val task = active[idx]
                    val pct = task.progressPercent()
                    rv.setTextViewText(R.id.wc_group, task.displayGroup(s.noGroup).uppercase())
                    rv.setTextViewText(R.id.wc_title, task.title)
                    rv.setTextViewText(R.id.wc_pct, "$pct%")
                    rv.setProgressBar(R.id.wc_bar, 100, pct, false)
                    rv.setOnClickPendingIntent(R.id.wc_root, WidgetUpdater.openAppPendingIntent(context, 63, taskId = task.id))

                    for (i in subIds.indices) {
                        val sub = task.subtasks.getOrNull(i)
                        if (sub != null) {
                            rv.setViewVisibility(subIds[i], View.VISIBLE)
                            rv.setTextViewText(subIds[i], "${if (sub.done) "☑" else "☐"}  ${sub.text}")
                        } else {
                            rv.setViewVisibility(subIds[i], View.GONE)
                        }
                    }
                }
                mgr.updateAppWidget(id, rv)
            }
        }
    }
}
