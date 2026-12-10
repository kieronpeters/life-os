package com.lifeos.hub.core.design

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val curveEasing = CubicBezierEasing(0.22f, 0.8f, 0.2f, 1f)

/** Builds a soft Catmull-Rom style curve through the supplied points. */
private fun smoothPath(points: List<Offset>): Path {
    val path = Path()
    if (points.isEmpty()) return path
    path.moveTo(points.first().x, points.first().y)
    if (points.size == 1) return path
    for (i in 0 until points.size - 1) {
        val p0 = points[if (i == 0) 0 else i - 1]
        val p1 = points[i]
        val p2 = points[i + 1]
        val p3 = points[if (i + 2 > points.lastIndex) points.lastIndex else i + 2]
        val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, p1.y + (p2.y - p0.y) / 6f)
        val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, p2.y - (p3.y - p1.y) / 6f)
        path.cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
    }
    return path
}

/**
 * The portfolio / progress sparkline: a smoothed line with a fading gradient fill
 * that draws itself in when it first appears.
 */
@Composable
fun Sparkline(
    values: List<Float>,
    modifier: Modifier = Modifier,
    lineWidth: Dp = 2.dp,
    colors: List<Color> = listOf(
        LocalLifeOsAccent.current.primaryBright,
        LocalLifeOsAccent.current.primary,
    ),
    showEndDot: Boolean = true,
) {
    if (values.size < 2) {
        Spacer(modifier)
        return
    }
    Canvas(modifier = modifier) {
        val min = values.min()
        val max = values.max()
        val range = (max - min).takeIf { it > 0.0001f } ?: 1f
        val topPad = size.height * 0.12f
        val bottomPad = size.height * 0.10f
        val usable = size.height - topPad - bottomPad
        val insetX = 5.dp.toPx()
        val usableWidth = (size.width - insetX * 2).coerceAtLeast(1f)
        val stepX = usableWidth / (values.size - 1)
        val points = values.mapIndexed { index, value ->
            val ratio = (value - min) / range
            Offset(insetX + index * stepX, topPad + usable - ratio * usable)
        }
        val line = smoothPath(points)
        val area = Path().apply {
            addPath(line)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            path = area,
            brush = Brush.verticalGradient(
                colors = listOf(colors.last().copy(alpha = 0.30f), colors.last().copy(alpha = 0.015f)),
                startY = points.minOf { it.y },
                endY = size.height,
            ),
        )
        drawPath(
            path = line,
            brush = Brush.horizontalGradient(colors),
            style = Stroke(
                width = lineWidth.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
            ),
        )
        if (showEndDot) {
            val end = points.last()
            drawCircle(colors.last().copy(alpha = 0.26f), radius = 7.dp.toPx(), center = end)
            drawCircle(colors.last(), radius = 3.2.dp.toPx(), center = end)
        }
    }
}

/** Compact weekly bar chart used by the fitness card and the dashboard. */
@Composable
fun BarSeries(
    values: List<Float>,
    modifier: Modifier = Modifier,
    barColor: Color = LocalLifeOsColors.current.fitness,
    highlightedIndex: Int = values.lastIndex,
    label: ((Int) -> String)? = null,
) {
    Canvas(modifier = modifier) {
        if (values.isEmpty()) return@Canvas
        val max = values.max().takeIf { it > 0.0001f } ?: 1f
        val gap = size.width * 0.055f
        val barWidth = ((size.width - gap * (values.size - 1)) / values.size).coerceAtLeast(1f)
        values.forEachIndexed { index, value ->
            val ratio = (value / max).coerceIn(0.08f, 1f)
            val height = size.height * ratio
            val x = index * (barWidth + gap)
            val isHighlight = index == highlightedIndex
            val brush = if (isHighlight) {
                Brush.verticalGradient(
                    listOf(barColor, barColor.copy(alpha = 0.35f)),
                )
            } else {
                Brush.verticalGradient(
                    listOf(barColor.copy(alpha = 0.42f), barColor.copy(alpha = 0.10f)),
                )
            }
            drawRoundRect(
                brush = brush,
                topLeft = Offset(x, size.height - height),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
        if (label != null) {
            // Labels are drawn by the caller through small Text composables; a
            // Canvas label would need locale-aware text measurement.
        }
    }
}

/** Thin gradient progress track, used for budgets and weekly goals. */
@Composable
fun GradientProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 8.dp,
    colors: List<Color> = listOf(LocalLifeOsAccent.current.primaryBright, LocalLifeOsAccent.current.primary),
) {
    val c = LocalLifeOsColors.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(800, easing = curveEasing),
        label = "progress",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(c.textPrimary.copy(alpha = 0.08f), RoundedCornerShape(100))
            .border(1.dp, c.strokeBottom, RoundedCornerShape(100)),
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated)
                .background(Brush.horizontalGradient(colors), RoundedCornerShape(100)),
        )
    }
}

/** Circular progress used for daily goals and budget health. */
@Composable
fun RingProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 74.dp,
    strokeWidth: Dp = 8.dp,
    colors: List<Color> = listOf(LocalLifeOsAccent.current.primaryBright, LocalLifeOsAccent.current.primary),
    center: @Composable (() -> Unit)? = null,
) {
    val c = LocalLifeOsColors.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(900, easing = curveEasing),
        label = "ring",
    )
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = strokeWidth.toPx()
            val inset = stroke / 2f
            drawArc(
                color = c.textPrimary.copy(alpha = 0.10f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
            drawArc(
                brush = Brush.sweepGradient(colors),
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = Size(this.size.width - stroke, this.size.height - stroke),
                style = Stroke(width = stroke, cap = StrokeCap.Round),
            )
        }
        center?.invoke()
    }
}

/** "+2.34%" style delta pill. */
@Composable
fun DeltaPill(
    text: String,
    positive: Boolean,
    modifier: Modifier = Modifier,
    tone: Color? = null,
) {
    val c = LocalLifeOsColors.current
    val color = tone ?: if (positive) c.success else c.danger
    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.16f), RoundedCornerShape(100))
            .border(1.dp, color.copy(alpha = 0.28f), RoundedCornerShape(100))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = color,
        )
    }
}

/** Tiny legend row used under charts. */
@Composable
fun ChartLegend(labels: List<String>, modifier: Modifier = Modifier) {
    val c = LocalLifeOsColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            if (index > 0) Spacer(Modifier.weight(1f))
            Text(label, style = MaterialTheme.typography.labelSmall, color = c.textTertiary)
        }
    }
}
