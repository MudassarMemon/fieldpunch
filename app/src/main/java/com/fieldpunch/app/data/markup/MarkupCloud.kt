package com.fieldpunch.app.data.markup

import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

object MarkupCloud {
    fun normalizedPoints(left: Float, top: Float, right: Float, bottom: Float): List<MarkupPoint> {
        val l = min(left, right)
        val t = min(top, bottom)
        val r = max(left, right)
        val b = max(top, bottom)
        val width = (r - l).coerceAtLeast(0.04f)
        val height = (b - t).coerceAtLeast(0.04f)
        val bump = (min(width, height) * 0.16f).coerceIn(0.012f, 0.045f)
        val points = mutableListOf<MarkupPoint>()
        fun edge(x1: Float, y1: Float, x2: Float, y2: Float, nx: Float, ny: Float) {
            val length = hypot((x2 - x1).toDouble(), (y2 - y1).toDouble()).toFloat().coerceAtLeast(0.001f)
            val count = max(2, (length / (bump * 1.7f)).toInt())
            for (i in 0 until count) {
                val start = i / count.toFloat()
                val end = (i + 1) / count.toFloat()
                for (step in 0..6) {
                    val along = start + (end - start) * (step / 6f)
                    val angle = PI * (step / 6.0)
                    val px = x1 + (x2 - x1) * along + nx * bump * sin(angle).toFloat()
                    val py = y1 + (y2 - y1) * along + ny * bump * sin(angle).toFloat()
                    if (points.isEmpty() || hypot((points.last().x - px).toDouble(), (points.last().y - py).toDouble()) > 0.0008) {
                        points += MarkupPoint(px, py)
                    }
                }
            }
        }
        edge(l, t, r, t, 0f, -1f)
        edge(r, t, r, b, 1f, 0f)
        edge(r, b, l, b, 0f, 1f)
        edge(l, b, l, t, -1f, 0f)
        return points
    }

    fun path(left: Float, top: Float, right: Float, bottom: Float, width: Float, height: Float): Path {
        val points = normalizedPoints(left, top, right, bottom)
        val path = Path()
        if (points.isEmpty()) return path
        path.moveTo(points.first().x * width, points.first().y * height)
        points.drop(1).forEach { point ->
            path.lineTo(point.x * width, point.y * height)
        }
        path.close()
        return path
    }

    fun trianglePoints(left: Float, top: Float, right: Float, bottom: Float): List<MarkupPoint> {
        val l = min(left, right)
        val t = min(top, bottom)
        val r = max(left, right)
        val b = max(top, bottom)
        return listOf(
            MarkupPoint((l + r) / 2f, t),
            MarkupPoint(r, b),
            MarkupPoint(l, b),
        )
    }
}
