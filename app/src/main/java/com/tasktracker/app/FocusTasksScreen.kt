package com.tasktracker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Calendar

/**
 * Reusable drill-down screen for the 3 Focus tiles:
 *  - "overdue"  -> Прострочено
 *  - "today"    -> Останній день
 *  - "high"     -> Високий пріоритет
 */
@Composable
internal fun FocusTasksScreen(
    mode: String,
    tasks: List<TaskItem>,
    projectStyles: Map<String, ProjectStyle>,
    existingProjects: List<String>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onBack: () -> Unit,
    onOpenTask: (String) -> Unit,
    onOpenProject: (String) -> Unit,
    onToggleSub: (String, String) -> Unit,
    onAddSubInline: (String, String) -> Unit,
    onUpdateDue: (String, String) -> Unit,
    onUpdatePriority: (String, String) -> Unit,
    onUpdateStatus: (String, String) -> Unit,
    onUpdateProject: (String, String, ProjectStyle?) -> Unit,
    onQuickToggleDone: (TaskItem) -> Unit
) {
    val todayStr = remember {
        val cal = Calendar.getInstance()
        "%04d-%02d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    }

    val (title, accent) = when (mode) {
        "overdue" -> (if (s.isEn) "Overdue" else "Прострочено") to pal.rose
        "today" -> (if (s.isEn) "Last day" else "Останній день") to pal.amber
        else -> (if (s.isEn) "High priority" else "Високий пріоритет") to pal.indigoLight
    }

    val matched = remember(tasks, mode, todayStr) {
        tasks.filter { t ->
            t.status != TaskStatus.DONE.serverValue && t.status != TaskStatus.ARCHIVE.serverValue && when (mode) {
                "overdue" -> t.due.length >= 10 && t.due.take(10) < todayStr
                "today" -> t.due.length >= 10 && t.due.take(10) == todayStr
                else -> t.priority == "Високий"
            }
        }.distinctBy { it.id }
    }

    val expandedIds = remember { mutableStateMapOf<String, Boolean>() }
    var quickPhotoTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickDateTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickLinksTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickPrioTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickStatusTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickProjectTask by remember { mutableStateOf<TaskItem?>(null) }

    Column(
        Modifier
            .fillMaxSize()
            .background(pal.bg)
            .systemBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, null, tint = pal.textPrimary)
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = pal.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    if (s.isEn) "${matched.size} active task(s)" else "Активних задач: ${matched.size}",
                    color = accent,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (matched.isEmpty()) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(pal.card)
                            .border(1.dp, pal.border, RoundedCornerShape(18.dp))
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            if (s.isEn) "Nothing urgent here" else "Зараз тут порожньо",
                            color = pal.textSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(matched, key = { "focus:$mode:${it.id}" }) { t ->
                    val isExp = expandedIds[t.id] ?: false
                    TaskCardItem(
                        task = t,
                        expanded = isExp,
                        isDragging = false,
                        projectStyle = projectStyles[t.project],
                        showGroupChip = true,
                        pal = pal,
                        s = s,
                        onToggleExpand = { expandedIds[t.id] = !isExp },
                        onOpen = { onOpenTask(t.id) },
                        onOpenPhoto = { quickPhotoTask = t },
                        onOpenDate = { quickDateTask = t },
                        onOpenLinks = { quickLinksTask = t },
                        onOpenProject = { onOpenProject(t.project) },
                        onLongPressProject = { quickProjectTask = t },
                        onOpenPriority = { quickPrioTask = t },
                        onOpenStatus = { quickStatusTask = t },
                        onToggleSub = { sid -> onToggleSub(t.id, sid) },
                        onAddSubInline = { txt -> onAddSubInline(t.id, txt) },
                        onQuickToggleDone = { onQuickToggleDone(t) },
                        onDragStart = {},
                        onDragMove = {},
                        onDragEnd = {},
                        onDragCancel = {}
                    )
                }
            }
        }
    }

    quickPhotoTask?.let { pt ->
        StandaloneLightboxDialog(images = pt.images, onDismiss = { quickPhotoTask = null })
    }
    quickDateTask?.let { dt ->
        KaizenDateTimePickerDialog(
            initialIso = dt.due,
            dateOnly = true,
            pal = pal,
            s = s,
            onDismiss = { quickDateTask = null },
            onConfirm = { newDue -> onUpdateDue(dt.id, newDue); quickDateTask = null }
        )
    }
    quickLinksTask?.let { lt ->
        QuickLinksPopupDialog(task = lt, pal = pal, s = s, onDismiss = { quickLinksTask = null })
    }
    quickPrioTask?.let { pt ->
        QuickPriorityDialog(
            current = pt.priority,
            pal = pal,
            s = s,
            onDismiss = { quickPrioTask = null },
            onSelect = { pr -> onUpdatePriority(pt.id, pr); quickPrioTask = null }
        )
    }
    quickStatusTask?.let { st ->
        QuickStatusDialog(
            current = st.status,
            pal = pal,
            s = s,
            onDismiss = { quickStatusTask = null },
            onSelect = { ns -> onUpdateStatus(st.id, ns); quickStatusTask = null }
        )
    }
    quickProjectTask?.let { pt ->
        ProjectPickerDialog(
            currentProject = pt.project,
            existingProjects = existingProjects,
            projectStyles = projectStyles,
            pal = pal,
            s = s,
            onDismiss = { quickProjectTask = null },
            onSelect = { np, cst -> onUpdateProject(pt.id, np, cst); quickProjectTask = null }
        )
    }
}
