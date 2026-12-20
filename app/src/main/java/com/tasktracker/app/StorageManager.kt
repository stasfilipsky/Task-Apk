package com.tasktracker.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.json.JSONArray
import org.json.JSONObject

class StorageManager(context: Context) {
    private val prefs = context.getSharedPreferences("task_tracker_prefs", Context.MODE_PRIVATE)

    var apiUrl: String
        get() = prefs.getString("api_url", "") ?: ""
        set(value) = prefs.edit().putString("api_url", value.trim()).apply()

    private fun getOrCreateTokenKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "kaizendo_token_key"
        val existing = ks.getKey(alias, null) as? SecretKey
        if (existing != null) return existing
        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(
            KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return kg.generateKey()
    }

    private fun encryptToken(plain: String): String? = try {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateTokenKey())
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val ct = Base64.encodeToString(cipher.doFinal(plain.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
        "$iv:$ct"
    } catch (_: Throwable) {
        null
    }

    private fun decryptToken(encoded: String): String {
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return ""
        return try {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val ct = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateTokenKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        } catch (_: Throwable) {
            ""
        }
    }

    var token: String
        get() {
            val enc = prefs.getString("api_token_enc", null)
            if (!enc.isNullOrBlank()) {
                return decryptToken(enc)
            }
            // One-time migration from legacy plaintext api_token
            val legacy = prefs.getString("api_token", "") ?: ""
            if (legacy.isNotBlank()) {
                val trimmed = legacy.trim()
                val encNew = encryptToken(trimmed)
                if (encNew != null) {
                    prefs.edit()
                        .putString("api_token_enc", encNew)
                        .remove("api_token")
                        .apply()
                }
                return trimmed
            }
            return ""
        }
        set(value) {
            val clean = value.trim()
            if (clean.isEmpty()) {
                prefs.edit().remove("api_token_enc").remove("api_token").apply()
            } else {
                val encNew = encryptToken(clean)
                if (encNew != null) {
                    prefs.edit()
                        .putString("api_token_enc", encNew)
                        .remove("api_token")
                        .apply()
                } else {
                    prefs.edit()
                        .putString("api_token", clean)
                        .remove("api_token_enc")
                        .apply()
                }
            }
        }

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
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let { obj -> TaskItem.fromJson(obj) } }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    @Synchronized
    fun enqueueMutation(action: String, payload: JSONObject) {
        val queue = loadQueue().toMutableList()
        val item = JSONObject().apply {
            put("action", action)
            put("payload", payload)
        }
        queue.add(item)
        prefs.edit().putString("pending_queue", JSONArray(queue).toString()).apply()
    }

    @Synchronized
    fun loadQueue(): List<JSONObject> {
        val raw = prefs.getString("pending_queue", null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun peekQueue(): JSONObject? = loadQueue().firstOrNull()

    @Synchronized
    fun removeFirstFromQueue() {
        val queue = loadQueue().toMutableList()
        if (queue.isNotEmpty()) {
            queue.removeAt(0)
            if (queue.isEmpty()) {
                prefs.edit().remove("pending_queue").apply()
            } else {
                prefs.edit().putString("pending_queue", JSONArray(queue).toString()).apply()
            }
        }
    }

    @Synchronized
    fun isQueueEmpty(): Boolean = loadQueue().isEmpty()

    @Synchronized
    fun clearQueue() {
        prefs.edit().remove("pending_queue").apply()
    }

    private fun loadLongMap(key: String): MutableMap<String, Long> {
        val raw = prefs.getString(key, null) ?: return mutableMapOf()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, Long>()
            obj.keys().forEach { k -> map[k] = obj.optLong(k, 0L) }
            map
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    private fun saveLongMap(key: String, map: Map<String, Long>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(key, obj.toString()).apply()
    }

    private fun loadStringMap(key: String): MutableMap<String, String> {
        val raw = prefs.getString(key, null) ?: return mutableMapOf()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k -> map[k] = obj.optString(k, "") }
            map
        } catch (_: Exception) {
            mutableMapOf()
        }
    }

    private fun saveStringMap(key: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(key, obj.toString()).apply()
    }

    fun getSnoozeUntil(taskId: String): Long = loadLongMap("kaizendo_snooze_until")[taskId] ?: 0L

    fun setSnoozeUntil(taskId: String, triggerAtMillis: Long) {
        val map = loadLongMap("kaizendo_snooze_until")
        map[taskId] = triggerAtMillis
        saveLongMap("kaizendo_snooze_until", map)
    }

    fun clearSnooze(taskId: String) {
        val map = loadLongMap("kaizendo_snooze_until")
        if (map.remove(taskId) != null) saveLongMap("kaizendo_snooze_until", map)
    }

    fun getShownReminder(taskId: String): String = loadStringMap("kaizendo_shown_reminders")[taskId] ?: ""

    fun markReminderShown(taskId: String, remindAt: String) {
        if (remindAt.isBlank()) return
        val map = loadStringMap("kaizendo_shown_reminders")
        map[taskId] = remindAt
        saveStringMap("kaizendo_shown_reminders", map)
    }

    fun clearShownReminder(taskId: String) {
        val map = loadStringMap("kaizendo_shown_reminders")
        if (map.remove(taskId) != null) saveStringMap("kaizendo_shown_reminders", map)
    }

    fun getLastScheduledRemindAt(taskId: String): String? =
        loadStringMap("kaizendo_last_remind_at")[taskId]

    fun setLastScheduledRemindAt(taskId: String, remindAt: String) {
        val map = loadStringMap("kaizendo_last_remind_at")
        map[taskId] = remindAt
        saveStringMap("kaizendo_last_remind_at", map)
    }

    fun clearLastScheduledRemindAt(taskId: String) {
        val map = loadStringMap("kaizendo_last_remind_at")
        if (map.remove(taskId) != null) saveStringMap("kaizendo_last_remind_at", map)
    }

    var autoArchiveDays: Int
        get() = prefs.getInt("kaizendo_auto_archive_days", 0)
        set(value) = prefs.edit().putInt("kaizendo_auto_archive_days", value.coerceAtLeast(0)).apply()

    fun getDoneAt(taskId: String): Long = loadLongMap("kaizendo_done_at")[taskId] ?: 0L

    fun setDoneAt(taskId: String, tsMillis: Long) {
        val map = loadLongMap("kaizendo_done_at")
        map[taskId] = tsMillis
        saveLongMap("kaizendo_done_at", map)
    }

    fun clearDoneAt(taskId: String) {
        val map = loadLongMap("kaizendo_done_at")
        if (map.remove(taskId) != null) saveLongMap("kaizendo_done_at", map)
    }

    private fun todayKey(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    private fun loadStringMap(prefKey: String): MutableMap<String, String> {
        val raw = prefs.getString(prefKey, null) ?: return mutableMapOf()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, String>()
            obj.keys().forEach { k ->
                val v = obj.optString(k, "")
                if (v.isNotBlank()) map[k] = v
            }
            map
        } catch (_: Throwable) {
            mutableMapOf()
        }
    }

    private fun saveStringMap(prefKey: String, map: Map<String, String>) {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString(prefKey, obj.toString()).apply()
    }

    fun loadCompletionHistory(): MutableMap<String, DayCompletion> {
        val raw = prefs.getString("kaizendo_completion_history", null) ?: return mutableMapOf()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, DayCompletion>()
            obj.keys().forEach { k ->
                val subObj = obj.optJSONObject(k)
                if (subObj != null) {
                    map[k] = DayCompletion(
                        tasks = subObj.optInt("t", 0).coerceAtLeast(0),
                        subtasks = subObj.optInt("s", 0).coerceAtLeast(0)
                    )
                } else {
                    // Backward compatibility with legacy Int entries
                    val legacy = obj.optInt(k, 0).coerceAtLeast(0)
                    if (legacy > 0) map[k] = DayCompletion(tasks = 0, subtasks = legacy)
                }
            }
            map
        } catch (_: Throwable) {
            mutableMapOf()
        }
    }

    private fun saveCompletionHistory(map: Map<String, DayCompletion>) {
        val obj = JSONObject()
        map.forEach { (k, v) ->
            if (v.tasks > 0 || v.subtasks > 0) {
                val entry = JSONObject()
                entry.put("t", v.tasks.coerceAtLeast(0))
                entry.put("s", v.subtasks.coerceAtLeast(0))
                obj.put(k, entry)
            }
        }
        prefs.edit().putString("kaizendo_completion_history", obj.toString()).apply()
    }

    private fun adjustDayCompletion(day: String, taskDelta: Int = 0, subDelta: Int = 0) {
        if (day.isBlank() || (taskDelta == 0 && subDelta == 0)) return
        val map = loadCompletionHistory()
        val cur = map[day] ?: DayCompletion()
        val next = DayCompletion(
            tasks = (cur.tasks + taskDelta).coerceAtLeast(0),
            subtasks = (cur.subtasks + subDelta).coerceAtLeast(0)
        )
        if (next.tasks == 0 && next.subtasks == 0) map.remove(day) else map[day] = next
        saveCompletionHistory(map)
    }

    fun recordTaskDone(taskId: String) {
        val dates = loadStringMap("kaizendo_task_done_dates")
        val day = todayKey()
        if (dates[taskId] == day) return
        dates[taskId] = day
        saveStringMap("kaizendo_task_done_dates", dates)
        adjustDayCompletion(day, taskDelta = 1)
    }

    fun rollbackTaskDone(taskId: String) {
        val dates = loadStringMap("kaizendo_task_done_dates")
        val recordedDay = dates.remove(taskId)
        if (recordedDay != null) {
            saveStringMap("kaizendo_task_done_dates", dates)
            adjustDayCompletion(recordedDay, taskDelta = -1)
        } else {
            adjustDayCompletion(todayKey(), taskDelta = -1)
        }
    }

    fun recordSubtaskDone(subId: String) {
        val dates = loadStringMap("kaizendo_sub_done_dates")
        val day = todayKey()
        if (dates[subId] == day) return
        dates[subId] = day
        saveStringMap("kaizendo_sub_done_dates", dates)
        adjustDayCompletion(day, subDelta = 1)
    }

    fun rollbackSubtaskDone(subId: String) {
        val dates = loadStringMap("kaizendo_sub_done_dates")
        val recordedDay = dates.remove(subId)
        if (recordedDay != null) {
            saveStringMap("kaizendo_sub_done_dates", dates)
            adjustDayCompletion(recordedDay, subDelta = -1)
        } else {
            adjustDayCompletion(todayKey(), subDelta = -1)
        }
    }

    fun loadProjectStyles(): MutableMap<String, ProjectStyle> {
        val raw = prefs.getString("kaizendo_project_styles", null) ?: return mutableMapOf()
        return try {
            val obj = JSONObject(raw)
            val map = mutableMapOf<String, ProjectStyle>()
            obj.keys().forEach { name ->
                val st = obj.optJSONObject(name) ?: return@forEach
                map[name] = ProjectStyle(
                    colorHex = st.optString("color", "#818CF8").ifBlank { "#818CF8" },
                    iconKey = st.optString("icon", "target").ifBlank { "target" },
                    goal = st.optString("goal", "")
                )
            }
            map
        } catch (_: Throwable) {
            mutableMapOf()
        }
    }

    fun saveProjectStyles(map: Map<String, ProjectStyle>) {
        val obj = JSONObject()
        map.forEach { (name, st) ->
            val o = JSONObject()
            o.put("color", st.colorHex)
            o.put("icon", st.iconKey)
            o.put("goal", st.goal)
            obj.put(name, o)
        }
        prefs.edit().putString("kaizendo_project_styles", obj.toString()).apply()
    }

    fun clearCachedTasksOnly() {
        prefs.edit()
            .remove("cached_tasks")
            .remove("kaizendo_task_order")
            .remove("kaizendo_collapsed_groups")
            .remove("kaizendo_last_filter")
            .remove("last_crash_log")
            .commit()
    }

    var lastCrashLog: String
        get() = prefs.getString("last_crash_log", "") ?: ""
        set(value) { prefs.edit().putString("last_crash_log", value).commit() }

    companion object {
        const val CRASH_FILE_NAME = "kaizendo_last_crash.txt"

        fun writeCrashFile(context: Context, text: String) {
            try {
                java.io.File(context.filesDir, CRASH_FILE_NAME).writeText(text.take(3500))
            } catch (_: Throwable) {}
        }

        fun readCrashFile(context: Context): String {
            return try {
                val f = java.io.File(context.filesDir, CRASH_FILE_NAME)
                if (f.exists()) f.readText() else ""
            } catch (_: Throwable) {
                ""
            }
        }

        fun clearCrashFile(context: Context) {
            try {
                java.io.File(context.filesDir, CRASH_FILE_NAME).delete()
            } catch (_: Throwable) {}
        }
        val MAIN_FILTERS = setOf("all", "planned", "in_progress", "done")
    }
}
