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

    /**
     * Persists ONLY the 4 main status tabs ("all", "planned", "in_progress", "done").
     * Opening "archive" never overwrites this value.
     */
    var lastFilter: String
        get() {
            val v = prefs.getString("kaizendo_last_filter", "all") ?: "all"
            return if (v in MAIN_FILTERS) v else "all"
        }
        set(value) {
            if (value in MAIN_FILTERS) {
                prefs.edit().putString("kaizendo_last_filter", value).apply()
            }
        }

    fun saveKnownGroups(groups: List<String>) {
        val arr = JSONArray(groups.distinct().filter { it.isNotBlank() })
        prefs.edit().putString("known_groups", arr.toString()).apply()
    }

    fun loadKnownGroups(): List<String> {
        val raw = prefs.getString("known_groups", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        } catch (_: Exception) {
            emptyList()
        }
    }


    fun saveCollapsedGroups(groups: Set<String>) {
        val arr = JSONArray(groups.filter { it.isNotBlank() })
        prefs.edit().putString("kaizendo_collapsed_groups", arr.toString()).apply()
    }

    fun loadCollapsedGroups(): Set<String> {
        val raw = prefs.getString("kaizendo_collapsed_groups", null) ?: return emptySet()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }.toSet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun saveTaskOrder(ids: List<String>) {
        val arr = JSONArray(ids.distinct().filter { it.isNotBlank() })
        prefs.edit().putString("kaizendo_task_order", arr.toString()).apply()
    }

    fun loadTaskOrder(): List<String> {
        val raw = prefs.getString("kaizendo_task_order", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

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

    companion object {
        val MAIN_FILTERS = setOf("all", "planned", "in_progress", "done")
    }
}
