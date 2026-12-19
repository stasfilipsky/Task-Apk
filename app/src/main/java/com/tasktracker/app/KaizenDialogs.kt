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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextDecoration
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import java.util.Calendar

data class KaizenPalette(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardSoft: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val inputBg: Color
) {
    val indigo = Color(0xFF4F46E5)
    val indigoLight = Color(0xFF818CF8)
    val sky = Color(0xFF0EA5E9)
    val emerald = Color(0xFF10B981)
    val amber = Color(0xFFF59E0B)
    val rose = Color(0xFFF43F5E)
    val heroBrush: Brush get() = Brush.linearGradient(listOf(Color(0xFF4F46E5), Color(0xFF0EA5E9)))
}

fun kaizenPalette(dark: Boolean): KaizenPalette = if (dark) {
    KaizenPalette(
        isDark = true,
        bg = Color(0xFF0F172A),
        card = Color(0xFF1E293B),
        cardSoft = Color(0xFF162032),
        border = Color(0xFF334155),
        textPrimary = Color(0xFFF1F5F9),
        textSecondary = Color(0xFF94A3B8),
        inputBg = Color(0xFF0F172A)
    )
} else {
    KaizenPalette(
        isDark = false,
        bg = Color(0xFFF8FAFC),
        card = Color(0xFFFFFFFF),
        cardSoft = Color(0xFFF1F5F9),
        border = Color(0xFFE2E8F0),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF64748B),
        inputBg = Color(0xFFF1F5F9)
    )
}

@Composable
private fun DialogHeader(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, pal: KaizenPalette, onDismiss: () -> Unit, subtitle: String? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(pal.heroBrush)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Column {
                if (subtitle != null) {
                    Text(subtitle, color = Color(0xFFE0E7FF), fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.18f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
fun KaizenDateTimePickerDialog(
    initialIso: String,
    dateOnly: Boolean,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val now = Calendar.getInstance()
    var year by remember { mutableStateOf(now.get(Calendar.YEAR)) }
    var month by remember { mutableStateOf(now.get(Calendar.MONTH)) }
    var day by remember { mutableStateOf(now.get(Calendar.DAY_OF_MONTH)) }
    var hour by remember { mutableStateOf(now.get(Calendar.HOUR_OF_DAY)) }
    var minute by remember { mutableStateOf(((now.get(Calendar.MINUTE) + 14) / 15 * 15) % 60) }

    LaunchedEffect(initialIso) {
        try {
            val dp = initialIso.substringBefore("T")
            val parts = dp.split("-")
            if (parts.size == 3) {
                year = parts[0].toInt()
                month = (parts[1].toInt() - 1).coerceIn(0, 11)
                day = parts[2].toInt().coerceIn(1, 31)
            }
            if (!dateOnly && initialIso.contains("T")) {
                val tp = initialIso.substringAfter("T").take(5).split(":")
                if (tp.size == 2) {
                    hour = tp[0].toInt().coerceIn(0, 23)
                    minute = tp[1].toInt().coerceIn(0, 59)
                }
            }
        } catch (_: Exception) { }
    }

    val previewText = if (dateOnly) {
        "$day ${s.monthsShort[month]} $year"
    } else {
        "$day ${s.monthsShort[month]} $year • %02d:%02d".format(hour, minute)
    }

    val cal = Calendar.getInstance().apply { set(year, month, 1) }
    val firstDow = cal.get(Calendar.DAY_OF_WEEK) // 1=Sun
    val offset = (firstDow + 5) % 7 // Mon=0
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val todayCal = Calendar.getInstance()
    val isThisMonth = todayCal.get(Calendar.YEAR) == year && todayCal.get(Calendar.MONTH) == month
    val totalCells = ((offset + daysInMonth + 6) / 7) * 7

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(24.dp))
        ) {
            DialogHeader(
                title = previewText,
                subtitle = if (dateOnly) s.dueLbl.uppercase() else s.reminderLbl.uppercase(),
                icon = if (dateOnly) Icons.Rounded.CalendarToday else Icons.Rounded.Alarm,
                pal = pal,
                onDismiss = onDismiss
            )

            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Month Switcher
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.cardSoft)
                            .border(1.dp, pal.border, RoundedCornerShape(10.dp))
                            .clickable {
                                val curY = todayCal.get(Calendar.YEAR)
                                val curM = todayCal.get(Calendar.MONTH)
                                val nextM = if (month == 0) 11 else month - 1
                                val nextY = if (month == 0) year - 1 else year
                                if (!dateOnly && (nextY < curY || (nextY == curY && nextM < curM))) {
                                    // Do not allow navigating to past months for reminders
                                } else {
                                    year = nextY; month = nextM
                                    val maxD = Calendar.getInstance().apply { set(year, month, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
                                    if (day > maxD) day = maxD
                                    if (!dateOnly && year == curY && month == curM && day < todayCal.get(Calendar.DAY_OF_MONTH)) {
                                        day = todayCal.get(Calendar.DAY_OF_MONTH)
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.ChevronLeft, null, tint = pal.textPrimary, modifier = Modifier.size(18.dp)) }

                    Text("${s.months[month]} $year", color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)

                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.cardSoft)
                            .border(1.dp, pal.border, RoundedCornerShape(10.dp))
                            .clickable {
                                if (month == 11) { month = 0; year++ } else month++
                                val maxD = Calendar.getInstance().apply { set(year, month, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH)
                                if (day > maxD) day = maxD
                            },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.ChevronRight, null, tint = pal.textPrimary, modifier = Modifier.size(18.dp)) }
                }

                // Weekday Labels
                Row(Modifier.fillMaxWidth()) {
                    s.weekdays.forEach { wd ->
                        Text(
                            wd,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            color = pal.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                // Calendar Grid
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (row in 0 until totalCells / 7) {
                        Row(Modifier.fillMaxWidth()) {
                            for (col in 0..6) {
                                val cellIdx = row * 7 + col
                                val d = cellIdx - offset + 1
                                if (d in 1..daysInMonth) {
                                    val cellCal = Calendar.getInstance().apply {
                                        set(year, month, d, 0, 0, 0); set(Calendar.MILLISECOND, 0)
                                    }
                                    val todayZero = Calendar.getInstance().apply {
                                        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                                        set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                                    }
                                    val isPastDay = !dateOnly && cellCal.before(todayZero)
                                    val selected = d == day && !isPastDay
                                    val isToday = isThisMonth && d == todayCal.get(Calendar.DAY_OF_MONTH)
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1.1f)
                                            .padding(2.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .alpha(if (isPastDay) 0.28f else 1f)
                                            .background(if (selected) pal.indigo else Color.Transparent)
                                            .then(
                                                if (!selected && isToday) Modifier.border(1.dp, pal.indigoLight, RoundedCornerShape(10.dp))
                                                else Modifier
                                            )
                                            .then(if (!isPastDay) Modifier.clickable { day = d } else Modifier),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "$d",
                                            color = if (selected) Color.White else if (isToday) pal.indigoLight else if (isPastDay) pal.textSecondary else pal.textPrimary,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            textDecoration = if (isPastDay) TextDecoration.LineThrough else TextDecoration.None
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }

                // Swipeable Wheel Time Picker (hours 00-23, minutes 00-59; no arrows, no :00/:15/:30/:45)
                var pastTimeError by remember { mutableStateOf(false) }
                if (!dateOnly) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(pal.cardSoft)
                            .border(1.dp, pal.border, RoundedCornerShape(16.dp))
                            .padding(vertical = 8.dp, horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Highlight band behind selected center row
                        Box(
                            Modifier
                                .width(170.dp)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.indigo.copy(alpha = 0.14f))
                                .border(1.dp, pal.indigoLight.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KaizenWheelPicker(count = 24, selected = hour, pal = pal, onSelect = { hour = it; pastTimeError = false })
                            Text(":", color = pal.indigoLight, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                            KaizenWheelPicker(count = 60, selected = minute, pal = pal, onSelect = { minute = it; pastTimeError = false })
                        }
                    }
                    if (pastTimeError) {
                        Text(
                            if (s.isEn) "Pick a future date and time" else "Цей час уже минув — обери майбутній час",
                            color = pal.rose,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                // Action buttons
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.cardSoft)
                            .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismiss)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(s.cancel, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.indigo)
                            .clickable {
                                if (dateOnly) {
                                    onConfirm("%04d-%02d-%02d".format(year, month + 1, day))
                                } else {
                                    val chosen = Calendar.getInstance().apply {
                                        set(year, month, day, hour, minute, 0); set(Calendar.MILLISECOND, 0)
                                    }
                                    if (chosen.timeInMillis <= System.currentTimeMillis()) {
                                        pastTimeError = true
                                    } else {
                                        onConfirm("%04d-%02d-%02dT%02d:%02d".format(year, month + 1, day, hour, minute))
                                    }
                                }
                            }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(s.apply, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun KaizenWheelPicker(
    count: Int,
    selected: Int,
    pal: KaizenPalette,
    onSelect: (Int) -> Unit
) {
    val itemHeight = 42.dp
    val state = rememberLazyListState(initialFirstVisibleItemIndex = selected.coerceIn(0, count - 1))
    val fling = rememberSnapFlingBehavior(lazyListState = state)
    val scope = rememberCoroutineScope()

    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { idx ->
                if (idx in 0 until count) onSelect(idx)
            }
    }

    LazyColumn(
        state = state,
        flingBehavior = fling,
        contentPadding = PaddingValues(vertical = itemHeight),
        modifier = Modifier
            .width(68.dp)
            .height(itemHeight * 3)
    ) {
        items(count) { i ->
            val isSel = i == selected
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeight)
                    .clickable {
                        onSelect(i)
                        scope.launch { state.animateScrollToItem(i) }
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "%02d".format(i),
                    color = if (isSel) pal.indigoLight else pal.textSecondary.copy(alpha = 0.42f),
                    fontSize = if (isSel) 20.sp else 15.sp,
                    fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun KaizenGroupPickerDialog(
    currentGroup: String,
    groupCounts: Map<String, Int>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    var newGroup by remember { mutableStateOf("") }
    val allGroups = remember(groupCounts, s.noGroup) {
        val m = groupCounts.toMutableMap()
        if (!m.containsKey(s.noGroup)) m[s.noGroup] = 0
        m.entries.toList()
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(24.dp))
        ) {
            DialogHeader(s.pickGroup, Icons.Rounded.FolderOpen, pal, onDismiss)
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(allGroups) { (gName, count) ->
                        val active = gName == currentGroup.ifBlank { s.noGroup }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (active) pal.indigo.copy(alpha = 0.18f) else pal.cardSoft)
                                .border(1.dp, if (active) pal.indigoLight.copy(alpha = 0.6f) else pal.border, RoundedCornerShape(12.dp))
                                .clickable { onSelect(if (gName == s.noGroup) "" else gName) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    if (active) Icons.Rounded.CheckCircle else Icons.Rounded.Folder,
                                    null,
                                    tint = if (active) pal.indigoLight else pal.textSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    gName,
                                    color = if (active) pal.indigoLight else pal.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                "$count",
                                color = pal.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(pal.card)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = pal.border)
                Text(s.orNewGroup.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = newGroup,
                        onValueChange = { newGroup = it },
                        placeholder = { Text(s.newGroupPh, fontSize = 12.sp) },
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
                    Button(
                        onClick = { if (newGroup.isNotBlank()) onSelect(newGroup.trim()) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = pal.indigo, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp)
                    ) { Text(s.addBtn, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                }
            }
        }
    }
}

@Composable
fun KaizenNewTaskDialog(
    groupCounts: Map<String, Int>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onCreate: (title: String, project: String, group: String, priority: String, due: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var project by remember { mutableStateOf(s.defaultProject) }
    var group by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf("Середній") }
    var due by remember { mutableStateOf("") }
    var showGroupPicker by remember { mutableStateOf(false) }
    var showDuePicker by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(24.dp))
        ) {
            DialogHeader(s.newTaskTitle, Icons.Rounded.AddCircleOutline, pal, onDismiss)
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(s.titleLbl, fontSize = 11.sp) },
                    placeholder = { Text(s.newTaskPh, fontSize = 12.sp) },
                    singleLine = true,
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

                // Priority & Due Date
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    Column(Modifier.weight(1f)) {
                        Text(s.priorityLbl.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("Високий", "Середній", "Низький").forEach { p ->
                                val active = priority == p
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (active) pal.indigo else pal.cardSoft)
                                        .border(1.dp, if (active) pal.indigo else pal.border, RoundedCornerShape(10.dp))
                                        .clickable { priority = p }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(p.take(3), color = if (active) Color.White else pal.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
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

                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.cardSoft)
                            .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismiss)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(s.cancel, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.indigo)
                            .clickable { if (title.isNotBlank()) onCreate(title, project, group, priority, due) }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(s.createBtn, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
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
}

@Composable
fun KaizenSettingsDialog(
    initialUrl: String,
    initialToken: String,
    initialDark: Boolean,
    initialLang: String,
    initialAutoArchiveDays: Int = 0,
    onDismiss: () -> Unit,
    onSave: (url: String, token: String, dark: Boolean, lang: String, autoArchiveDays: Int) -> Unit
) {
    var url by remember { mutableStateOf(initialUrl) }
    var token by remember { mutableStateOf(initialToken) }
    var dark by remember { mutableStateOf(initialDark) }
    var lang by remember { mutableStateOf(initialLang) }
    var autoArchDays by remember { mutableStateOf(initialAutoArchiveDays) }
    val pal = kaizenPalette(dark)
    val s = KaizenStrings(lang)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(24.dp))
        ) {
            DialogHeader(s.settingsTitle, Icons.Rounded.Settings, pal, onDismiss)
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text(s.urlLbl, fontSize = 11.sp) },
                    singleLine = true,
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
                OutlinedTextField(
                    value = token,
                    onValueChange = { token = it },
                    label = { Text(s.tokenLbl, fontSize = 11.sp) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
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

                // Dark theme switch
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.cardSoft)
                        .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (dark) Icons.Rounded.DarkMode else Icons.Rounded.LightMode, null, tint = pal.indigoLight, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.darkTheme, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Switch(
                        checked = dark,
                        onCheckedChange = { dark = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = pal.indigo, checkedThumbColor = Color.White)
                    )
                }

                // Language toggle UA / EN
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.cardSoft)
                        .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Language, null, tint = pal.indigoLight, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(s.langLbl, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(pal.card)
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("uk" to "UA", "en" to "EN").forEach { (code, lbl) ->
                            val active = lang == code
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) pal.indigo else Color.Transparent)
                                    .clickable { lang = code }
                                    .padding(horizontal = 10.dp, vertical = 5.dp)
                            ) {
                                Text(lbl, color = if (active) Color.White else pal.textSecondary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Auto-archive selector
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.cardSoft)
                        .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(Icons.Rounded.Archive, null, tint = pal.indigoLight, modifier = Modifier.size(17.dp))
                        Text(
                            if (s.isEn) "Auto-archive completed" else "Авто-архів завершених",
                            color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        val opts = listOf(0 to (if (s.isEn) "Off" else "Вимк"), 1 to "1д", 3 to "3д", 7 to "7д", 14 to "14д", 30 to "30д")
                        opts.forEach { (d, lbl) ->
                            val active = autoArchDays == d
                            Box(
                                Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) pal.indigo else pal.card)
                                    .clickable { autoArchDays = d }
                                    .padding(vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(lbl, color = if (active) Color.White else pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                }

                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.cardSoft)
                            .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                            .clickable(onClick = onDismiss)
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(s.cancel, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

                    Box(
                        Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(pal.indigo)
                            .clickable { onSave(url, token, dark, lang, autoArchDays) }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(s.saveShort, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
fun KaizenDeleteDialog(
    taskTitle: String,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(24.dp))
                .padding(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(pal.rose.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.DeleteOutline, null, tint = pal.rose, modifier = Modifier.size(26.dp)) }

            Text(s.delTitle, color = pal.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(
                "«$taskTitle»",
                color = pal.textSecondary,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.cardSoft)
                        .border(1.dp, pal.border, RoundedCornerShape(12.dp))
                        .clickable(onClick = onDismiss)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) { Text(s.cancel, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }

                Box(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(pal.rose)
                        .clickable(onClick = onConfirm)
                        .padding(vertical = 11.dp),
                    contentAlignment = Alignment.Center
                ) { Text(s.delBtn, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
