package com.tasktracker.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class StorageManager(context: Context) {
    private val prefs = context.getSharedPreferences("task_tracker_prefs", Context.MODE_PRIVATE)

    var apiUrl: String
        get() = prefs.getString("api_url", "") ?: ""
        set(value) = prefs.edit().putString("api_url", value.trim()).apply()

    var token: String
        get() = prefs.getString("api_token", "") ?: ""
        set(value) = prefs.edit().putString("api_token", value.trim()).apply()

    var autoComplete: Boolean
        get() = prefs.getBoolean("auto_complete", true)
        set(value) = prefs.edit().putBoolean("auto_complete", value).apply()

    var darkMode: Boolean
        get() = prefs.getBoolean("dark_mode", true)
        set(value) = prefs.edit().putBoolean("dark_mode", value).apply()

    var lang: String
        get() = prefs.getString("app_lang", "uk") ?: "uk"
        set(value) = prefs.edit().putString("app_lang", value).apply()

    var groupBy: Boolean
        get() = prefs.getBoolean("group_by", true)
        set(value) = prefs.edit().putBoolean("group_by", value).apply()

    var widgetFocusIndex: Int
        get() = prefs.getInt("widget_focus_idx", 0)
        set(value) = prefs.edit().putInt("widget_focus_idx", value).apply()

    fun saveTasks(tasks: List<TaskItem>) {
        val arr = JSONArray(tasks.map { it.toJson() })
        prefs.edit().putString("cached_tasks", arr.toString()).apply()
    }

    fun loadTasks(): List<TaskItem> {
        val raw = prefs.getString("cached_tasks", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { TaskItem.fromJson(arr.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun enqueueMutation(action: String, payload: JSONObject) {
        val queue = loadQueue().toMutableList()
        val item = JSONObject().apply {
            put("action", action)
            put("payload", payload)
        }
        queue.add(item)
        prefs.edit().putString("pending_queue", JSONArray(queue).toString()).apply()
    }

    fun loadQueue(): List<JSONObject> {
        val raw = prefs.getString("pending_queue", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getJSONObject(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun clearQueue() {
        prefs.edit().remove("pending_queue").apply()
    }
}
