package com.tasktracker.app

class KaizenStrings(val lang: String) {
    val isEn: Boolean get() = lang == "en"

    val synced get() = if (isEn) "Synced" else "Синхронізовано"
    val offline get() = if (isEn) "Offline cache" else "Офлайн-кеш"
    val totalProgress get() = if (isEn) "Overall progress" else "Загальний прогрес"
    fun ofSubtasks(done: Int, total: Int) = if (isEn) "$done of $total subtasks" else "$done з $total підзадач"
    fun activeTasks(n: Int) = if (isEn) "$n active tasks" else "$n активних задач"
    val searchPh get() = if (isEn) "Search task or group..." else "Пошук задачі або групи..."
    val fActive get() = if (isEn) "Active" else "Активні"
    val fAll get() = if (isEn) "All" else "Всі"
    val fDone get() = if (isEn) "Done" else "Готово"
    val fArchive get() = if (isEn) "Archive" else "Архів"
    val noTasks get() = if (isEn) "No tasks" else "Задач немає"
    fun subtasksCount(done: Int, total: Int) = if (isEn) "$done/$total subtasks" else "$done/$total підзадач"
    val noSubtasks get() = if (isEn) "No subtasks yet" else "Підзадач ще немає"
    val noDue get() = if (isEn) "No date" else "Без дати"
    val noGroup get() = if (isEn) "No group" else "Без групи"
    val back get() = if (isEn) "Back" else "Назад"
    val saveChanges get() = if (isEn) "Save changes" else "Зберегти зміни"
    val cancel get() = if (isEn) "Cancel" else "Скасувати"
    val apply get() = if (isEn) "Set" else "Встановити"
    val titleLbl get() = if (isEn) "Task title" else "Назва задачі"
    val descLbl get() = if (isEn) "Description" else "Опис"
    val descPh get() = if (isEn) "Add context or notes..." else "Додай контекст або нотатки..."
    val statusLbl get() = if (isEn) "Status" else "Статус"
    val projectLbl get() = if (isEn) "Project" else "Проєкт"
    val groupLbl get() = if (isEn) "Group" else "Група"
    val priorityLbl get() = if (isEn) "Priority" else "Пріоритет"
    val dueLbl get() = if (isEn) "Due date" else "Дедлайн"
    val reminderLbl get() = if (isEn) "Reminder" else "Нагадування"
    val reminderOff get() = if (isEn) "Off" else "Вимкнено"
    val reset get() = if (isEn) "Clear" else "Скинути"
    val pickDt get() = if (isEn) "Pick date & time" else "Обрати дату й час"
    val quick1h get() = if (isEn) "+1h" else "+1 год"
    val quick3h get() = if (isEn) "+3h" else "+3 год"
    val quickTmr get() = if (isEn) "Tomorrow" else "Завтра"
    val subtasksLbl get() = if (isEn) "Subtasks" else "Підзадачі"
    val newSubPh get() = if (isEn) "New subtask..." else "Нова підзадача..."
    val materialsLbl get() = if (isEn) "Files & links" else "Матеріали та посилання"
    val addPhoto get() = if (isEn) "+ Photo" else "+ Фото"
    val emptyMat get() = if (isEn) "Empty — photos sync to Google Drive" else "Поки порожньо — фото зберігаються в Google Drive"
    val logsLbl get() = if (isEn) "History & notes" else "Історія та нотатки"
    val logPh get() = if (isEn) "Add a note..." else "Додати нотатку..."
    val noLogs get() = if (isEn) "No notes yet" else "Нотаток ще немає"
    val settingsTitle get() = if (isEn) "Settings" else "Налаштування"
    val urlLbl get() = if (isEn) "Google Apps Script URL" else "URL Google Apps Script"
    val tokenLbl get() = if (isEn) "Secret token" else "Секретний токен"
    val darkTheme get() = if (isEn) "Dark theme" else "Темна тема"
    val langLbl get() = if (isEn) "Language" else "Мова інтерфейсу"
    val saveShort get() = if (isEn) "Save" else "Зберегти"
    val newTaskTitle get() = if (isEn) "New task" else "Нова задача"
    val newTaskPh get() = if (isEn) "What needs to be done?" else "Що потрібно зробити?"
    val createBtn get() = if (isEn) "Create" else "Створити"
    val pickGroup get() = if (isEn) "Choose group" else "Обери групу"
    val orNewGroup get() = if (isEn) "Or create a new group" else "Або створи нову групу"
    val newGroupPh get() = if (isEn) "New group name..." else "Назва нової групи..."
    val addBtn get() = if (isEn) "Add" else "Додати"
    val delTitle get() = if (isEn) "Delete task?" else "Видалити задачу?"
    val delBtn get() = if (isEn) "Delete" else "Видалити"
    val splashTag get() = if (isEn) "Small steps • Daily progress" else "Малі кроки • Щоденний прогрес"
    val savedToast get() = if (isEn) "Changes saved" else "Зміни збережено"
    val deletedToast get() = if (isEn) "Task deleted" else "Задачу видалено"
    val createdToast get() = if (isEn) "Task created" else "Задачу створено"
    val offlineSaved get() = if (isEn) "Saved offline" else "Збережено офлайн"
    val syncDone get() = if (isEn) "Synced with Google Sheet" else "Синхронізовано з Google Таблицею"

    val months get() = if (isEn)
        listOf("January","February","March","April","May","June","July","August","September","October","November","December")
    else
        listOf("Січень","Лютий","Березень","Квітень","Травень","Червень","Липень","Серпень","Вересень","Жовтень","Листопад","Грудень")

    val monthsShort get() = if (isEn)
        listOf("Jan","Feb","Mar","Apr","May","Jun","Jul","Aug","Sep","Oct","Nov","Dec")
    else
        listOf("січ.","лют.","бер.","квіт.","трав.","черв.","лип.","серп.","вер.","жовт.","лист.","груд.")

    val weekdays get() = if (isEn)
        listOf("Mo","Tu","We","Th","Fr","Sa","Su")
    else
        listOf("Пн","Вт","Ср","Чт","Пт","Сб","Нд")

    fun formatDateOnly(iso: String): String {
        if (!iso.contains("-")) return iso.ifBlank { noDue }
        val parts = iso.split("-")
        if (parts.size != 3) return iso
        val y = parts[0].toIntOrNull() ?: return iso
        val m = parts[1].toIntOrNull() ?: return iso
        val d = parts[2].toIntOrNull() ?: return iso
        if (m !in 1..12) return iso
        return "$d ${monthsShort[m - 1]} $y"
    }

    fun formatDateTime(iso: String): String {
        if (!iso.contains("T")) return iso
        val dp = iso.substringBefore("T")
        val tp = iso.substringAfter("T").take(5)
        return "${formatDateOnly(dp)} • $tp"
    }
}
