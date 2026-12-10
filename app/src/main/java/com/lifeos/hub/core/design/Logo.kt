package com.lifeos.hub.core.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The LifeOS mark: three stacked glass layers, drawn as isometric diamonds with
 * the accent gradient. It is vector-drawn so it stays crisp at every size.
 */
@Composable
fun LifeOsMark(
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    layers: Int = 3,
    baseColor: Color? = null,
) {
    val accent = LocalLifeOsAccent.current
    val top = baseColor ?: accent.primaryBright
    val bottom = accent.primaryDeep
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val diamondW = w * 0.88f
        val diamondH = h * 0.34f
        val gap = h * 0.115f
        val startY = h * 0.20f
        for (index in 0 until layers) {
            val y = startY + index * (diamondH * 0.55f + gap)
            val path = Path().apply {
                moveTo(cx, y)
                lineTo(cx + diamondW / 2f, y + diamondH / 2f)
                lineTo(cx, y + diamondH)
                lineTo(cx - diamondW / 2f, y + diamondH / 2f)
                close()
            }
            val alpha = 1f - index * 0.28f
            drawPath(
                path = path,
                brush = Brush.linearGradient(
                    colors = listOf(
                        top.copy(alpha = alpha),
                        bottom.copy(alpha = alpha * 0.85f),
                    ),
                    start = Offset(cx - diamondW / 2f, y),
                    end = Offset(cx + diamondW / 2f, y + diamondH),
                ),
            )
            // Glass edge highlight on the top-left half.
            val edge = Path().apply {
                moveTo(cx - diamondW / 2f, y + diamondH / 2f)
                lineTo(cx, y)
                lineTo(cx, y + diamondH / 2f)
                close()
            }
            drawPath(edge, Color.White.copy(alpha = 0.12f * alpha))
        }
    }
}

/** The wordmark with the mark beside it, used on onboarding and the dashboard. */
@Composable
fun LifeOsWordmark(
    modifier: Modifier = Modifier,
    size: Dp = 34.dp,
    showTagline: Boolean = false,
) {
    val c = LocalLifeOsColors.current
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        LifeOsMark(size = size)
        Spacer(Modifier.width(10.dp))
        androidx.compose.foundation.layout.Column(
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "LifeOS",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                color = c.textPrimary,
            )
            if (showTagline) {
                Text(
                    text = "Your personal life hub",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            }
        }
    }
}
