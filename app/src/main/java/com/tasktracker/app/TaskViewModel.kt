package com.tasktracker.app

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Base64
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class UndoStatusAction(
    val id: Long,
    val taskId: String,
    val prevStatus: String,
    val message: String
)

class TaskViewModel(application: Application) : AndroidViewModel(application) {
    val storage = StorageManager(application)
    private val appCtx: Context = application.applicationContext
    private val syncMutex = Mutex()

    private val _tasks = MutableStateFlow(applySavedOrder(storage.loadTasks()))
    val tasks: StateFlow<List<TaskItem>> = _tasks.asStateFlow()

    private val _knownGroups = MutableStateFlow(
        (storage.loadKnownGroups() + _tasks.value.map { it.displayGroup() }).distinct()
    )
    val knownGroups: StateFlow<List<String>> = _knownGroups.asStateFlow()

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

    private val _filter = MutableStateFlow(storage.lastFilter)
    val filter: StateFlow<String> = _filter.asStateFlow()

    private val _openTaskId = MutableStateFlow<String?>(null)
    val openTaskId: StateFlow<String?> = _openTaskId.asStateFlow()

    private val _statsOpen = MutableStateFlow(false)
    val statsOpen: StateFlow<Boolean> = _statsOpen.asStateFlow()

    private val _toast = MutableStateFlow<Pair<Long, String>?>(null)
    val toast: StateFlow<Pair<Long, String>?> = _toast.asStateFlow()

    private val _undoAction = MutableStateFlow<UndoStatusAction?>(null)
    val undoAction: StateFlow<UndoStatusAction?> = _undoAction.asStateFlow()

    private val _celebrateEvent = MutableStateFlow<Long?>(null)
    val celebrateEvent: StateFlow<Long?> = _celebrateEvent.asStateFlow()

    private val _collapsedGroups = MutableStateFlow(storage.loadCollapsedGroups())
    val collapsedGroups: StateFlow<Set<String>> = _collapsedGroups.asStateFlow()

    private val _isUploadingImage = MutableStateFlow(false)
    val isUploadingImage: StateFlow<Boolean> = _isUploadingImage.asStateFlow()

    private val _autoArchiveDays = MutableStateFlow(storage.autoArchiveDays)
    val autoArchiveDays: StateFlow<Int> = _autoArchiveDays.asStateFlow()

    var hasShownSplash: Boolean = false

    private val _openProjectName = MutableStateFlow<String?>(null)
    val openProjectName: StateFlow<String?> = _openProjectName.asStateFlow()

    private val _focusMode = MutableStateFlow<String?>(null)
    val focusMode: StateFlow<String?> = _focusMode.asStateFlow()

    private val _projectStyles = MutableStateFlow(storage.loadProjectStyles().toMap())
    val projectStyles: StateFlow<Map<String, ProjectStyle>> = _projectStyles.asStateFlow()

    private val _completionHistory = MutableStateFlow(storage.loadCompletionHistory().toMap())
    val completionHistory: StateFlow<Map<String, DayCompletion>> = _completionHistory.asStateFlow()

    private fun refreshHistory() {
        _completionHistory.value = storage.loadCompletionHistory().toMap()
    }

    fun openProject(name: String?) {
        _openProjectName.value = name?.trim()?.takeIf { it.isNotEmpty() }
    }

    fun openFocus(mode: String?) {
        _focusMode.value = mode
    }

    fun saveProjectStyle(name: String, style: ProjectStyle) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val map = storage.loadProjectStyles()
        map[clean] = style
        storage.saveProjectStyles(map)
        _projectStyles.value = map.toMap()
    }

    fun updateTaskPriority(taskId: String, newPriority: String) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        if (current.priority == newPriority) return
        val updated = current.copy(priority = newPriority)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveTask", JSONObject().apply { put("task", updated.toJson()) })
    }

    fun updateTaskProject(taskId: String, newProject: String, customStyle: ProjectStyle? = null) {
        val clean = newProject.trim()
        if (clean.isEmpty()) return
        if (customStyle != null) saveProjectStyle(clean, customStyle)
        val current = _tasks.value.find { it.id == taskId } ?: return
        if (current.project == clean) return
        val updated = current.copy(project = clean)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveTask", JSONObject().apply { put("task", updated.toJson()) })
    }

    fun setAutoArchiveDays(days: Int) {
        val clean = days.coerceAtLeast(0)
        storage.autoArchiveDays = clean
        _autoArchiveDays.value = clean
        if (clean > 0) runAutoArchive()
    }

    fun runAutoArchive() {
        val days = storage.autoArchiveDays
        if (days <= 0) return
        val cutoff = System.currentTimeMillis() - days * 86_400_000L
        var changed = false
        val next = _tasks.value.map { t ->
            if (t.status == TaskStatus.DONE.serverValue) {
                var doneAt = storage.getDoneAt(t.id)
                if (doneAt == 0L) {
                    doneAt = System.currentTimeMillis()
                    storage.setDoneAt(t.id, doneAt)
                }
                if (doneAt <= cutoff) {
                    changed = true
                    val arch = t.copy(status = TaskStatus.ARCHIVE.serverValue)
                    pushOrQueue("saveTask", JSONObject().apply { put("task", arch.toJson()) })
                    arch
                } else t
            } else t
        }
        if (changed) commitLocal(next)
    }

    fun archiveAllDone(): Int {
        val toArchive = _tasks.value.filter { it.status == TaskStatus.DONE.serverValue }
        if (toArchive.isEmpty()) return 0
        val ids = toArchive.map { it.id }.toSet()
        val next = _tasks.value.map { t ->
            if (t.id in ids) {
                val arch = t.copy(status = TaskStatus.ARCHIVE.serverValue)
                pushOrQueue("saveTask", JSONObject().apply { put("task", arch.toJson()) })
                arch
            } else t
        }
        commitLocal(next)
        showToast(if (s().isEn) "Archived: ${toArchive.size}" else "Перенесено в архів: ${toArchive.size}")
        return toArchive.size
    }

    fun restoreFromArchive(taskId: String) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        val targetStatus = if (current.subtasks.isNotEmpty() && current.subtasks.all { it.done }) {
            TaskStatus.DONE.serverValue
        } else TaskStatus.IN_PROGRESS.serverValue
        moveTaskToStatus(taskId, targetStatus, showUndo = true)
    }

    fun updateTaskDue(taskId: String, newDue: String) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        val clean = newDue.trim()
        if (current.due == clean) return
        val updated = current.copy(due = clean)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveTask", JSONObject().apply { put("task", updated.toJson()) })
    }

    fun flushDeferredDoneTasks(taskIds: Collection<String>) {
        if (taskIds.isEmpty()) return
        var moved = false
        val next = _tasks.value.map { t ->
            if (t.id in taskIds && t.status == TaskStatus.DONE.serverValue && t.hasIncompleteSubtasks()) {
                moved = true
                storage.clearDoneAt(t.id)
                storage.rollbackTaskDone(t.id)
                val upd = t.copy(status = TaskStatus.IN_PROGRESS.serverValue)
                pushOrQueue("saveTask", JSONObject().apply { put("task", upd.toJson()) })
                upd
            } else t
        }
        if (moved) {
            commitLocal(next)
            refreshHistory()
        }
    }

    fun toggleGroupCollapsed(group: String) {
        val cur = _collapsedGroups.value.toMutableSet()
        if (cur.contains(group)) cur.remove(group) else cur.add(group)
        _collapsedGroups.value = cur
        storage.saveCollapsedGroups(cur)
    }

    fun reorderGroups(fromGroup: String, toGroup: String, insertBefore: Boolean) {
        if (fromGroup == toGroup) return
        val list = _knownGroups.value.toMutableList()
        if (!list.contains(fromGroup)) list.add(fromGroup)
        list.remove(fromGroup)
        var targetIdx = list.indexOf(toGroup)
        if (targetIdx < 0) targetIdx = list.size
        if (!insertBefore) targetIdx++
        list.add(targetIdx.coerceIn(0, list.size), fromGroup)
        _knownGroups.value = list
        storage.saveKnownGroups(list)
    }

    fun reorderTask(taskId: String, targetTaskId: String, insertBefore: Boolean) {
        if (taskId == targetTaskId) return
        val list = _tasks.value.toMutableList()
        val srcIdx = list.indexOfFirst { it.id == taskId }
        val tgtIdxOriginal = list.indexOfFirst { it.id == targetTaskId }
        if (srcIdx < 0 || tgtIdxOriginal < 0) return
        val oldGroup = list[srcIdx].group
        val targetGroup = list[tgtIdxOriginal].group
        val moved = list.removeAt(srcIdx).copy(group = targetGroup)
        var tgtIdx = list.indexOfFirst { it.id == targetTaskId }
        if (tgtIdx < 0) tgtIdx = list.size
        if (!insertBefore) tgtIdx++
        list.add(tgtIdx.coerceIn(0, list.size), moved)
        storage.saveTaskOrder(list.map { it.id })
        commitLocal(list)
        if (moved.group != oldGroup) {
            pushOrQueue("saveTask", JSONObject().apply { put("task", moved.toJson()) })
        }
    }

    fun updateDescription(taskId: String, newDescription: String) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        if (current.description == newDescription) return
        val updated = current.copy(description = newDescription)
        val next = _tasks.value.map { if (it.id == taskId) updated else it }
        commitLocal(next)
        pushOrQueue("saveTask", JSONObject().apply { put("task", updated.toJson()) })
    }

    fun deleteImage(taskId: String, index: Int) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        if (index !in current.images.indices) return
        val next = current.images.toMutableList().apply { removeAt(index) }
        updateTask(current.copy(images = next))
        showToast(if (s().isEn) "Photo deleted" else "Фото видалено")
    }

    init {
        try {
            ReminderManager.reconcileAll(appCtx, _tasks.value)
            runAutoArchive()
            if (storage.apiUrl.isNotBlank() && storage.token.isNotBlank()) {
                sync()
            }
        } catch (_: Throwable) {}
    }

    private fun s(): KaizenStrings = KaizenStrings(_lang.value)

    fun showToast(msg: String) {
        _toast.value = System.currentTimeMillis() to msg
    }

    fun clearToast() {
        _toast.value = null
    }

    fun clearUndo() {
        _undoAction.value = null
    }

    fun triggerCelebrate() {
        _celebrateEvent.value = System.currentTimeMillis()
    }

    fun clearCelebrate() {
        _celebrateEvent.value = null
    }

    fun setFilter(next: String) {
        _filter.value = next
        if (next in StorageManager.MAIN_FILTERS) {
            storage.lastFilter = next
        }
    }

    fun openTask(taskId: String?) {
        if (taskId != null) _statsOpen.value = false
        _openTaskId.value = taskId
    }

    fun openStats(open: Boolean) {
        if (open) _openTaskId.value = null
        _statsOpen.value = open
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

    fun ensureGroup(groupName: String) {
        val clean = groupName.trim()
        if (clean.isEmpty()) return
        val merged = (_knownGroups.value + clean).distinct()
        _knownGroups.value = merged
        storage.saveKnownGroups(merged)
    }

    fun saveSettings(url: String, token: String, dark: Boolean, newLang: String, archiveDays: Int = storage.autoArchiveDays) {
        storage.apiUrl = url
        storage.token = token
        setDarkMode(dark)
        setLang(newLang)
        setAutoArchiveDays(archiveDays)
        showToast(s().savedToast)
        sync()
    }

    private fun applySavedOrder(list: List<TaskItem>): List<TaskItem> {
        val order = storage.loadTaskOrder()
        if (order.isEmpty()) return list
        val byId = list.associateBy { it.id }
        val ordered = mutableListOf<TaskItem>()
        val used = mutableSetOf<String>()
        for (id in order) {
            val item = byId[id]
            if (item != null && used.add(id)) ordered.add(item)
        }
        for (item in list) {
            if (used.add(item.id)) ordered.add(item)
        }
        return ordered
    }

    private fun commitLocal(list: List<TaskItem>) {
        _tasks.value = list
        storage.saveTasks(list)
        val mergedGroups = (_knownGroups.value + list.map { it.displayGroup() }).distinct()
        if (mergedGroups != _knownGroups.value) {
            _knownGroups.value = mergedGroups
            storage.saveKnownGroups(mergedGroups)
        }
        ReminderManager.reconcileAll(appCtx, list)
        WidgetUpdater.refreshAll(appCtx)
    }


    private suspend fun drainQueue(url: String, token: String) {
        while (true) {
            val next = storage.peekQueue() ?: break
            val act = next.optString("action")
            val pl = next.optJSONObject("payload") ?: JSONObject()
            if (act.isNotBlank()) {
                ApiClient.post(url, token, act, pl)
            }
            storage.removeFirstFromQueue()
        }
    }

    fun sync() {
        val url = storage.apiUrl
        val token = storage.token
        if (url.isBlank() || token.isBlank()) {
            _isOffline.value = true
            return
        }
        viewModelScope.launch {
            syncMutex.withLock {
                _isSyncing.value = true
                try {
                    drainQueue(url, token)
                    if (!storage.isQueueEmpty()) {
                        return@withLock
                    }

                    val res = ApiClient.post(url, token, "getAll")
                    val dataObj = res.optJSONObject("data")
                    val arr = dataObj?.optJSONArray("tasks") ?: res.optJSONArray("tasks")
                    if (arr != null && storage.isQueueEmpty()) {
                        val loaded = (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(TaskItem::fromJson) }.distinctBy { it.id }
                        commitLocal(applySavedOrder(loaded))
                    }
                    _isOffline.value = false
                    showToast(s().syncDone)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    _isOffline.value = true
                    showToast(e.message?.take(60)?.ifBlank { s().offline } ?: s().offline)
                } finally {
                    _isSyncing.value = false
                }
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
            syncMutex.withLock {
                if (!storage.isQueueEmpty()) {
                    storage.enqueueMutation(action, payload)
                    try {
                        drainQueue(url, token)
                        _isOffline.value = false
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        _isOffline.value = true
                    }
                    return@withLock
                }
                try {
                    ApiClient.post(url, token, action, payload)
                    _isOffline.value = false
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    storage.enqueueMutation(action, payload)
                    _isOffline.value = true
                }
            }
        }
    }

    fun createTask(title: String, project: String, group: String, priority: String, due: String) {
        val cleanGroup = group.trim()
        if (cleanGroup.isNotEmpty()) ensureGroup(cleanGroup)
        val id = "t_${System.currentTimeMillis()}"
        val item = TaskItem(
            id = id,
            title = title.trim(),
            project = project.trim().ifEmpty { s().defaultProject },
            group = cleanGroup,
            status = TaskStatus.PLANNED.serverValue,
            priority = priority,
            due = due.trim(),
            remindAt = "",
            description = ""
        )
        commitLocal(listOf(item) + _tasks.value)
        pushOrQueue("saveTask", JSONObject().apply { put("task", item.toJson()) })
        showToast(if (_isOffline.value) s().offlineSaved else s().createdToast)
    }

    fun updateTask(updated: TaskItem, closeAfter: Boolean = false): Boolean {
        val prevStatus = _tasks.value.find { it.id == updated.id }?.status
        val norm = updated.copy(status = normalizeKaizenStatus(updated.status))
        if (norm.status == TaskStatus.DONE.serverValue && norm.hasIncompleteSubtasks()) {
            showToast(s().doneGuardMsg)
            return false
        }
        if (norm.status == TaskStatus.DONE.serverValue && prevStatus != TaskStatus.DONE.serverValue) {
            triggerCelebrate()
        }
        val next = _tasks.value.map { if (it.id == norm.id) norm else it }
        commitLocal(next)
        pushOrQueue("saveTask", JSONObject().apply { put("task", norm.toJson()) })
        if (closeAfter) {
            _openTaskId.value = null
            showToast(if (_isOffline.value) s().offlineSaved else s().savedToast)
        }
        return true
    }

    fun moveTaskToStatus(taskId: String, newStatus: String, showUndo: Boolean = true): Boolean {
        val current = _tasks.value.find { it.id == taskId } ?: return false
        val norm = normalizeKaizenStatus(newStatus)
        if (current.status == norm) return true
        if (norm == TaskStatus.DONE.serverValue && current.hasIncompleteSubtasks()) {
            showToast(s().doneGuardMsg)
            return false
        }
        val prev = current.status
        val updated = current.copy(status = norm)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveTask", JSONObject().apply { put("task", updated.toJson()) })
        if (norm == TaskStatus.DONE.serverValue) {
            storage.setDoneAt(taskId, System.currentTimeMillis())
            storage.recordTaskDone(taskId)
            refreshHistory()
            triggerCelebrate()
        } else if (prev == TaskStatus.DONE.serverValue && norm != TaskStatus.ARCHIVE.serverValue) {
            storage.clearDoneAt(taskId)
            storage.rollbackTaskDone(taskId)
            refreshHistory()
        }
        if (showUndo) {
            val msg = when (norm) {
                TaskStatus.DONE.serverValue -> s().movedToDone
                TaskStatus.IN_PROGRESS.serverValue -> if (prev == TaskStatus.DONE.serverValue) s().movedBack else s().movedToStatus(TaskStatus.IN_PROGRESS.serverValue)
                else -> s().movedToStatus(norm)
            }
            _undoAction.value = UndoStatusAction(System.currentTimeMillis(), taskId, prev, msg)
        }
        return true
    }

    fun moveTaskToGroup(taskId: String, newGroup: String) {
        val clean = newGroup.trim()
        val current = _tasks.value.find { it.id == taskId } ?: return
        if (current.group.trim() == clean) return
        if (clean.isNotEmpty()) ensureGroup(clean)
        val updated = current.copy(group = clean)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveTask", JSONObject().apply { put("task", updated.toJson()) })
        showToast("→ ${clean.ifEmpty { s().noGroup }}")
    }

    fun undoLastStatus() {
        val act = _undoAction.value ?: return
        _undoAction.value = null
        val current = _tasks.value.find { it.id == act.taskId } ?: return
        val restored = current.copy(status = act.prevStatus)
        commitLocal(_tasks.value.map { if (it.id == act.taskId) restored else it })
        pushOrQueue("saveTask", JSONObject().apply { put("task", restored.toJson()) })
    }

    fun deleteTask(taskId: String) {
        ReminderManager.cancel(appCtx, taskId)
        val next = _tasks.value.filterNot { it.id == taskId }
        commitLocal(next)
        pushOrQueue("deleteTask", JSONObject().apply { put("taskId", taskId) })
        if (_openTaskId.value == taskId) _openTaskId.value = null
        showToast(s().deletedToast)
    }

    fun toggleSubtask(taskId: String, subId: String, deferStatusMove: Boolean = false) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        val prevStatus = current.status
        val newSubs = current.subtasks.map {
            if (it.id == subId) it.copy(done = !it.done) else it
        }
        val allDone = newSubs.isNotEmpty() && newSubs.all { it.done }
        val newStatus = when {
            allDone && storage.autoComplete && current.status != TaskStatus.ARCHIVE.serverValue -> TaskStatus.DONE.serverValue
            !allDone && !deferStatusMove && current.status == TaskStatus.DONE.serverValue -> TaskStatus.IN_PROGRESS.serverValue
            else -> current.status
        }
        val updated = current.copy(subtasks = newSubs, status = newStatus)
        val toggledSub = newSubs.find { it.id == subId }
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        if (toggledSub != null) {
            if (toggledSub.done) storage.recordSubtaskDone(subId) else storage.rollbackSubtaskDone(subId)
        }
        if (newStatus != prevStatus) {
            if (newStatus == TaskStatus.DONE.serverValue) {
                storage.setDoneAt(taskId, System.currentTimeMillis())
                storage.recordTaskDone(taskId)
                triggerCelebrate()
                _undoAction.value = UndoStatusAction(System.currentTimeMillis(), taskId, prevStatus, s().movedToDone)
            } else if (prevStatus == TaskStatus.DONE.serverValue && newStatus == TaskStatus.IN_PROGRESS.serverValue) {
                storage.clearDoneAt(taskId)
                storage.rollbackTaskDone(taskId)
                _undoAction.value = UndoStatusAction(System.currentTimeMillis(), taskId, prevStatus, s().movedBack)
            }
        }
        refreshHistory()
        if (toggledSub != null) {
            pushOrQueue("toggleSubtask", JSONObject().apply {
                put("subtaskId", subId)
                put("done", toggledSub.done)
                put("autoComplete", if (deferStatusMove) false else storage.autoComplete)
            })
        }
    }

    fun addSubtask(taskId: String, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val current = _tasks.value.find { it.id == taskId } ?: return
        val newSub = SubtaskItem("s_${System.currentTimeMillis()}", taskId, clean, false)
        val newStatus = if (current.status == TaskStatus.DONE.serverValue) TaskStatus.IN_PROGRESS.serverValue else current.status
        val updated = current.copy(subtasks = current.subtasks + newSub, status = newStatus)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveSubtask", JSONObject().apply { put("subtask", newSub.toJson()) })
    }

    fun editSubtask(taskId: String, subId: String, newText: String) {
        val clean = newText.trim()
        if (clean.isEmpty()) return
        val current = _tasks.value.find { it.id == taskId } ?: return
        val newSubs = current.subtasks.map { if (it.id == subId) it.copy(text = clean) else it }
        val edited = newSubs.find { it.id == subId } ?: return
        val updated = current.copy(subtasks = newSubs)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveSubtask", JSONObject().apply { put("subtask", edited.toJson()) })
    }

    fun moveSubtask(taskId: String, subId: String, delta: Int) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        val list = current.subtasks.toMutableList()
        val idx = list.indexOfFirst { it.id == subId }
        val target = idx + delta
        if (idx < 0 || target !in list.indices) return
        val item = list.removeAt(idx)
        list.add(target, item)
        val updated = current.copy(subtasks = list)
        commitLocal(_tasks.value.map { if (it.id == taskId) updated else it })
        pushOrQueue("saveTask", JSONObject().apply { put("task", updated.toJson()) })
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

    fun uploadImage(taskId: String, uri: Uri, replaceIndex: Int = -1) {
        val current = _tasks.value.find { it.id == taskId } ?: return
        val url = storage.apiUrl
        val token = storage.token
        if (url.isBlank() || token.isBlank()) {
            showToast(s().offline)
            return
        }
        viewModelScope.launch {
            _isUploadingImage.value = true
            try {
                val b64 = withContext(Dispatchers.IO) {
                    val optsBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    appCtx.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, optsBounds)
                    }
                    var sample = 1
                    val maxDim = 1280
                    while ((optsBounds.outWidth / sample) > maxDim * 2 || (optsBounds.outHeight / sample) > maxDim * 2) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    val rawBmp = appCtx.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, opts)
                    } ?: return@withContext null
                    val w = rawBmp.width
                    val h = rawBmp.height
                    val scaled = if (w > maxDim || h > maxDim) {
                        val ratio = maxDim.toFloat() / maxOf(w, h).toFloat()
                        Bitmap.createScaledBitmap(rawBmp, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
                    } else rawBmp
                    val baos = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, 80, baos)
                    if (scaled !== rawBmp) rawBmp.recycle()
                    scaled.recycle()
                    Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                } ?: return@launch

                val name = "kaizendo_${System.currentTimeMillis()}.jpg"
                val res = withContext(Dispatchers.IO) {
                    ApiClient.post(url, token, "uploadImage", JSONObject().apply {
                        put("fileName", name)
                        put("mimeType", "image/jpeg")
                        put("base64Data", b64)
                    })
                }
                val imgObj = res.optJSONObject("image")
                val imgUrl = imgObj?.optString("url", "")?.ifBlank { res.optString("url", "") } ?: res.optString("url", "")
                if (imgUrl.isNotBlank()) {
                    val fresh = _tasks.value.find { it.id == taskId } ?: current
                    val newItem = ImageItem(name, imgUrl)
                    val newImgs = fresh.images.toMutableList()
                    if (replaceIndex in newImgs.indices) newImgs[replaceIndex] = newItem else newImgs.add(newItem)
                    updateTask(fresh.copy(images = newImgs))
                    showToast(s().savedToast)
                } else {
                    showToast(s().offline)
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                showToast(s().offline)
            } finally {
                _isUploadingImage.value = false
            }
        }
    }
}
