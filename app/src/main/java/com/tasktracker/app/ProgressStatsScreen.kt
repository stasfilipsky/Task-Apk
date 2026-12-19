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

@Composable
internal fun ProgressStatsScreen(
    tasks: List<TaskItem>,
    knownGroups: List<String>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onBack: () -> Unit
) {
    val allSubs = remember(tasks) { tasks.flatMap { it.subtasks } }
    val doneSubs = remember(allSubs) { allSubs.count { it.done } }
    val totalPct = if (allSubs.isEmpty()) 0 else ((doneSubs.toFloat() / allSubs.size) * 100).toInt()
    val doneTasks = tasks.count { it.status == TaskStatus.DONE.serverValue }
    val activeTotal = tasks.count { it.status != TaskStatus.ARCHIVE.serverValue }
    val plannedCount = tasks.count { it.status == TaskStatus.PLANNED.serverValue }
    val doingCount = tasks.count { it.status == TaskStatus.IN_PROGRESS.serverValue }
    val archiveCount = tasks.count { it.status == TaskStatus.ARCHIVE.serverValue }

    val cal = Calendar.getInstance()
    val today = "%04d-%02d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    val overdueCount = tasks.count { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue && it.due.isNotBlank() && it.due < today }
    val todayCount = tasks.count { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue && it.due == today }
    val highCount = tasks.count { it.status != TaskStatus.DONE.serverValue && it.status != TaskStatus.ARCHIVE.serverValue && it.priority == "Високий" }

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

    val card1Alpha = remember { Animatable(0f) }
    val card2Alpha = remember { Animatable(0f) }
    val card3Alpha = remember { Animatable(0f) }
    val card4Alpha = remember { Animatable(0f) }
    val barsProgress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { delay(40); card1Alpha.animateTo(1f, tween(380, easing = statsEase)) }
        launch { delay(110); card2Alpha.animateTo(1f, tween(380, easing = statsEase)) }
        launch { delay(180); card3Alpha.animateTo(1f, tween(380, easing = statsEase)) }
        launch { delay(250); card4Alpha.animateTo(1f, tween(380, easing = statsEase)) }
        launch { delay(200); barsProgress.animateTo(1f, tween(700, easing = statsEase)) }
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
            contentPadding = PaddingValues(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Ring Summary Card
            item {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = card1Alpha.value
                            translationY = (1f - card1Alpha.value) * 28f
                        }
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
                        Text("$animDisplayPct%", color = pal.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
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
                Column(
                    Modifier.graphicsLayer {
                        alpha = card2Alpha.value
                        translationY = (1f - card2Alpha.value) * 28f
                    },
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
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
                        .graphicsLayer {
                            alpha = card3Alpha.value
                            translationY = (1f - card3Alpha.value) * 28f
                        }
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
                                        .weight((cnt.toFloat() / totalAll) * barsProgress.value.coerceAtLeast(0.001f))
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

            // By Group
            item {
                val groups = (knownGroups + tasks.map { it.displayGroup(s.noGroup) }).distinct().filter { it.isNotBlank() }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            alpha = card4Alpha.value
                            translationY = (1f - card4Alpha.value) * 28f
                        }
                        .clip(RoundedCornerShape(20.dp))
                        .background(pal.card)
                        .border(1.dp, pal.border, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(s.statsByGroup.uppercase(), color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp)
                    groups.forEach { g ->
                        val gTasks = tasks.filter { it.displayGroup(s.noGroup) == g && it.status != TaskStatus.ARCHIVE.serverValue }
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
                                        .fillMaxWidth(((gPct / 100f) * barsProgress.value).coerceIn(0f, 1f))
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

