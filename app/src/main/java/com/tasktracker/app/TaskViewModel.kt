package com.tasktracker.app

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.util.Base64
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class TaskViewModel(app: Application) : AndroidViewModel(app) {
    private val storage = StorageManager(app)

    private val _tasks = MutableStateFlow<List<TaskItem>>(storage.loadTasks())
    val tasks: StateFlow<List<TaskItem>> = _tasks

    private val _syncing = MutableStateFlow(false)
    val syncing: StateFlow<Boolean> = _syncing

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message

    val apiUrl: String get() = storage.apiUrl
    val token: String get() = storage.token
    val autoComplete: Boolean get() = storage.autoComplete

    init {
        if (storage.apiUrl.isNotBlank() && storage.token.isNotBlank()) {
            sync()
        }
    }

    fun clearMessage() { _message.value = null }

    fun saveSettings(url: String, tok: String, auto: Boolean) {
        storage.apiUrl = url
        storage.token = tok
        storage.autoComplete = auto
        sync()
    }

    private fun isOnline(): Boolean {
        val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun sync() {
        val url = storage.apiUrl
        val tok = storage.token
        if (url.isBlank() || tok.isBlank()) {
            _message.value = "Налаштуй URL та токен у налаштуваннях"
            return
        }
        if (!isOnline()) {
            _message.value = "Офлайн: показані кешовані дані"
            return
        }

        viewModelScope.launch {
            _syncing.value = true
            try {
                // Flush pending offline mutations first
                val queue = storage.loadQueue()
                if (queue.isNotEmpty()) {
                    for (item in queue) {
                        ApiClient.post(url, tok, item.getString("action"), item.getJSONObject("payload"))
                    }
                    storage.clearQueue()
                }

                val res = ApiClient.post(url, tok, "getAll")
                val arr = res.getJSONObject("data").getJSONArray("tasks")
                val list = (0 until arr.length()).map { TaskItem.fromJson(arr.getJSONObject(it)) }
                _tasks.value = list
                storage.saveTasks(list)
                TaskWidgetProvider.refreshAll(getApplication())
                _message.value = "Синхронізовано"
            } catch (e: Exception) {
                _message.value = "Помилка: \${e.message}"
            } finally {
                _syncing.value = false
            }
        }
    }

    private fun sendOrQueue(action: String, payload: JSONObject) {
        storage.saveTasks(_tasks.value)
        TaskWidgetProvider.refreshAll(getApplication())
        val url = storage.apiUrl
        val tok = storage.token
        if (url.isBlank() || tok.isBlank()) return

        if (!isOnline()) {
            storage.enqueueMutation(action, payload)
            _message.value = "Збережено офлайн (синхронізується пізніше)"
            return
        }

        viewModelScope.launch {
            try {
                ApiClient.post(url, tok, action, payload)
            } catch (e: Exception) {
                storage.enqueueMutation(action, payload)
                _message.value = "Додано в чергу синхронізації"
            }
        }
    }

    fun createTask(title: String, project: String, priority: String, due: String, desc: String) {
        val task = TaskItem(
            id = "t_\${System.currentTimeMillis()}",
            title = title,
            project = project.ifBlank { "Робота" },
            status = "До виконання",
            priority = priority,
            due = due,
            description = desc
        )
        _tasks.value = listOf(task) + _tasks.value
        sendOrQueue("saveTask", JSONObject().put("task", task.toJson()))
    }

    fun updateTask(updated: TaskItem) {
        _tasks.value = _tasks.value.map { if (it.id == updated.id) updated else it }
        sendOrQueue("saveTask", JSONObject().put("task", updated.toJson()))
    }

    fun deleteTask(taskId: String) {
        _tasks.value = _tasks.value.filterNot { it.id == taskId }
        sendOrQueue("deleteTask", JSONObject().put("taskId", taskId))
    }

    fun toggleSubtask(taskId: String, subId: String) {
        _tasks.value = _tasks.value.map { task ->
            if (task.id != taskId) task
            else {
                val newSubs = task.subtasks.map { s -> if (s.id == subId) s.copy(done = !s.done) else s }
                val allDone = newSubs.isNotEmpty() && newSubs.all { it.done }
                val newStatus = if (storage.autoComplete && allDone) "Готово" else task.status
                task.copy(subtasks = newSubs, status = newStatus)
            }
        }
        val toggled = _tasks.value.find { it.id == taskId }?.subtasks?.find { it.id == subId }
        if (toggled != null) {
            val payload = JSONObject()
                .put("subtaskId", subId)
                .put("done", toggled.done)
                .put("autoComplete", storage.autoComplete)
            sendOrQueue("toggleSubtask", payload)
        }
    }

    fun addSubtask(taskId: String, text: String) {
        val sub = SubtaskItem("s_\${System.currentTimeMillis()}", taskId, text, false)
        _tasks.value = _tasks.value.map { if (it.id == taskId) it.copy(subtasks = it.subtasks + sub) else it }
        sendOrQueue("saveSubtask", JSONObject().put("subtask", sub.toJson()))
    }

    fun addLog(taskId: String, note: String) {
        val ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        val log = LogItem("l_\${System.currentTimeMillis()}", taskId, ts, "Я (Android)", note)
        _tasks.value = _tasks.value.map { if (it.id == taskId) it.copy(logs = it.logs + log) else it }
        sendOrQueue("addLog", JSONObject().put("log", log.toJson()))
    }

    fun uploadImage(taskId: String, uri: Uri) {
        val url = storage.apiUrl
        val tok = storage.token
        if (url.isBlank() || tok.isBlank() || !isOnline()) {
            _message.value = "Для завантаження фото потрібен інтернет і налаштований API"
            return
        }
        viewModelScope.launch {
            _syncing.value = true
            try {
                val bytes = getApplication<Application>().contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw Exception("Не вдалося прочитати файл")
                val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val res = ApiClient.post(url, tok, "uploadImage", JSONObject().apply {
                    put("fileName", "android_\${System.currentTimeMillis()}.jpg")
                    put("mimeType", "image/jpeg")
                    put("base64Data", b64)
                })
                val img = ImageItem.fromJson(res.getJSONObject("image"))
                val task = _tasks.value.find { it.id == taskId }
                if (task != null) {
                    val updated = task.copy(images = task.images + img)
                    updateTask(updated)
                    _message.value = "Фото завантажено на Google Диск"
                }
            } catch (e: Exception) {
                _message.value = "Помилка фото: \${e.message}"
            } finally {
                _syncing.value = false
            }
        }
    }
}
