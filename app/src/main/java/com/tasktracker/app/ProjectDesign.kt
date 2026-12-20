package com.tasktracker.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import kotlin.math.roundToInt

/**
 * Clean flat vector D-infinity check-arrow mark for Header Variant 2 ("Kaizen[D∞]").
 */
@Composable
internal fun KaizenLogoMark(
    tint: Color,
    modifier: Modifier = Modifier,
    height: Dp = 18.dp
) {
    val width = height * 1.95f
    Canvas(modifier = modifier.size(width = width, height = height)) {
        val w = size.width
        val h = size.height
        val sw = h * 0.145f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        // Left D loop
        val dPath = Path().apply {
            moveTo(w * 0.06f, h * 0.18f)
            lineTo(w * 0.24f, h * 0.18f)
            cubicTo(w * 0.44f, h * 0.18f, w * 0.48f, h * 0.82f, w * 0.24f, h * 0.82f)
            lineTo(w * 0.06f, h * 0.82f)
            close()
        }
        drawPath(dPath, color = tint, style = stroke)

        // Flowing infinity bridge into right O loop
        val oCx = w * 0.65f
        val oCy = h * 0.50f
        val r = h * 0.31f
        drawCircle(color = tint, radius = r, center = Offset(oCx, oCy), style = stroke)

        // Rising check-arrow cutting cleanly through the right loop
        val arrow = Path().apply {
            moveTo(w * 0.53f, h * 0.54f)
            lineTo(w * 0.64f, h * 0.66f)
            lineTo(w * 0.92f, h * 0.20f)
        }
        drawPath(arrow, color = tint, style = Stroke(width = sw * 0.95f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        // Arrow head
        val head = Path().apply {
            moveTo(w * 0.78f, h * 0.21f)
            lineTo(w * 0.93f, h * 0.19f)
            lineTo(w * 0.91f, h * 0.36f)
        }
        drawPath(head, color = tint, style = Stroke(width = sw * 0.9f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

internal data class ProjectIconOption(
    val key: String,
    val labelUk: String,
    val labelEn: String
)

internal val PROJECT_ICONS: List<ProjectIconOption> = listOf(
    ProjectIconOption("target", "Ціль", "Target"),
    ProjectIconOption("launch", "Запуск", "Launch"),
    ProjectIconOption("trading", "Трейдинг", "Trading"),
    ProjectIconOption("code", "Код", "Code"),
    ProjectIconOption("growth", "Зростання", "Growth"),
    ProjectIconOption("system", "Система", "System"),
    ProjectIconOption("finance", "Фінанси", "Finance"),
    ProjectIconOption("automation", "Авто", "Auto"),
    ProjectIconOption("business", "Бізнес", "Business"),
    ProjectIconOption("learning", "Навчання", "Learning"),
    ProjectIconOption("ideas", "Ідеї", "Ideas"),
    ProjectIconOption("analytics", "Аналітика", "Analytics"),
    ProjectIconOption("design", "Дизайн", "Design"),
    ProjectIconOption("marketing", "Маркетинг", "Marketing"),
    ProjectIconOption("personal", "Особисте", "Personal"),
    ProjectIconOption("priority", "Пріоритет", "Priority")
)

internal val PROJECT_COLOR_PRESETS: List<String> = listOf(
    "#818CF8", "#6366F1", "#38BDF8", "#34D399",
    "#10B981", "#FBBF24", "#FB7185", "#C084FC"
)

internal fun parseHexColor(hex: String, fallback: Color = Color(0xFF818CF8)): Color {
    return try {
        val clean = hex.trim().removePrefix("#")
        if (clean.length == 6) {
            Color(android.graphics.Color.parseColor("#$clean"))
        } else if (clean.length == 8) {
            Color(android.graphics.Color.parseColor("#$clean"))
        } else {
            fallback
        }
    } catch (_: Throwable) {
        fallback
    }
}

internal fun colorToHex(color: Color): String {
    val r = (color.red * 255f).roundToInt().coerceIn(0, 255)
    val g = (color.green * 255f).roundToInt().coerceIn(0, 255)
    val b = (color.blue * 255f).roundToInt().coerceIn(0, 255)
    return String.format("#%02X%02X%02X", r, g, b)
}

internal fun colorFromHsv(h: Float, s: Float, v: Float): Color {
    val argb = android.graphics.Color.HSVToColor(floatArrayOf(h.coerceIn(0f, 360f), s.coerceIn(0f, 1f), v.coerceIn(0f, 1f)))
    return Color(argb)
}

internal fun colorToHsv(color: Color): FloatArray {
    val hsv = FloatArray(3)
    val argb = android.graphics.Color.rgb(
        (color.red * 255f).roundToInt().coerceIn(0, 255),
        (color.green * 255f).roundToInt().coerceIn(0, 255),
        (color.blue * 255f).roundToInt().coerceIn(0, 255)
    )
    android.graphics.Color.colorToHSV(argb, hsv)
    return hsv
}

/**
 * 16 bespoke monoline vector icons drawn natively in Compose Canvas (no system emojis).
 */
@Composable
internal fun ProjectVectorIcon(
    iconKey: String,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = (minOf(w, h) * 0.095f).coerceAtLeast(1.6f)
        val st = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = Offset(w / 2f, h / 2f)

        when (iconKey) {
            "target" -> {
                drawCircle(tint, radius = w * 0.38f, center = c, style = st)
                drawCircle(tint, radius = w * 0.21f, center = c, style = st)
                drawCircle(tint, radius = w * 0.06f, center = c)
                drawLine(tint, Offset(w * 0.5f, h * 0.06f), Offset(w * 0.5f, h * 0.20f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.5f, h * 0.80f), Offset(w * 0.5f, h * 0.94f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.06f, h * 0.5f), Offset(w * 0.20f, h * 0.5f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.80f, h * 0.5f), Offset(w * 0.94f, h * 0.5f), sw, StrokeCap.Round)
            }
            "launch" -> {
                val p = Path().apply {
                    moveTo(w * 0.82f, h * 0.18f)
                    cubicTo(w * 0.82f, h * 0.48f, w * 0.62f, h * 0.72f, w * 0.36f, h * 0.76f)
                    lineTo(w * 0.24f, h * 0.64f)
                    cubicTo(w * 0.28f, h * 0.38f, w * 0.52f, h * 0.18f, w * 0.82f, h * 0.18f)
                    close()
                }
                drawPath(p, tint, style = st)
                drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.58f, h * 0.42f), style = st)
                drawLine(tint, Offset(w * 0.24f, h * 0.76f), Offset(w * 0.14f, h * 0.86f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, h * 0.78f), Offset(w * 0.28f, h * 0.90f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.22f, h * 0.66f), Offset(w * 0.10f, h * 0.72f), sw, StrokeCap.Round)
            }
            "trading" -> {
                val xs = listOf(0.22f, 0.42f, 0.60f, 0.78f)
                val tops = listOf(0.50f, 0.32f, 0.38f, 0.16f)
                val bots = listOf(0.84f, 0.72f, 0.68f, 0.54f)
                val bTop = listOf(0.58f, 0.42f, 0.46f, 0.24f)
                val bBot = listOf(0.76f, 0.62f, 0.60f, 0.44f)
                for (i in xs.indices) {
                    val x = w * xs[i]
                    drawLine(tint, Offset(x, h * tops[i]), Offset(x, h * bots[i]), sw * 0.8f, StrokeCap.Round)
                    drawRoundRect(
                        tint,
                        topLeft = Offset(x - w * 0.055f, h * bTop[i]),
                        size = Size(w * 0.11f, h * (bBot[i] - bTop[i])),
                        cornerRadius = CornerRadius(2f, 2f),
                        style = st
                    )
                }
            }
            "code" -> {
                val left = Path().apply {
                    moveTo(w * 0.32f, h * 0.28f)
                    lineTo(w * 0.12f, h * 0.50f)
                    lineTo(w * 0.32f, h * 0.72f)
                }
                val right = Path().apply {
                    moveTo(w * 0.68f, h * 0.28f)
                    lineTo(w * 0.88f, h * 0.50f)
                    lineTo(w * 0.68f, h * 0.72f)
                }
                drawPath(left, tint, style = st)
                drawPath(right, tint, style = st)
                drawLine(tint, Offset(w * 0.56f, h * 0.20f), Offset(w * 0.44f, h * 0.80f), sw, StrokeCap.Round)
            }
            "growth" -> {
                drawLine(tint, Offset(w * 0.50f, h * 0.86f), Offset(w * 0.50f, h * 0.36f), sw, StrokeCap.Round)
                val l = Path().apply {
                    moveTo(w * 0.50f, h * 0.58f)
                    cubicTo(w * 0.20f, h * 0.58f, w * 0.18f, h * 0.34f, w * 0.20f, h * 0.28f)
                    cubicTo(w * 0.36f, h * 0.28f, w * 0.50f, h * 0.38f, w * 0.50f, h * 0.58f)
                }
                val r = Path().apply {
                    moveTo(w * 0.50f, h * 0.42f)
                    cubicTo(w * 0.80f, h * 0.42f, w * 0.82f, h * 0.20f, w * 0.80f, h * 0.16f)
                    cubicTo(w * 0.62f, h * 0.16f, w * 0.50f, h * 0.26f, w * 0.50f, h * 0.42f)
                }
                drawPath(l, tint, style = st)
                drawPath(r, tint, style = st)
                drawLine(tint, Offset(w * 0.28f, h * 0.86f), Offset(w * 0.72f, h * 0.86f), sw, StrokeCap.Round)
            }
            "system" -> {
                val hex = Path().apply {
                    moveTo(w * 0.50f, h * 0.12f)
                    lineTo(w * 0.84f, h * 0.31f)
                    lineTo(w * 0.84f, h * 0.69f)
                    lineTo(w * 0.50f, h * 0.88f)
                    lineTo(w * 0.16f, h * 0.69f)
                    lineTo(w * 0.16f, h * 0.31f)
                    close()
                }
                drawPath(hex, tint, style = st)
                drawCircle(tint, radius = w * 0.11f, center = c, style = st)
                drawLine(tint, Offset(w * 0.50f, h * 0.12f), Offset(w * 0.50f, h * 0.39f), sw * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.84f, h * 0.69f), Offset(w * 0.59f, h * 0.55f), sw * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.16f, h * 0.69f), Offset(w * 0.41f, h * 0.55f), sw * 0.85f, StrokeCap.Round)
            }
            "finance" -> {
                val d = Path().apply {
                    moveTo(w * 0.26f, h * 0.20f)
                    lineTo(w * 0.74f, h * 0.20f)
                    lineTo(w * 0.90f, h * 0.42f)
                    lineTo(w * 0.50f, h * 0.86f)
                    lineTo(w * 0.10f, h * 0.42f)
                    close()
                }
                drawPath(d, tint, style = st)
                drawLine(tint, Offset(w * 0.10f, h * 0.42f), Offset(w * 0.90f, h * 0.42f), sw * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, h * 0.42f), Offset(w * 0.50f, h * 0.86f), sw * 0.8f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.66f, h * 0.42f), Offset(w * 0.50f, h * 0.86f), sw * 0.8f, StrokeCap.Round)
            }
            "automation" -> {
                drawCircle(tint, radius = w * 0.34f, center = c, style = st)
                val bolt = Path().apply {
                    moveTo(w * 0.54f, h * 0.28f)
                    lineTo(w * 0.38f, h * 0.54f)
                    lineTo(w * 0.52f, h * 0.54f)
                    lineTo(w * 0.46f, h * 0.74f)
                    lineTo(w * 0.64f, h * 0.46f)
                    lineTo(w * 0.50f, h * 0.46f)
                    close()
                }
                drawPath(bolt, tint, style = Stroke(width = sw * 0.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            "business" -> {
                drawRoundRect(tint, topLeft = Offset(w * 0.12f, h * 0.32f), size = Size(w * 0.76f, h * 0.52f), cornerRadius = CornerRadius(w * 0.10f), style = st)
                val handle = Path().apply {
                    moveTo(w * 0.34f, h * 0.32f)
                    lineTo(w * 0.34f, h * 0.22f)
                    lineTo(w * 0.66f, h * 0.22f)
                    lineTo(w * 0.66f, h * 0.32f)
                }
                drawPath(handle, tint, style = st)
                drawLine(tint, Offset(w * 0.12f, h * 0.56f), Offset(w * 0.88f, h * 0.56f), sw * 0.85f, StrokeCap.Round)
            }
            "learning" -> {
                val left = Path().apply {
                    moveTo(w * 0.50f, h * 0.26f)
                    cubicTo(w * 0.36f, h * 0.18f, w * 0.18f, h * 0.20f, w * 0.12f, h * 0.26f)
                    lineTo(w * 0.12f, h * 0.78f)
                    cubicTo(w * 0.22f, h * 0.72f, w * 0.38f, h * 0.74f, w * 0.50f, h * 0.82f)
                }
                val right = Path().apply {
                    moveTo(w * 0.50f, h * 0.26f)
                    cubicTo(w * 0.64f, h * 0.18f, w * 0.82f, h * 0.20f, w * 0.88f, h * 0.26f)
                    lineTo(w * 0.88f, h * 0.78f)
                    cubicTo(w * 0.78f, h * 0.72f, w * 0.62f, h * 0.74f, w * 0.50f, h * 0.82f)
                }
                drawPath(left, tint, style = st)
                drawPath(right, tint, style = st)
                drawLine(tint, Offset(w * 0.50f, h * 0.26f), Offset(w * 0.50f, h * 0.82f), sw, StrokeCap.Round)
            }
            "ideas" -> {
                drawCircle(tint, radius = w * 0.26f, center = Offset(w * 0.50f, h * 0.42f), style = st)
                drawLine(tint, Offset(w * 0.40f, h * 0.74f), Offset(w * 0.60f, h * 0.74f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.43f, h * 0.86f), Offset(w * 0.57f, h * 0.86f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.06f), Offset(w * 0.50f, h * 0.12f), sw * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.14f, h * 0.42f), Offset(w * 0.20f, h * 0.42f), sw * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.80f, h * 0.42f), Offset(w * 0.86f, h * 0.42f), sw * 0.85f, StrokeCap.Round)
            }
            "analytics" -> {
                drawLine(tint, Offset(w * 0.14f, h * 0.82f), Offset(w * 0.86f, h * 0.82f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.26f, h * 0.82f), Offset(w * 0.26f, h * 0.52f), sw * 1.15f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.50f, h * 0.82f), Offset(w * 0.50f, h * 0.24f), sw * 1.15f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.74f, h * 0.82f), Offset(w * 0.74f, h * 0.38f), sw * 1.15f, StrokeCap.Round)
            }
            "design" -> {
                val nib = Path().apply {
                    moveTo(w * 0.50f, h * 0.14f)
                    lineTo(w * 0.78f, h * 0.56f)
                    lineTo(w * 0.62f, h * 0.84f)
                    lineTo(w * 0.38f, h * 0.84f)
                    lineTo(w * 0.22f, h * 0.56f)
                    close()
                }
                drawPath(nib, tint, style = st)
                drawLine(tint, Offset(w * 0.50f, h * 0.14f), Offset(w * 0.50f, h * 0.48f), sw * 0.85f, StrokeCap.Round)
                drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.50f, h * 0.54f), style = st)
            }
            "marketing" -> {
                val horn = Path().apply {
                    moveTo(w * 0.14f, h * 0.42f)
                    lineTo(w * 0.38f, h * 0.42f)
                    lineTo(w * 0.72f, h * 0.20f)
                    lineTo(w * 0.72f, h * 0.72f)
                    lineTo(w * 0.38f, h * 0.54f)
                    lineTo(w * 0.14f, h * 0.54f)
                    close()
                }
                drawPath(horn, tint, style = st)
                drawLine(tint, Offset(w * 0.28f, h * 0.54f), Offset(w * 0.32f, h * 0.80f), sw, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.82f, h * 0.36f), Offset(w * 0.90f, h * 0.32f), sw * 0.85f, StrokeCap.Round)
                drawLine(tint, Offset(w * 0.82f, h * 0.54f), Offset(w * 0.90f, h * 0.58f), sw * 0.85f, StrokeCap.Round)
            }
            "personal" -> {
                val house = Path().apply {
                    moveTo(w * 0.16f, h * 0.48f)
                    lineTo(w * 0.50f, h * 0.16f)
                    lineTo(w * 0.84f, h * 0.48f)
                    lineTo(w * 0.84f, h * 0.84f)
                    lineTo(w * 0.16f, h * 0.84f)
                    close()
                }
                drawPath(house, tint, style = st)
                drawRoundRect(tint, topLeft = Offset(w * 0.40f, h * 0.56f), size = Size(w * 0.20f, h * 0.28f), cornerRadius = CornerRadius(3f, 3f), style = st)
            }
            else -> { // priority
                val bolt = Path().apply {
                    moveTo(w * 0.56f, h * 0.10f)
                    lineTo(w * 0.22f, h * 0.54f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.42f, h * 0.90f)
                    lineTo(w * 0.78f, h * 0.44f)
                    lineTo(w * 0.52f, h * 0.44f)
                    close()
                }
                drawPath(bolt, tint, style = st)
            }
        }
    }
}

@Composable
internal fun CustomColorPickerInline(
    selectedHex: String,
    pal: KaizenPalette,
    s: KaizenStrings,
    onColorChange: (String) -> Unit
) {
    val initColor = remember(selectedHex) { parseHexColor(selectedHex, pal.indigoLight) }
    val initHsv = remember(selectedHex) { colorToHsv(initColor) }
    var hue by remember { mutableStateOf(initHsv[0]) }
    var sat by remember { mutableStateOf(initHsv[1].coerceAtLeast(0.2f)) }
    var bri by remember { mutableStateOf(initHsv[2].coerceAtLeast(0.4f)) }
    var hexInput by remember(selectedHex) { mutableStateOf(selectedHex.uppercase()) }

    val previewColor = colorFromHsv(hue, sat, bri)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Quick swatches
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            PROJECT_COLOR_PRESETS.forEach { preset ->
                val c = parseHexColor(preset)
                val active = selectedHex.equals(preset, ignoreCase = true)
                Box(
                    Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(if (active) 2.5.dp else 1.dp, if (active) Color.White else pal.border, CircleShape)
                        .clickable {
                            val hsv = colorToHsv(c)
                            hue = hsv[0]; sat = hsv[1]; bri = hsv[2]
                            hexInput = preset.uppercase()
                            onColorChange(preset.uppercase())
                        }
                )
            }
        }

        // Hue slider with rainbow track
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (s.isEn) "Custom color" else "Власний відтінок", color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.size(16.dp).clip(CircleShape).background(previewColor).border(1.dp, Color.White.copy(alpha = 0.4f), CircleShape))
                    Text(hexInput, color = pal.textPrimary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red)
                        )
                    )
            )
            Slider(
                value = hue,
                onValueChange = {
                    hue = it
                    val h = colorToHex(colorFromHsv(hue, sat, bri))
                    hexInput = h
                    onColorChange(h)
                },
                valueRange = 0f..360f,
                colors = SliderDefaults.colors(thumbColor = previewColor, activeTrackColor = Color.Transparent, inactiveTrackColor = Color.Transparent),
                modifier = Modifier.height(26.dp)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(if (s.isEn) "Saturation" else "Насиченість", color = pal.textSecondary, fontSize = 9.sp)
                    Slider(
                        value = sat,
                        onValueChange = {
                            sat = it
                            val h = colorToHex(colorFromHsv(hue, sat, bri))
                            hexInput = h
                            onColorChange(h)
                        },
                        valueRange = 0.1f..1f,
                        colors = SliderDefaults.colors(thumbColor = previewColor, activeTrackColor = previewColor),
                        modifier = Modifier.height(24.dp)
                    )
                }
                Column(Modifier.weight(1f)) {
                    Text(if (s.isEn) "Brightness" else "Яскравість", color = pal.textSecondary, fontSize = 9.sp)
                    Slider(
                        value = bri,
                        onValueChange = {
                            bri = it
                            val h = colorToHex(colorFromHsv(hue, sat, bri))
                            hexInput = h
                            onColorChange(h)
                        },
                        valueRange = 0.35f..1f,
                        colors = SliderDefaults.colors(thumbColor = previewColor, activeTrackColor = previewColor),
                        modifier = Modifier.height(24.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ProjectIconGrid(
    selectedKey: String,
    accent: Color,
    pal: KaizenPalette,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        PROJECT_ICONS.chunked(4).forEach { rowItems ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                rowItems.forEach { opt ->
                    val active = opt.key == selectedKey
                    Box(
                        Modifier
                            .weight(1f)
                            .height(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) accent.copy(alpha = 0.20f) else pal.bg.copy(alpha = 0.55f))
                            .border(1.dp, if (active) accent else pal.border, RoundedCornerShape(12.dp))
                            .clickable { onSelect(opt.key) },
                        contentAlignment = Alignment.Center
                    ) {
                        ProjectVectorIcon(iconKey = opt.key, tint = if (active) accent else pal.textSecondary, size = 20.dp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProjectStyleEditorDialog(
    projectName: String,
    initialStyle: ProjectStyle,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onSave: (ProjectStyle) -> Unit
) {
    var colorHex by remember { mutableStateOf(initialStyle.colorHex) }
    var iconKey by remember { mutableStateOf(initialStyle.iconKey) }
    var goal by remember { mutableStateOf(initialStyle.goal) }
    val accent = parseHexColor(colorHex, pal.indigoLight)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    ProjectVectorIcon(iconKey, accent, size = 20.dp)
                }
                Column(Modifier.weight(1f)) {
                    Text(if (s.isEn) "Project style" else "Стиль проєкту", color = pal.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(projectName, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            OutlinedTextField(
                value = goal,
                onValueChange = { goal = it },
                label = { Text(if (s.isEn) "Short goal / note" else "Коротка мета / опис", fontSize = 11.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = pal.border,
                    focusedTextColor = pal.textPrimary,
                    unfocusedTextColor = pal.textPrimary,
                    focusedContainerColor = pal.inputBg,
                    unfocusedContainerColor = pal.inputBg
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Text(if (s.isEn) "ACCENT COLOR" else "АКЦЕНТНИЙ КОЛІР", color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            CustomColorPickerInline(colorHex, pal, s) { colorHex = it }

            Text(if (s.isEn) "ICON" else "ІКОНКА", color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.7.sp)
            ProjectIconGrid(iconKey, accent, pal) { iconKey = it }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text(s.cancel, color = pal.textSecondary)
                }
                Button(
                    onClick = { onSave(ProjectStyle(colorHex = colorHex, iconKey = iconKey, goal = goal.trim())) },
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0B1120)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (s.isEn) "Save" else "Зберегти", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
internal fun ProjectPickerDialog(
    currentProject: String,
    existingProjects: List<String>,
    projectStyles: Map<String, ProjectStyle>,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onSelect: (projectName: String, customStyle: ProjectStyle?) -> Unit
) {
    var creatingCustom by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customIcon by remember { mutableStateOf("target") }
    var customHex by remember { mutableStateOf("#818CF8") }
    val customAccent = parseHexColor(customHex, pal.indigoLight)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(pal.card)
                .border(1.dp, pal.border, RoundedCornerShape(22.dp))
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                if (creatingCustom) (if (s.isEn) "New project" else "Новий проєкт")
                else (if (s.isEn) "Select project" else "Обрати проєкт"),
                color = pal.textPrimary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            if (!creatingCustom) {
                existingProjects.forEach { proj ->
                    val st = projectStyles[proj] ?: ProjectStyle()
                    val acc = parseHexColor(st.colorHex, pal.indigoLight)
                    val selected = proj == currentProject
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (selected) acc.copy(alpha = 0.16f) else pal.bg.copy(alpha = 0.55f))
                            .border(1.dp, if (selected) acc.copy(alpha = 0.55f) else pal.border, RoundedCornerShape(13.dp))
                            .clickable { onSelect(proj, null) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(acc.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            ProjectVectorIcon(st.iconKey, acc, size = 16.dp)
                        }
                        Text(proj, color = pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (selected) {
                            Icon(Icons.Rounded.Check, null, tint = acc, modifier = Modifier.size(18.dp))
                        }
                    }
                }

                // Last item: + Custom project
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(13.dp))
                        .background(pal.indigo.copy(alpha = 0.12f))
                        .border(1.dp, pal.indigo.copy(alpha = 0.35f), RoundedCornerShape(13.dp))
                        .clickable { creatingCustom = true }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Add, null, tint = pal.indigoLight, modifier = Modifier.size(18.dp))
                    Text(if (s.isEn) "Custom project..." else "Свій проєкт...", color = pal.indigoLight, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) {
                    Text(s.cancel, color = pal.textSecondary)
                }
            } else {
                OutlinedTextField(
                    value = customName,
                    onValueChange = { customName = it },
                    label = { Text(if (s.isEn) "Project name" else "Назва проєкту", fontSize = 11.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = customAccent,
                        unfocusedBorderColor = pal.border,
                        focusedTextColor = pal.textPrimary,
                        unfocusedTextColor = pal.textPrimary,
                        focusedContainerColor = pal.inputBg,
                        unfocusedContainerColor = pal.inputBg
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(if (s.isEn) "ICON" else "ІКОНКА", color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                ProjectIconGrid(customIcon, customAccent, pal) { customIcon = it }
                Text(if (s.isEn) "COLOR" else "КОЛІР", color = pal.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                CustomColorPickerInline(customHex, pal, s) { customHex = it }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { creatingCustom = false }, modifier = Modifier.weight(1f)) {
                        Text(if (s.isEn) "Back" else "Назад", color = pal.textSecondary)
                    }
                    Button(
                        enabled = customName.isNotBlank(),
                        onClick = { onSelect(customName.trim(), ProjectStyle(colorHex = customHex, iconKey = customIcon)) },
                        colors = ButtonDefaults.buttonColors(containerColor = customAccent, contentColor = Color(0xFF0B1120)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(if (s.isEn) "Create" else "Створити", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun QuickPriorityDialog(
    current: String,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val opts = listOf(
        "Високий" to pal.rose,
        "Середній" to pal.amber,
        "Низький" to pal.sky
    )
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
            Text(if (s.isEn) "Priority" else "Пріоритет", color = pal.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            opts.forEach { (prio, col) ->
                val active = prio == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) col.copy(alpha = 0.18f) else pal.bg.copy(alpha = 0.5f))
                        .border(1.dp, if (active) col.copy(alpha = 0.6f) else pal.border, RoundedCornerShape(12.dp))
                        .clickable { onSelect(prio) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(col))
                        Text(prio, color = if (active) col else pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (active) Icon(Icons.Rounded.Check, null, tint = col, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@Composable
internal fun QuickStatusDialog(
    current: String,
    pal: KaizenPalette,
    s: KaizenStrings,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val opts = listOf(
        TaskStatus.PLANNED.serverValue to Color(0xFF94A3B8),
        TaskStatus.IN_PROGRESS.serverValue to pal.indigoLight,
        TaskStatus.DONE.serverValue to pal.emerald,
        TaskStatus.ARCHIVE.serverValue to Color(0xFF64748B)
    )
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
            Text(if (s.isEn) "Status" else "Статус", color = pal.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            opts.forEach { (stVal, col) ->
                val active = stVal == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) col.copy(alpha = 0.18f) else pal.bg.copy(alpha = 0.5f))
                        .border(1.dp, if (active) col.copy(alpha = 0.6f) else pal.border, RoundedCornerShape(12.dp))
                        .clickable { onSelect(stVal) }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background(col))
                        Text(stVal, color = if (active) col else pal.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (active) Icon(Icons.Rounded.Check, null, tint = col, modifier = Modifier.size(16.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun StandaloneLightboxDialog(
    images: List<TaskImage>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    if (images.isEmpty()) return
    val safeIdx = initialIndex.coerceIn(0, images.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeIdx, pageCount = { images.size })
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xF0050811))
                .systemBarsPadding()
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val img = images[page]
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    AsyncImage(
                        model = img.url,
                        contentDescription = img.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 12.dp, vertical = 56.dp)
                    )
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        "${pagerState.currentPage + 1} / ${images.size}",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                ) {
                    Icon(Icons.Rounded.Close, null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
