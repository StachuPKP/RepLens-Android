package com.local.replens.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.local.replens.core.Formatters
import com.local.replens.domain.BarDatum
import com.local.replens.domain.ExerciseProgressPoint
import com.local.replens.domain.WeightSeriesPoint
import com.local.replens.ui.theme.RepLensColors
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun shortDayMonth(yyyyMmDd: String): String {
    val parts = yyyyMmDd.split('-')
    return if (parts.size >= 3) "${parts[2].take(2)}.${parts[1]}" else yyyyMmDd
}

@Composable
fun WeightTrendChart(
    points: List<WeightSeriesPoint>,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(172.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(RepLensColors.SurfaceDeep)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Dodaj pierwszy pomiar wagi powyżej, aby zobaczyć wykres i 7-dniową średnią kroczącą.",
                fontSize = 12.sp,
                color = RepLensColors.TextDim,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val labelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RepLensColors.TextDim.toArgb()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(RepLensColors.SurfaceDeep)
            .padding(vertical = 8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
        ) {
            val padLeft = 44.dp.toPx()
            val padRight = 14.dp.toPx()
            val padTop = 16.dp.toPx()
            val padBottom = 26.dp.toPx()
            val plotW = (size.width - padLeft - padRight).coerceAtLeast(10f)
            val plotH = (size.height - padTop - padBottom).coerceAtLeast(10f)

            val allVals = points.flatMap { listOf(it.weightKg, it.movingAvg7d) }
            val rawMin = allVals.minOrNull() ?: 0.0
            val rawMax = allVals.maxOrNull() ?: 100.0
            val padY = max(0.6, (rawMax - rawMin) * 0.18)
            val minY = rawMin - padY
            val maxY = rawMax + padY
            val spanY = max(0.5, maxY - minY)

            val minTs = points.first().timestamp
            val maxTs = points.last().timestamp
            val spanTs = maxTs - minTs

            fun getX(pt: WeightSeriesPoint): Float {
                if (points.size == 1 || spanTs <= 0L) return padLeft + plotW / 2f
                return padLeft + ((pt.timestamp - minTs).toFloat() / spanTs.toFloat()) * plotW
            }

            fun getY(v: Double): Float {
                val ratio = ((v - minY) / spanY).toFloat().coerceIn(0f, 1f)
                return padTop + (1f - ratio) * plotH
            }

            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            labelPaint.textSize = 10.sp.toPx()

            for (t in listOf(0f, 0.5f, 1f)) {
                val y = padTop + t * plotH
                val v = maxY - t * spanY
                drawLine(
                    color = RepLensColors.Line,
                    start = Offset(padLeft, y),
                    end = Offset(size.width - padRight, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash,
                )
                labelPaint.textAlign = Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(
                    Formatters.formatNumber(v, 1),
                    padLeft - 6.dp.toPx(),
                    y + 3.5.dp.toPx(),
                    labelPaint,
                )
            }

            val avgOffsets = points.map { Offset(getX(it), getY(it.movingAvg7d)) }
            val bottomY = padTop + plotH

            if (avgOffsets.size >= 2) {
                val areaPath = Path().apply {
                    moveTo(avgOffsets.first().x, avgOffsets.first().y)
                    for (i in 1 until avgOffsets.size) {
                        lineTo(avgOffsets[i].x, avgOffsets[i].y)
                    }
                    lineTo(avgOffsets.last().x, bottomY)
                    lineTo(avgOffsets.first().x, bottomY)
                    close()
                }
                drawPath(
                    path = areaPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            RepLensColors.Accent.copy(alpha = 0.28f),
                            RepLensColors.Accent.copy(alpha = 0.0f),
                        ),
                        startY = padTop,
                        endY = bottomY,
                    ),
                )
            }

            val dotRadius = if (points.size > 45) 2.2.dp.toPx() else 3.2.dp.toPx()
            for (pt in points) {
                drawCircle(
                    color = Color(0xFF52525B),
                    radius = dotRadius,
                    center = Offset(getX(pt), getY(pt.weightKg)),
                )
            }

            if (avgOffsets.size >= 2) {
                val linePath = Path().apply {
                    moveTo(avgOffsets.first().x, avgOffsets.first().y)
                    for (i in 1 until avgOffsets.size) {
                        lineTo(avgOffsets[i].x, avgOffsets[i].y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = RepLensColors.Accent,
                    style = Stroke(
                        width = 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
                drawCircle(
                    color = RepLensColors.Bg,
                    radius = 5.5.dp.toPx(),
                    center = avgOffsets.last(),
                )
                drawCircle(
                    color = RepLensColors.Accent,
                    radius = 4.dp.toPx(),
                    center = avgOffsets.last(),
                )
            } else {
                drawCircle(
                    color = RepLensColors.Accent,
                    radius = 5.dp.toPx(),
                    center = avgOffsets.first(),
                )
            }

            val labelY = size.height - 6.dp.toPx()
            if (points.size == 1) {
                labelPaint.textAlign = Paint.Align.CENTER
                drawContext.canvas.nativeCanvas.drawText(
                    shortDayMonth(points.first().date),
                    padLeft + plotW / 2f,
                    labelY,
                    labelPaint,
                )
            } else {
                labelPaint.textAlign = Paint.Align.LEFT
                drawContext.canvas.nativeCanvas.drawText(
                    shortDayMonth(points.first().date),
                    padLeft,
                    labelY,
                    labelPaint,
                )
                if (points.size >= 3) {
                    labelPaint.textAlign = Paint.Align.CENTER
                    drawContext.canvas.nativeCanvas.drawText(
                        shortDayMonth(points[points.size / 2].date),
                        padLeft + plotW / 2f,
                        labelY,
                        labelPaint,
                    )
                }
                labelPaint.textAlign = Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(
                    shortDayMonth(points.last().date),
                    size.width - padRight,
                    labelY,
                    labelPaint,
                )
            }
        }
    }
}

@Composable
fun BarSeriesChart(
    bars: List<BarDatum>,
    modifier: Modifier = Modifier,
    targetValue: Double? = null,
    targetLabel: String? = null,
    barColor: Color = RepLensColors.Accent,
    emptyText: String = "Brak danych w wybranym okresie.",
    unitSuffix: String = "",
) {
    val hasAnyPositive = bars.any { it.value > 0.0 }
    if (bars.isEmpty() || !hasAnyPositive) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(156.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(RepLensColors.SurfaceDeep)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = emptyText,
                fontSize = 12.sp,
                color = RepLensColors.TextDim,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val axisPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RepLensColors.TextDim.toArgb()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }
    val targetPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RepLensColors.Warmup.toArgb()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(RepLensColors.SurfaceDeep)
            .padding(vertical = 8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(165.dp),
        ) {
            val padLeft = 42.dp.toPx()
            val padRight = 12.dp.toPx()
            val padTop = 16.dp.toPx()
            val padBottom = 25.dp.toPx()
            val plotW = (size.width - padLeft - padRight).coerceAtLeast(10f)
            val plotH = (size.height - padTop - padBottom).coerceAtLeast(10f)

            val maxBar = max(bars.maxOf { it.value }, targetValue ?: 0.0).coerceAtLeast(1.0)
            val maxY = maxBar * 1.14
            val bottomY = padTop + plotH

            fun getY(v: Double): Float {
                val clamped = v.coerceIn(0.0, maxY)
                return padTop + (1f - (clamped / maxY).toFloat()) * plotH
            }

            axisPaint.textSize = 9.5.sp.toPx()
            for (t in listOf(0f, 0.5f, 1f)) {
                val y = padTop + t * plotH
                val v = (maxY * (1f - t)).roundToInt()
                drawLine(
                    color = Color(0xFF232329),
                    start = Offset(padLeft, y),
                    end = Offset(size.width - padRight, y),
                    strokeWidth = 1.dp.toPx(),
                )
                val label = if (v >= 10000) "${(v / 1000.0).roundToInt()}k" else "$v$unitSuffix"
                axisPaint.textAlign = Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(
                    label,
                    padLeft - 6.dp.toPx(),
                    y + 3.5.dp.toPx(),
                    axisPaint,
                )
            }

            val slotW = plotW / bars.size.toFloat()
            val barW = min(22.dp.toPx(), max(4.dp.toPx(), slotW * 0.64f))
            val labelStride = when {
                bars.size <= 8 -> 1
                bars.size <= 16 -> 2
                else -> ceil(bars.size / 6.0).toInt()
            }

            bars.forEachIndexed { idx, b ->
                val cx = padLeft + idx * slotW + slotW / 2f
                val topY = getY(b.value)
                val h = if (b.value > 0.0) max(2.5.dp.toPx(), bottomY - topY) else 0f

                if (b.value > 0.0) {
                    val c = if (b.highlight) RepLensColors.AccentBright else barColor.copy(alpha = 0.85f)
                    val r = min(5.dp.toPx(), barW / 2f)
                    drawRoundRect(
                        color = c,
                        topLeft = Offset(cx - barW / 2f, bottomY - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(r, r),
                    )
                }

                if (idx % labelStride == 0 || idx == bars.lastIndex) {
                    axisPaint.textAlign = Paint.Align.CENTER
                    drawContext.canvas.nativeCanvas.drawText(
                        b.label,
                        cx,
                        size.height - 6.dp.toPx(),
                        axisPaint,
                    )
                }
            }

            if (targetValue != null && targetValue > 0.0) {
                val ty = getY(targetValue)
                drawLine(
                    color = RepLensColors.Warmup,
                    start = Offset(padLeft, ty),
                    end = Offset(size.width - padRight, ty),
                    strokeWidth = 1.6.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f),
                )
                if (!targetLabel.isNullOrBlank()) {
                    targetPaint.textSize = 9.5.sp.toPx()
                    targetPaint.textAlign = Paint.Align.RIGHT
                    drawContext.canvas.nativeCanvas.drawText(
                        targetLabel,
                        size.width - padRight - 2.dp.toPx(),
                        max(11.dp.toPx(), ty - 4.dp.toPx()),
                        targetPaint,
                    )
                }
            }
        }
    }
}

@Composable
fun ExerciseProgressChart(
    points: List<ExerciseProgressPoint>,
    unitLabel: String,
    modifier: Modifier = Modifier,
) {
    if (points.isEmpty()) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .fillMaxWidth()
                .height(156.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(RepLensColors.SurfaceDeep)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Brak zaliczonych serii roboczych dla wybranego ćwiczenia w tym okresie.",
                fontSize = 12.sp,
                color = RepLensColors.TextDim,
                textAlign = TextAlign.Center,
            )
        }
        return
    }

    val axisPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = RepLensColors.TextDim.toArgb()
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(RepLensColors.SurfaceDeep)
            .padding(vertical = 8.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(165.dp),
        ) {
            val padLeft = 46.dp.toPx()
            val padRight = 16.dp.toPx()
            val padTop = 18.dp.toPx()
            val padBottom = 25.dp.toPx()
            val plotW = (size.width - padLeft - padRight).coerceAtLeast(10f)
            val plotH = (size.height - padTop - padBottom).coerceAtLeast(10f)

            val rawMin = points.minOf { it.value }
            val rawMax = points.maxOf { it.value }
            val padVal = max(1.0, (rawMax - rawMin) * 0.22)
            val minY = max(0.0, rawMin - padVal)
            val maxY = rawMax + padVal
            val spanY = max(1.0, maxY - minY)

            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            axisPaint.textSize = 9.5.sp.toPx()

            for (t in listOf(0f, 0.5f, 1f)) {
                val y = padTop + t * plotH
                val v = maxY - t * spanY
                drawLine(
                    color = Color(0xFF232329),
                    start = Offset(padLeft, y),
                    end = Offset(size.width - padRight, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dash,
                )
                axisPaint.textAlign = Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(
                    Formatters.formatNumber(v, 1),
                    padLeft - 6.dp.toPx(),
                    y + 3.5.dp.toPx(),
                    axisPaint,
                )
            }

            val coords = points.mapIndexed { idx, pt ->
                val x = if (points.size == 1) {
                    padLeft + plotW / 2f
                } else {
                    padLeft + (idx.toFloat() / (points.size - 1).toFloat()) * plotW
                }
                val y = padTop + (1f - ((pt.value - minY) / spanY).toFloat().coerceIn(0f, 1f)) * plotH
                Offset(x, y) to pt
            }

            if (coords.size >= 2) {
                val linePath = Path().apply {
                    moveTo(coords.first().first.x, coords.first().first.y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].first.x, coords[i].first.y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = RepLensColors.Accent,
                    style = Stroke(
                        width = 2.6.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )
            }

            for ((offset, pt) in coords) {
                val isPeak = pt.value == rawMax
                val r = if (isPeak) 4.8.dp.toPx() else 3.5.dp.toPx()
                drawCircle(
                    color = RepLensColors.Bg,
                    radius = r + 1.5.dp.toPx(),
                    center = offset,
                )
                drawCircle(
                    color = if (isPeak) RepLensColors.AccentBright else RepLensColors.Accent,
                    radius = r,
                    center = offset,
                )
            }

            val labelY = size.height - 6.dp.toPx()
            if (points.size == 1) {
                axisPaint.textAlign = Paint.Align.CENTER
                drawContext.canvas.nativeCanvas.drawText(
                    "${shortDayMonth(points.first().date)} ($unitLabel)",
                    padLeft + plotW / 2f,
                    labelY,
                    axisPaint,
                )
            } else {
                axisPaint.textAlign = Paint.Align.LEFT
                drawContext.canvas.nativeCanvas.drawText(
                    shortDayMonth(points.first().date),
                    padLeft,
                    labelY,
                    axisPaint,
                )
                axisPaint.textAlign = Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(
                    "${shortDayMonth(points.last().date)} ($unitLabel)",
                    size.width - padRight,
                    labelY,
                    axisPaint,
                )
            }
        }
    }
}
