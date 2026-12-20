package com.tasktracker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun ProjectDetailScreen(
    projectName: String,
    tasks: List<TaskItem>,
    projectStyles: Map<String, ProjectStyle>,
    existingProjects: List<String>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onBack: () -> Unit,
    onSaveStyle: (String, ProjectStyle) -> Unit,
    onOpenNewForProject: (String) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleSub: (String, String) -> Unit,
    onAddSubInline: (String, String) -> Unit,
    onUpdateDue: (String, String) -> Unit,
    onUpdatePriority: (String, String) -> Unit,
    onUpdateStatus: (String, String) -> Unit,
    onUpdateProject: (String, String, ProjectStyle?) -> Unit,
    onQuickToggleDone: (TaskItem) -> Unit
) {
    val style = projectStyles[projectName] ?: ProjectStyle()
    val accent = parseHexColor(style.colorHex, pal.indigoLight)
    val projTasks = remember(tasks, projectName) {
        tasks.filter { it.project.equals(projectName, ignoreCase = true) && it.status != TaskStatus.ARCHIVE.serverValue }
    }
    val gp = remember(projTasks) { computeGlobalProgress(projTasks) }
    val todayStr = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    val overdueCount = remember(projTasks, todayStr) {
        projTasks.count { it.status != TaskStatus.DONE.serverValue && it.due.length >= 10 && it.due.take(10) < todayStr }
    }

    var filterMode by remember { mutableStateOf("all") } // all | active | done
    val shownTasks = remember(projTasks, filterMode) {
        when (filterMode) {
            "active" -> projTasks.filter { it.status != TaskStatus.DONE.serverValue }
            "done" -> projTasks.filter { it.status == TaskStatus.DONE.serverValue }
            else -> projTasks
        }.distinctBy { it.id }
    }

    val expandedIds = remember { mutableStateMapOf<String, Boolean>() }
    var showStyleDialog by remember { mutableStateOf(false) }
    var quickPhotoTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickDateTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickLinksTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickPrioTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickStatusTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickProjectTask by remember { mutableStateOf<TaskItem?>(null) }

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        Column(Modifier.fillMaxSize().systemBarsPadding()) {
            // Top Bar
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, null, tint = pal.textPrimary)
                }
                Text(
                    if (s.isEn) "PROJECT" else "ПРОЄКТ",
                    color = pal.textSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = { showStyleDialog = true }) {
                        Icon(Icons.Rounded.Palette, null, tint = accent, modifier = Modifier.size(21.dp))
                    }
                    IconButton(onClick = { onOpenNewForProject(projectName) }) {
                        Icon(Icons.Rounded.Add, null, tint = pal.textPrimary, modifier = Modifier.size(22.dp))
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Hero Header
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(accent.copy(alpha = 0.16f), pal.card)
                                )
                            )
                            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(22.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(accent.copy(alpha = 0.18f))
                                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(15.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                ProjectVectorIcon(style.iconKey, accent, size = 24.dp)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(projectName, color = pal.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                if (style.goal.isNotBlank()) {
                                    Text(style.goal, color = pal.textSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Text("${gp.pct}%", color = accent, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                        }

                        // Progress Bar
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(pal.border.copy(alpha = 0.55f))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((gp.pct / 100f).coerceIn(0f, 1f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ProjectMiniStat(
                                label = if (s.isEn) "Active" else "Активні",
                                value = "${gp.activeTasks}",
                                color = accent,
                                pal = pal,
                                modifier = Modifier.weight(1f)
                            )
                            ProjectMiniStat(
                                label = if (s.isEn) "Done" else "Готово",
                                value = "${gp.doneTasks}",
                                color = pal.emerald,
                                pal = pal,
                                modifier = Modifier.weight(1f)
                            )
                            ProjectMiniStat(
                                label = if (s.isEn) "Overdue" else "Прострочено",
                                value = "$overdueCount",
                                color = if (overdueCount > 0) pal.rose else pal.textSecondary,
                                pal = pal,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Filter tabs
                item {
                    val tabs = listOf(
                        "all" to (if (s.isEn) "All (${projTasks.size})" else "Усі (${projTasks.size})"),
                        "active" to (if (s.isEn) "Active (${gp.activeTasks})" else "Активні (${gp.activeTasks})"),
                        "done" to (if (s.isEn) "Done (${gp.doneTasks})" else "Готово (${gp.doneTasks})")
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        tabs.forEach { (id, lbl) ->
                            val selected = filterMode == id
                            Box(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) accent.copy(alpha = 0.20f) else pal.card)
                                    .border(1.dp, if (selected) accent.copy(alpha = 0.55f) else pal.border, RoundedCornerShape(12.dp))
                                    .clickable { filterMode = id }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (selected) accent else pal.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (shownTasks.isEmpty()) {
                    item {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(pal.card)
                                .border(1.dp, pal.border, RoundedCornerShape(18.dp))
                                .padding(vertical = 28.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                if (s.isEn) "No tasks in this filter" else "Немає задач у цьому фільтрі",
                                color = pal.textSecondary,
                                fontSize = 13.sp
                            )
                        }
                    }
                } else {
                    items(shownTasks, key = { "proj:${it.id}" }) { t ->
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
                            onOpenProject = { /* Already on this project */ },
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
    }

    if (showStyleDialog) {
        ProjectStyleEditorDialog(
            projectName = projectName,
            initialStyle = style,
            pal = pal,
            s = s,
            onDismiss = { showStyleDialog = false },
            onSave = { st ->
                onSaveStyle(projectName, st)
                showStyleDialog = false
            }
        )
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
            onConfirm = { newDue ->
                onUpdateDue(dt.id, newDue)
                quickDateTask = null
            }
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

@Composable
private fun ProjectMiniStat(
    label: String,
    value: String,
    color: Color,
    pal: KaizenPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(pal.bg.copy(alpha = 0.45f))
            .border(1.dp, pal.border.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(value, color = color, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = pal.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
