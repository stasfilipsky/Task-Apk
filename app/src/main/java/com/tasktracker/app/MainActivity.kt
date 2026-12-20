package com.tasktracker.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.IntOffset
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : ComponentActivity() {
    private val vm: TaskViewModel by viewModels()
    private val pendingOpenNew = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val appCtxForCrash = applicationContext
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            try {
                val sw = java.io.StringWriter()
                e.printStackTrace(java.io.PrintWriter(sw))
                val txt = sw.toString().take(3500)
                StorageManager.writeCrashFile(appCtxForCrash, txt)
                StorageManager(appCtxForCrash).lastCrashLog = txt.take(2000)
            } catch (_: Throwable) {}
            prevHandler?.uncaughtException(t, e)
        }
        super.onCreate(savedInstanceState)

        // Native Safe-Mode Crash Screen: runs BEFORE TaskViewModel & Compose!
        val crashDump = StorageManager.readCrashFile(this).ifBlank {
            try { StorageManager(this).lastCrashLog } catch (_: Throwable) { "" }
        }
        if (crashDump.isNotBlank()) {
            showNativeCrashScreen(crashDump)
            return
        }

        handleIntent(intent)

        setContent {
            val darkMode by vm.darkMode.collectAsState()
            val view = LocalView.current
            val pal = kaizenPalette(darkMode)

            SideEffect {
                window.statusBarColor = pal.bg.toArgb()
                window.navigationBarColor = pal.bg.toArgb()
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkMode
                controller.isAppearanceLightNavigationBars = !darkMode
            }

            MaterialTheme(
                colorScheme = if (darkMode) {
                    darkColorScheme(
                        background = pal.bg,
                        surface = pal.card,
                        primary = pal.indigo,
                        onPrimary = Color.White,
                        onBackground = pal.textPrimary,
                        onSurface = pal.textPrimary
                    )
                } else {
                    lightColorScheme(
                        background = pal.bg,
                        surface = pal.card,
                        primary = pal.indigo,
                        onPrimary = Color.White,
                        onBackground = pal.textPrimary,
                        onSurface = pal.textPrimary
                    )
                }
            ) {
                KaizenRoot(vm = vm, openNewFlag = pendingOpenNew)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val taskId = intent?.getStringExtra(ReminderManager.EXTRA_TASK_ID)
        if (!taskId.isNullOrBlank()) {
            vm.openTask(taskId)
        }
        if (intent?.getBooleanExtra("open_new_task", false) == true) {
            pendingOpenNew.value = true
        }
    }

    private fun showNativeCrashScreen(crashText: String) {
        val pad = (18 * resources.displayMetrics.density).toInt()
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.parseColor("#0B1120"))
            setPadding(pad, pad * 2, pad, pad)
        }
        val title = android.widget.TextView(this).apply {
            text = "KaizenDO — Лог попередньої помилки"
            setTextColor(android.graphics.Color.WHITE)
            textSize = 18f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, pad / 2)
        }
        val scroll = android.widget.ScrollView(this).apply {
            layoutParams = android.widget.LinearLayout.LayoutParams(
                android.widget.LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setBackgroundColor(android.graphics.Color.parseColor("#0F172A"))
            setPadding(pad / 2, pad / 2, pad / 2, pad / 2)
        }
        val body = android.widget.TextView(this).apply {
            text = crashText
            setTextColor(android.graphics.Color.parseColor("#FCA5A5"))
            textSize = 11f
            typeface = android.graphics.Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        scroll.addView(body)

        val btnCopy = android.widget.Button(this).apply {
            text = "Скопіювати лог"
            setOnClickListener {
                val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("KaizenDO Crash", crashText))
                android.widget.Toast.makeText(this@MainActivity, "Скопійовано", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
        val btnRetry = android.widget.Button(this).apply {
            text = "Спробувати запустити"
            setOnClickListener {
                StorageManager.clearCrashFile(this@MainActivity)
                try { StorageManager(this@MainActivity).lastCrashLog = "" } catch (_: Throwable) {}
                recreate()
            }
        }
        val btnClear = android.widget.Button(this).apply {
            text = "Очистити локальний кеш і запустити"
            setOnClickListener {
                StorageManager.clearCrashFile(this@MainActivity)
                try { StorageManager(this@MainActivity).clearCachedTasksOnly() } catch (_: Throwable) {}
                recreate()
            }
        }
        root.addView(title)
        root.addView(scroll)
        root.addView(btnCopy)
        root.addView(btnRetry)
        root.addView(btnClear)
        setContentView(root)
    }
}

@Composable
private fun KaizenRoot(vm: TaskViewModel, openNewFlag: MutableState<Boolean>) {
    val tasks by vm.tasks.collectAsState()
    val knownGroups by vm.knownGroups.collectAsState()
    val isSyncing by vm.isSyncing.collectAsState()
    val isOffline by vm.isOffline.collectAsState()
    val darkMode by vm.darkMode.collectAsState()
    val lang by vm.lang.collectAsState()
    val groupBy by vm.groupBy.collectAsState()
    val filter by vm.filter.collectAsState()
    val openTaskId by vm.openTaskId.collectAsState()
    val statsOpen by vm.statsOpen.collectAsState()
    val collapsedGroupsSet by vm.collapsedGroups.collectAsState()
    val isUploadingImage by vm.isUploadingImage.collectAsState()
    val toast by vm.toast.collectAsState()
    val undoAction by vm.undoAction.collectAsState()
    val celebrateEvent by vm.celebrateEvent.collectAsState()
    val completionHistory by vm.completionHistory.collectAsState()
    val autoArchiveDays by vm.autoArchiveDays.collectAsState()
    val openProjectName by vm.openProjectName.collectAsState()
    val focusMode by vm.focusMode.collectAsState()
    val projectStyles by vm.projectStyles.collectAsState()

    val pal = kaizenPalette(darkMode)
    val s = KaizenStrings(lang)

    var showSplash by remember { mutableStateOf(!vm.hasShownSplash) }
    var showNewDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var deleteConfirmTask by remember { mutableStateOf<TaskItem?>(null) }
    var completeConfirmTask by remember { mutableStateOf<TaskItem?>(null) }
    var newTaskPrefillGroup by remember { mutableStateOf<String?>(null) }
    var openLightboxIdx by remember { mutableStateOf(-1) }
    var lastBackPressAt by remember { mutableStateOf(0L) }
    val rootContext = LocalContext.current

    LaunchedEffect(openNewFlag.value) {
        if (openNewFlag.value) {
            newTaskPrefillGroup = null
            showNewDialog = true
            openNewFlag.value = false
        }
    }

    LaunchedEffect(Unit) {
        if (!vm.hasShownSplash) {
            delay(1750)
            vm.hasShownSplash = true
            showSplash = false
        }
    }

    LaunchedEffect(toast?.first) {
        if (toast != null) {
            delay(2300)
            vm.clearToast()
        }
    }

    LaunchedEffect(undoAction?.id) {
        if (undoAction != null) {
            delay(5000)
            vm.clearUndo()
        }
    }

    LaunchedEffect(celebrateEvent) {
        if (celebrateEvent != null) {
            delay(1350)
            vm.clearCelebrate()
        }
    }

    // Proper Android system Back button / gesture handling + double-back to exit
    BackHandler(enabled = true) {
        when {
            completeConfirmTask != null -> completeConfirmTask = null
            deleteConfirmTask != null -> deleteConfirmTask = null
            showSettingsDialog -> showSettingsDialog = false
            showNewDialog -> { showNewDialog = false; newTaskPrefillGroup = null }
            openTaskId != null -> { openLightboxIdx = -1; vm.openTask(null) }
            openProjectName != null -> vm.openProject(null)
            focusMode != null -> vm.openFocus(null)
            statsOpen -> vm.openStats(false)
            filter == "archive" -> vm.setFilter(vm.storage.lastFilter)
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastBackPressAt < 2000L) {
                    (rootContext as? ComponentActivity)?.finish()
                } else {
                    lastBackPressAt = now
                    vm.showToast(s.pressBackAgainToExit)
                }
            }
        }
    }

    val groupCounts = remember(tasks, knownGroups, s.noGroup) {
        val map = linkedMapOf<String, Int>()
        knownGroups.forEach { if (it.isNotBlank()) map[it] = 0 }
        tasks.forEach { t ->
            val g = t.displayGroup(s.noGroup)
            map[g] = (map[g] ?: 0) + 1
        }
        map
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg)
    ) {
        val openTask = remember(tasks, openTaskId) {
            tasks.find { it.id == openTaskId }
        }
        val allExistingProjects = remember(tasks, projectStyles) {
            (tasks.map { it.project } + projectStyles.keys).map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        }
        val screenKey = when {
            openTask != null -> "detail:${openTask.id}"
            openProjectName != null -> "project:${openProjectName}"
            focusMode != null -> "focus:${focusMode}"
            statsOpen -> "stats"
            else -> "main"
        }

        AnimatedContent(
            targetState = screenKey,
            transitionSpec = {
                val slideSpec = tween<IntOffset>(durationMillis = 220, easing = FastOutSlowInEasing)
                if (targetState != "main") {
                    (slideInHorizontally(slideSpec) { it / 4 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(slideSpec) { -it / 8 } + fadeOut(tween(160)))
                } else {
                    (slideInHorizontally(slideSpec) { -it / 8 } + fadeIn(tween(200))) togetherWith
                        (slideOutHorizontally(slideSpec) { it / 3 } + fadeOut(tween(180)))
                }
            },
            label = "screen_transition"
        ) { key ->
            when {
                key.startsWith("project:") && openProjectName != null -> {
                    val pName = openProjectName ?: ""
                    ProjectDetailScreen(
                        projectName = pName,
                        tasks = tasks,
                        projectStyles = projectStyles,
                        existingProjects = allExistingProjects,
                        pal = pal,
                        s = s,
                        onBack = { vm.openProject(null) },
                        onSaveStyle = { nm, st -> vm.saveProjectStyle(nm, st) },
                        onOpenNewForProject = { _ ->
                            newTaskPrefillGroup = null
                            showNewDialog = true
                        },
                        onOpenTask = { tid -> openLightboxIdx = -1; vm.openTask(tid) },
                        onToggleSub = { tid, sid -> vm.toggleSubtask(tid, sid) },
                        onAddSubInline = { tid, txt -> vm.addSubtask(tid, txt) },
                        onUpdateDue = { tid, due -> vm.updateTaskDue(tid, due) },
                        onUpdatePriority = { tid, pr -> vm.updateTaskPriority(tid, pr) },
                        onUpdateStatus = { tid, ns ->
                            val t = tasks.find { it.id == tid }
                            if (t != null && ns == TaskStatus.DONE.serverValue && t.subtasks.isEmpty() && t.status != TaskStatus.DONE.serverValue) {
                                completeConfirmTask = t
                            } else {
                                vm.moveTaskToStatus(tid, ns, showUndo = true)
                            }
                        },
                        onUpdateProject = { tid, np, cst -> vm.updateTaskProject(tid, np, cst) },
                        onQuickToggleDone = { t ->
                            if (t.status == TaskStatus.DONE.serverValue) {
                                vm.moveTaskToStatus(t.id, TaskStatus.IN_PROGRESS.serverValue, showUndo = true)
                            } else if (t.subtasks.isEmpty()) {
                                completeConfirmTask = t
                            } else if (t.hasIncompleteSubtasks()) {
                                vm.showToast(s.doneGuardMsg)
                            } else {
                                vm.moveTaskToStatus(t.id, TaskStatus.DONE.serverValue, showUndo = true)
                            }
                        }
                    )
                }
                key.startsWith("focus:") && focusMode != null -> {
                    val fMode = focusMode ?: "today"
                    FocusTasksScreen(
                        mode = fMode,
                        tasks = tasks,
                        projectStyles = projectStyles,
                        existingProjects = allExistingProjects,
                        pal = pal,
                        s = s,
                        onBack = { vm.openFocus(null) },
                        onOpenTask = { tid -> openLightboxIdx = -1; vm.openTask(tid) },
                        onOpenProject = { pn -> vm.openProject(pn) },
                        onToggleSub = { tid, sid -> vm.toggleSubtask(tid, sid) },
                        onAddSubInline = { tid, txt -> vm.addSubtask(tid, txt) },
                        onUpdateDue = { tid, due -> vm.updateTaskDue(tid, due) },
                        onUpdatePriority = { tid, pr -> vm.updateTaskPriority(tid, pr) },
                        onUpdateStatus = { tid, ns ->
                            val t = tasks.find { it.id == tid }
                            if (t != null && ns == TaskStatus.DONE.serverValue && t.subtasks.isEmpty() && t.status != TaskStatus.DONE.serverValue) {
                                completeConfirmTask = t
                            } else {
                                vm.moveTaskToStatus(tid, ns, showUndo = true)
                            }
                        },
                        onUpdateProject = { tid, np, cst -> vm.updateTaskProject(tid, np, cst) },
                        onQuickToggleDone = { t ->
                            if (t.status == TaskStatus.DONE.serverValue) {
                                vm.moveTaskToStatus(t.id, TaskStatus.IN_PROGRESS.serverValue, showUndo = true)
                            } else if (t.subtasks.isEmpty()) {
                                completeConfirmTask = t
                            } else if (t.hasIncompleteSubtasks()) {
                                vm.showToast(s.doneGuardMsg)
                            } else {
                                vm.moveTaskToStatus(t.id, TaskStatus.DONE.serverValue, showUndo = true)
                            }
                        }
                    )
                }
                key == "stats" -> {
                    ProgressStatsScreen(
                        tasks = tasks,
                        knownGroups = knownGroups,
                        completionHistory = completionHistory,
                        autoArchiveDays = autoArchiveDays,
                        pal = pal,
                        s = s,
                        onBack = { vm.openStats(false) },
                        onOpenFocus = { mode -> vm.openFocus(mode) },
                        onSetAutoArchiveDays = { vm.setAutoArchiveDays(it) },
                        onArchiveAllDone = { vm.archiveAllDone() },
                        onOpenTask = { tid -> openLightboxIdx = -1; vm.openTask(tid) },
                        onRestoreTask = { tid -> vm.restoreFromArchive(tid) }
                    )
                }
                key.startsWith("detail:") && openTask != null -> {
                    TaskDetailScreen(
                        task = openTask,
                        groupCounts = groupCounts,
                        pal = pal,
                        s = s,
                        onBack = { openLightboxIdx = -1; vm.openTask(null) },
                        onSave = { updated ->
                            vm.updateTask(updated, closeAfter = true)
                        },
                        onDeleteAsk = { deleteConfirmTask = openTask },
                        onToggleSub = { subId -> vm.toggleSubtask(openTask.id, subId) },
                        onAddSub = { txt -> vm.addSubtask(openTask.id, txt) },
                        onEditSub = { subId, txt -> vm.editSubtask(openTask.id, subId, txt) },
                        onMoveSub = { subId, delta -> vm.moveSubtask(openTask.id, subId, delta) },
                        onDeleteSub = { subId -> vm.deleteSubtask(openTask.id, subId) },
                        onAddLog = { note -> vm.addLog(openTask.id, note) },
                        isUploadingImage = isUploadingImage,
                        onUploadImage = { uri, replaceIdx -> vm.uploadImage(openTask.id, uri, replaceIdx) },
                        onDeleteImage = { idx -> vm.deleteImage(openTask.id, idx) },
                        onAutoSaveDescription = { desc -> vm.updateDescription(openTask.id, desc) },
                        onShowToast = { msg -> vm.showToast(msg) },
                        initialLightboxIdx = openLightboxIdx,
                        existingProjects = allExistingProjects,
                        projectStyles = projectStyles,
                        onSaveProjectStyle = { nm, st -> vm.saveProjectStyle(nm, st) }
                    )
                }
                else -> {
                    MainTasksScreen(
                        tasks = tasks,
                        knownGroups = knownGroups,
                        collapsedGroups = collapsedGroupsSet,
                        filter = filter,
                        isSyncing = isSyncing,
                        isOffline = isOffline,
                        groupBy = true,
                        projectStyles = projectStyles,
                        pal = pal,
                        s = s,
                        actions = MainTasksActions(
                            onToggleGroupCollapsed = { g -> vm.toggleGroupCollapsed(g) },
                            onFilterChange = { vm.setFilter(it) },
                            onToggleGroupBy = { },
                            onSync = { vm.sync() },
                            onOpenSettings = { showSettingsDialog = true },
                            onOpenStats = { vm.openStats(true) },
                            onOpenNew = { prefill ->
                                newTaskPrefillGroup = prefill
                                showNewDialog = true
                            },
                            onOpenTask = { openLightboxIdx = -1; vm.openTask(it) },
                            onOpenProject = { pn -> vm.openProject(pn) },
                            onUpdatePriority = { tid, pr -> vm.updateTaskPriority(tid, pr) },
                            onUpdateProject = { tid, np, cst -> vm.updateTaskProject(tid, np, cst) },
                            onToggleSub = { tid, sid, deferMove -> vm.toggleSubtask(tid, sid, deferStatusMove = deferMove) },
                            onAddSubtaskInline = { tid, txt -> vm.addSubtask(tid, txt) },
                            onUpdateDue = { tid, due -> vm.updateTaskDue(tid, due) },
                            onFlushDeferredDone = { ids -> vm.flushDeferredDoneTasks(ids) },
                            onQuickToggleDone = { t ->
                                if (t.status == TaskStatus.DONE.serverValue) {
                                    vm.moveTaskToStatus(t.id, TaskStatus.IN_PROGRESS.serverValue, showUndo = true)
                                } else if (t.subtasks.isEmpty()) {
                                    completeConfirmTask = t
                                } else if (t.hasIncompleteSubtasks()) {
                                    vm.showToast(s.doneGuardMsg)
                                } else {
                                    vm.moveTaskToStatus(t.id, TaskStatus.DONE.serverValue, showUndo = true)
                                }
                            },
                            onDropToStatus = { taskId, targetStatus ->
                                val t = tasks.find { it.id == taskId }
                                if (t != null) {
                                    if (targetStatus == TaskStatus.DONE.serverValue && t.subtasks.isEmpty() && t.status != TaskStatus.DONE.serverValue) {
                                        completeConfirmTask = t
                                    } else {
                                        vm.moveTaskToStatus(taskId, targetStatus, showUndo = true)
                                    }
                                }
                            },
                            onDropToGroup = { taskId, targetGroup ->
                                vm.moveTaskToGroup(taskId, targetGroup)
                            },
                            onReorderTask = { srcId, tgtId, insertBefore ->
                                vm.reorderTask(srcId, tgtId, insertBefore)
                            },
                            onReorderGroups = { fromG, toG, insertBefore ->
                                vm.reorderGroups(fromG, toG, insertBefore)
                            }
                        )
                    )
                }
            }
        }

        // Undo Banner (5 seconds)
        AnimatedVisibility(
            visible = undoAction != null,
            enter = slideInVertically(tween(220)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            undoAction?.let { act ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0F172A).copy(alpha = 0.96f))
                        .border(1.dp, pal.indigoLight.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(act.message, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                    Text(
                        s.undoBtn,
                        color = pal.indigoLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { vm.undoLastStatus() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Animated Toast Pill
        AnimatedVisibility(
            visible = toast != null && undoAction == null,
            enter = slideInVertically(tween(220)) { it } + fadeIn(tween(200)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF020617).copy(alpha = 0.94f))
                    .border(1.dp, pal.border, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(toast?.second ?: "", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }

        // Custom Styled Dialogs
        if (showNewDialog) {
            KaizenNewTaskDialog(
                groupCounts = groupCounts,
                pal = pal,
                s = s,
                onDismiss = {
                    showNewDialog = false
                    newTaskPrefillGroup = null
                },
                onCreate = { title, proj, grp, prio, due ->
                    val finalGrp = grp.ifBlank { newTaskPrefillGroup.orEmpty() }
                    vm.createTask(title, proj, finalGrp, prio, due)
                    showNewDialog = false
                    newTaskPrefillGroup = null
                }
            )
        }

        if (showSettingsDialog) {
            KaizenSettingsDialog(
                initialUrl = vm.storage.apiUrl,
                initialToken = vm.storage.token,
                initialDark = darkMode,
                initialLang = lang,
                initialAutoArchiveDays = autoArchiveDays,
                onDismiss = { showSettingsDialog = false },
                onSave = { url, tok, dk, lg, archDays ->
                    vm.saveSettings(url, tok, dk, lg, archDays)
                    showSettingsDialog = false
                }
            )
        }

        deleteConfirmTask?.let { t ->
            KaizenDeleteDialog(
                taskTitle = t.title,
                pal = pal,
                s = s,
                onDismiss = { deleteConfirmTask = null },
                onConfirm = {
                    vm.deleteTask(t.id)
                    deleteConfirmTask = null
                }
            )
        }

        completeConfirmTask?.let { t ->
            CompleteConfirmDialog(
                taskTitle = t.title,
                pal = pal,
                s = s,
                onDismiss = { completeConfirmTask = null },
                onConfirm = {
                    vm.moveTaskToStatus(t.id, TaskStatus.DONE.serverValue, showUndo = true)
                    completeConfirmTask = null
                }
            )
        }

        // Confetti / Salute Celebration Overlay
        celebrateEvent?.let { seed ->
            ConfettiOverlay(seed = seed)
        }

        // Clean Animated Splash Screen Overlay
        AnimatedVisibility(
            visible = showSplash,
            exit = fadeOut(tween(340)) + scaleOut(tween(340), targetScale = 1.04f)
        ) {
            KaizenSplashScreen(pal = pal, s = s)
        }
    }
}

