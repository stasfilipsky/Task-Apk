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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
internal fun TaskDetailScreen(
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
    onAutoSaveDescription: (String) -> Unit,
    onShowToast: (String) -> Unit,
    initialLightboxIdx: Int = -1,
    existingProjects: List<String> = emptyList(),
    projectStyles: Map<String, ProjectStyle> = emptyMap(),
    onSaveProjectStyle: (String, ProjectStyle) -> Unit = { _, _ -> }
) {
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current

    var title by remember(task.id) { mutableStateOf(task.title) }
    var description by remember(task.id) { mutableStateOf(task.description) }
    var lastSavedDesc by remember(task.id) { mutableStateOf(task.description) }
    val curOnAutoSaveDesc by rememberUpdatedState(onAutoSaveDescription)
    LaunchedEffect(task.id, description) {
        if (description == lastSavedDesc) return@LaunchedEffect
        delay(650)
        if (description != lastSavedDesc) {
            lastSavedDesc = description
            curOnAutoSaveDesc(description)
        }
    }
    fun flushDescription() {
        if (description != lastSavedDesc) {
            lastSavedDesc = description
            curOnAutoSaveDesc(description)
        }
    }
    var status by remember(task.id) { mutableStateOf(task.status) }
    var project by remember(task.id) { mutableStateOf(task.project) }
    var showProjectPicker by remember { mutableStateOf(false) }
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
    var lightboxPhotoIdx by remember(task.id, initialLightboxIdx) { mutableStateOf(initialLightboxIdx) }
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
                            onDismissRequest = { flushDescription(); showFullDesc = false },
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
                                    TextButton(onClick = { flushDescription(); showFullDesc = false }) {
                                        Icon(Icons.Rounded.Close, null, tint = pal.textSecondary, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.cancel, color = pal.textSecondary, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(s.descLbl.uppercase(), color = pal.indigoLight, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                                    Button(
                                        onClick = { flushDescription(); showFullDesc = false },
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
                        val statuses = listOf(TaskStatus.PLANNED.serverValue, TaskStatus.IN_PROGRESS.serverValue, TaskStatus.DONE.serverValue, TaskStatus.ARCHIVE.serverValue)
                        statuses.forEach { st ->
                            val active = status == st
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) pal.indigo else pal.card)
                                    .border(1.dp, if (active) pal.indigo else pal.border, RoundedCornerShape(12.dp))
                                    .clickable { if (st == TaskStatus.DONE.serverValue && task.hasIncompleteSubtasks()) onShowToast(s.doneGuardMsg) else status = st }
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
                            val curProjStyle = projectStyles[project] ?: ProjectStyle()
                            val curProjAccent = parseHexColor(curProjStyle.colorHex, pal.indigoLight)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pal.inputBg)
                                    .border(1.dp, curProjAccent.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                    .clickable { showProjectPicker = true }
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    Modifier
                                        .size(26.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(curProjAccent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    ProjectVectorIcon(curProjStyle.iconKey, curProjAccent, size = 14.dp)
                                }
                                Text(
                                    project.ifBlank { s.defaultProject },
                                    color = pal.textPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = pal.textSecondary, modifier = Modifier.size(16.dp))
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

                    val subBringIntoView = remember { BringIntoViewRequester() }
                    val subScrollScope = rememberCoroutineScope()
                    Row(
                        modifier = Modifier.bringIntoViewRequester(subBringIntoView),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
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
                                    subScrollScope.launch {
                                        delay(90)
                                        subBringIntoView.bringIntoView()
                                    }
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
                                        subScrollScope.launch {
                                            delay(90)
                                            subBringIntoView.bringIntoView()
                                        }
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
                            project = project.trim().ifBlank { s.defaultProject },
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

    if (showProjectPicker) {
        val projList = (existingProjects + project).map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        ProjectPickerDialog(
            currentProject = project,
            existingProjects = projList,
            projectStyles = projectStyles,
            pal = pal,
            s = s,
            onDismiss = { showProjectPicker = false },
            onSelect = { np, customStyle ->
                if (customStyle != null) onSaveProjectStyle(np, customStyle)
                project = np
                showProjectPicker = false
            }
        )
    }
}


