package com.tasktracker.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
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
    val isSyncing by vm.isSyncing.collectAsState()
    val isOffline by vm.isOffline.collectAsState()
    val darkMode by vm.darkMode.collectAsState()
    val lang by vm.lang.collectAsState()
    val groupBy by vm.groupBy.collectAsState()
    val openTaskId by vm.openTaskId.collectAsState()
    val toast by vm.toast.collectAsState()

    val pal = kaizenPalette(darkMode)
    val s = KaizenStrings(lang)

    var showSplash by remember { mutableStateOf(true) }
    var showNewDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var deleteConfirmTask by remember { mutableStateOf<TaskItem?>(null) }

    LaunchedEffect(openNewFlag.value) {
        if (openNewFlag.value) {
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

    val groupCounts = remember(tasks, s.noGroup) {
        val map = linkedMapOf<String, Int>()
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

        AnimatedContent(
            targetState = openTask,
            transitionSpec = {
                if (targetState != null) {
                    (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(240))) togetherWith
                        (slideOutHorizontally(tween(220)) { -it / 5 } + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(tween(220)) { -it / 5 } + fadeIn(tween(220))) togetherWith
                        (slideOutHorizontally(tween(240)) { it / 3 } + fadeOut(tween(180)))
                }
            },
            label = "screen_transition"
        ) { targetTask ->
            if (targetTask != null) {
                TaskDetailScreen(
                    task = targetTask,
                    groupCounts = groupCounts,
                    pal = pal,
                    s = s,
                    onBack = { vm.openTask(null) },
                    onSave = { updated -> vm.updateTask(updated, closeAfter = true) },
                    onDeleteAsk = { deleteConfirmTask = targetTask },
                    onToggleSub = { subId -> vm.toggleSubtask(targetTask.id, subId) },
                    onAddSub = { txt -> vm.addSubtask(targetTask.id, txt) },
                    onDeleteSub = { subId -> vm.deleteSubtask(targetTask.id, subId) },
                    onAddLog = { note -> vm.addLog(targetTask.id, note) },
                    onUploadImage = { uri -> vm.uploadImage(targetTask.id, uri) },
                    onShowToast = { msg -> vm.showToast(msg) }
                )
            } else {
                MainTasksScreen(
                    tasks = tasks,
                    isSyncing = isSyncing,
                    isOffline = isOffline,
                    groupBy = groupBy,
                    pal = pal,
                    s = s,
                    onToggleGroupBy = { vm.toggleGroupBy() },
                    onSync = { vm.sync() },
                    onOpenSettings = { showSettingsDialog = true },
                    onOpenNew = { showNewDialog = true },
                    onOpenTask = { vm.openTask(it) },
                    onToggleSub = { tid, sid -> vm.toggleSubtask(tid, sid) }
                )
            }
        }

        // Animated Toast Pill
        AnimatedVisibility(
            visible = toast != null,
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
                onDismiss = { showNewDialog = false },
                onCreate = { title, proj, grp, prio, due ->
                    vm.createTask(title, proj, grp, prio, due)
                    showNewDialog = false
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

        // Animated Splash Screen Overlay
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

@Composable
private fun MainTasksScreen(
    tasks: List<TaskItem>,
    isSyncing: Boolean,
    isOffline: Boolean,
    groupBy: Boolean,
    pal: KaizenPalette,
    s: KaizenStrings,
    onToggleGroupBy: () -> Unit,
    onSync: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenNew: () -> Unit,
    onOpenTask: (String) -> Unit,
    onToggleSub: (String, String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("active") }
    val collapsedGroups = remember { mutableStateMapOf<String, Boolean>() }
    val expandedTaskIds = remember { mutableStateMapOf<String, Boolean>() }

    val allSubs = remember(tasks) { tasks.flatMap { it.subtasks } }
    val doneSubs = remember(allSubs) { allSubs.count { it.done } }
    val totalPct = if (allSubs.isEmpty()) 0 else ((doneSubs.toFloat() / allSubs.size) * 100).toInt()
    val activeCount = remember(tasks) { tasks.count { it.status != "Готово" && it.status != "Архів" } }

    val filtered = remember(tasks, search, filter) {
        tasks.filter { t ->
            val q = search.trim().lowercase()
            val matchQ = q.isEmpty() ||
                t.title.lowercase().contains(q) ||
                t.project.lowercase().contains(q) ||
                t.group.lowercase().contains(q)
            val matchF = when (filter) {
                "active" -> t.status != "Готово" && t.status != "Архів"
                "done" -> t.status == "Готово"
                "archive" -> t.status == "Архів"
                else -> true
            }
            matchQ && matchF
        }
    }

    val spinTrans = rememberInfiniteTransition(label = "sync_spin")
    val spinAngle by spinTrans.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(750, easing = LinearEasing)),
        label = "sync_angle"
    )

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top App Bar
            item {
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
            }

            // Hero Progress Card
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(pal.heroBrush)
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            s.totalProgress.uppercase(),
                            color = Color(0xFFE0E7FF),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        )
                        Text(
                            s.ofSubtasks(doneSubs, allSubs.size),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            s.activeTasks(activeCount),
                            color = Color(0xFFE0E7FF),
                            fontSize = 11.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                            .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("$totalPct%", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(s.searchPh, fontSize = 13.sp, color = pal.textSecondary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, tint = pal.textSecondary, modifier = Modifier.size(19.dp)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = pal.textPrimary,
                        unfocusedTextColor = pal.textPrimary,
                        focusedBorderColor = pal.indigoLight,
                        unfocusedBorderColor = pal.border,
                        focusedContainerColor = pal.card,
                        unfocusedContainerColor = pal.card
                    )
                )
            }

            // Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val tabs = listOf("active" to s.fActive, "all" to s.fAll, "done" to s.fDone, "archive" to s.fArchive)
                    items(tabs) { (id, lbl) ->
                        val active = filter == id
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) pal.indigo else pal.card)
                                .border(1.dp, if (active) pal.indigo else pal.border, CircleShape)
                                .clickable { filter = id }
                                .padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            Text(
                                lbl,
                                color = if (active) Color.White else pal.textSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Empty State
            if (filtered.isEmpty()) {
                item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) {
                        Text(s.noTasks, color = pal.textSecondary, fontSize = 13.sp)
                    }
                }
            } else if (groupBy) {
                val grouped = filtered.groupBy { it.displayGroup(s.noGroup) }
                grouped.forEach { (gName, gTasks) ->
                    val collapsed = collapsedGroups[gName] == true
                    val gDone = gTasks.sumOf { t -> t.subtasks.count { it.done } }
                    val gTot = gTasks.sumOf { t -> t.subtasks.size }

                    item(key = "hdr_$gName") {
                        val chevRot by animateFloatAsState(if (collapsed) -90f else 0f, tween(200), label = "g_chev")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { collapsedGroups[gName] = !collapsed }
                                .padding(horizontal = 4.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(
                                    Icons.Rounded.KeyboardArrowDown,
                                    null,
                                    tint = pal.textSecondary,
                                    modifier = Modifier.size(18.dp).rotate(chevRot)
                                )
                                Text(
                                    gName.uppercase(),
                                    color = pal.textPrimary.copy(alpha = 0.85f),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.7.sp
                                )
                                Text(
                                    "${gTasks.size}",
                                    color = pal.textSecondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(pal.card)
                                        .border(1.dp, pal.border, CircleShape)
                                        .padding(horizontal = 7.dp, vertical = 1.dp)
                                )
                            }
                            Text("$gDone/$gTot", color = pal.indigoLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }

                    if (!collapsed) {
                        items(gTasks, key = { it.id }) { task ->
                            TaskCardItem(
                                task = task,
                                expanded = expandedTaskIds[task.id] ?: (tasks.size <= 2),
                                pal = pal,
                                s = s,
                                onToggleExpand = {
                                    val cur = expandedTaskIds[task.id] ?: (tasks.size <= 2)
                                    expandedTaskIds[task.id] = !cur
                                },
                                onOpenTask = { onOpenTask(task.id) },
                                onToggleSub = { sid -> onToggleSub(task.id, sid) }
                            )
                        }
                    }
                }
            } else {
                items(filtered, key = { it.id }) { task ->
                    TaskCardItem(
                        task = task,
                        expanded = expandedTaskIds[task.id] ?: false,
                        pal = pal,
                        s = s,
                        onToggleExpand = { expandedTaskIds[task.id] = !(expandedTaskIds[task.id] ?: false) },
                        onOpenTask = { onOpenTask(task.id) },
                        onToggleSub = { sid -> onToggleSub(task.id, sid) }
                    )
                }
            }
        }

        // Floating Action Button
        FloatingActionButton(
            onClick = onOpenNew,
            containerColor = pal.indigo,
            contentColor = Color.White,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
        ) {
            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun TaskCardItem(
    task: TaskItem,
    expanded: Boolean,
    pal: KaizenPalette,
    s: KaizenStrings,
    onToggleExpand: () -> Unit,
    onOpenTask: () -> Unit,
    onToggleSub: (String) -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val pct = task.progressPercent()
    val animPct by animateFloatAsState(
        targetValue = pct / 100f,
        animationSpec = tween(360, easing = FastOutSlowInEasing),
        label = "card_prog"
    )
    val chevRot by animateFloatAsState(if (expanded) 180f else 0f, tween(220), label = "s_chev")

    val prioColor = when (task.priority) {
        "Високий" -> pal.rose
        "Середній" -> pal.amber
        else -> pal.emerald
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow))
            .clip(RoundedCornerShape(18.dp))
            .background(pal.card)
            .border(1.dp, pal.border, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Clickable header opens full Task Detail Page
        Column(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenTask),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(task.project, color = pal.indigoLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(prioColor.copy(alpha = 0.16f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(task.priority, color = prioColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(
                    "$pct%",
                    color = if (pct == 100) pal.emerald else pal.indigoLight,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Text(
                task.title,
                color = pal.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                lineHeight = 20.sp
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
        }

        // Meta + Expand/Collapse Subtasks Row
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (task.due.isBlank()) s.noDue else s.formatDateOnly(task.due),
                    color = pal.textSecondary,
                    fontSize = 11.sp
                )
                if (task.remindAt.isNotBlank()) {
                    Icon(Icons.Rounded.Alarm, null, tint = pal.indigoLight, modifier = Modifier.size(13.dp))
                }
                if (task.images.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Icon(Icons.Rounded.Image, null, tint = pal.textSecondary, modifier = Modifier.size(13.dp))
                        Text("${task.images.size}", color = pal.textSecondary, fontSize = 11.sp)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    s.subtasksCount(task.subtasks.count { it.done }, task.subtasks.size),
                    color = pal.indigoLight,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    null,
                    tint = pal.indigoLight,
                    modifier = Modifier.size(16.dp).rotate(chevRot)
                )
            }
        }

        // Collapsible Subtasks List
        if (expanded) {
            HorizontalDivider(color = pal.border.copy(alpha = 0.7f))
            if (task.subtasks.isEmpty()) {
                Text(s.noSubtasks, color = pal.textSecondary, fontSize = 12.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    task.subtasks.forEach { sub ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onToggleSub(sub.id)
                                }
                                .padding(vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(20.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (sub.done) pal.indigo else Color.Transparent)
                                    .border(1.5.dp, if (sub.done) pal.indigo else pal.textSecondary, RoundedCornerShape(6.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (sub.done) {
                                    Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                            Text(
                                sub.text,
                                color = if (sub.done) pal.textSecondary else pal.textPrimary,
                                textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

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
    onDeleteSub: (String) -> Unit,
    onAddLog: (String) -> Unit,
    onUploadImage: (android.net.Uri) -> Unit,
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

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) onUploadImage(uri)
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

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text(s.descLbl, fontSize = 11.sp) },
                        placeholder = { Text(s.descPh, fontSize = 12.sp) },
                        minLines = 2,
                        maxLines = 4,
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
                }
            }

            // Status Chips
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(s.statusLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val statuses = listOf("До виконання", "В роботі", "На перевірці", "Готово", "Архів")
                        items(statuses) { st ->
                            val active = status == st
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) pal.indigo else pal.card)
                                    .border(1.dp, if (active) pal.indigo else pal.border, RoundedCornerShape(12.dp))
                                    .clickable { status = st }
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
                        OutlinedTextField(
                            value = project,
                            onValueChange = { project = it },
                            label = { Text(s.projectLbl, fontSize = 11.sp) },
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

                    task.subtasks.forEach { sub ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.cardSoft)
                                .padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                            Text(
                                sub.text,
                                color = if (sub.done) pal.textSecondary else pal.textPrimary,
                                textDecoration = if (sub.done) TextDecoration.LineThrough else TextDecoration.None,
                                fontSize = 13.sp,
                                modifier = Modifier.weight(1f)
                            )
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
                                .clickable { imagePicker.launch("image/*") }
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(s.addPhoto, color = pal.indigoLight, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(task.images) { img ->
                                    AsyncImage(
                                        model = img.url,
                                        contentDescription = img.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                                    )
                                }
                            }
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
