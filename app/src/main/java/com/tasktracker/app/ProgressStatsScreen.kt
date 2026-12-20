package com.tasktracker.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun ProgressStatsScreen(
    tasks: List<TaskItem>,
    knownGroups: List<String>,
    completionHistory: Map<String, Int>,
    autoArchiveDays: Int,
    pal: KaizenPalette,
    s: KaizenStrings,
    onBack: () -> Unit,
    onSetAutoArchiveDays: (Int) -> Unit,
    onArchiveAllDone: () -> Unit,
    onOpenTask: (String) -> Unit,
    onRestoreTask: (String) -> Unit
) {
    val gp = remember(tasks) { computeGlobalProgress(tasks) }
    val totalPct = gp.pct
    val doneTasks = gp.doneTasks
    val activeTotal = gp.totalTasks
    val plannedCount = tasks.count { it.status == TaskStatus.PLANNED.serverValue }
    val doingCount = tasks.count { it.status == TaskStatus.IN_PROGRESS.serverValue }
    val archivedTasks = remember(tasks) { tasks.filter { it.status == TaskStatus.ARCHIVE.serverValue } }
    val archiveCount = archivedTasks.size

    val cal = Calendar.getInstance()
    val today = "%04d-%02d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    val overdueCount = tasks.count { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue && it.due.isNotBlank() && it.due < today }
    val todayCount = tasks.count { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue && it.due == today }
    val highCount = tasks.count { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue && it.priority == "Високий" }

    // Last 7 days history + streak
    val last7Days = remember(completionHistory) {
        val fmtKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val fmtLbl = SimpleDateFormat(if (s.isEn) "EEE" else "EE", if (s.isEn) Locale.US else Locale("uk"))
        (6 downTo 0).map { offset ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -offset) }
            val key = fmtKey.format(c.time)
            val lbl = fmtLbl.format(c.time).take(2).replaceFirstChar { it.uppercase() }
            lbl to (completionHistory[key] ?: 0)
        }
    }
    val doneLast7 = last7Days.sumOf { it.second }
    val maxDayVal = last7Days.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    val streakDays = remember(completionHistory) {
        val fmtKey = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var streak = 0
        val c = Calendar.getInstance()
        while (true) {
            val k = fmtKey.format(c.time)
            if ((completionHistory[k] ?: 0) > 0) {
                streak++
                c.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                // Allow today to still be 0 if yesterday was active
                if (streak == 0) {
                    c.add(Calendar.DAY_OF_YEAR, -1)
                    if ((completionHistory[fmtKey.format(c.time)] ?: 0) > 0) {
                        continue
                    }
                }
                break
            }
        }
        streak
    }

    val remSteps = (gp.totalSteps - gp.doneSteps).coerceAtLeast(0)
    val remTasks = gp.activeTasks

    val statsEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val animProgress = remember { Animatable(0f) }
    LaunchedEffect(totalPct) {
        animProgress.snapTo(0f)
        animProgress.animateTo(
            targetValue = (totalPct / 100f).coerceIn(0f, 1f),
            animationSpec = tween(durationMillis = 780, delayMillis = 80, easing = statsEase)
        )
    }
    val animSweep = animProgress.value * 360f
    val animDisplayPct = (animProgress.value * 100f).roundToInt().coerceIn(0, 100)

    val cardAlphas = remember { List(6) { Animatable(0f) } }
    val barsProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        cardAlphas.forEachIndexed { idx, a ->
            launch {
                delay(40L + idx * 65L)
                a.animateTo(1f, tween(380, easing = statsEase))
            }
        }
        launch {
            delay(200)
            barsProgress.animateTo(1f, tween(700, easing = statsEase))
        }
    }

    fun Modifier.stagger(i: Int): Modifier = graphicsLayer {
        val v = cardAlphas[i].value
        alpha = v
        translationY = (1f - v) * 26f
    }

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
            contentPadding = PaddingValues(bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 0. Ring Summary Card
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .stagger(0)
                        .clip(RoundedCornerShape(22.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(22.dp))
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(Modifier.size(86.dp), contentAlignment = Alignment.Center) {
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
                        Text("$animDisplayPct%", color = pal.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(s.totalProgress, color = pal.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
                        Text("${s.statsTasksDone}: $doneTasks / $activeTotal", color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text("${s.statsStepsDone}: ${gp.doneSteps} / ${gp.totalSteps}", color = pal.indigoLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (s.isEn) "Left: $remTasks tasks · $remSteps steps" else "Залишилось: $remTasks задач · $remSteps кроків",
                            color = pal.textSecondary,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // 1. Focus KPI row
            item {
                Column(Modifier.stagger(1), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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

            // 2. History & Streak Card
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .stagger(2)
                        .clip(RoundedCornerShape(20.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        if (s.isEn) "ACTIVITY & STREAK" else "АКТИВНІСТЬ ТА УСПІХИ",
                        color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.bg.copy(alpha = 0.55f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text("$streakDays ${if (s.isEn) "d" else "д"}", color = pal.amber, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            Text(if (s.isEn) "Streak" else "Серія днів", color = pal.textSecondary, fontSize = 10.sp)
                        }
                        Column(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(pal.bg.copy(alpha = 0.55f))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text("$doneLast7", color = pal.emerald, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                            Text(if (s.isEn) "Done in 7 days" else "Зроблено за 7 днів", color = pal.textSecondary, fontSize = 10.sp)
                        }
                    }
                    // Mini 7-day bar chart
                    Row(
                        Modifier.fillMaxWidth().height(74.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        last7Days.forEach { (lbl, dayCount) ->
                            val frac = ((dayCount.toFloat() / maxDayVal) * barsProgress.value).coerceIn(0f, 1f)
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                verticalArrangement = Arrangement.Bottom,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (dayCount > 0) {
                                    Text("$dayCount", color = pal.indigoLight, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(2.dp))
                                Box(
                                    Modifier
                                        .fillMaxWidth(0.72f)
                                        .height((4.dp + 38.dp * frac))
                                        .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                        .background(if (dayCount > 0) pal.indigoLight else pal.border.copy(alpha = 0.45f))
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(lbl, color = pal.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            // 3. By Status
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .stagger(3)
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
                    val totalAll = rows.sumOf { it.second }.coerceAtLeast(1)
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(CircleShape)
                            .background(pal.border.copy(alpha = 0.5f))
                    ) {
                        rows.forEach { (_, cnt, col) ->
                            if (cnt > 0) {
                                Box(
                                    Modifier
                                        .fillMaxHeight()
                                        .weight(((cnt.toFloat() / totalAll) * barsProgress.value).coerceAtLeast(0.001f))
                                        .background(col)
                                )
                            }
                        }
                        val rem = (1f - barsProgress.value).coerceAtLeast(0f)
                        if (rem > 0.001f) Spacer(Modifier.weight(rem))
                    }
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

            // 4. By Group
            item {
                val groups = (knownGroups + tasks.map { it.displayGroup(s.noGroup) }).distinct().filter { it.isNotBlank() }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .stagger(4)
                        .clip(RoundedCornerShape(20.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(s.statsByGroup.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    groups.forEach { g ->
                        val gTasks = tasks.filter { it.displayGroup(s.noGroup) == g && it.status != TaskStatus.ARCHIVE.serverValue }
                        val gStats = computeGlobalProgress(gTasks)
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(g, color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                Text("${gStats.doneSteps}/${gStats.totalSteps} • ${gStats.pct}%", color = pal.indigoLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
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
                                        .fillMaxWidth(((gStats.pct / 100f) * barsProgress.value).coerceIn(0f, 1f))
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(pal.heroBrush)
                                )
                            }
                        }
                    }
                }
            }

            // 5. Archive Section (moved here from Main Screen!)
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .stagger(5)
                        .clip(RoundedCornerShape(20.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            Icon(Icons.Rounded.Archive, null, tint = pal.indigoLight, modifier = Modifier.size(18.dp))
                            Text(
                                "${s.fArchive.uppercase()} ($archiveCount)",
                                color = pal.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp
                            )
                        }
                        if (doneTasks > 0) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(pal.indigo)
                                    .clickable { onArchiveAllDone() }
                                    .padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    if (s.isEn) "Archive done ($doneTasks)" else "В архів ($doneTasks)",
                                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Auto-archive interval chips
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            if (s.isEn) "Auto-archive after completing:" else "Авто-архів після завершення:",
                            color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            val opts = listOf(0 to (if (s.isEn) "Off" else "Вимк"), 1 to "1д", 3 to "3д", 7 to "7д", 14 to "14д", 30 to "30д")
                            opts.forEach { (d, lbl) ->
                                val active = autoArchiveDays == d
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (active) pal.indigo else pal.bg.copy(alpha = 0.6f))
                                        .border(1.dp, if (active) pal.indigoLight else pal.border, RoundedCornerShape(8.dp))
                                        .clickable { onSetAutoArchiveDays(d) }
                                        .padding(vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(lbl, color = if (active) Color.White else pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    if (archivedTasks.isEmpty()) {
                        Text(
                            s.emptyArchive,
                            color = pal.textSecondary,
                            fontSize = 12.sp,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            archivedTasks.forEach { t ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(pal.bg.copy(alpha = 0.55f))
                                        .border(1.dp, pal.border.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                                        .clickable { onOpenTask(t.id) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                        Text(t.title, color = pal.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(t.displayGroup(s.noGroup), color = pal.textSecondary, fontSize = 10.sp)
                                    }
                                    Box(
                                        Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(pal.indigo.copy(alpha = 0.16f))
                                            .clickable { onRestoreTask(t.id) }
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            if (s.isEn) "Restore" else "Повернути",
                                            color = pal.indigoLight, fontSize = 10.sp, fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
