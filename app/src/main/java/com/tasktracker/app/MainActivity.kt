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
        super.onCreate(savedInstanceState)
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

    val pal = kaizenPalette(darkMode)
    val s = KaizenStrings(lang)

    var showSplash by remember { mutableStateOf(true) }
    var showNewDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var deleteConfirmTask by remember { mutableStateOf<TaskItem?>(null) }
    var completeConfirmTask by remember { mutableStateOf<TaskItem?>(null) }
    var newTaskPrefillGroup by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openNewFlag.value) {
        if (openNewFlag.value) {
            newTaskPrefillGroup = null
            showNewDialog = true
            openNewFlag.value = false
        }
    }

    LaunchedEffect(Unit) {
        delay(1750)
        showSplash = false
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

    // Proper Android system Back button / gesture handling
    BackHandler(
        enabled = showNewDialog || showSettingsDialog || deleteConfirmTask != null ||
            completeConfirmTask != null || statsOpen || openTaskId != null || filter == "archive"
    ) {
        when {
            completeConfirmTask != null -> completeConfirmTask = null
            deleteConfirmTask != null -> deleteConfirmTask = null
            showSettingsDialog -> showSettingsDialog = false
            showNewDialog -> { showNewDialog = false; newTaskPrefillGroup = null }
            statsOpen -> vm.openStats(false)
            openTaskId != null -> vm.openTask(null)
            filter == "archive" -> vm.setFilter(vm.storage.lastFilter)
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
        val screenKey = when {
            statsOpen -> "stats"
            openTask != null -> "detail:${openTask.id}"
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
                key == "stats" -> {
                    ProgressStatsScreen(
                        tasks = tasks,
                        knownGroups = knownGroups,
                        pal = pal,
                        s = s,
                        onBack = { vm.openStats(false) }
                    )
                }
                key.startsWith("detail:") && openTask != null -> {
                    TaskDetailScreen(
                        task = openTask,
                        groupCounts = groupCounts,
                        pal = pal,
                        s = s,
                        onBack = { vm.openTask(null) },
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
                        onShowToast = { msg -> vm.showToast(msg) }
                    )
                }
                else -> {
                    MainTasksScreen(
                        tasks = tasks,
                        knownGroups = knownGroups,
                        collapsedGroups = collapsedGroupsSet,
                        onToggleGroupCollapsed = { g -> vm.toggleGroupCollapsed(g) },
                        filter = filter,
                        isSyncing = isSyncing,
                        isOffline = isOffline,
                        groupBy = groupBy,
                        pal = pal,
                        s = s,
                        onFilterChange = { vm.setFilter(it) },
                        onToggleGroupBy = { vm.toggleGroupBy() },
                        onSync = { vm.sync() },
                        onOpenSettings = { showSettingsDialog = true },
                        onOpenStats = { vm.openStats(true) },
                        onOpenNew = { prefill ->
                            newTaskPrefillGroup = prefill
                            showNewDialog = true
                        },
                        onOpenTask = { vm.openTask(it) },
                        onToggleSub = { tid, sid -> vm.toggleSubtask(tid, sid) },
                        onQuickToggleDone = { t ->
                            if (t.status == "Готово") {
                                vm.moveTaskToStatus(t.id, "В роботі", showUndo = true)
                            } else if (t.subtasks.isEmpty()) {
                                completeConfirmTask = t
                            } else if (t.hasIncompleteSubtasks()) {
                                vm.showToast(s.doneGuardMsg)
                            } else {
                                vm.moveTaskToStatus(t.id, "Готово", showUndo = true)
                            }
                        },
                        onDropToStatus = { taskId, targetStatus ->
                            val t = tasks.find { it.id == taskId }
                            if (t != null) {
                                if (targetStatus == "Готово" && t.subtasks.isEmpty() && t.status != "Готово") {
                                    completeConfirmTask = t
                                } else {
                                    vm.moveTaskToStatus(taskId, targetStatus, showUndo = true)
                                }
                            }
                        },
                        onDropToGroup = { taskId, targetGroup ->
                            vm.moveTaskToGroup(taskId, targetGroup)
                        }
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
                onDismiss = { showSettingsDialog = false },
                onSave = { url, tok, dk, lg ->
                    vm.saveSettings(url, tok, dk, lg)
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
                    vm.moveTaskToStatus(t.id, "Готово", showUndo = true)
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

@Composable
private fun KaizenSplashScreen(pal: KaizenPalette, s: KaizenStrings) {
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.55f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessLow),
        label = "logo_scale"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(420),
        label = "logo_alpha"
    )
    val textOffset by animateDpAsState(
        targetValue = if (started) 0.dp else 18.dp,
        animationSpec = tween(520, delayMillis = 220),
        label = "text_offset"
    )
    val textAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(480, delayMillis = 220),
        label = "text_alpha"
    )
    val barProgress by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(1250, delayMillis = 220, easing = FastOutSlowInEasing),
        label = "bar_prog"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(pal.bg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(136.dp)
                        .clip(CircleShape)
                        .background(pal.indigo.copy(alpha = 0.28f))
                        .blur(28.dp)
                )
                Image(
                    painter = painterResource(id = R.drawable.kaizendo_logo),
                    contentDescription = "KaizenDO",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(88.dp)
                        .scale(logoScale)
                        .alpha(logoAlpha)
                        .clip(RoundedCornerShape(24.dp))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .offset(y = textOffset)
                    .alpha(textAlpha),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Kaizen", color = pal.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.heroBrush)
                            .padding(horizontal = 9.dp, vertical = 2.dp)
                    ) {
                        Text("DO", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
                Text(s.splashTag, color = pal.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }

            Box(
                Modifier
                    .width(120.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(pal.border)
                    .alpha(textAlpha)
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(barProgress)
                        .clip(CircleShape)
                        .background(pal.heroBrush)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MainTasksScreen(
    tasks: List<TaskItem>,
    knownGroups: List<String>,
    collapsedGroups: Set<String>,
    onToggleGroupCollapsed: (String) -> Unit,
    filter: String,
    isSyncing: Boolean,
    isOffline: Boolean,
    groupBy: Boolean,
    pal: KaizenPalette,
    s: KaizenStrings,
    onFilterChange: (String) -> Unit,
    onToggleGroupBy: () -> Unit,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenNew: (String?) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleSub: (String, String) -> Unit,
    onQuickToggleDone: (TaskItem) -> Unit,
    onDropToStatus: (String, String) -> Unit,
    onDropToGroup: (String, String) -> Unit
) {
    val tabOrder = remember { listOf("all", "planned", "in_progress", "done") }
    val tabLabels = listOf(s.fAll, s.fPlanned, s.fInProgress, s.fDone)
    var search by remember { mutableStateOf("") }
    val expandedTaskIds = remember { mutableStateMapOf<String, Boolean>() }
    val scope = rememberCoroutineScope()

    // Native long-press drag-and-drop state (live derivedStateOf + active-page-scoped group bounds)
    var draggedTask by remember { mutableStateOf<TaskItem?>(null) }
    var dragPosInRoot by remember { mutableStateOf(Offset.Zero) }
    val statusDropBounds = remember { mutableStateMapOf<String, Rect>() }
    val groupDropBounds = remember { mutableStateMapOf<String, Rect>() }
    val rejectShake = remember { Animatable(0f) }
    val isArchiveNow = filter == "archive"
    val activeFilterKey by rememberUpdatedState(if (isArchiveNow) "archive" else filter)
    val isDoneBlocked by remember {
        derivedStateOf {
            val dt = draggedTask
            dt != null && dt.hasIncompleteSubtasks() && dt.status != "Готово"
        }
    }
    val hoveredStatus by remember {
        derivedStateOf {
            if (draggedTask == null) null
            else statusDropBounds.entries.firstOrNull { it.value.inflate(26f).contains(dragPosInRoot) }?.key
        }
    }
    val hoveredGroup by remember {
        derivedStateOf {
            if (draggedTask == null || hoveredStatus != null) null
            else {
                val prefix = "$activeFilterKey|"
                groupDropBounds.entries.firstOrNull { (k, rect) ->
                    k.startsWith(prefix) && rect.inflate(10f).contains(dragPosInRoot)
                }?.key?.removePrefix(prefix)
            }
        }
    }
    val statusIdToLabel = remember {
        mapOf("planned" to "В планах", "in_progress" to "В роботі", "done" to "Готово", "archive" to "Архів")
    }
    val hapticMain = LocalHapticFeedback.current
    fun finishDrag() {
        val dt = draggedTask
        val hs = hoveredStatus
        val hg = hoveredGroup
        draggedTask = null
        if (dt != null) {
            when {
                hs != null -> {
                    val target = statusIdToLabel[hs]
                    if (target == "Готово" && dt.hasIncompleteSubtasks() && dt.status != "Готово") {
                        hapticMain.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            rejectShake.snapTo(0f)
                            for (offset in listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f)) {
                                rejectShake.animateTo(offset, tween(45, easing = LinearEasing))
                            }
                        }
                        onDropToStatus(dt.id, target)
                    } else if (target != null && target != dt.status) {
                        onDropToStatus(dt.id, target)
                    }
                }
                hg != null && hg != dt.displayGroup(s.noGroup) -> {
                    onDropToGroup(dt.id, hg)
                }
            }
        }
    }

    val isArchive = filter == "archive"
    val initialPage = remember { tabOrder.indexOf(filter).coerceAtLeast(0) }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { tabOrder.size })

    LaunchedEffect(pagerState.currentPage, pagerState.isScrollInProgress, isArchive) {
        if (!isArchive && !pagerState.isScrollInProgress) {
            val target = tabOrder[pagerState.currentPage]
            if (filter != target) onFilterChange(target)
        }
    }

    LaunchedEffect(filter) {
        val idx = tabOrder.indexOf(filter)
        if (idx >= 0 && pagerState.currentPage != idx) {
            pagerState.animateScrollToPage(
                page = idx,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val allSubs = remember(tasks) { tasks.flatMap { it.subtasks } }
    val doneSubs = remember(allSubs) { allSubs.count { it.done } }
    val totalPct = if (allSubs.isEmpty()) 0 else ((doneSubs.toFloat() / allSubs.size) * 100).toInt()
    val activeCount = remember(tasks) { tasks.count { it.status != "Готово" && it.status != "Архів" } }

    val spinTrans = rememberInfiniteTransition(label = "sync_spin")
    val spinAngle by spinTrans.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing)),
        label = "sync_angle"
    )

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            // Fixed Top Header (App Bar + Hero Progress + Search + 4-Tab Sliding Pill)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Top App Bar
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.kaizendo_logo),
                            contentDescription = "KaizenDO",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(11.dp))
                        )
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Kaizen", color = pal.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                Text("DO", color = pal.indigoLight, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                Box(
                                    Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(if (isOffline) pal.amber else pal.emerald)
                                )
                                Text(
                                    if (isOffline) s.offline else s.synced,
                                    color = if (isOffline) pal.amber else pal.emerald,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (isArchive) onFilterChange(tabOrder[pagerState.currentPage])
                                else onFilterChange("archive")
                            },
                            modifier = Modifier
                                .onGloballyPositioned { coords -> statusDropBounds["archive"] = coords.boundsInRoot() }
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    when {
                                        hoveredStatus == "archive" -> pal.indigo.copy(alpha = 0.38f)
                                        isArchive -> pal.indigo.copy(alpha = 0.2f)
                                        else -> Color.Transparent
                                    }
                                )
                                .border(
                                    width = if (hoveredStatus == "archive") 1.5.dp else 0.dp,
                                    color = if (hoveredStatus == "archive") pal.indigoLight else Color.Transparent,
                                    shape = RoundedCornerShape(12.dp)
                                )
                        ) {
                            Icon(
                                Icons.Rounded.Archive,
                                contentDescription = s.fArchive,
                                tint = if (isArchive) pal.indigoLight else pal.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onToggleGroupBy) {
                            Icon(
                                Icons.Rounded.FolderCopy,
                                null,
                                tint = if (groupBy) pal.indigoLight else pal.textSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = onSync) {
                            Icon(
                                Icons.Rounded.Refresh,
                                null,
                                tint = if (isSyncing) pal.indigoLight else pal.textPrimary,
                                modifier = Modifier
                                    .size(21.dp)
                                    .rotate(if (isSyncing) spinAngle else 0f)
                            )
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, null, tint = pal.textPrimary, modifier = Modifier.size(21.dp))
                        }
                    }
                }

                // Tappable Hero Progress Card -> Opens Full Analytics Screen
                val todayStr = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) }
                val overdueCnt = remember(tasks) {
                    tasks.count { t ->
                        t.status != "Готово" && t.status != "Архів" &&
                            t.due.length >= 10 && t.due.take(10) < todayStr
                    }
                }
                val isAllDoneHero = allSubs.isNotEmpty() && totalPct == 100 && activeCount == 0
                val heroBg = if (isAllDoneHero) {
                    Brush.linearGradient(listOf(Color(0xFF059669), Color(0xFF0D9488), Color(0xFF0284C7)))
                } else pal.heroBrush
                val heroBorderColor = when {
                    isAllDoneHero -> Color(0xFF6EE7B7).copy(alpha = 0.85f)
                    overdueCnt > 0 -> Color(0xFFFB923C).copy(alpha = 0.78f)
                    else -> Color.White.copy(alpha = 0.22f)
                }
                val animHeroPct by animateFloatAsState(
                    targetValue = totalPct.toFloat(),
                    animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                    label = "heroRingPct"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(heroBg)
                        .border(1.dp, heroBorderColor, RoundedCornerShape(20.dp))
                        .clickable { onOpenStats() }
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp), modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                s.totalProgress.uppercase(),
                                color = Color.White.copy(alpha = 0.88f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.6.sp
                            )
                            Icon(Icons.Rounded.BarChart, null, tint = Color.White.copy(alpha = 0.88f), modifier = Modifier.size(14.dp))
                            if (isAllDoneHero) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color.White.copy(alpha = 0.22f))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(if (s.isEn) "All done!" else "Все виконано!", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                            } else if (overdueCnt > 0) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(0xFFFB7185).copy(alpha = 0.28f))
                                        .border(1.dp, Color(0xFFFDA4AF).copy(alpha = 0.55f), RoundedCornerShape(999.dp))
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        (if (s.isEn) "Overdue: " else "Прострочено: ") + overdueCnt,
                                        color = Color.White,
                                        fontSize = 9.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Text(
                            s.ofSubtasks(doneSubs, allSubs.size),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            if (isAllDoneHero) (if (s.isEn) "Clean slate · Stats ›" else "Усі задачі закрито · Статистика ›")
                            else s.activeTasks(activeCount) + "  ›",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }
                    Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                        androidx.compose.foundation.Canvas(modifier = Modifier.size(58.dp)) {
                            val sw = 5.5.dp.toPx()
                            drawArc(
                                color = Color.White.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = sw, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = Color.White,
                                startAngle = -90f,
                                sweepAngle = (animHeroPct / 100f) * 360f,
                                useCenter = false,
                                style = Stroke(width = sw, cap = StrokeCap.Round)
                            )
                        }
                        Text("${animHeroPct.roundToInt()}%", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }

                // Search Bar
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(s.searchPh, fontSize = 12.sp, color = pal.textSecondary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = pal.textSecondary, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Rounded.Close, null, tint = pal.textSecondary, modifier = Modifier.size(16.dp))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = pal.textPrimary,
                        unfocusedTextColor = pal.textPrimary,
                        focusedBorderColor = pal.indigoLight,
                        unfocusedBorderColor = pal.border,
                        focusedContainerColor = pal.inputBg,
                        unfocusedContainerColor = pal.inputBg
                    )
                )

                // Single-row 4-Tab Bar with Smooth Continuous Sliding Pill
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(14.dp))
                        .padding(3.dp)
                ) {
                    val tabWidth = maxWidth / tabOrder.size
                    val continuousPos = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, (tabOrder.size - 1).toFloat())
                    if (!isArchive) {
                        Box(
                            modifier = Modifier
                                .offset(x = tabWidth * continuousPos)
                                .width(tabWidth)
                                .height(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(
                                    Brush.linearGradient(listOf(pal.indigo, pal.indigoLight))
                                )
                        )
                    }
                    Row(Modifier.fillMaxWidth()) {
                        tabOrder.forEachIndexed { idx, fid ->
                            val selected = !isArchive && pagerState.currentPage == idx
                            val isDropHover = hoveredStatus == fid && fid != "all"
                            val isBlockedHover = isDropHover && fid == "done" && isDoneBlocked
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(34.dp)
                                    .graphicsLayer {
                                        if (fid == "done") translationX = rejectShake.value
                                    }
                                    .onGloballyPositioned { coords ->
                                        if (fid != "all") statusDropBounds[fid] = coords.boundsInRoot()
                                    }
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(
                                        when {
                                            isBlockedHover -> pal.rose.copy(alpha = 0.34f)
                                            isDropHover && fid == "done" -> pal.emerald.copy(alpha = 0.35f)
                                            isDropHover -> pal.indigoLight.copy(alpha = 0.32f)
                                            else -> Color.Transparent
                                        }
                                    )
                                    .border(
                                        width = if (isDropHover) 1.5.dp else 0.dp,
                                        color = when {
                                            isBlockedHover -> pal.rose
                                            isDropHover && fid == "done" -> pal.emerald
                                            isDropHover -> pal.indigoLight
                                            else -> Color.Transparent
                                        },
                                        shape = RoundedCornerShape(11.dp)
                                    )
                                    .clickable {
                                        onFilterChange(fid)
                                        scope.launch {
                                            pagerState.animateScrollToPage(
                                                page = idx,
                                                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
                                            )
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    tabLabels[idx],
                                    color = if (selected) Color.White else pal.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Archive Banner
                AnimatedVisibility(visible = isArchive) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.indigo.copy(alpha = 0.14f))
                            .border(1.dp, pal.indigo.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Rounded.Archive, null, tint = pal.indigoLight, modifier = Modifier.size(16.dp))
                            Text(s.fArchive, color = pal.indigoLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(
                            s.backToTasks,
                            color = pal.indigoLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable { onFilterChange(tabOrder[pagerState.currentPage]) }
                        )
                    }
                }
            }

            // Content Area: Archive List OR Native 1:1 HorizontalPager for the 4 Main Tabs
            if (isArchive) {
                TaskFilterPage(
                    filterId = "archive",
                    tasks = tasks,
                    knownGroups = knownGroups,
                    search = search,
                    groupBy = groupBy,
                    collapsedGroups = collapsedGroups,
                    onToggleGroupCollapsed = onToggleGroupCollapsed,
                    expandedTaskIds = expandedTaskIds,
                    pal = pal,
                    s = s,
                    onOpenNew = onOpenNew,
                    onOpenTask = onOpenTask,
                    onToggleSub = onToggleSub,
                    onQuickToggleDone = onQuickToggleDone,
                    draggingTaskId = draggedTask?.id,
                    hoveredGroup = hoveredGroup,
                    onGroupBounds = { g, rect -> groupDropBounds["archive|$g"] = rect },
                    onDragStart = { task, rootPos ->
                        draggedTask = task
                        dragPosInRoot = rootPos
                    },
                    onDragMove = { delta ->
                        dragPosInRoot += delta
                    },
                    onDragEnd = { finishDrag() },
                    onDragCancel = { draggedTask = null }
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    userScrollEnabled = draggedTask == null,
                    beyondBoundsPageCount = 1
                ) { pageIdx ->
                    TaskFilterPage(
                        filterId = tabOrder[pageIdx],
                        tasks = tasks,
                        knownGroups = knownGroups,
                        search = search,
                        groupBy = groupBy,
                        collapsedGroups = collapsedGroups,
                    onToggleGroupCollapsed = onToggleGroupCollapsed,
                        expandedTaskIds = expandedTaskIds,
                        pal = pal,
                        s = s,
                        onOpenNew = onOpenNew,
                        onOpenTask = onOpenTask,
                        onToggleSub = onToggleSub,
                        onQuickToggleDone = onQuickToggleDone,
                        draggingTaskId = draggedTask?.id,
                        hoveredGroup = hoveredGroup,
                        onGroupBounds = { g, rect -> groupDropBounds["${tabOrder[pageIdx]}|$g"] = rect },
                        onDragStart = { task, rootPos ->
                            draggedTask = task
                            dragPosInRoot = rootPos
                        },
                        onDragMove = { delta ->
                            dragPosInRoot += delta
                        },
                        onDragEnd = { finishDrag() },
                        onDragCancel = { draggedTask = null }
                    )
                }
            }
        }

        // Floating Drag Ghost Card
        draggedTask?.let { dt ->
            var ghostSize by remember { mutableStateOf(IntSize.Zero) }
            val ghostScale by animateFloatAsState(
                targetValue = if (hoveredStatus != null) 0.62f else 0.88f,
                animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                label = "ghostScale"
            )
            Box(
                modifier = Modifier
                    .onSizeChanged { ghostSize = it }
                    .offset {
                        IntOffset(
                            (dragPosInRoot.x - ghostSize.width / 2f).roundToInt(),
                            (dragPosInRoot.y - ghostSize.height / 2f).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = ghostScale
                        scaleY = ghostScale
                        alpha = if (hoveredStatus != null) 0.9f else 0.96f
                        shadowElevation = 22f
                    }
                    .width(260.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(pal.card)
                    .border(
                        2.dp,
                        when {
                            hoveredStatus == "done" && isDoneBlocked -> pal.rose
                            hoveredStatus == "done" -> pal.emerald
                            else -> pal.indigoLight
                        },
                        RoundedCornerShape(18.dp)
                    )
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(dt.project, color = if (hoveredStatus == "done" && isDoneBlocked) pal.rose else pal.indigoLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text(dt.title, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (hoveredStatus == "done" && isDoneBlocked) {
                        Text(
                            if (s.isEn) "Finish subtasks first!" else "Спочатку заверши підзадачі!",
                            color = pal.rose,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Floating Action Button (hidden inside Archive)
        AnimatedVisibility(
            visible = !isArchive,
            enter = scaleIn(spring(stiffness = Spring.StiffnessMediumLow)) + fadeIn(),
            exit = scaleOut(tween(160)) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 18.dp, bottom = 22.dp)
        ) {
            FloatingActionButton(
                onClick = { onOpenNew(null) },
                containerColor = pal.indigo,
                contentColor = Color.White,
                shape = RoundedCornerShape(18.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = s.newTaskTitle, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@Composable
private fun TaskFilterPage(
    filterId: String,
    tasks: List<TaskItem>,
    knownGroups: List<String>,
    search: String,
    groupBy: Boolean,
    collapsedGroups: Set<String>,
    onToggleGroupCollapsed: (String) -> Unit,
    expandedTaskIds: MutableMap<String, Boolean>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onOpenNew: (String?) -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleSub: (String, String) -> Unit,
    onQuickToggleDone: (TaskItem) -> Unit,
    draggingTaskId: String?,
    hoveredGroup: String?,
    onGroupBounds: (String, Rect) -> Unit,
    onDragStart: (TaskItem, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit
) {
    val filtered = remember(tasks, search, filterId) {
        val q = search.trim().lowercase()
        tasks.filter { t ->
            val matchQ = q.isEmpty() ||
                t.title.lowercase().contains(q) ||
                t.project.lowercase().contains(q) ||
                t.group.lowercase().contains(q)
            val matchF = when (filterId) {
                "planned" -> t.status == "В планах"
                "in_progress" -> t.status == "В роботі"
                "done" -> t.status == "Готово"
                "archive" -> t.status == "Архів"
                else -> t.status != "Архів"
            }
            matchQ && matchF
        }
    }

    val groupedMap = remember(filtered, knownGroups, search, groupBy, s.noGroup) {
        val map = linkedMapOf<String, MutableList<TaskItem>>()
        if (groupBy) {
            if (search.isBlank()) {
                knownGroups.forEach { g -> if (g.isNotBlank()) map[g] = mutableListOf() }
            }
            filtered.forEach { t ->
                val g = t.displayGroup(s.noGroup)
                map.getOrPut(g) { mutableListOf() }.add(t)
            }
        }
        map
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (filtered.isEmpty() && (!groupBy || groupedMap.isEmpty())) {
            item {
                Box(
                    Modifier.fillMaxWidth().padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val emptyMsg = when (filterId) {
                        "archive" -> s.emptyArchive
                        "done" -> s.emptyDone
                        else -> s.noTasks
                    }
                    Text(emptyMsg, color = pal.textSecondary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                }
            }
        } else if (groupBy) {
            groupedMap.forEach { (groupName, groupTasks) ->
                val collapsed = collapsedGroups.contains(groupName)
                val gDone = groupTasks.sumOf { it.subtasks.count { sub -> sub.done } }
                val gTot = groupTasks.sumOf { it.subtasks.size }

                item(key = "grp_$filterId:$groupName") {
                    val isGrpHover = hoveredGroup == groupName
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { coords -> onGroupBounds(groupName, coords.boundsInRoot()) }
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isGrpHover) pal.indigo.copy(alpha = 0.08f) else Color.Transparent)
                            .border(
                                width = if (isGrpHover) 1.5.dp else 0.dp,
                                color = if (isGrpHover) pal.indigoLight.copy(alpha = 0.5f) else Color.Transparent,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .padding(if (isGrpHover) 6.dp else 0.dp)
                            .animateContentSize(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleGroupCollapsed(groupName) }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    null,
                                    tint = pal.textSecondary,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .rotate(if (collapsed) -90f else 0f)
                                )
                                Text(
                                    groupName.uppercase(),
                                    color = pal.textSecondary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.6.sp
                                )
                                Box(
                                    Modifier
                                        .clip(CircleShape)
                                        .background(pal.border.copy(alpha = 0.6f))
                                        .padding(horizontal = 6.dp, vertical = 1.dp)
                                ) {
                                    Text("${groupTasks.size}", color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("$gDone/$gTot", color = pal.indigoLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                if (filterId != "archive") {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .clickable { onOpenNew(groupName) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = s.addTaskToGroup, tint = pal.indigoLight, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }

                        AnimatedVisibility(
                            visible = !collapsed,
                            enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(180)),
                            exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(150))
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (groupTasks.isEmpty()) {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(1.dp, pal.border.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                            .padding(vertical = 12.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(s.dropHere, color = pal.textSecondary.copy(alpha = 0.7f), fontSize = 11.sp)
                                    }
                                } else {
                                    groupTasks.forEach { t ->
                                        TaskCardItem(
                                            task = t,
                                            expanded = expandedTaskIds[t.id] == true,
                                            pal = pal,
                                            s = s,
                                            onOpen = { onOpenTask(t.id) },
                                            onToggleExpand = { expandedTaskIds[t.id] = !(expandedTaskIds[t.id] ?: false) },
                                            onToggleSub = { sid -> onToggleSub(t.id, sid) },
                                            onQuickToggleDone = { onQuickToggleDone(t) },
                                            isDragging = draggingTaskId == t.id,
                                            onDragStart = { rootPos -> onDragStart(t, rootPos) },
                                            onDragMove = onDragMove,
                                            onDragEnd = onDragEnd,
                                            onDragCancel = onDragCancel
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(filtered, key = { "$filterId:${it.id}" }) { t ->
                TaskCardItem(
                    task = t,
                    expanded = expandedTaskIds[t.id] == true,
                    pal = pal,
                    s = s,
                    onOpen = { onOpenTask(t.id) },
                    onToggleExpand = { expandedTaskIds[t.id] = !(expandedTaskIds[t.id] ?: false) },
                    onToggleSub = { sid -> onToggleSub(t.id, sid) },
                    onQuickToggleDone = { onQuickToggleDone(t) },
                    isDragging = draggingTaskId == t.id,
                    onDragStart = { rootPos -> onDragStart(t, rootPos) },
                    onDragMove = onDragMove,
                    onDragEnd = onDragEnd,
                    onDragCancel = onDragCancel
                )
            }
        }
    }
}

@Composable
private fun dueBadgeInfo(due: String, isDone: Boolean, s: KaizenStrings): Pair<String, Color>? {
    if (due.isBlank() || isDone || !due.contains("-")) return null
    val cal = Calendar.getInstance()
    val today = "%04d-%02d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    cal.add(Calendar.DAY_OF_YEAR, 1)
    val tomorrow = "%04d-%02d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    return when {
        due < today -> s.overdueLbl to Color(0xFFF43F5E)
        due == today -> s.todayLbl to Color(0xFFF59E0B)
        due == tomorrow -> s.tomorrowLbl to Color(0xFF38BDF8)
        else -> s.formatDateOnly(due) to Color(0xFF94A3B8)
    }
}

@Composable
private fun TaskCardItem(
    task: TaskItem,
    expanded: Boolean,
    pal: KaizenPalette,
    s: KaizenStrings,
    onOpen: () -> Unit,
    onToggleExpand: () -> Unit,
    onToggleSub: (String) -> Unit,
    onQuickToggleDone: () -> Unit,
    isDragging: Boolean = false,
    onDragStart: (Offset) -> Unit = {},
    onDragMove: (Offset) -> Unit = {},
    onDragEnd: () -> Unit = {},
    onDragCancel: () -> Unit = {}
) {
    val pct = task.progressPercent()
    val doneCount = task.subtasks.count { it.done }
    val animPct by animateFloatAsState(
        targetValue = (pct / 100f).coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "card_prog"
    )
    val prioColor = when (task.priority) {
        "Високий" -> Color(0xFFF43F5E)
        "Низький" -> Color(0xFF94A3B8)
        else -> pal.amber
    }
    val dueBadge = dueBadgeInfo(task.due, task.status == "Готово", s)

    val hapticCard = LocalHapticFeedback.current
    var cardTopLeft by remember { mutableStateOf(Offset.Zero) }
    val curOnDragStart by rememberUpdatedState(onDragStart)
    val curOnDragMove by rememberUpdatedState(onDragMove)
    val curOnDragEnd by rememberUpdatedState(onDragEnd)
    val curOnDragCancel by rememberUpdatedState(onDragCancel)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isDragging) 0.32f else 1f)
            .onGloballyPositioned { coords ->
                cardTopLeft = coords.boundsInRoot().topLeft
            }
            .pointerInput(task.id) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { localOffset ->
                        hapticCard.performHapticFeedback(HapticFeedbackType.LongPress)
                        curOnDragStart(cardTopLeft + localOffset)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        curOnDragMove(dragAmount)
                    },
                    onDragEnd = { curOnDragEnd() },
                    onDragCancel = { curOnDragCancel() }
                )
            }
            .clip(RoundedCornerShape(18.dp))
            .background(pal.card)
            .border(1.dp, if (task.status == "Готово") pal.emerald.copy(alpha = 0.35f) else pal.border, RoundedCornerShape(18.dp))
            .clickable { onOpen() }
            .padding(14.dp)
            .animateContentSize(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Badges row
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(task.project, color = pal.indigoLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(prioColor.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(task.priority, color = prioColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(pal.border.copy(alpha = 0.55f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(task.status, color = pal.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                "$pct%",
                color = if (pct == 100) pal.emerald else pal.indigoLight,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        // Title
        Text(
            task.title,
            color = if (task.status == "Готово") pal.textSecondary else pal.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textDecoration = if (task.status == "Готово") TextDecoration.LineThrough else TextDecoration.None
        )

        // Smooth Progress Bar
        Box(
            Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
                .background(pal.border.copy(alpha = 0.6f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(animPct)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(if (pct == 100) Brush.horizontalGradient(listOf(pal.emerald, pal.emerald)) else pal.heroBrush)
            )
        }

        // Meta & Quick Complete Row
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                dueBadge?.let { (label, col) ->
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(col.copy(alpha = 0.16f))
                            .border(1.dp, col.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(label, color = col, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (task.images.isNotEmpty()) {
                    Text("🖼 ${task.images.size}", color = pal.textSecondary, fontSize = 10.sp)
                }
                if (task.links.isNotEmpty()) {
                    Text("🔗 ${task.links.size}", color = pal.textSecondary, fontSize = 10.sp)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (task.subtasks.isEmpty() && task.status != "Архів") {
                    val isDone = task.status == "Готово"
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isDone) pal.emerald.copy(alpha = 0.18f) else pal.indigo.copy(alpha = 0.16f))
                            .border(1.dp, if (isDone) pal.emerald.copy(alpha = 0.4f) else pal.indigo.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .clickable { onQuickToggleDone() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (isDone) s.reopenBtn else s.completeBtn,
                            color = if (isDone) pal.emerald else pal.indigoLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                if (task.subtasks.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleExpand() }
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            s.subtasksCount(doneCount, task.subtasks.size),
                            color = pal.indigoLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            Icons.Rounded.KeyboardArrowDown,
                            null,
                            tint = pal.indigoLight,
                            modifier = Modifier
                                .size(15.dp)
                                .rotate(if (expanded) 180f else 0f)
                        )
                    }
                }
            }
        }

        // Expandable Subtasks
        AnimatedVisibility(
            visible = expanded && task.subtasks.isNotEmpty(),
            enter = expandVertically(spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow)) + fadeIn(tween(160)),
            exit = shrinkVertically(spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow)) + fadeOut(tween(140))
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HorizontalDivider(color = pal.border.copy(alpha = 0.6f))
                task.subtasks.forEach { sub ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onToggleSub(sub.id) }
                            .padding(vertical = 3.dp, horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = sub.done,
                            onCheckedChange = { onToggleSub(sub.id) },
                            modifier = Modifier.size(20.dp),
                            colors = CheckboxDefaults.colors(
                                checkedColor = pal.indigo,
                                uncheckedColor = pal.textSecondary,
                                checkmarkColor = Color.White
                            )
                        )
                        Text(
                            sub.text,
                            color = if (sub.done) pal.textSecondary else pal.textPrimary,
                            fontSize = 12.sp,
                            textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressStatsScreen(
    tasks: List<TaskItem>,
    knownGroups: List<String>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onBack: () -> Unit
) {
    val allSubs = remember(tasks) { tasks.flatMap { it.subtasks } }
    val doneSubs = remember(allSubs) { allSubs.count { it.done } }
    val totalPct = if (allSubs.isEmpty()) 0 else ((doneSubs.toFloat() / allSubs.size) * 100).toInt()
    val doneTasks = tasks.count { it.status == "Готово" }
    val activeTotal = tasks.count { it.status != "Архів" }
    val plannedCount = tasks.count { it.status == "В планах" }
    val doingCount = tasks.count { it.status == "В роботі" }
    val archiveCount = tasks.count { it.status == "Архів" }

    val cal = Calendar.getInstance()
    val today = "%04d-%02d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    val overdueCount = tasks.count { it.status != "Готово" && it.status != "Архів" && it.due.isNotBlank() && it.due < today }
    val todayCount = tasks.count { it.status != "Готово" && it.status != "Архів" && it.due == today }
    val highCount = tasks.count { it.status != "Готово" && it.status != "Архів" && it.priority == "Високий" }

    val animSweep by animateFloatAsState(
        targetValue = (totalPct / 100f) * 360f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessLow),
        label = "stats_sweep"
    )

    Column(
        Modifier
            .fillMaxSize()
            .background(pal.bg)
    ) {
        // Header
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Icon(Icons.Rounded.ArrowBack, null, tint = pal.textPrimary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text(s.back, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.weight(1f))
            Text(s.statsTitle, color = pal.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.width(64.dp))
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Ring Summary Card
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(Modifier.size(84.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawArc(
                                color = pal.border.copy(alpha = 0.6f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 18f, cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = pal.heroBrush,
                                startAngle = -90f,
                                sweepAngle = animSweep,
                                useCenter = false,
                                style = Stroke(width = 18f, cap = StrokeCap.Round)
                            )
                        }
                        Text("$totalPct%", color = pal.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.totalProgress, color = pal.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${s.statsTasksDone}: $doneTasks / $activeTotal", color = pal.textSecondary, fontSize = 12.sp)
                        Text("${s.statsStepsDone}: $doneSubs / ${allSubs.size}", color = pal.indigoLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Focus KPI row
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.statsFocus.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(
                            Triple(s.statsOverdue, overdueCount, Color(0xFFF43F5E)),
                            Triple(s.statsToday, todayCount, pal.amber),
                            Triple(s.statsHigh, highCount, pal.indigoLight)
                        ).forEach { (lbl, cnt, col) ->
                            Column(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(pal.card)
                                    .border(1.dp, pal.border, RoundedCornerShape(16.dp))
                                    .padding(vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text("$cnt", color = if (cnt > 0) col else pal.textSecondary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                                Text(lbl, color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // By Status
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(s.statsByStatus.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    val rows = listOf(
                        Triple(s.fPlanned, plannedCount, Color(0xFF94A3B8)),
                        Triple(s.fInProgress, doingCount, pal.indigoLight),
                        Triple(s.fDone, doneTasks, pal.emerald),
                        Triple(s.fArchive, archiveCount, Color(0xFF64748B))
                    )
                    rows.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            pair.forEach { (lbl, cnt, col) ->
                                Row(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pal.bg.copy(alpha = 0.5f))
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Box(Modifier.size(7.dp).clip(CircleShape).background(col))
                                        Text(lbl, color = pal.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text("$cnt", color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                        }
                    }
                }
            }

            // By Group
            item {
                val groups = (knownGroups + tasks.map { it.displayGroup(s.noGroup) }).distinct().filter { it.isNotBlank() }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(s.statsByGroup.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    groups.forEach { g ->
                        val gTasks = tasks.filter { it.displayGroup(s.noGroup) == g && it.status != "Архів" }
                        val gDone = gTasks.sumOf { it.subtasks.count { sub -> sub.done } }
                        val gTot = gTasks.sumOf { it.subtasks.size }
                        val gPct = if (gTot == 0) 0 else ((gDone.toFloat() / gTot) * 100).toInt()
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(g, color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("$gDone/$gTot • $gPct%", color = pal.indigoLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                                    .background(pal.border.copy(alpha = 0.6f))
                            ) {
                                Box(
                                    Modifier
                                        .fillMaxWidth((gPct / 100f).coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(pal.heroBrush)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompleteConfirmDialog(
    taskTitle: String,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = pal.card,
        shape = RoundedCornerShape(22.dp),
        title = { Text(s.completeConfirmTitle, color = pal.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(taskTitle, color = pal.indigoLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(s.completeConfirmSub, color = pal.textSecondary, fontSize = 12.sp)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel, color = pal.textSecondary) }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = pal.emerald),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(s.completeBtn, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskDetailScreen(
    task: TaskItem,
    groupCounts: Map<String, Int>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onBack: () -> Unit,
    onSave: (TaskItem) -> Unit,
    onDeleteAsk: () -> Unit,
    onToggleSub: (String) -> Unit,
    onAddSub: (String) -> Unit,
    onEditSub: (String, String) -> Unit,
    onMoveSub: (String, Int) -> Unit,
    onDeleteSub: (String) -> Unit,
    onAddLog: (String) -> Unit,
    isUploadingImage: Boolean,
    onUploadImage: (android.net.Uri, Int) -> Unit,
    onDeleteImage: (Int) -> Unit,
    onShowToast: (String) -> Unit
) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var title by remember(task.id) { mutableStateOf(task.title) }
    var description by remember(task.id) { mutableStateOf(task.description) }
    var status by remember(task.id) { mutableStateOf(task.status) }
    var project by remember(task.id) { mutableStateOf(task.project) }
    var group by remember(task.id) { mutableStateOf(task.group) }
    var priority by remember(task.id) { mutableStateOf(task.priority) }
    var due by remember(task.id) { mutableStateOf(task.due) }
    var remindAt by remember(task.id) { mutableStateOf(task.remindAt) }

    var newSub by remember { mutableStateOf("") }
    var newLog by remember { mutableStateOf("") }

    var showGroupPicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }
    var showRemindPicker by remember { mutableStateOf(false) }

    var pendingReplacePhotoIdx by remember { mutableStateOf(-1) }
    var lightboxPhotoIdx by remember { mutableStateOf(-1) }
    var deletePhotoConfirmIdx by remember { mutableStateOf(-1) }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            onUploadImage(uri, pendingReplacePhotoIdx)
            pendingReplacePhotoIdx = -1
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

    fun ensureNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun setQuickReminder(minutes: Int) {
        ensureNotifPermission()
        val cal = Calendar.getInstance().apply { add(Calendar.MINUTE, minutes) }
        remindAt = "%04d-%02d-%02dT%02d:%02d".format(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        onShowToast("${s.reminderLbl}: ${s.formatDateTime(remindAt)}")
    }

    val pct = task.progressPercent()
    val animPct by animateFloatAsState(pct / 100f, tween(340), label = "detail_prog")

    Column(Modifier.fillMaxSize().background(pal.bg)) {
        // Sticky Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(pal.bg)
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onBack)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Rounded.ArrowBack, null, tint = pal.textPrimary, modifier = Modifier.size(20.dp))
                Text(s.back, color = pal.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background((if (pct == 100) pal.emerald else pal.indigoLight).copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        "$pct%",
                        color = if (pct == 100) pal.emerald else pal.indigoLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                IconButton(onClick = onDeleteAsk) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = pal.rose, modifier = Modifier.size(21.dp))
                }
            }
        }
        HorizontalDivider(color = pal.border.copy(alpha = 0.7f))

        // Scrollable Body
        LazyColumn(
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Title + Progress + Description Card
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(s.titleLbl, fontSize = 11.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = pal.textPrimary,
                            unfocusedTextColor = pal.textPrimary,
                            focusedBorderColor = pal.indigoLight,
                            unfocusedBorderColor = pal.border,
                            focusedContainerColor = pal.inputBg,
                            unfocusedContainerColor = pal.inputBg
                        )
                    )

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(pal.border.copy(alpha = 0.6f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animPct.coerceIn(0f, 1f))
                                .clip(CircleShape)
                                .background(if (pct == 100) Brush.linearGradient(listOf(pal.emerald, pal.emerald)) else pal.heroBrush)
                        )
                    }

                    var showFullDesc by remember { mutableStateOf(false) }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(s.descLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (s.isEn) "Fullscreen" else "На весь екран",
                            color = pal.indigoLight,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { showFullDesc = true }
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        placeholder = { Text(s.descPh, fontSize = 12.sp) },
                        minLines = 3,
                        maxLines = 5,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 96.dp, max = 160.dp)
                            .nestedScroll(remember {
                                object : NestedScrollConnection {
                                    override fun onPostScroll(
                                        consumed: Offset,
                                        available: Offset,
                                        source: NestedScrollSource
                                    ): Offset = Offset(0f, available.y)

                                    override suspend fun onPostFling(
                                        consumed: Velocity,
                                        available: Velocity
                                    ): Velocity = Velocity(0f, available.y)
                                }
                            }),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = pal.textPrimary,
                            unfocusedTextColor = pal.textPrimary,
                            focusedBorderColor = pal.indigoLight,
                            unfocusedBorderColor = pal.border,
                            focusedContainerColor = pal.inputBg,
                            unfocusedContainerColor = pal.inputBg
                        )
                    )
                    if (showFullDesc) {
                        Dialog(
                            onDismissRequest = { showFullDesc = false },
                            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                        ) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(pal.bg)
                                    .systemBarsPadding()
                                    .imePadding()
                            ) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(pal.card)
                                        .border(1.dp, pal.border)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(onClick = { showFullDesc = false }) {
                                        Icon(Icons.Rounded.Close, null, tint = pal.textSecondary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.cancel, color = pal.textSecondary, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(s.descLbl.uppercase(), color = pal.indigoLight, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    Button(
                                        onClick = { showFullDesc = false },
                                        colors = ButtonDefaults.buttonColors(containerColor = pal.indigo),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                    ) { Text(s.saveShort, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                                }
                                OutlinedTextField(
                                    value = description,
                                    onValueChange = { description = it },
                                    placeholder = { Text(s.descPh, fontSize = 13.sp) },
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f)
                                        .padding(14.dp),
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = pal.textPrimary,
                                        unfocusedTextColor = pal.textPrimary,
                                        focusedBorderColor = pal.indigoLight,
                                        unfocusedBorderColor = pal.border,
                                        focusedContainerColor = pal.inputBg,
                                        unfocusedContainerColor = pal.inputBg
                                    )
                                )
                            }
                        }
                    }
                }
            }

            // Status Chips (wrapped cleanly in FlowRow)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.statusLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val statuses = listOf("В планах", "В роботі", "Готово", "Архів")
                        statuses.forEach { st ->
                            val active = status == st
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) pal.indigo else pal.card)
                                    .border(1.dp, if (active) pal.indigo else pal.border, RoundedCornerShape(12.dp))
                                    .clickable { if (st == "Готово" && task.hasIncompleteSubtasks()) onShowToast(s.doneGuardMsg) else status = st }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(st, color = if (active) Color.White else pal.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Project / Group / Priority / Due / Reminder Card
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(s.projectLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pal.inputBg)
                                    .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                BasicTextField(
                                    value = project,
                                    onValueChange = { project = it },
                                    singleLine = true,
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        color = pal.textPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    cursorBrush = SolidColor(pal.indigoLight),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(s.groupLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pal.inputBg)
                                    .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                                    .clickable { showGroupPicker = true }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    group.ifBlank { s.noGroup },
                                    color = pal.textPrimary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = pal.indigoLight, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Column(Modifier.weight(1f)) {
                            Text(s.priorityLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                listOf("Високий", "Середній", "Низький").forEach { p ->
                                    val active = priority == p
                                    val pCol = when (p) { "Високий" -> pal.rose; "Середній" -> pal.amber; else -> pal.emerald }
                                    Box(
                                        Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (active) pCol.copy(alpha = 0.2f) else pal.inputBg)
                                            .border(1.dp, if (active) pCol else pal.border, RoundedCornerShape(10.dp))
                                            .clickable { priority = p }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(p.take(3), color = if (active) pCol else pal.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Column(Modifier.weight(1f)) {
                            Text(s.dueLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.inputBg)
                                    .border(1.dp, pal.border, RoundedCornerShape(10.dp))
                                    .clickable { showDuePicker = true }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    if (due.isBlank()) s.noDue else s.formatDateOnly(due),
                                    color = pal.textPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Rounded.CalendarToday, null, tint = pal.indigoLight, modifier = Modifier.size(14.dp))
                            }
                        }
                    }

                    HorizontalDivider(color = pal.border.copy(alpha = 0.6f))

                    // Reminder Block
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.NotificationsNone, null, tint = pal.indigoLight, modifier = Modifier.size(15.dp))
                                Text(s.reminderLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                            if (remindAt.isNotBlank()) {
                                Text(
                                    s.reset,
                                    color = pal.rose,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { remindAt = "" }
                                )
                            } else {
                                Text(s.reminderOff, color = pal.textSecondary, fontSize = 10.sp)
                            }
                        }

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (remindAt.isNotBlank()) pal.indigo.copy(alpha = 0.14f) else pal.inputBg)
                                .border(1.dp, if (remindAt.isNotBlank()) pal.indigoLight.copy(alpha = 0.5f) else pal.border, RoundedCornerShape(12.dp))
                                .clickable {
                                    ensureNotifPermission()
                                    showRemindPicker = true
                                }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Alarm, null, tint = if (remindAt.isNotBlank()) pal.indigoLight else pal.textSecondary, modifier = Modifier.size(17.dp))
                                Text(
                                    if (remindAt.isBlank()) s.pickDt else s.formatDateTime(remindAt),
                                    color = if (remindAt.isNotBlank()) pal.indigoLight else pal.textSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Icon(Icons.Rounded.ChevronRight, null, tint = pal.textSecondary, modifier = Modifier.size(18.dp))
                        }

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(60 to s.quick1h, 180 to s.quick3h, 1440 to s.quickTmr).forEach { (mins, lbl) ->
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(pal.cardSoft)
                                        .border(1.dp, pal.border, RoundedCornerShape(8.dp))
                                        .clickable { setQuickReminder(mins) }
                                        .padding(vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(lbl, color = pal.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Subtasks Card
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.subtasksLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Text("${task.subtasks.count { it.done }} / ${task.subtasks.size}", color = pal.indigoLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    var editingSubId by remember { mutableStateOf<String?>(null) }
                    var editingSubText by remember { mutableStateOf("") }
                    task.subtasks.forEachIndexed { idx, sub ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.cardSoft)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sub.done) pal.indigo else Color.Transparent)
                                    .border(1.5.dp, if (sub.done) pal.indigo else pal.textSecondary, RoundedCornerShape(6.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSub(sub.id)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                if (sub.done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                            }
                            if (editingSubId == sub.id) {
                                OutlinedTextField(
                                    value = editingSubText,
                                    onValueChange = { editingSubText = it },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Done
                                    ),
                                    keyboardActions = KeyboardActions(onDone = {
                                        if (editingSubText.isNotBlank()) onEditSub(sub.id, editingSubText)
                                        editingSubId = null
                                    }),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                Icon(
                                    Icons.Rounded.Check,
                                    null,
                                    tint = pal.emerald,
                                    modifier = Modifier.size(19.dp).clickable {
                                        if (editingSubText.isNotBlank()) onEditSub(sub.id, editingSubText)
                                        editingSubId = null
                                    }
                                )
                            } else {
                                Text(
                                    sub.text,
                                    color = if (sub.done) pal.textSecondary else pal.textPrimary,
                                    textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                                    fontSize = 13.sp,
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            editingSubId = sub.id
                                            editingSubText = sub.text
                                        }
                                )
                                if (idx > 0) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowUp,
                                        null,
                                        tint = pal.textSecondary.copy(alpha = 0.75f),
                                        modifier = Modifier.size(17.dp).clickable { onMoveSub(sub.id, -1) }
                                    )
                                }
                                if (idx < task.subtasks.lastIndex) {
                                    Icon(
                                        Icons.Rounded.KeyboardArrowDown,
                                        null,
                                        tint = pal.textSecondary.copy(alpha = 0.75f),
                                        modifier = Modifier.size(17.dp).clickable { onMoveSub(sub.id, 1) }
                                    )
                                }
                                Icon(
                                    Icons.Rounded.Edit,
                                    null,
                                    tint = pal.indigoLight.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp).clickable {
                                        editingSubId = sub.id
                                        editingSubText = sub.text
                                    }
                                )
                            }
                            Icon(
                                Icons.Rounded.Close,
                                null,
                                tint = pal.textSecondary.copy(alpha = 0.7f),
                                modifier = Modifier.size(17.dp).clickable { onDeleteSub(sub.id) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newSub,
                            onValueChange = { newSub = it },
                            placeholder = { Text(s.newSubPh, fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = {
                                if (newSub.isNotBlank()) {
                                    onAddSub(newSub)
                                    newSub = ""
                                }
                            }),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = pal.textPrimary,
                                unfocusedTextColor = pal.textPrimary,
                                focusedBorderColor = pal.indigoLight,
                                unfocusedBorderColor = pal.border,
                                focusedContainerColor = pal.inputBg,
                                unfocusedContainerColor = pal.inputBg
                            )
                        )
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.indigo)
                                .clickable {
                                    if (newSub.isNotBlank()) {
                                        onAddSub(newSub)
                                        newSub = ""
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Rounded.Add, null, tint = Color.White) }
                    }
                }
            }

            // Files & Links Card
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.materialsLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(pal.indigo.copy(alpha = 0.16f))
                                .clickable(enabled = !isUploadingImage) { pendingReplacePhotoIdx = -1; imagePicker.launch("image/*") }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            if (isUploadingImage) {
                                CircularProgressIndicator(color = pal.indigoLight, strokeWidth = 2.dp, modifier = Modifier.size(14.dp))
                            } else {
                                Text(s.addPhoto, color = pal.indigoLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (task.images.isEmpty() && task.links.isEmpty()) {
                        Text(s.emptyMat, color = pal.textSecondary, fontSize = 11.sp)
                    } else {
                        task.links.forEach { lk ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.cardSoft)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Link, null, tint = pal.sky, modifier = Modifier.size(16.dp))
                                Text(lk.label.ifBlank { lk.url }, color = pal.sky, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        if (task.images.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(task.images.size) { idx ->
                                    val img = task.images[idx]
                                    Box(
                                        Modifier
                                            .size(92.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(1.dp, pal.border, RoundedCornerShape(14.dp))
                                            .clickable { lightboxPhotoIdx = idx }
                                    ) {
                                        AsyncImage(
                                            model = img.url,
                                            contentDescription = img.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Row(
                                            Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Box(
                                                Modifier
                                                    .size(22.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                                    .clickable { pendingReplacePhotoIdx = idx; imagePicker.launch("image/*") },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Refresh, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                            }
                                            Box(
                                                Modifier
                                                    .size(22.dp)
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .background(Color.Black.copy(alpha = 0.65f))
                                                    .clickable { deletePhotoConfirmIdx = idx },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(Icons.Rounded.Delete, null, tint = Color(0xFFFDA4AF), modifier = Modifier.size(13.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    if (lightboxPhotoIdx in task.images.indices) {
                        val curImg = task.images[lightboxPhotoIdx]
                        Dialog(
                            onDismissRequest = { lightboxPhotoIdx = -1 },
                            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                        ) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(Color(0xF0020617))
                                    .systemBarsPadding()
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(onClick = { lightboxPhotoIdx = -1 }) {
                                        Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (s.isEn) "Close" else "Закрити", color = Color.White)
                                    }
                                    Text(
                                        "${lightboxPhotoIdx + 1} / ${task.images.size}",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(Modifier.width(64.dp))
                                }
                                Box(Modifier.fillMaxWidth().weight(1f).padding(12.dp), contentAlignment = Alignment.Center) {
                                    AsyncImage(
                                        model = curImg.url,
                                        contentDescription = curImg.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))
                                    )
                                }
                                Row(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            pendingReplacePhotoIdx = lightboxPhotoIdx
                                            lightboxPhotoIdx = -1
                                            imagePicker.launch("image/*")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = pal.indigo),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) { Text(if (s.isEn) "Replace" else "Замінити", color = Color.White, fontWeight = FontWeight.Bold) }
                                    Button(
                                        onClick = {
                                            deletePhotoConfirmIdx = lightboxPhotoIdx
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = pal.rose),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) { Text(if (s.isEn) "Delete" else "Видалити", color = Color.White, fontWeight = FontWeight.Bold) }
                                }
                            }
                        }
                    }
                    if (deletePhotoConfirmIdx in task.images.indices) {
                        val delImg = task.images[deletePhotoConfirmIdx]
                        AlertDialog(
                            onDismissRequest = { deletePhotoConfirmIdx = -1 },
                            containerColor = pal.card,
                            shape = RoundedCornerShape(22.dp),
                            title = { Text(if (s.isEn) "Delete photo?" else "Видалити фото?", color = pal.textPrimary, fontWeight = FontWeight.ExtraBold) },
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    AsyncImage(
                                        model = delImg.url,
                                        contentDescription = delImg.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(52.dp).clip(RoundedCornerShape(10.dp))
                                    )
                                    Text(delImg.name, color = pal.textSecondary, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { deletePhotoConfirmIdx = -1 }) {
                                    Text(s.cancel, color = pal.textSecondary)
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        val idxToDel = deletePhotoConfirmIdx
                                        deletePhotoConfirmIdx = -1
                                        lightboxPhotoIdx = -1
                                        onDeleteImage(idxToDel)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = pal.rose),
                                    shape = RoundedCornerShape(10.dp)
                                ) { Text(if (s.isEn) "Delete" else "Видалити", color = Color.White, fontWeight = FontWeight.Bold) }
                            }
                        )
                    }
                    }
                }
            }

            // History & Notes Card
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(s.logsLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newLog,
                            onValueChange = { newLog = it },
                            placeholder = { Text(s.logPh, fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = pal.textPrimary,
                                unfocusedTextColor = pal.textPrimary,
                                focusedBorderColor = pal.indigoLight,
                                unfocusedBorderColor = pal.border,
                                focusedContainerColor = pal.inputBg,
                                unfocusedContainerColor = pal.inputBg
                            )
                        )
                        Box(
                            Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.cardSoft)
                                .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (newLog.isNotBlank()) {
                                        onAddLog(newLog)
                                        newLog = ""
                                    }
                                }
                                .padding(horizontal = 14.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("OK", color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }

                    if (task.logs.isEmpty()) {
                        Text(s.noLogs, color = pal.textSecondary, fontSize = 11.sp)
                    } else {
                        task.logs.forEach { lg ->
                            Column(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.cardSoft)
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(lg.author, color = pal.indigoLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    Text(lg.timestamp, color = pal.textSecondary, fontSize = 10.sp)
                                }
                                Text(lg.note, color = pal.textPrimary, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Save Bar
        HorizontalDivider(color = pal.border.copy(alpha = 0.7f))
        Box(
            Modifier
                .fillMaxWidth()
                .background(pal.bg)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSave(
                        task.copy(
                            title = title.trim().ifBlank { task.title },
                            description = description.trim(),
                            status = status,
                            project = project.trim().ifBlank { "Робота" },
                            group = group.trim(),
                            priority = priority,
                            due = due.trim(),
                            remindAt = remindAt.trim()
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = pal.indigo, contentColor = Color.White)
            ) {
                Text(s.saveChanges, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showGroupPicker) {
        KaizenGroupPickerDialog(
            currentGroup = group,
            groupCounts = groupCounts,
            pal = pal,
            s = s,
            onDismiss = { showGroupPicker = false },
            onSelect = { group = it; showGroupPicker = false }
        )
    }

    if (showDuePicker) {
        KaizenDateTimePickerDialog(
            initialIso = due,
            dateOnly = true,
            pal = pal,
            s = s,
            onDismiss = { showDuePicker = false },
            onConfirm = { due = it; showDuePicker = false }
        )
    }

    if (showRemindPicker) {
        KaizenDateTimePickerDialog(
            initialIso = remindAt,
            dateOnly = false,
            pal = pal,
            s = s,
            onDismiss = { showRemindPicker = false },
            onConfirm = {
                remindAt = it
                showRemindPicker = false
                onShowToast("${s.reminderLbl}: ${s.formatDateTime(it)}")
            }
        )
    }
}

private data class ConfettiParticle(
    val xFrac: Float,
    val yFrac: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val rotSpeed: Float
)

@Composable
private fun ConfettiOverlay(seed: Long) {
    val colors = remember {
        listOf(
            Color(0xFF6366F1),
            Color(0xFF38BDF8),
            Color(0xFF10B981),
            Color(0xFFF59E0B),
            Color(0xFFF43F5E),
            Color(0xFFA855F7)
        )
    }
    val particles = remember(seed) {
        val rng = Random(seed)
        List(52) {
            val angle = rng.nextDouble(-Math.PI * 0.88, -Math.PI * 0.12)
            val speed = rng.nextDouble(280.0, 820.0).toFloat()
            ConfettiParticle(
                xFrac = 0.5f + rng.nextFloat() * 0.18f - 0.09f,
                yFrac = 0.42f + rng.nextFloat() * 0.08f,
                vx = (cos(angle) * speed).toFloat(),
                vy = (sin(angle) * speed).toFloat(),
                size = rng.nextFloat() * 10f + 7f,
                color = colors[rng.nextInt(colors.size)],
                rotSpeed = rng.nextFloat() * 540f - 270f
            )
        }
    }
    val progress = remember(seed) { Animatable(0f) }
    LaunchedEffect(seed) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(1250, easing = LinearOutSlowInEasing))
    }
    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = progress.value
        val sec = t * 1.25f
        val alpha = (1f - (t * t)).coerceIn(0f, 1f)
        particles.forEach { p ->
            val x = size.width * p.xFrac + p.vx * sec
            val y = size.height * p.yFrac + p.vy * sec + 680f * sec * sec
            drawRect(
                color = p.color.copy(alpha = alpha),
                topLeft = Offset(x, y),
                size = androidx.compose.ui.geometry.Size(p.size, p.size * 0.6f)
            )
        }
    }
}
