package com.tasktracker.app

import org.json.JSONArray
import org.json.JSONObject

const val DEFAULT_PROJECT_NAME = "Робота"
const val DEFAULT_NO_GROUP = "Без групи"

enum class TaskStatus(val serverValue: String) {
    PLANNED("В планах"),
    IN_PROGRESS("В роботі"),
    DONE("Готово"),
    ARCHIVE("Архів");

    companion object {
        fun fromServer(raw: String?): TaskStatus = when (raw?.trim().orEmpty()) {
            IN_PROGRESS.serverValue -> IN_PROGRESS
            DONE.serverValue -> DONE
            ARCHIVE.serverValue -> ARCHIVE
            PLANNED.serverValue, "До виконання", "На паузі", "" -> PLANNED
            else -> PLANNED
        }
    }
}

fun normalizeKaizenStatus(raw: String?): String = TaskStatus.fromServer(raw).serverValue

data class SubtaskItem(
    val id: String,
    val taskId: String,
    val text: String,
    val done: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("task_id", taskId)
        put("text", text)
        put("done", done)
    }

    companion object {
        fun fromJson(obj: JSONObject) = SubtaskItem(
            id = obj.optString("id"),
            taskId = obj.optString("task_id"),
            text = obj.optString("text"),
            done = obj.optBoolean("done", false)
        )
    }
}

data class LinkItem(
    val label: String,
    val url: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("label", label)
        put("url", url)
    }

    companion object {
        fun fromJson(obj: JSONObject) = LinkItem(
            label = obj.optString("label"),
            url = obj.optString("url")
        )
    }
}

data class ImageItem(
    val name: String,
    val url: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("url", url)
    }

    companion object {
        fun fromJson(obj: JSONObject) = ImageItem(
            name = obj.optString("name"),
            url = obj.optString("url")
        )
    }
}

data class LogItem(
    val id: String,
    val taskId: String,
    val timestamp: String,
    val author: String,
    val note: String
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("task_id", taskId)
        put("timestamp", timestamp)
        put("author", author)
        put("note", note)
    }

    companion object {
        fun fromJson(obj: JSONObject) = LogItem(
            id = obj.optString("id"),
            taskId = obj.optString("task_id"),
            timestamp = obj.optString("timestamp"),
            author = obj.optString("author"),
            note = obj.optString("note")
        )
    }
}

data class TaskItem(
    val id: String,
    val title: String,
    val project: String,
    val group: String = "",
    val status: String,
    val priority: String,
    val due: String,
    val remindAt: String = "",
    val description: String,
    val links: List<LinkItem> = emptyList(),
    val images: List<ImageItem> = emptyList(),
    val subtasks: List<SubtaskItem> = emptyList(),
    val logs: List<LogItem> = emptyList()
) {
    fun progressPercent(): Int {
        if (subtasks.isEmpty()) return if (status == TaskStatus.DONE.serverValue) 100 else 0
        val done = subtasks.count { it.done }
        return ((done.toFloat() / subtasks.size) * 100).toInt()
    }

    fun hasIncompleteSubtasks(): Boolean = subtasks.isNotEmpty() && subtasks.any { !it.done }

    fun displayGroup(noGroupLabel: String = DEFAULT_NO_GROUP): String =
        group.trim().ifEmpty { noGroupLabel }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("project", project)
        put("group", group)
        put("status", status)
        put("priority", priority)
        put("due", due)
        put("remind_at", remindAt)
        put("description", description)
        put("links", JSONArray(links.map { it.toJson() }))
        put("images", JSONArray(images.map { it.toJson() }))
        put("subtasks", JSONArray(subtasks.map { it.toJson() }))
        put("logs", JSONArray(logs.map { it.toJson() }))
    }

    companion object {
        fun fromJson(obj: JSONObject): TaskItem {
            val linksArr = obj.optJSONArray("links") ?: JSONArray()
            val imagesArr = obj.optJSONArray("images") ?: JSONArray()
            val subsArr = obj.optJSONArray("subtasks") ?: JSONArray()
            val logsArr = obj.optJSONArray("logs") ?: JSONArray()
            val rem = obj.optString("remind_at", "").ifEmpty { obj.optString("remindAt", "") }

            return TaskItem(
                id = obj.optString("id"),
                title = obj.optString("title"),
                project = obj.optString("project", DEFAULT_PROJECT_NAME),
                group = obj.optString("group", ""),
                status = normalizeKaizenStatus(obj.optString("status", TaskStatus.PLANNED.serverValue)),
                priority = obj.optString("priority", "Середній"),
                due = obj.optString("due"),
                remindAt = rem,
                description = obj.optString("description"),
                links = (0 until linksArr.length()).mapNotNull { linksArr.optJSONObject(it)?.let(LinkItem::fromJson) },
                images = (0 until imagesArr.length()).mapNotNull { imagesArr.optJSONObject(it)?.let(ImageItem::fromJson) },
                subtasks = (0 until subsArr.length()).mapNotNull { subsArr.optJSONObject(it)?.let(SubtaskItem::fromJson) },
                logs = (0 until logsArr.length()).mapNotNull { logsArr.optJSONObject(it)?.let(LogItem::fromJson) }
            )
        }
    }
}

data class GlobalProgressStats(
    val doneSteps: Int,
    val totalSteps: Int,
    val doneTasks: Int,
    val totalTasks: Int,
    val activeTasks: Int,
    val pct: Int,
    val isAllDone: Boolean
)

fun computeGlobalProgress(tasks: List<TaskItem>): GlobalProgressStats {
    val nonArch = tasks.filter { it.status != TaskStatus.ARCHIVE.serverValue }
    var doneSteps = 0
    var totalSteps = 0
    var doneTasks = 0
    var activeTasks = 0
    for (t in nonArch) {
        val isTaskDone = t.status == TaskStatus.DONE.serverValue
        if (isTaskDone) doneTasks++ else activeTasks++
        if (t.subtasks.isEmpty()) {
            totalSteps += 1
            if (isTaskDone) doneSteps += 1
        } else {
            totalSteps += t.subtasks.size
            doneSteps += t.subtasks.count { it.done }
        }
    }
    val pct = if (totalSteps == 0) 0 else ((doneSteps.toFloat() / totalSteps) * 100).toInt().coerceIn(0, 100)
    val isAllDone = nonArch.isNotEmpty() && activeTasks == 0 && doneSteps == totalSteps
    return GlobalProgressStats(doneSteps, totalSteps, doneTasks, nonArch.size, activeTasks, pct, isAllDone)
}

data class DayCompletion(
    val tasks: Int = 0,
    val subtasks: Int = 0
)

data class ProjectStyle(
    val colorHex: String = "#818CF8",
    val iconKey: String = "target",
    val goal: String = ""
)
