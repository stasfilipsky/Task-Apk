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
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalDensity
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.combinedClickable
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


internal data class MainTasksActions(
    val onToggleGroupCollapsed: (String) -> Unit,
    val onFilterChange: (String) -> Unit,
    val onToggleGroupBy: () -> Unit,
    val onSync: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenStats: () -> Unit,
    val onOpenNew: (String?) -> Unit,
    val onOpenTask: (String) -> Unit,
    val onOpenProject: (String) -> Unit,
    val onUpdatePriority: (String, String) -> Unit,
    val onUpdateProject: (String, String, ProjectStyle?) -> Unit,
    val onToggleSub: (String, String, Boolean) -> Unit,
    val onAddSubtaskInline: (String, String) -> Unit,
    val onUpdateDue: (String, String) -> Unit,
    val onFlushDeferredDone: (Collection<String>) -> Unit,
    val onQuickToggleDone: (TaskItem) -> Unit,
    val onDropToStatus: (String, String) -> Unit,
    val onDropToGroup: (String, String) -> Unit,
    val onReorderTask: (String, String, Boolean) -> Unit,
    val onReorderGroups: (String, String, Boolean) -> Unit
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MainTasksScreen(
    tasks: List<TaskItem>,
    knownGroups: List<String>,
    collapsedGroups: Set<String>,
    filter: String,
    isSyncing: Boolean,
    isOffline: Boolean,
    groupBy: Boolean,
    projectStyles: Map<String, ProjectStyle>,
    pal: KaizenPalette,
    s: KaizenStrings,
    actions: MainTasksActions
) {
    val onToggleGroupCollapsed = actions.onToggleGroupCollapsed
    val onFilterChange = actions.onFilterChange
    val onToggleGroupBy = actions.onToggleGroupBy
    val onSync = actions.onSync
    val onOpenSettings = actions.onOpenSettings
    val onOpenStats = actions.onOpenStats
    val onOpenNew = actions.onOpenNew
    val onOpenTask = actions.onOpenTask
    val onOpenProject = actions.onOpenProject
    val onUpdatePriority = actions.onUpdatePriority
    val onUpdateProject = actions.onUpdateProject
    val onToggleSub = actions.onToggleSub
    val onAddSubtaskInline = actions.onAddSubtaskInline
    val onUpdateDue = actions.onUpdateDue
    val onFlushDeferredDone = actions.onFlushDeferredDone
    val onQuickToggleDone = actions.onQuickToggleDone
    val onDropToStatus = actions.onDropToStatus
    val onDropToGroup = actions.onDropToGroup
    val onReorderTask = actions.onReorderTask
    val onReorderGroups = actions.onReorderGroups
    val tabOrder = remember { listOf("all", "planned", "in_progress", "done") }
    val tabLabels = listOf(s.fAll, s.fPlanned, s.fInProgress, s.fDone)
    var search by remember { mutableStateOf("") }
    val expandedTaskIds = remember { mutableStateMapOf<String, Boolean>() }
    val heldDoneTaskIds = remember { mutableStateMapOf<String, Boolean>() }
    var prevFilterForDone by remember { mutableStateOf(filter) }
    var quickDateTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickLinksTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickPhotoTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickPrioTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickStatusTask by remember { mutableStateOf<TaskItem?>(null) }
    var quickProjectTask by remember { mutableStateOf<TaskItem?>(null) }
    var dragVelX by remember { mutableStateOf(0f) }
    var groupDragVelX by remember { mutableStateOf(0f) }
    val ctxMain = LocalContext.current
    val scope = rememberCoroutineScope()

    // Native long-press drag-and-drop state (tasks + groups + portal-vortex + tabs hit-zone priority)
    val density = LocalDensity.current
    var draggedTask by remember { mutableStateOf<TaskItem?>(null) }
    var dragPosInRoot by remember { mutableStateOf(Offset.Zero) }
    var draggedGroupName by remember { mutableStateOf<String?>(null) }
    var groupDragPosInRoot by remember { mutableStateOf(Offset.Zero) }
    val statusDropBounds = remember { mutableStateMapOf<String, Rect>() }
    var tabsBarBounds by remember { mutableStateOf<Rect?>(null) }
    val groupDropBounds = remember { mutableStateMapOf<String, Rect>() }
    val groupHeaderBounds = remember { mutableStateMapOf<String, Rect>() }
    val taskDropBounds = remember { mutableStateMapOf<String, Rect>() }
    val rejectShake = remember { Animatable(0f) }
    var absorbedStatus by remember { mutableStateOf<String?>(null) }
    val absorbScale = remember { Animatable(1f) }
    // Portal-vortex absorb animation state
    var vortexTask by remember { mutableStateOf<TaskItem?>(null) }
    var vortexStartPos by remember { mutableStateOf(Offset.Zero) }
    var vortexTargetCenter by remember { mutableStateOf(Offset.Zero) }
    var vortexTargetStatus by remember { mutableStateOf<String?>(null) }
    val vortexProgress = remember { Animatable(0f) }
    val vortexRingProgress = remember { Animatable(0f) }
    var showVortexRing by remember { mutableStateOf(false) }

    val isArchiveNow = filter == "archive"
    val activeFilterKey by rememberUpdatedState(if (isArchiveNow) "archive" else filter)

    // Fail-safe reset on tab/mode switch or dispose
    LaunchedEffect(filter, groupBy) {
        draggedTask = null
        draggedGroupName = null
    }
    DisposableEffect(Unit) {
        onDispose {
            draggedTask = null
            draggedGroupName = null
        }
    }

    val isDoneBlocked by remember {
        derivedStateOf {
            val dt = draggedTask
            dt != null && dt.hasIncompleteSubtasks() && dt.status != TaskStatus.DONE.serverValue
        }
    }
    val isOverTabsBar by remember {
        derivedStateOf {
            val tb = tabsBarBounds
            draggedTask != null && tb != null &&
                dragPosInRoot.y in (tb.top - 42f)..(tb.bottom + 36f) &&
                dragPosInRoot.x in (tb.left - 16f)..(tb.right + 16f)
        }
    }
    val hoveredStatus by remember {
        derivedStateOf {
            if (draggedTask == null) return@derivedStateOf null
            // Archive icon in top bar takes priority when hovered directly
            val archRect = statusDropBounds["archive"]
            if (archRect != null && archRect.inflate(26f).contains(dragPosInRoot)) return@derivedStateOf "archive"
            // Status tabs bar hit-zone always picks a status tab, never falls through to group/task
            if (isOverTabsBar) {
                val tabEntries = statusDropBounds.entries.filter { it.key != "archive" }
                if (tabEntries.isNotEmpty()) {
                    val closest = tabEntries.minByOrNull { kotlin.math.abs(it.value.center.x - dragPosInRoot.x) }
                    return@derivedStateOf closest?.key
                }
            }
            statusDropBounds.entries.firstOrNull { it.key != "archive" && it.value.inflate(24f).contains(dragPosInRoot) }?.key
        }
    }
    val hoveredTaskTarget by remember {
        derivedStateOf {
            val dt = draggedTask ?: return@derivedStateOf null
            if (hoveredStatus != null || isOverTabsBar) return@derivedStateOf null
            val prefix = "$activeFilterKey|"
            val hit = taskDropBounds.entries.firstOrNull { (k, rect) ->
                k.startsWith(prefix) && k.removePrefix(prefix) != dt.id && rect.contains(dragPosInRoot)
            } ?: return@derivedStateOf null
            val targetId = hit.key.removePrefix(prefix)
            val insertBefore = dragPosInRoot.y < hit.value.center.y
            targetId to insertBefore
        }
    }
    val hoveredGroup by remember {
        derivedStateOf {
            if (draggedTask == null || hoveredStatus != null || isOverTabsBar) null
            else {
                val prefix = "$activeFilterKey|"
                groupDropBounds.entries.firstOrNull { (k, rect) ->
                    k.startsWith(prefix) && rect.inflate(10f).contains(dragPosInRoot)
                }?.key?.removePrefix(prefix)
            }
        }
    }
    val hoveredReorderGroup by remember {
        derivedStateOf {
            val dg = draggedGroupName ?: return@derivedStateOf null
            val prefix = "$activeFilterKey|"
            val hit = groupDropBounds.entries.firstOrNull { (k, rect) ->
                k.startsWith(prefix) && k.removePrefix(prefix) != dg && rect.contains(groupDragPosInRoot)
            } ?: return@derivedStateOf null
            val targetG = hit.key.removePrefix(prefix)
            val insertBefore = groupDragPosInRoot.y < hit.value.center.y
            targetG to insertBefore
        }
    }
    val statusIdToLabel = remember {
        mapOf("planned" to TaskStatus.PLANNED.serverValue, "in_progress" to TaskStatus.IN_PROGRESS.serverValue, "done" to TaskStatus.DONE.serverValue, "archive" to TaskStatus.ARCHIVE.serverValue)
    }
    val hapticMain = LocalHapticFeedback.current
    fun finishDrag() {
        val dt = draggedTask
        val hs = hoveredStatus
        val ht = hoveredTaskTarget
        val hg = hoveredGroup
        val releasePos = dragPosInRoot
        draggedTask = null
        dragVelX = 0f
        if (dt != null) {
            when {
                hs != null -> {
                    val target = statusIdToLabel[hs]
                    if (target == TaskStatus.DONE.serverValue && dt.hasIncompleteSubtasks() && dt.status != TaskStatus.DONE.serverValue) {
                        hapticMain.performHapticFeedback(HapticFeedbackType.LongPress)
                        scope.launch {
                            rejectShake.snapTo(0f)
                            for (offset in listOf(-14f, 14f, -10f, 10f, -6f, 6f, 0f)) {
                                rejectShake.animateTo(offset, tween(45, easing = LinearEasing))
                            }
                        }
                        onDropToStatus(dt.id, target)
                    } else if (target != null && target != dt.status) {
                        val targetRect = statusDropBounds[hs]
                        val targetCenter = targetRect?.center ?: releasePos
                        val willOpenConfirm = target == TaskStatus.DONE.serverValue && dt.subtasks.isEmpty()
                        if (!willOpenConfirm) {
                            vortexTask = dt
                            vortexStartPos = releasePos
                            vortexTargetCenter = targetCenter
                            vortexTargetStatus = hs
                            showVortexRing = true
                            scope.launch {
                                vortexProgress.snapTo(0f)
                                vortexRingProgress.snapTo(0f)
                                launch {
                                    vortexRingProgress.animateTo(1f, tween(440, easing = FastOutSlowInEasing))
                                    showVortexRing = false
                                }
                                vortexProgress.animateTo(1f, tween(340, easing = FastOutSlowInEasing))
                                vortexTask = null
                            }
                        }
                        absorbedStatus = hs
                        scope.launch {
                            absorbScale.snapTo(1f)
                            absorbScale.animateTo(1.22f, tween(120, easing = FastOutSlowInEasing))
                            absorbScale.animateTo(1f, spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium))
                            absorbedStatus = null
                        }
                        scope.launch {
                            if (!willOpenConfirm) delay(140)
                            onDropToStatus(dt.id, target)
                        }
                    }
                }
                isOverTabsBar -> {
                    // Released on tab bar (e.g. "Всі") — ignore, do not drop into a group
                }
                ht != null -> {
                    onReorderTask(dt.id, ht.first, ht.second)
                }
                hg != null && hg != dt.displayGroup(s.noGroup) -> {
                    onDropToGroup(dt.id, hg)
                }
            }
        }
    }
    fun finishGroupDrag() {
        val dg = draggedGroupName
        val hr = hoveredReorderGroup
        draggedGroupName = null
        groupDragVelX = 0f
        if (dg != null && hr != null && hr.first != dg) {
            onReorderGroups(dg, hr.first, hr.second)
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
        if (prevFilterForDone == "done" && filter != "done" && heldDoneTaskIds.isNotEmpty()) {
            onFlushDeferredDone(heldDoneTaskIds.keys.toList())
            heldDoneTaskIds.clear()
        }
        prevFilterForDone = filter
        val idx = tabOrder.indexOf(filter)
        if (idx >= 0 && pagerState.currentPage != idx) {
            pagerState.animateScrollToPage(
                page = idx,
                animationSpec = spring(dampingRatio = 0.88f, stiffness = Spring.StiffnessMediumLow)
            )
        }
    }

    val allSubs = remember(tasks) { tasks.flatMap { it.subtasks } }
    val gp = remember(tasks) { computeGlobalProgress(tasks) }
    val doneSubs = gp.doneSteps
    val totalSteps = gp.totalSteps
    val totalPct = gp.pct
    val activeCount = gp.activeTasks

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
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("Kaizen", color = pal.textPrimary, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.2).sp)
                                KaizenLogoMark(tint = pal.indigoLight, height = 18.dp, modifier = Modifier.padding(top = 1.dp))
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
                KaizenHeroProgressCard(
                    tasks = tasks,
                    allSubsSize = allSubs.size,
                    gp = gp,
                    isSyncing = isSyncing,
                    pal = pal,
                    s = s,
                    onOpenStats = onOpenStats
                )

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
                        .onGloballyPositioned { coords -> tabsBarBounds = coords.boundsInRoot() }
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
                                        if (absorbedStatus == fid) {
                                            scaleX = absorbScale.value
                                            scaleY = absorbScale.value
                                        }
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
                    projectStyles = projectStyles,
                    onOpenTaskPhoto = { quickPhotoTask = it },
                    onOpenTaskDate = { quickDateTask = it },
                    onOpenTaskLinks = { quickLinksTask = it },
                    onOpenTaskProject = onOpenProject,
                    onLongPressTaskProject = { quickProjectTask = it },
                    onOpenTaskPriority = { quickPrioTask = it },
                    onOpenTaskStatus = { quickStatusTask = it },
                    onToggleSub = { tid, sid -> onToggleSub(tid, sid, false) },
                    onAddSubtaskInline = onAddSubtaskInline,
                    onQuickToggleDone = onQuickToggleDone,
                    draggingTaskId = draggedTask?.id,
                    dragPosInRoot = dragPosInRoot,
                    draggingGroupName = draggedGroupName,
                    groupDragPosInRoot = groupDragPosInRoot,
                    hoveredGroup = hoveredGroup,
                    hoveredTaskTarget = hoveredTaskTarget,
                    hoveredReorderGroup = hoveredReorderGroup,
                    onGroupBounds = { g, rect -> groupDropBounds["archive|$g"] = rect },
                    onGroupHeaderBounds = { g, rect -> groupHeaderBounds["archive|$g"] = rect },
                    onTaskBounds = { tid, rect -> taskDropBounds["archive|$tid"] = rect },
                    onDragStart = { task, rootPos ->
                        draggedTask = task
                        dragPosInRoot = rootPos
                    },
                    onDragMove = { delta ->
                        dragPosInRoot += delta
                        dragVelX = delta.x.coerceIn(-22f, 22f)
                    },
                    onDragEnd = { finishDrag() },
                    onDragCancel = { draggedTask = null },
                    onGroupDragStart = { g, rootPos ->
                        draggedGroupName = g
                        groupDragPosInRoot = rootPos
                    },
                    onGroupDragMove = { delta ->
                        groupDragPosInRoot += delta
                        groupDragVelX = delta.x.coerceIn(-22f, 22f)
                    },
                    onGroupDragEnd = { finishGroupDrag() },
                    onGroupDragCancel = { draggedGroupName = null }
                )
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    userScrollEnabled = draggedTask == null && draggedGroupName == null,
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
                        projectStyles = projectStyles,
                        onOpenTaskPhoto = { quickPhotoTask = it },
                        onOpenTaskDate = { quickDateTask = it },
                        onOpenTaskLinks = { quickLinksTask = it },
                        onOpenTaskProject = onOpenProject,
                        onLongPressTaskProject = { quickProjectTask = it },
                        onOpenTaskPriority = { quickPrioTask = it },
                        onOpenTaskStatus = { quickStatusTask = it },
                        onToggleSub = { tid, sid ->
                            val isDoneTab = tabOrder[pageIdx] == "done"
                            if (isDoneTab) heldDoneTaskIds[tid] = true
                            onToggleSub(tid, sid, isDoneTab)
                        },
                        onAddSubtaskInline = onAddSubtaskInline,
                        onQuickToggleDone = onQuickToggleDone,
                        draggingTaskId = draggedTask?.id,
                        dragPosInRoot = dragPosInRoot,
                        draggingGroupName = draggedGroupName,
                        groupDragPosInRoot = groupDragPosInRoot,
                        hoveredGroup = hoveredGroup,
                        hoveredTaskTarget = hoveredTaskTarget,
                        hoveredReorderGroup = hoveredReorderGroup,
                        onGroupBounds = { g, rect -> groupDropBounds["${tabOrder[pageIdx]}|$g"] = rect },
                        onGroupHeaderBounds = { g, rect -> groupHeaderBounds["${tabOrder[pageIdx]}|$g"] = rect },
                        onTaskBounds = { tid, rect -> taskDropBounds["${tabOrder[pageIdx]}|$tid"] = rect },
                        onDragStart = { task, rootPos ->
                            draggedTask = task
                            dragPosInRoot = rootPos
                        },
                        onDragMove = { delta ->
                            dragPosInRoot += delta
                            dragVelX = delta.x.coerceIn(-22f, 22f)
                        },
                        onDragEnd = { finishDrag() },
                        onDragCancel = { draggedTask = null },
                        onGroupDragStart = { g, rootPos ->
                            draggedGroupName = g
                            groupDragPosInRoot = rootPos
                        },
                        onGroupDragMove = { delta ->
                            groupDragPosInRoot += delta
                            groupDragVelX = delta.x.coerceIn(-22f, 22f)
                        },
                        onGroupDragEnd = { finishGroupDrag() },
                        onGroupDragCancel = { draggedGroupName = null }
                    )
                }
            }
        }

        // Floating Drag Ghost Card (offset above finger so status tab remains visible)
        draggedTask?.let { dt ->
            var ghostSize by remember { mutableStateOf(IntSize.Zero) }
            val overTab = hoveredStatus != null || isOverTabsBar
            val ghostScale by animateFloatAsState(
                targetValue = if (overTab) 0.62f else 0.96f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "ghostScale"
            )
            val ghostTilt by animateFloatAsState(
                targetValue = if (overTab) 0f else (dragVelX * 0.25f).coerceIn(-5f, 5f),
                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessLow),
                label = "ghostTilt"
            )
            val liftPx = with(density) { (if (overTab) 46.dp else 32.dp).toPx() }
            Box(
                modifier = Modifier
                    .onSizeChanged { ghostSize = it }
                    .offset {
                        IntOffset(
                            (dragPosInRoot.x - ghostSize.width / 2f).roundToInt(),
                            (dragPosInRoot.y - ghostSize.height * 0.65f - liftPx).roundToInt()
                        )
                    }
                    .graphicsLayer {
                        scaleX = ghostScale
                        scaleY = ghostScale
                        rotationZ = animateFloatAsState(targetValue = ghostTilt, animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow), label = "smoothTilt").value
                        alpha = if (overTab) 0.94f else 0.98f
                        shadowElevation = 28f
                    }
                    .width(248.dp)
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
                    } else if (hoveredStatus != null) {
                        val targetLabel = statusIdToLabel[hoveredStatus]?.let { s.statusLabel(it) } ?: ""
                        if (targetLabel.isNotBlank()) {
                            Text(
                                "→ $targetLabel",
                                color = if (hoveredStatus == "done") pal.emerald else pal.indigoLight,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (hoveredGroup != null && !isOverTabsBar && hoveredGroup != dt.displayGroup(s.noGroup)) {
                        Text(
                            "→ $hoveredGroup",
                            color = pal.indigoLight,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        VortexAndGroupOverlays(
            vortexTask = vortexTask,
            vortexProgressVal = vortexProgress.value,
            vortexStartPos = vortexStartPos,
            vortexTargetCenter = vortexTargetCenter,
            vortexTargetStatus = vortexTargetStatus,
            showVortexRing = showVortexRing,
            vortexRingVal = vortexRingProgress.value,
            draggedGroupName = draggedGroupName,
            groupDragPosInRoot = groupDragPosInRoot,
            groupDragVelX = groupDragVelX,
            pal = pal
        )

        // Quick Date Picker Popup (from clicking task date badge)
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

        // Quick Links Popup (from clicking task links badge)
        quickLinksTask?.let { lt ->
            QuickLinksPopupDialog(
                task = lt,
                pal = pal,
                s = s,
                onDismiss = { quickLinksTask = null }
            )
        }

        // Standalone Photo Lightbox (keeps user on main screen)
        quickPhotoTask?.let { pt ->
            StandaloneLightboxDialog(
                images = pt.images,
                onDismiss = { quickPhotoTask = null }
            )
        }

        // Quick Priority Picker
        quickPrioTask?.let { pt ->
            QuickPriorityDialog(
                current = pt.priority,
                pal = pal,
                s = s,
                onDismiss = { quickPrioTask = null },
                onSelect = { pr ->
                    onUpdatePriority(pt.id, pr)
                    quickPrioTask = null
                }
            )
        }

        // Quick Status Picker
        quickStatusTask?.let { st ->
            QuickStatusDialog(
                current = st.status,
                pal = pal,
                s = s,
                onDismiss = { quickStatusTask = null },
                onSelect = { ns ->
                    onDropToStatus(st.id, ns)
                    quickStatusTask = null
                }
            )
        }

        // Quick Project Picker (long-press on project badge)
        quickProjectTask?.let { pt ->
            val allProjs = (tasks.map { it.project } + projectStyles.keys).map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
            ProjectPickerDialog(
                currentProject = pt.project,
                existingProjects = allProjs,
                projectStyles = projectStyles,
                pal = pal,
                s = s,
                onDismiss = { quickProjectTask = null },
                onSelect = { np, cst ->
                    onUpdateProject(pt.id, np, cst)
                    quickProjectTask = null
                }
            )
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
    projectStyles: Map<String, ProjectStyle>,
    onOpenTask: (String) -> Unit,
    onOpenTaskPhoto: (TaskItem) -> Unit,
    onOpenTaskDate: (TaskItem) -> Unit,
    onOpenTaskLinks: (TaskItem) -> Unit,
    onOpenTaskProject: (String) -> Unit,
    onLongPressTaskProject: (TaskItem) -> Unit,
    onOpenTaskPriority: (TaskItem) -> Unit,
    onOpenTaskStatus: (TaskItem) -> Unit,
    onToggleSub: (String, String) -> Unit,
    onAddSubtaskInline: (String, String) -> Unit,
    onQuickToggleDone: (TaskItem) -> Unit,
    draggingTaskId: String?,
    dragPosInRoot: Offset,
    draggingGroupName: String?,
    groupDragPosInRoot: Offset,
    hoveredGroup: String?,
    hoveredTaskTarget: Pair<String, Boolean>?,
    hoveredReorderGroup: Pair<String, Boolean>?,
    onGroupBounds: (String, Rect) -> Unit,
    onGroupHeaderBounds: (String, Rect) -> Unit,
    onTaskBounds: (String, Rect) -> Unit,
    onDragStart: (TaskItem, Offset) -> Unit,
    onDragMove: (Offset) -> Unit,
    onDragEnd: () -> Unit,
    onDragCancel: () -> Unit,
    onGroupDragStart: (String, Offset) -> Unit,
    onGroupDragMove: (Offset) -> Unit,
    onGroupDragEnd: () -> Unit,
    onGroupDragCancel: () -> Unit
) {
    val filtered = remember(tasks, search, filterId) {
        val q = search.trim().lowercase()
        tasks.filter { t ->
            val matchQ = q.isEmpty() ||
                t.title.lowercase().contains(q) ||
                t.project.lowercase().contains(q) ||
                t.group.lowercase().contains(q)
            val matchF = when (filterId) {
                "planned" -> t.status == TaskStatus.PLANNED.serverValue
                "in_progress" -> t.status == TaskStatus.IN_PROGRESS.serverValue
                "done" -> t.status == TaskStatus.DONE.serverValue
                "archive" -> t.status == TaskStatus.ARCHIVE.serverValue
                else -> t.status != TaskStatus.ARCHIVE.serverValue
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

    val listState = rememberLazyListState()
    var listBoundsInRoot by remember { mutableStateOf<Rect?>(null) }
    val curDragPos by rememberUpdatedState(if (draggingTaskId != null) dragPosInRoot else groupDragPosInRoot)
    val isAnyDragging = draggingTaskId != null || draggingGroupName != null
    val densityLocal = LocalDensity.current

    // Smooth edge auto-scroll up/down while dragging a task or group
    LaunchedEffect(isAnyDragging) {
        if (!isAnyDragging) return@LaunchedEffect
        val edgePx = with(densityLocal) { 88.dp.toPx() }
        val maxSpeedPx = with(densityLocal) { 11.dp.toPx() }
        while (true) {
            val bounds = listBoundsInRoot
            val pos = curDragPos
            if (bounds != null && bounds.height > edgePx * 1.5f) {
                val distTop = pos.y - bounds.top
                val distBot = bounds.bottom - pos.y
                when {
                    distTop in -80f..edgePx && listState.canScrollBackward -> {
                        val factor = ((edgePx - distTop) / edgePx).coerceIn(0.2f, 1.35f)
                        listState.scrollBy(-maxSpeedPx * factor)
                    }
                    distBot in -80f..edgePx && listState.canScrollForward -> {
                        val factor = ((edgePx - distBot) / edgePx).coerceIn(0.2f, 1.35f)
                        listState.scrollBy(maxSpeedPx * factor)
                    }
                }
            }
            delay(16)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { coords -> listBoundsInRoot = coords.boundsInRoot() }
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
                    val isDraggingThisGrp = draggingGroupName == groupName
                    val insertGrpBefore = hoveredReorderGroup?.first == groupName && hoveredReorderGroup?.second == true
                    val insertGrpAfter = hoveredReorderGroup?.first == groupName && hoveredReorderGroup?.second == false
                    var grpHdrTopLeft by remember { mutableStateOf(Offset.Zero) }
                    val grpHaptic = LocalHapticFeedback.current
                    val curOnGrpStart by rememberUpdatedState(onGroupDragStart)
                    val curOnGrpMove by rememberUpdatedState(onGroupDragMove)
                    val curOnGrpEnd by rememberUpdatedState(onGroupDragEnd)
                    val curOnGrpCancel by rememberUpdatedState(onGroupDragCancel)
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .alpha(if (isDraggingThisGrp) 0.35f else 1f)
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
                        val topGrpGap by animateDpAsState(if (insertGrpBefore) 14.dp else 0.dp, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow), label = "grpTopGap")
                        if (topGrpGap > 0.dp) {
                            Box(Modifier.fillMaxWidth().height(topGrpGap), contentAlignment = Alignment.Center) {
                                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)).background(pal.indigoLight))
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { coords ->
                                    val r = coords.boundsInRoot()
                                    grpHdrTopLeft = r.topLeft
                                    onGroupHeaderBounds(groupName, r)
                                }
                                .pointerInput(groupName) {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { localOffset ->
                                            grpHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            curOnGrpStart(groupName, grpHdrTopLeft + localOffset)
                                        },
                                        onDrag = { change, dragAmount ->
                                            change.consume()
                                            curOnGrpMove(dragAmount)
                                        },
                                        onDragEnd = { curOnGrpEnd() },
                                        onDragCancel = { curOnGrpCancel() }
                                    )
                                }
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
                                        .background(pal.indigo.copy(alpha = 0.16f))
                                        .border(1.dp, pal.indigoLight.copy(alpha = 0.40f), CircleShape)
                                        .padding(horizontal = 7.dp, vertical = 1.5.dp)
                                ) {
                                    Text("${groupTasks.size}", color = pal.indigoLight, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                        val insertBeforeHere = hoveredTaskTarget?.first == t.id && hoveredTaskTarget.second
                                        val insertAfterHere = hoveredTaskTarget?.first == t.id && !hoveredTaskTarget.second
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onGloballyPositioned { coords -> onTaskBounds(t.id, coords.boundsInRoot()) }
                                        ) {
                                            val topGap by animateDpAsState(if (insertBeforeHere) 14.dp else 0.dp, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow), label = "tTopGap")
                                            if (topGap > 0.dp) {
                                                Box(Modifier.fillMaxWidth().height(topGap), contentAlignment = Alignment.Center) {
                                                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)).background(pal.indigoLight))
                                                }
                                            }
                                            TaskCardItem(
                                                task = t,
                                                expanded = expandedTaskIds[t.id] == true,
                                                pal = pal,
                                                s = s,
                                                onOpen = { onOpenTask(t.id) },
                                                projectStyle = projectStyles[t.project],
                                                onOpenPhoto = { onOpenTaskPhoto(t) },
                                                onOpenDate = { onOpenTaskDate(t) },
                                                onOpenLinks = { onOpenTaskLinks(t) },
                                                onOpenProject = { onOpenTaskProject(t.project) },
                                                onLongPressProject = { onLongPressTaskProject(t) },
                                                onOpenPriority = { onOpenTaskPriority(t) },
                                                onOpenStatus = { onOpenTaskStatus(t) },
                                                onToggleExpand = { expandedTaskIds[t.id] = !(expandedTaskIds[t.id] ?: false) },
                                                onToggleSub = { sid -> onToggleSub(t.id, sid) },
                                                onAddSubInline = { txt -> onAddSubtaskInline(t.id, txt) },
                                                onQuickToggleDone = { onQuickToggleDone(t) },
                                                isDragging = draggingTaskId == t.id,
                                                onDragStart = { rootPos -> onDragStart(t, rootPos) },
                                                onDragMove = onDragMove,
                                                onDragEnd = onDragEnd,
                                                onDragCancel = onDragCancel
                                            )
                                            val botGap by animateDpAsState(if (insertAfterHere) 14.dp else 0.dp, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow), label = "tBotGap")
                                            if (botGap > 0.dp) {
                                                Box(Modifier.fillMaxWidth().height(botGap), contentAlignment = Alignment.Center) {
                                                    Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)).background(pal.indigoLight))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        val botGrpGap by animateDpAsState(if (insertGrpAfter) 14.dp else 0.dp, spring(dampingRatio = 0.86f, stiffness = Spring.StiffnessMediumLow), label = "grpBotGap")
                        if (botGrpGap > 0.dp) {
                            Box(Modifier.fillMaxWidth().height(botGrpGap), contentAlignment = Alignment.Center) {
                                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(999.dp)).background(pal.indigoLight))
                            }
                        }
                    }
                }
            }
        } else {
            items(filtered.distinctBy { it.id }, key = { "$filterId:${it.id}" }) { t ->
                TaskCardItem(
                    task = t,
                    expanded = expandedTaskIds[t.id] == true,
                    pal = pal,
                    s = s,
                    onOpen = { onOpenTask(t.id) },
                    projectStyle = projectStyles[t.project],
                    onOpenPhoto = { onOpenTaskPhoto(t) },
                    onOpenDate = { onOpenTaskDate(t) },
                    onOpenLinks = { onOpenTaskLinks(t) },
                    onOpenProject = { onOpenTaskProject(t.project) },
                    onLongPressProject = { onLongPressTaskProject(t) },
                    onOpenPriority = { onOpenTaskPriority(t) },
                    onOpenStatus = { onOpenTaskStatus(t) },
                    onToggleExpand = { expandedTaskIds[t.id] = !(expandedTaskIds[t.id] ?: false) },
                    onToggleSub = { sid -> onToggleSub(t.id, sid) },
                    onAddSubInline = { txt -> onAddSubtaskInline(t.id, txt) },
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun TaskCardItem(
    task: TaskItem,
    expanded: Boolean,
    pal: KaizenPalette,
    s: KaizenStrings,
    onOpen: () -> Unit,
    projectStyle: ProjectStyle? = null,
    showGroupChip: Boolean = false,
    onOpenPhoto: () -> Unit = {},
    onOpenDate: () -> Unit = {},
    onOpenLinks: () -> Unit = {},
    onOpenProject: () -> Unit = {},
    onLongPressProject: () -> Unit = {},
    onOpenPriority: () -> Unit = {},
    onOpenStatus: () -> Unit = {},
    onToggleExpand: () -> Unit,
    onToggleSub: (String) -> Unit,
    onAddSubInline: (String) -> Unit = {},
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
    val dueBadge = dueBadgeInfo(task.due, task.status == TaskStatus.DONE.serverValue, s)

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
            .border(1.dp, if (task.status == TaskStatus.DONE.serverValue) pal.emerald.copy(alpha = 0.35f) else pal.border, RoundedCornerShape(18.dp))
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
            val projAccent = parseHexColor(projectStyle?.colorHex ?: "#818CF8", pal.indigoLight)
            val projIcon = projectStyle?.iconKey ?: "target"
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(projAccent.copy(alpha = 0.12f))
                        .border(1.dp, projAccent.copy(alpha = 0.30f), RoundedCornerShape(7.dp))
                        .combinedClickable(
                            onClick = { onOpenProject() },
                            onLongClick = { onLongPressProject() }
                        )
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ProjectVectorIcon(iconKey = projIcon, tint = projAccent, size = 11.dp)
                    Text(task.project, color = projAccent, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(prioColor.copy(alpha = 0.16f))
                        .border(1.dp, prioColor.copy(alpha = 0.32f), RoundedCornerShape(7.dp))
                        .clickable { onOpenPriority() }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(task.priority, color = prioColor, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
                Box(
                    Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(pal.border.copy(alpha = 0.55f))
                        .clickable { onOpenStatus() }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(task.status, color = pal.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                }
                if (showGroupChip && task.group.isNotBlank()) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(pal.bg.copy(alpha = 0.65f))
                            .border(1.dp, pal.border.copy(alpha = 0.7f), RoundedCornerShape(7.dp))
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    ) {
                        Text(task.group, color = pal.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                    }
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
            color = if (task.status == TaskStatus.DONE.serverValue) pal.textSecondary else pal.textPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textDecoration = if (task.status == TaskStatus.DONE.serverValue) TextDecoration.LineThrough else TextDecoration.None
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
                if (dueBadge != null) {
                    val (label, col) = dueBadge
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(col.copy(alpha = 0.16f))
                            .border(1.dp, col.copy(alpha = 0.35f), RoundedCornerShape(7.dp))
                            .clickable { onOpenDate() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(label, color = col, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    }
                } else if (task.status != TaskStatus.ARCHIVE.serverValue) {
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(pal.border.copy(alpha = 0.35f))
                            .clickable { onOpenDate() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(if (s.isEn) "+ Date" else "+ Дата", color = pal.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (task.images.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(pal.indigo.copy(alpha = 0.14f))
                            .border(1.dp, pal.indigo.copy(alpha = 0.30f), RoundedCornerShape(7.dp))
                            .clickable { onOpenPhoto() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("🖼 ${task.images.size}", color = pal.indigoLight, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
                if (task.links.isNotEmpty()) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(pal.sky.copy(alpha = 0.14f))
                            .border(1.dp, pal.sky.copy(alpha = 0.30f), RoundedCornerShape(7.dp))
                            .clickable { onOpenLinks() }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("🔗 ${task.links.size}", color = pal.sky, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (task.subtasks.isEmpty() && task.status != TaskStatus.ARCHIVE.serverValue) {
                    val isDone = task.status == TaskStatus.DONE.serverValue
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
                if (task.status != TaskStatus.ARCHIVE.serverValue) {
                    var quickSubText by remember(task.id) { mutableStateOf("") }
                    val quickBringIntoView = remember(task.id) { BringIntoViewRequester() }
                    val quickScope = rememberCoroutineScope()
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(quickBringIntoView)
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(pal.inputBg)
                                .border(1.dp, pal.border, RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            if (quickSubText.isEmpty()) {
                                Text(s.newSubPh, color = pal.textSecondary.copy(alpha = 0.7f), fontSize = 11.sp)
                            }
                            BasicTextField(
                                value = quickSubText,
                                onValueChange = { quickSubText = it },
                                singleLine = true,
                                textStyle = androidx.compose.ui.text.TextStyle(color = pal.textPrimary, fontSize = 11.sp),
                                cursorBrush = SolidColor(pal.indigoLight),
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Sentences,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(onDone = {
                                    if (quickSubText.isNotBlank()) {
                                        onAddSubInline(quickSubText)
                                        quickSubText = ""
                                        quickScope.launch {
                                            delay(90)
                                            quickBringIntoView.bringIntoView()
                                        }
                                    }
                                }),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (quickSubText.isNotBlank()) pal.indigo else pal.border.copy(alpha = 0.5f))
                                .clickable {
                                    if (quickSubText.isNotBlank()) {
                                        onAddSubInline(quickSubText)
                                        quickSubText = ""
                                        quickScope.launch {
                                            delay(90)
                                            quickBringIntoView.bringIntoView()
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun KaizenHeroProgressCard(
    tasks: List<TaskItem>,
    allSubsSize: Int,
    gp: GlobalProgressStats,
    isSyncing: Boolean,
    pal: KaizenPalette,
    s: KaizenStrings,
    onOpenStats: () -> Unit
) {
    val doneSubs = gp.doneSteps
    val totalSteps = gp.totalSteps
    val totalPct = gp.pct
    val activeCount = gp.activeTasks
                // Tappable Hero Progress Card -> Opens Full Analytics Screen
                val todayStr = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date()) }
                val overdueCnt = remember(tasks) {
                    tasks.count { t ->
                        t.status != TaskStatus.DONE.serverValue && t.status != TaskStatus.ARCHIVE.serverValue &&
                            t.due.length >= 10 && t.due.take(10) < todayStr
                    }
                }
                val isAllDoneHero = gp.isAllDone
                val heroInf = rememberInfiniteTransition(label = "hero_fx")
                val zeroBreatheScale by heroInf.animateFloat(
                    initialValue = 1f,
                    targetValue = 1.018f,
                    animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    label = "zeroBreathe"
                )
                val overduePulseAlpha by heroInf.animateFloat(
                    initialValue = 0.42f,
                    targetValue = 0.95f,
                    animationSpec = infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    label = "overduePulse"
                )
                val syncPulseAlpha by heroInf.animateFloat(
                    initialValue = 0f,
                    targetValue = 0.14f,
                    animationSpec = infiniteRepeatable(tween(680, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                    label = "syncPulse"
                )
                val doneShimmer by heroInf.animateFloat(
                    initialValue = 0f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Reverse),
                    label = "doneShimmer"
                )
                // Gleam sweep triggered when a task or subtask is added
                val gleamProgress = remember { Animatable(-0.5f) }
                var prevTaskCount by remember { mutableStateOf(tasks.size) }
                var prevSubCount by remember { mutableStateOf(allSubsSize) }
                LaunchedEffect(tasks.size, allSubsSize) {
                    if (tasks.size > prevTaskCount || allSubsSize > prevSubCount) {
                        gleamProgress.snapTo(-0.5f)
                        gleamProgress.animateTo(1.5f, tween(780, easing = FastOutSlowInEasing))
                    }
                    prevTaskCount = tasks.size
                    prevSubCount = allSubsSize
                }
                val heroBg = if (isAllDoneHero) {
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF059669), Color(0xFF0D9488), Color(0xFF0284C7), Color(0xFF10B981)),
                        start = Offset(doneShimmer * 220f, 0f),
                        end = Offset(600f + doneShimmer * 260f, 240f)
                    )
                } else pal.heroBrush
                val heroBorderColor = when {
                    isAllDoneHero -> Color(0xFF6EE7B7).copy(alpha = 0.88f)
                    overdueCnt > 0 -> Color(0xFFFB923C).copy(alpha = overduePulseAlpha)
                    else -> Color.White.copy(alpha = 0.22f)
                }
                val animHeroPct by animateFloatAsState(
                    targetValue = totalPct.toFloat(),
                    animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                    label = "heroRingPct"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (totalPct == 0 && !isAllDoneHero && overdueCnt == 0) {
                                scaleX = zeroBreatheScale
                                scaleY = zeroBreatheScale
                            }
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(heroBg)
                        .border(if (overdueCnt > 0 && !isAllDoneHero) 1.5.dp else 1.dp, heroBorderColor, RoundedCornerShape(20.dp))
                        .clickable { onOpenStats() }
                ) {
                    if (isSyncing) {
                        Box(
                            Modifier
                                .matchParentSize()
                                .background(Color.White.copy(alpha = syncPulseAlpha))
                        )
                    }
                    if (gleamProgress.value in -0.45f..1.45f) {
                        androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                            val gx = size.width * gleamProgress.value
                            drawRect(
                                brush = Brush.linearGradient(
                                    colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.28f), Color.Transparent),
                                    start = Offset(gx - 90f, 0f),
                                    end = Offset(gx + 90f, size.height)
                                )
                            )
                        }
                    }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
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
                            s.ofSubtasks(doneSubs, totalSteps),
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(Color.White.copy(alpha = 0.20f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    if (isAllDoneHero) (if (s.isEn) "All ${gp.totalTasks} tasks done" else "Усі ${gp.totalTasks} задачі готові")
                                    else (if (s.isEn) "Tasks: ${gp.doneTasks}/${gp.totalTasks} · Left: $activeCount" else "Задач: ${gp.doneTasks}/${gp.totalTasks} · Лишилось: $activeCount"),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                if (s.isEn) "Stats ›" else "Прогрес ›",
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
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
                }


}

@Composable
internal fun QuickLinksPopupDialog(
    task: TaskItem,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit
) {
    val ctxMain = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(
                    if (s.isEn) "Links · ${task.title}" else "Вкладення · ${task.title}",
                    color = pal.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, null, tint = pal.textSecondary, modifier = Modifier.size(18.dp))
                }
            }
            task.links.forEach { link ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.bg.copy(alpha = 0.6f))
                        .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                        .clickable {
                            try {
                                val u = link.url.trim()
                                val fixed = if (u.startsWith("http://") || u.startsWith("https://")) u else "https://$u"
                                ctxMain.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(fixed)))
                            } catch (_: Exception) {}
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Link, null, tint = pal.sky, modifier = Modifier.size(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(link.label.ifBlank { link.url }, color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (link.label.isNotBlank()) {
                            Text(link.url, color = pal.textSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Icon(Icons.Rounded.OpenInNew, null, tint = pal.indigoLight, modifier = Modifier.size(15.dp))
                }
            }
        }
    }
}

@Composable
private fun VortexAndGroupOverlays(
    vortexTask: TaskItem?,
    vortexProgressVal: Float,
    vortexStartPos: Offset,
    vortexTargetCenter: Offset,
    vortexTargetStatus: String?,
    showVortexRing: Boolean,
    vortexRingVal: Float,
    draggedGroupName: String?,
    groupDragPosInRoot: Offset,
    groupDragVelX: Float,
    pal: KaizenPalette
) {
    val density = LocalDensity.current
    vortexTask?.let { vt ->
        var vSize by remember { mutableStateOf(IntSize.Zero) }
        val p = vortexProgressVal
        val curX = vortexStartPos.x + (vortexTargetCenter.x - vortexStartPos.x) * p
        val curY = vortexStartPos.y + (vortexTargetCenter.y - vortexStartPos.y) * p
        val vScale = (0.86f * (1f - p * 0.86f)).coerceAtLeast(0.08f)
        val vAlpha = (1f - ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)).coerceIn(0f, 1f)
        val vRot = p * 22f
        val accentCol = if (vortexTargetStatus == "done") pal.emerald else pal.indigoLight
        Box(
            modifier = Modifier
                .onSizeChanged { vSize = it }
                .offset { IntOffset((curX - vSize.width / 2f).roundToInt(), (curY - vSize.height / 2f).roundToInt()) }
                .graphicsLayer {
                    scaleX = vScale; scaleY = vScale; rotationZ = vRot; alpha = vAlpha; shadowElevation = 24f * (1f - p)
                }
                .width(220.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(pal.card)
                .border(2.dp, accentCol, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Text(vt.title, color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    if (showVortexRing) {
        val rp = vortexRingVal
        val ringColor = if (vortexTargetStatus == "done") pal.emerald else pal.indigoLight
        androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                color = ringColor.copy(alpha = (1f - rp) * 0.82f),
                radius = (14.dp + 38.dp * rp).toPx(),
                center = vortexTargetCenter,
                style = Stroke(width = (3.5.dp * (1f - rp * 0.65f)).toPx())
            )
        }
    }
    draggedGroupName?.let { dg ->
        var pillSize by remember { mutableStateOf(IntSize.Zero) }
        Box(
            modifier = Modifier
                .onSizeChanged { pillSize = it }
                .offset {
                    IntOffset(
                        (groupDragPosInRoot.x - pillSize.width / 2f).roundToInt(),
                        (groupDragPosInRoot.y - pillSize.height - with(density) { 26.dp.toPx() }).roundToInt()
                    )
                }
                .graphicsLayer {
                    rotationZ = (groupDragVelX * 0.22f).coerceIn(-4f, 4f)
                    scaleX = 1.04f; scaleY = 1.04f; shadowElevation = 24f
                }
                .clip(RoundedCornerShape(12.dp))
                .background(pal.card)
                .border(1.5.dp, pal.indigoLight, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.DragIndicator, null, tint = pal.indigoLight, modifier = Modifier.size(16.dp))
                Text(dg.uppercase(), color = pal.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
            }
        }
    }
}
