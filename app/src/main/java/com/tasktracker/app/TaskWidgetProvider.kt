package com.tasktracker.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class TaskWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, TaskWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        private fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val storage = StorageManager(context)
            val tasks = storage.loadTasks()
            val active = tasks.filter { it.status != "Готово" && it.status != "Архів" }

            val allSubs = tasks.flatMap { it.subtasks }
            val pct = if (allSubs.isNotEmpty()) {
                ((allSubs.count { it.done }.toFloat() / allSubs.size) * 100).toInt()
            } else 0

            val summary = if (active.isEmpty()) {
                "Активних задач немає"
            } else {
                active.take(4).joinToString("\n") { t ->
                    "• \${t.title} (\${t.progressPercent()}%)"
                }
            }

            val views = RemoteViews(context.packageName, R.layout.widget_tasks).apply {
                setTextViewText(R.id.widget_progress, "\$pct%")
                setTextViewText(R.id.widget_list, summary)
                val intent = Intent(context, MainActivity::class.java)
                val pending = PendingIntent.getActivity(
                    context, 0, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                setOnClickPendingIntent(R.id.widget_root, pending)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
