
package com.wareply.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** Whether the rule list shows the pattern. Settings > Appearance changes it; the choice is kept in [com.wareply.app.AppPrefs.doodle]. */
object DoodleSetting {
    var on by mutableStateOf(false)
}

/** How strong the pattern's ink is. It was 0.06; Eli asked for it quieter. */
internal const val DOODLE_ALPHA = 0.04f

/**
 * A very faint tiled pattern of simple outlined doodles behind [content]. All shapes are drawn here, so there are no image assets.
 * To remove it, replace the call with a plain Box.
 */
@Composable
fun DoodleBackground(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val ink = MaterialTheme.colorScheme.onSurface.copy(alpha = DOODLE_ALPHA)
    Box(if (enabled) modifier.drawBehind { drawDoodles(ink) } else modifier, contentAlignment = contentAlignment, content = content)
}

private fun DrawScope.drawDoodles(ink: Color) {
    val tile = 176.dp.toPx()
    val style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    val columns = ceil(size.width / tile).toInt()
    val rows = ceil(size.height / tile).toInt()
    for (row in 0 until rows) {
        for (column in 0 until columns) {
            translate(column * tile, row * tile) {
                // Alternate rows shift the glyphs a little so the tiling does not look like a grid.
                val shift = if (row % 2 == 0) 0f else tile * 0.12f
                translate(shift, 0f) {
                    star(Offset(tile * 0.18f, tile * 0.20f), 12.dp.toPx(), ink, style)
                    circle(Offset(tile * 0.62f, tile * 0.14f), 9.dp.toPx(), ink, style)
                    bubble(Offset(tile * 0.74f, tile * 0.42f), 40.dp.toPx(), 26.dp.toPx(), ink, style)
                    squiggle(Offset(tile * 0.10f, tile * 0.55f), 44.dp.toPx(), ink, style)
                    check(Offset(tile * 0.46f, tile * 0.66f), 16.dp.toPx(), ink, style)
                    circle(Offset(tile * 0.84f, tile * 0.82f), 5.dp.toPx(), ink, style)
                    star(Offset(tile * 0.30f, tile * 0.90f), 7.dp.toPx(), ink, style)
                    plus(Offset(tile * 0.42f, tile * 0.36f), 7.dp.toPx(), ink, style)
                    diamond(Offset(tile * 0.40f, tile * 0.10f), 8.dp.toPx(), ink, style)
                    triangle(Offset(tile * 0.07f, tile * 0.82f), 11.dp.toPx(), ink, style)
                    heart(Offset(tile * 0.68f, tile * 0.80f), 8.dp.toPx(), ink, style)
                    circle(Offset(tile * 0.54f, tile * 0.50f), 3.dp.toPx(), ink, style)
                    circle(Offset(tile * 0.93f, tile * 0.12f), 4.dp.toPx(), ink, style)
                }
            }
        }
    }
}

private fun DrawScope.circle(center: Offset, radius: Float, ink: Color, style: Stroke) = drawCircle(ink, radius, center, style = style)

private fun DrawScope.star(center: Offset, radius: Float, ink: Color, style: Stroke) {
    val path = Path()
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) radius else radius * 0.45f
        val angle = -PI / 2 + i * PI / 5
        val point = Offset(center.x + (r * cos(angle)).toFloat(), center.y + (r * sin(angle)).toFloat())
        if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
    }
    path.close()
    drawPath(path, ink, style = style)
}

private fun DrawScope.bubble(topLeft: Offset, width: Float, height: Float, ink: Color, style: Stroke) {
    val corner = height * 0.35f
    val path = Path().apply {
        addRoundRect(RoundRect(topLeft.x, topLeft.y, topLeft.x + width, topLeft.y + height, corner, corner))
        moveTo(topLeft.x + width * 0.2f, topLeft.y + height)
        lineTo(topLeft.x + width * 0.1f, topLeft.y + height + height * 0.3f)
        lineTo(topLeft.x + width * 0.4f, topLeft.y + height)
    }
    drawPath(path, ink, style = style)
}

private fun DrawScope.squiggle(start: Offset, length: Float, ink: Color, style: Stroke) {
    val path = Path().apply {
        moveTo(start.x, start.y)
        val step = length / 4
        for (i in 0 until 4) {
            val sign = if (i % 2 == 0) -1f else 1f
            quadraticTo(start.x + step * i + step / 2, start.y + sign * step * 0.6f, start.x + step * (i + 1), start.y)
        }
    }
    drawPath(path, ink, style = style)
}

private fun DrawScope.check(start: Offset, size: Float, ink: Color, style: Stroke) {
    val path = Path().apply {
        moveTo(start.x, start.y)
        lineTo(start.x + size * 0.35f, start.y + size * 0.35f)
        lineTo(start.x + size, start.y - size * 0.45f)
    }
    drawPath(path, ink, style = style)
}

private fun DrawScope.plus(center: Offset, arm: Float, ink: Color, style: Stroke) {
    val path = Path().apply {
        moveTo(center.x - arm, center.y)
        lineTo(center.x + arm, center.y)
        moveTo(center.x, center.y - arm)
        lineTo(center.x, center.y + arm)
    }
    drawPath(path, ink, style = style)
}

private fun DrawScope.diamond(center: Offset, radius: Float, ink: Color, style: Stroke) {
    val path = Path().apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + radius * 0.7f, center.y)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - radius * 0.7f, center.y)
        close()
    }
    drawPath(path, ink, style = style)
}

private fun DrawScope.triangle(topLeft: Offset, size: Float, ink: Color, style: Stroke) {
    val path = Path().apply {
        moveTo(topLeft.x + size / 2, topLeft.y)
        lineTo(topLeft.x + size, topLeft.y + size * 0.85f)
        lineTo(topLeft.x, topLeft.y + size * 0.85f)
        close()
    }
    drawPath(path, ink, style = style)
}

private fun DrawScope.heart(center: Offset, size: Float, ink: Color, style: Stroke) {
    val path = Path().apply {
        moveTo(center.x, center.y + size * 0.9f)
        cubicTo(center.x - size * 1.4f, center.y + size * 0.1f, center.x - size * 0.7f, center.y - size * 0.9f, center.x, center.y - size * 0.3f)
        cubicTo(center.x + size * 0.7f, center.y - size * 0.9f, center.x + size * 1.4f, center.y + size * 0.1f, center.x, center.y + size * 0.9f)
    }
    drawPath(path, ink, style = style)
}
