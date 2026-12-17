package com.tasktracker.app

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class TaskViewModel(application: Application) : AndroidViewModel(application) {
    val storage = StorageManager(application)
    private val appCtx: Context = application.applicationContext

    private val _tasks = MutableStateFlow(storage.loadTasks())
    val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isOffline = MutableStateFlow(false)
    val isOffline: StateFlow<Boolean> = _isOffline.asStateFlow()

    private val _darkMode = MutableStateFlow(storage.darkMode)
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    private val _lang = MutableStateFlow(storage.lang)
    val lang: StateFlow<String> = _lang.asStateFlow()

    private val _groupBy = MutableStateFlow(storage.groupBy)
    val groupBy: StateFlow<Boolean> = _groupBy.asStateFlow()

    private val _openTaskId = MutableStateFlow<String?>(null)
    val openTaskId: StateFlow<String?> = _openTaskId.asStateFlow()

    private val _toast = MutableStateFlow<Pair<Long, String>?>(null)
    val toast: StateFlow<Pair<Long, String>?> = _toast.asStateFlow()

    init {
        ReminderManager.reconcileAll(appCtx, _tasks.value)
        if (storage.apiUrl.isNotBlank() && storage.token.isNotBlank()) {
            sync()
        }
    }

    private fun s(): KaizenStrings = KaizenStrings(_lang.value)

    fun showToast(msg: String) {
        _toast.value = System.currentTimeMillis() to msg
    }

    fun clearToast() {
        _toast.value = null
    }

    fun openTask(taskId: String?) {
        _openTaskId.value = taskId
    }

    fun setDarkMode(dark: Boolean) {
        storage.darkMode = dark
        _darkMode.value = dark
    }

    fun setLang(newLang: String) {
        storage.lang = newLang
        _lang.value = newLang
    }

    fun toggleGroupBy() {
        val next = !_groupBy.value
        storage.groupBy = next
        _groupBy.value = next
    }

    fun saveSettings(url: String, token: String, dark: Boolean, newLang: String) {
        storage.apiUrl = url
        storage.token = token
        setDarkMode(dark)
        setLang(newLang)
        showToast(s().savedToast)
        sync()
    }

    private fun commitLocal(list: List<TaskItem>) {
        _tasks.value = list
        storage.saveTasks(list)
        ReminderManager.reconcileAll(appCtx, list)
        WidgetUpdater.refreshAll(appCtx)
    }

    fun sync() {
        val url = storage.apiUrl
        val token = storage.token
        if (url.isBlank() || token.isBlank()) {
            _isOffline.value = true
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            try {
                // Flush pending offline mutations
                val queue = storage.loadQueue()
                for (q in queue) {
                    val act = q.optString("action")
                    val pl = q.optJSONObject("payload") ?: JSONObject()
                    if (act.isNotBlank()) {
                        ApiClient.post(url, token, act, pl)
                    }
                }
                if (queue.isNotEmpty()) storage.clearQueue()

                val res = ApiClient.post(url, token, "getAll")
                val dataObj = res.optJSONObject("data")
                val arr = dataObj?.optJSONArray("tasks") ?: res.optJSONArray("tasks")
                if (arr != null) {
                    val loaded = (0 until arr.length()).map { TaskItem.fromJson(arr.getJSONObject(it)) }
                    commitLocal(loaded)
                }
                _isOffline.value = false
                showToast(s().syncDone)
            } catch (e: Exception) {
                _isOffline.value = true
                showToast(e.message?.take(60)?.ifBlank { s().offline } ?: s().offline)
            } finally {
                _isSyncing.value = false
            }
        }
    }

    private fun pushOrQueue(action: String, payload: JSONObject) {
        val url = storage.apiUrl
        val token = storage.token
        if (url.isBlank() || token.isBlank()) {
            storage.enqueueMutation(action, payload)
            return
        }
        viewModelScope.launch {
            try {
                ApiClient.post(url, token, action, payload)
                _isOffline.value = false
            } catch (_: Exception) {
                storage.enqueueMutation(action, payload)
                _isOffline.value = true
            }
        }
    }

    fun createTask(title: String, project: String, group: String, priority: String, due: String) {
        val id = "t_${System.currentTimeMillis()}"
        val item = TaskItem(
            id = id,
            title = title.trim(),
            project = project.trim().ifEmpty { "Робота" },
            group = group.trim(),
            status = "До виконання",
            priority = priority,
            due = due.trim(),
            remindAt = "",
            description = ""
        )
        commitLocal(listOf(item) + _tasks.value)
        pushOrQueue("saveTask", JSONObject().apply { put("task", item.toJson()) })
        showToast(if (_isOffline.value) s().offlineSaved else s().createdToast)
    }

    fun updateTask(updated: TaskItem, closeAfter: Boolean = false) {
        val next = _tasks.value.map { if (it.id == updated.id) updated else it }
        commitLocal(next)
        pushOrQueue("saveTask", JSONObject().apply { put("task", updated.toJson()) })
        if (closeAfter) {
            _openTaskId.value = null
            showToast(if (_isOffline.value) s().offlineSaved else s().savedToast)
        }
    }

    fun deleteTask(taskId: String) {
        ReminderManager.cancel(appCtx, taskId)
        val next = _tasks.value.filterNot { it.id == taskId }
        commitLocal(next)
        pushOrQueue("deleteTask", JSONObject().apply { put("taskId", taskId) })
        if (_openTaskId.value == taskId) _openTaskId.value = null
        showToast(s().deletedToast)
    }

    fun toggleSubtask(taskId: String, subId: String) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        val newSubs = current.subtasks.map {
            if (it.id == subId) it.copy(done = !it.done) else it
        }
        val allDone = newSubs.isNotEmpty() && newSubs.all { it.done }
        val newStatus = if (allDone && storage.autoComplete) "Готово" else current.status
        val updated = current.copy(subtasks = newSubs, status = newStatus)
        val toggledSub = newSubs.find { it.id == subId }
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        if (toggledSub != null) {
            pushOrQueue("toggleSubtask", JSONObject().apply {
                put("subtaskId", subId)
                put("done", toggledSub.done)
                put("autoComplete", storage.autoComplete)
            })
        }
    }

    fun addSubtask(taskId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = _tasks.value.find { it.id == taskId } ?: return
        val newSub = SubtaskItem("s_${System.currentTimeMillis()}", taskId, clean, false)
        val updated = current.copy(subtasks = current.subtasks + newSub)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveSubtask", JSONObject().apply { put("subtask", newSub.toJson()) })
    }

    fun deleteSubtask(taskId: String, subId: String) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        val updated = current.copy(subtasks = current.subtasks.filterNot { it.id == subId })
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("deleteSubtask", JSONObject().apply { put("subtaskId", subId) })
    }

    fun addLog(taskId: String, note: String) {
        val clean = note.trim()
        if (clean.isEmpty()) return
        val current = _tasks.value.find { it.id == taskId } ?: return
        val ts = SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date())
        val author = if (s().isEn) "You" else "Ти"
        val log = LogItem("l_${System.currentTimeMillis()}", taskId, ts, author, clean)
        val updated = current.copy(logs = listOf(log) + current.logs)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("addLog", JSONObject().apply { put("log", log.toJson()) })
    }

    fun uploadImage(taskId: String, uri: Uri) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        val url = storage.apiUrl
        val token = storage.token
        if (url.isBlank() || token.isBlank()) {
            showToast(s().offline)
            return
        }
        viewModelScope.launch {
            try {
                val bytes = appCtx.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return@launch
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val name = "kaizendo_${System.currentTimeMillis()}.jpg"
                val res = ApiClient.post(url, token, "uploadImage", JSONObject().apply {
                    put("fileName", name)
                    put("mimeType", "image/jpeg")
                    put("base64Data", b64)
                })
                val imgObj = res.optJSONObject("image")
                val imgUrl = imgObj?.optString("url", "")?.ifBlank { res.optString("url", "") } ?: res.optString("url", "")
                if (imgUrl.isNotBlank()) {
                    val updated = current.copy(images = current.images + ImageItem(name, imgUrl))
                    updateTask(updated)
                    showToast(s().savedToast)
                }
            } catch (_: Exception) {
                showToast(s().offline)
            }
        }
    }
}
