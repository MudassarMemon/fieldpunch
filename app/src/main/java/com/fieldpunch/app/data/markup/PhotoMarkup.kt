package com.fieldpunch.app.data.markup

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class MarkupTool { SELECT, PAN, DRAW, SHAPES, TEXT, ERASER }

enum class MarkupShape { CIRCLE, ARROW, RECTANGLE, TRIANGLE, CLOUD }

data class MarkupPoint(val x: Float, val y: Float)

sealed class MarkupAnnotation {
    abstract val id: String
    abstract val color: Int

    data class Oval(
        override val color: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float = MarkupStroke.DEFAULT,
        val erasures: List<MarkupErase> = emptyList(),
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class Rect(
        override val color: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float = MarkupStroke.DEFAULT,
        val erasures: List<MarkupErase> = emptyList(),
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class Triangle(
        override val color: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float = MarkupStroke.DEFAULT,
        val erasures: List<MarkupErase> = emptyList(),
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class Cloud(
        override val color: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float = MarkupStroke.DEFAULT,
        val erasures: List<MarkupErase> = emptyList(),
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class Arrow(
        override val color: Int,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val strokeWidth: Float = MarkupStroke.DEFAULT,
        val erasures: List<MarkupErase> = emptyList(),
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class Freehand(
        override val color: Int,
        val points: List<MarkupPoint>,
        val strokeWidth: Float = MarkupStroke.DEFAULT,
        val erasures: List<MarkupErase> = emptyList(),
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class TextCallout(
        override val color: Int,
        val x: Float,
        val y: Float,
        val text: String,
        val scale: Float = 1.0f,
        val backgroundColor: Int = MarkupBackgrounds.darkTranslucent,
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val font: String = MarkupFonts.SANS,
        val boxWidth: Float = 0f,
        val erasures: List<MarkupErase> = emptyList(),
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()
}

object MarkupColors {
    val red = Color.parseColor("#E53935")
    val yellow = Color.parseColor("#FDD835")
    val blue = Color.parseColor("#1E88E5")
    val white = Color.WHITE
    val orange = Color.parseColor("#F97316")
    val black = Color.BLACK
    val all = listOf("Red" to red, "Yellow" to yellow, "Blue" to blue, "White" to white, "Orange" to orange, "Black" to black)
}

object MarkupEditor {
    fun hitTest(
        annotations: List<MarkupAnnotation>,
        x: Float,
        y: Float,
        slop: Float = 0.04f,
        imageWidth: Float = 1000f,
        imageHeight: Float = 1000f,
    ): MarkupAnnotation? =
        annotations.asReversed().firstOrNull { hits(it, x, y, slop, imageWidth, imageHeight) }

    fun hits(
        annotation: MarkupAnnotation,
        x: Float,
        y: Float,
        slop: Float = 0.04f,
        imageWidth: Float = 1000f,
        imageHeight: Float = 1000f,
    ): Boolean = when (annotation) {
        is MarkupAnnotation.Oval -> {
            val cx = (annotation.left + annotation.right) / 2f
            val cy = (annotation.top + annotation.bottom) / 2f
            val rx = max((annotation.right - annotation.left) / 2f, 0.01f) + slop
            val ry = max((annotation.bottom - annotation.top) / 2f, 0.01f) + slop
            val nx = (x - cx) / rx
            val ny = (y - cy) / ry
            nx * nx + ny * ny <= 1.15f
        }
        is MarkupAnnotation.Rect -> hitsBounds(annotation.left, annotation.top, annotation.right, annotation.bottom, x, y, slop)
        is MarkupAnnotation.Triangle -> hitsBounds(annotation.left, annotation.top, annotation.right, annotation.bottom, x, y, slop) &&
            (hitsPolyline(MarkupCloud.trianglePoints(annotation.left, annotation.top, annotation.right, annotation.bottom), x, y, slop + 0.02f, closed = true) ||
                pointInTriangle(x, y, MarkupCloud.trianglePoints(annotation.left, annotation.top, annotation.right, annotation.bottom)))
        is MarkupAnnotation.Cloud -> hitsBounds(annotation.left, annotation.top, annotation.right, annotation.bottom, x, y, slop)
        is MarkupAnnotation.Arrow -> distanceToSegment(x, y, annotation.startX, annotation.startY, annotation.endX, annotation.endY) <= slop
        is MarkupAnnotation.Freehand -> annotation.points.zipWithNext().any { (a, b) ->
            distanceToSegment(x, y, a.x, a.y, b.x, b.y) <= slop
        } || annotation.points.any { hypot((it.x - x).toDouble(), (it.y - y).toDouble()) <= slop }
        is MarkupAnnotation.TextCallout -> {
            val bounds = textBounds(annotation, imageWidth, imageHeight)
            x in (bounds[0] - slop)..(bounds[2] + slop) && y in (bounds[1] - slop)..(bounds[3] + slop)
        }
    }

    fun hitsResizeHandle(
        annotation: MarkupAnnotation,
        x: Float,
        y: Float,
        slop: Float = 0.05f,
        imageWidth: Float = 1000f,
        imageHeight: Float = 1000f,
    ): Boolean {
        val box = PhotoMarkup.selectionRect(annotation, imageWidth, imageHeight)
        val handleX = box.right / imageWidth
        val handleY = box.bottom / imageHeight
        return hypot((x - handleX).toDouble(), (y - handleY).toDouble()) <= slop
    }

    fun hitsResizeHandle(annotation: MarkupAnnotation.Oval, x: Float, y: Float, slop: Float = 0.05f): Boolean {
        val right = max(annotation.left, annotation.right)
        val bottom = max(annotation.top, annotation.bottom)
        return hypot((x - right).toDouble(), (y - bottom).toDouble()) <= slop
    }

    fun move(annotation: MarkupAnnotation, dx: Float, dy: Float): MarkupAnnotation = when (annotation) {
        is MarkupAnnotation.Oval -> annotation.copy(
            left = annotation.left + dx,
            top = annotation.top + dy,
            right = annotation.right + dx,
            bottom = annotation.bottom + dy,
        )
        is MarkupAnnotation.Rect -> annotation.copy(
            left = annotation.left + dx,
            top = annotation.top + dy,
            right = annotation.right + dx,
            bottom = annotation.bottom + dy,
        )
        is MarkupAnnotation.Triangle -> annotation.copy(
            left = annotation.left + dx,
            top = annotation.top + dy,
            right = annotation.right + dx,
            bottom = annotation.bottom + dy,
        )
        is MarkupAnnotation.Cloud -> annotation.copy(
            left = annotation.left + dx,
            top = annotation.top + dy,
            right = annotation.right + dx,
            bottom = annotation.bottom + dy,
        )
        is MarkupAnnotation.Arrow -> annotation.copy(
            startX = annotation.startX + dx,
            startY = annotation.startY + dy,
            endX = annotation.endX + dx,
            endY = annotation.endY + dy,
        )
        is MarkupAnnotation.Freehand -> annotation.copy(
            points = annotation.points.map { MarkupPoint(it.x + dx, it.y + dy) },
        )
        is MarkupAnnotation.TextCallout -> annotation.copy(x = annotation.x + dx, y = annotation.y + dy)
    }.withErasures(MarkupEraser.translate(annotation.erasures(), dx, dy))

    fun resizeOval(annotation: MarkupAnnotation.Oval, handleX: Float, handleY: Float): MarkupAnnotation.Oval {
        val left = min(annotation.left, annotation.right)
        val top = min(annotation.top, annotation.bottom)
        val right = max(handleX, left + 0.04f).coerceAtMost(1f)
        val bottom = max(handleY, top + 0.04f).coerceAtMost(1f)
        return mapBounds(
            annotation,
            min(annotation.left, annotation.right),
            min(annotation.top, annotation.bottom),
            max(annotation.left, annotation.right),
            max(annotation.top, annotation.bottom),
            left,
            top,
            right,
            bottom,
        ) as MarkupAnnotation.Oval
    }

    fun resize(annotation: MarkupAnnotation, handleX: Float, handleY: Float): MarkupAnnotation {
        val bounds = boundsNorm(annotation)
        val left = bounds[0]
        val top = bounds[1]
        val right = max(handleX, left + 0.04f).coerceAtMost(1f)
        val bottom = max(handleY, top + 0.04f).coerceAtMost(1f)
        return mapBounds(annotation, bounds[0], bounds[1], bounds[2], bounds[3], left, top, right, bottom)
    }

    fun scaleOval(annotation: MarkupAnnotation.Oval, factor: Float): MarkupAnnotation.Oval {
        val cx = (annotation.left + annotation.right) / 2f
        val cy = (annotation.top + annotation.bottom) / 2f
        val halfW = max((annotation.right - annotation.left) / 2f * factor, 0.02f)
        val halfH = max((annotation.bottom - annotation.top) / 2f * factor, 0.02f)
        return mapBounds(
            annotation,
            annotation.left,
            annotation.top,
            annotation.right,
            annotation.bottom,
            (cx - halfW).coerceIn(0f, 1f),
            (cy - halfH).coerceIn(0f, 1f),
            (cx + halfW).coerceIn(0f, 1f),
            (cy + halfH).coerceIn(0f, 1f),
        ) as MarkupAnnotation.Oval
    }

    fun scale(annotation: MarkupAnnotation, factor: Float): MarkupAnnotation {
        if (annotation is MarkupAnnotation.TextCallout) {
            val old = textBounds(annotation)
            val updated = annotation.copy(scale = (annotation.scale * factor).coerceIn(0.7f, 2.8f))
            val next = textBounds(updated)
            return updated.withErasures(
                MarkupEraser.map(annotation.erasures, old[0], old[1], old[2], old[3], next[0], next[1], next[2], next[3]),
            )
        }
        val bounds = boundsNorm(annotation)
        val cx = (bounds[0] + bounds[2]) / 2f
        val cy = (bounds[1] + bounds[3]) / 2f
        val halfW = max((bounds[2] - bounds[0]) / 2f * factor, 0.02f)
        val halfH = max((bounds[3] - bounds[1]) / 2f * factor, 0.02f)
        return mapBounds(
            annotation,
            bounds[0],
            bounds[1],
            bounds[2],
            bounds[3],
            (cx - halfW).coerceIn(0f, 1f),
            (cy - halfH).coerceIn(0f, 1f),
            (cx + halfW).coerceIn(0f, 1f),
            (cy + halfH).coerceIn(0f, 1f),
        )
    }

    fun withStroke(annotation: MarkupAnnotation, strokeWidth: Float): MarkupAnnotation = when (annotation) {
        is MarkupAnnotation.Oval -> annotation.copy(strokeWidth = strokeWidth)
        is MarkupAnnotation.Rect -> annotation.copy(strokeWidth = strokeWidth)
        is MarkupAnnotation.Triangle -> annotation.copy(strokeWidth = strokeWidth)
        is MarkupAnnotation.Cloud -> annotation.copy(strokeWidth = strokeWidth)
        is MarkupAnnotation.Arrow -> annotation.copy(strokeWidth = strokeWidth)
        is MarkupAnnotation.Freehand -> annotation.copy(strokeWidth = strokeWidth)
        is MarkupAnnotation.TextCallout -> annotation
    }

    fun withColor(annotation: MarkupAnnotation, color: Int): MarkupAnnotation = when (annotation) {
        is MarkupAnnotation.Oval -> annotation.copy(color = color)
        is MarkupAnnotation.Rect -> annotation.copy(color = color)
        is MarkupAnnotation.Triangle -> annotation.copy(color = color)
        is MarkupAnnotation.Cloud -> annotation.copy(color = color)
        is MarkupAnnotation.Arrow -> annotation.copy(color = color)
        is MarkupAnnotation.Freehand -> annotation.copy(color = color)
        is MarkupAnnotation.TextCallout -> annotation.copy(color = color)
    }

    fun eraseAt(
        annotations: List<MarkupAnnotation>,
        x: Float,
        y: Float,
        radius: Float = MarkupEraser.DEFAULT_RADIUS,
        imageWidth: Float = 1000f,
        imageHeight: Float = 1000f,
    ): List<MarkupAnnotation> = MarkupEraser.brush(annotations, x, y, radius, imageWidth, imageHeight)

    fun handleAt(
        annotation: MarkupAnnotation,
        x: Float,
        y: Float,
        slop: Float = 0.045f,
        imageWidth: Float = 1000f,
        imageHeight: Float = 1000f,
    ): MarkupHandle? {
        val box = PhotoMarkup.selectionRect(annotation, imageWidth, imageHeight)
        if (annotation is MarkupAnnotation.Arrow) {
            if (hypot((x - annotation.startX).toDouble(), (y - annotation.startY).toDouble()) <= slop) return MarkupHandle.START
            if (hypot((x - annotation.endX).toDouble(), (y - annotation.endY).toDouble()) <= slop) return MarkupHandle.END
        }
        val handles = listOf(
            MarkupHandle.TOP_LEFT to (box.left to box.top),
            MarkupHandle.BOTTOM_LEFT to (box.left to box.bottom),
            MarkupHandle.BOTTOM_RIGHT to (box.right to box.bottom),
            MarkupHandle.RIGHT to (box.right to (box.top + box.bottom) / 2f),
            MarkupHandle.LEFT to (box.left to (box.top + box.bottom) / 2f),
            MarkupHandle.TOP to ((box.left + box.right) / 2f to box.top),
            MarkupHandle.BOTTOM to ((box.left + box.right) / 2f to box.bottom),
        )
        val deleteDistance = hypot(((x * imageWidth) - box.right).toDouble(), ((y * imageHeight) - box.top).toDouble())
        val nearestHandle = handles.minByOrNull { (_, point) ->
            hypot(((x * imageWidth) - point.first).toDouble(), ((y * imageHeight) - point.second).toDouble())
        }
        val nearestHandleDistance = nearestHandle?.let { (_, point) ->
            hypot(((x * imageWidth) - point.first).toDouble(), ((y * imageHeight) - point.second).toDouble())
        } ?: Double.MAX_VALUE
        if (deleteDistance <= MarkupDeleteHit.radiusPx(imageWidth) && deleteDistance <= nearestHandleDistance) {
            return MarkupHandle.DELETE
        }
        if (nearestHandle != null && nearestHandleDistance <= slop * imageWidth) return nearestHandle.first
        if (hits(annotation, x, y, slop, imageWidth, imageHeight)) return MarkupHandle.BODY
        return null
    }

    fun resizeHandle(
        annotation: MarkupAnnotation,
        handle: MarkupHandle,
        x: Float,
        y: Float,
        imageWidth: Float = 1000f,
        imageHeight: Float = 1000f,
    ): MarkupAnnotation {
        if (annotation is MarkupAnnotation.Arrow) {
            val updated = when (handle) {
                MarkupHandle.START -> annotation.copy(startX = x, startY = y)
                MarkupHandle.END -> annotation.copy(endX = x, endY = y)
                else -> return resize(annotation, x, y)
            }
            val old = boundsNorm(annotation)
            val next = boundsNorm(updated)
            return updated.withErasures(
                MarkupEraser.map(annotation.erasures, old[0], old[1], old[2], old[3], next[0], next[1], next[2], next[3]),
            )
        }
        if (annotation is MarkupAnnotation.TextCallout) {
            val bounds = textBounds(annotation, imageWidth, imageHeight)
            val right = when (handle) {
                MarkupHandle.LEFT, MarkupHandle.TOP_LEFT, MarkupHandle.BOTTOM_LEFT -> bounds[2]
                MarkupHandle.RIGHT, MarkupHandle.TOP_RIGHT, MarkupHandle.BOTTOM_RIGHT -> x
                else -> bounds[2]
            }
            val newLeft = when (handle) {
                MarkupHandle.LEFT, MarkupHandle.TOP_LEFT, MarkupHandle.BOTTOM_LEFT -> x.coerceAtMost(right - 0.08f)
                else -> annotation.x
            }
            val width = (right - newLeft).coerceAtLeast(0.12f)
            val scale = when (handle) {
                MarkupHandle.BOTTOM, MarkupHandle.BOTTOM_LEFT, MarkupHandle.BOTTOM_RIGHT ->
                    (annotation.scale * ((y - bounds[1]) / (bounds[3] - bounds[1]).coerceAtLeast(0.02f))).coerceIn(0.7f, 2.8f)
                MarkupHandle.TOP, MarkupHandle.TOP_LEFT, MarkupHandle.TOP_RIGHT ->
                    (annotation.scale * ((bounds[3] - y) / (bounds[3] - bounds[1]).coerceAtLeast(0.02f))).coerceIn(0.7f, 2.8f)
                else -> annotation.scale
            }
            val newTop = when (handle) {
                MarkupHandle.TOP, MarkupHandle.TOP_LEFT, MarkupHandle.TOP_RIGHT -> y
                else -> annotation.y
            }
            val updated = annotation.copy(x = newLeft, y = newTop, boxWidth = width, scale = scale)
            val next = textBounds(updated, imageWidth, imageHeight)
            return updated.withErasures(
                MarkupEraser.map(annotation.erasures, bounds[0], bounds[1], bounds[2], bounds[3], next[0], next[1], next[2], next[3]),
            )
        }
        val bounds = boundsNorm(annotation)
        val left = when (handle) {
            MarkupHandle.LEFT, MarkupHandle.TOP_LEFT, MarkupHandle.BOTTOM_LEFT -> x
            else -> bounds[0]
        }
        val right = when (handle) {
            MarkupHandle.RIGHT, MarkupHandle.TOP_RIGHT, MarkupHandle.BOTTOM_RIGHT -> x
            else -> bounds[2]
        }
        val top = when (handle) {
            MarkupHandle.TOP, MarkupHandle.TOP_LEFT, MarkupHandle.TOP_RIGHT -> y
            else -> bounds[1]
        }
        val bottom = when (handle) {
            MarkupHandle.BOTTOM, MarkupHandle.BOTTOM_LEFT, MarkupHandle.BOTTOM_RIGHT -> y
            else -> bounds[3]
        }
        return mapBounds(
            annotation,
            bounds[0],
            bounds[1],
            bounds[2],
            bounds[3],
            min(left, right),
            min(top, bottom),
            max(left, right).coerceAtLeast(min(left, right) + 0.04f),
            max(top, bottom).coerceAtLeast(min(top, bottom) + 0.04f),
        )
    }

    fun delete(annotations: List<MarkupAnnotation>, id: String): List<MarkupAnnotation> =
        annotations.filterNot { it.id == id }

    fun replace(annotations: List<MarkupAnnotation>, updated: MarkupAnnotation): List<MarkupAnnotation> =
        annotations.map { if (it.id == updated.id) updated else it }

    fun textBounds(
        annotation: MarkupAnnotation.TextCallout,
        imageWidth: Float = 1000f,
        imageHeight: Float = 1000f,
    ): FloatArray = MarkupText.boundsNorm(annotation, imageWidth, imageHeight)

    fun boundsNorm(annotation: MarkupAnnotation): FloatArray = when (annotation) {
        is MarkupAnnotation.Oval -> floatArrayOf(
            min(annotation.left, annotation.right),
            min(annotation.top, annotation.bottom),
            max(annotation.left, annotation.right),
            max(annotation.top, annotation.bottom),
        )
        is MarkupAnnotation.Rect -> floatArrayOf(
            min(annotation.left, annotation.right),
            min(annotation.top, annotation.bottom),
            max(annotation.left, annotation.right),
            max(annotation.top, annotation.bottom),
        )
        is MarkupAnnotation.Triangle -> floatArrayOf(
            min(annotation.left, annotation.right),
            min(annotation.top, annotation.bottom),
            max(annotation.left, annotation.right),
            max(annotation.top, annotation.bottom),
        )
        is MarkupAnnotation.Cloud -> floatArrayOf(
            min(annotation.left, annotation.right),
            min(annotation.top, annotation.bottom),
            max(annotation.left, annotation.right),
            max(annotation.top, annotation.bottom),
        )
        is MarkupAnnotation.Arrow -> floatArrayOf(
            min(annotation.startX, annotation.endX),
            min(annotation.startY, annotation.endY),
            max(annotation.startX, annotation.endX),
            max(annotation.startY, annotation.endY),
        )
        is MarkupAnnotation.Freehand -> floatArrayOf(
            annotation.points.minOfOrNull { it.x } ?: 0f,
            annotation.points.minOfOrNull { it.y } ?: 0f,
            annotation.points.maxOfOrNull { it.x } ?: 0f,
            annotation.points.maxOfOrNull { it.y } ?: 0f,
        )
        is MarkupAnnotation.TextCallout -> textBounds(annotation)
    }

    private fun mapBounds(
        annotation: MarkupAnnotation,
        oldLeft: Float,
        oldTop: Float,
        oldRight: Float,
        oldBottom: Float,
        newLeft: Float,
        newTop: Float,
        newRight: Float,
        newBottom: Float,
    ): MarkupAnnotation {
        val oldW = (oldRight - oldLeft).coerceAtLeast(0.0001f)
        val oldH = (oldBottom - oldTop).coerceAtLeast(0.0001f)
        fun mapX(x: Float) = newLeft + ((x - oldLeft) / oldW) * (newRight - newLeft)
        fun mapY(y: Float) = newTop + ((y - oldTop) / oldH) * (newBottom - newTop)
        return when (annotation) {
            is MarkupAnnotation.Oval -> annotation.copy(left = newLeft, top = newTop, right = newRight, bottom = newBottom)
            is MarkupAnnotation.Rect -> annotation.copy(left = newLeft, top = newTop, right = newRight, bottom = newBottom)
            is MarkupAnnotation.Triangle -> annotation.copy(left = newLeft, top = newTop, right = newRight, bottom = newBottom)
            is MarkupAnnotation.Cloud -> annotation.copy(left = newLeft, top = newTop, right = newRight, bottom = newBottom)
            is MarkupAnnotation.Arrow -> annotation.copy(
                startX = mapX(annotation.startX),
                startY = mapY(annotation.startY),
                endX = mapX(annotation.endX),
                endY = mapY(annotation.endY),
            )
            is MarkupAnnotation.Freehand -> annotation.copy(
                points = annotation.points.map { MarkupPoint(mapX(it.x), mapY(it.y)) },
            )
            is MarkupAnnotation.TextCallout -> {
                val factor = ((newBottom - newTop) / oldH).coerceIn(0.4f, 3f)
                annotation.copy(
                    x = newLeft,
                    y = newTop,
                    boxWidth = (newRight - newLeft).coerceAtLeast(0.12f),
                    scale = (annotation.scale * factor).coerceIn(0.7f, 2.8f),
                )
            }
        }.withErasures(
            MarkupEraser.map(
                annotation.erasures(),
                oldLeft,
                oldTop,
                oldRight,
                oldBottom,
                newLeft,
                newTop,
                newRight,
                newBottom,
            ),
        )
    }

    private fun hitsBounds(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        x: Float,
        y: Float,
        slop: Float,
    ): Boolean {
        val l = min(left, right) - slop
        val t = min(top, bottom) - slop
        val r = max(left, right) + slop
        val b = max(top, bottom) + slop
        return x in l..r && y in t..b
    }

    private fun pointInTriangle(x: Float, y: Float, points: List<MarkupPoint>): Boolean {
        if (points.size < 3) return false
        fun sign(p1: MarkupPoint, p2: MarkupPoint, p3x: Float, p3y: Float): Float =
            (p1.x - p3x) * (p2.y - p3y) - (p2.x - p3x) * (p1.y - p3y)
        val b1 = sign(points[0], points[1], x, y) < 0f
        val b2 = sign(points[1], points[2], x, y) < 0f
        val b3 = sign(points[2], points[0], x, y) < 0f
        return b1 == b2 && b2 == b3
    }

    private fun hitsBoxStroke(
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        x: Float,
        y: Float,
        slop: Float,
    ): Boolean {
        val l = min(left, right)
        val t = min(top, bottom)
        val r = max(left, right)
        val b = max(top, bottom)
        return distanceToSegment(x, y, l, t, r, t) <= slop ||
            distanceToSegment(x, y, r, t, r, b) <= slop ||
            distanceToSegment(x, y, r, b, l, b) <= slop ||
            distanceToSegment(x, y, l, b, l, t) <= slop
    }

    private fun hitsPolyline(
        points: List<MarkupPoint>,
        x: Float,
        y: Float,
        slop: Float,
        closed: Boolean,
    ): Boolean {
        if (points.size < 2) return false
        val segments = points.zipWithNext()
        if (segments.any { (a, b) -> distanceToSegment(x, y, a.x, a.y, b.x, b.y) <= slop }) return true
        if (closed) {
            val first = points.first()
            val last = points.last()
            if (distanceToSegment(x, y, last.x, last.y, first.x, first.y) <= slop) return true
        }
        return false
    }

    private fun distanceToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
        val dx = x2 - x1
        val dy = y2 - y1
        if (dx == 0f && dy == 0f) return hypot((px - x1).toDouble(), (py - y1).toDouble()).toFloat()
        val t = (((px - x1) * dx + (py - y1) * dy) / (dx * dx + dy * dy)).coerceIn(0f, 1f)
        val projX = x1 + t * dx
        val projY = y1 + t * dy
        return hypot((px - projX).toDouble(), (py - projY).toDouble()).toFloat()
    }
}

object PhotoMarkup {
    fun encode(annotations: List<MarkupAnnotation>): String {
        val array = JSONArray()
        annotations.forEach { annotation ->
            val obj = JSONObject()
            obj.put("id", annotation.id)
            obj.put("color", annotation.color)
            when (annotation) {
                is MarkupAnnotation.Oval -> {
                    obj.put("type", "oval")
                    obj.put("left", annotation.left.toDouble())
                    obj.put("top", annotation.top.toDouble())
                    obj.put("right", annotation.right.toDouble())
                    obj.put("bottom", annotation.bottom.toDouble())
                    obj.put("strokeWidth", annotation.strokeWidth.toDouble())
                    putErasures(obj, annotation.erasures)
                }
                is MarkupAnnotation.Rect -> {
                    obj.put("type", "rect")
                    obj.put("left", annotation.left.toDouble())
                    obj.put("top", annotation.top.toDouble())
                    obj.put("right", annotation.right.toDouble())
                    obj.put("bottom", annotation.bottom.toDouble())
                    obj.put("strokeWidth", annotation.strokeWidth.toDouble())
                    putErasures(obj, annotation.erasures)
                }
                is MarkupAnnotation.Triangle -> {
                    obj.put("type", "triangle")
                    obj.put("left", annotation.left.toDouble())
                    obj.put("top", annotation.top.toDouble())
                    obj.put("right", annotation.right.toDouble())
                    obj.put("bottom", annotation.bottom.toDouble())
                    obj.put("strokeWidth", annotation.strokeWidth.toDouble())
                    putErasures(obj, annotation.erasures)
                }
                is MarkupAnnotation.Cloud -> {
                    obj.put("type", "cloud")
                    obj.put("left", annotation.left.toDouble())
                    obj.put("top", annotation.top.toDouble())
                    obj.put("right", annotation.right.toDouble())
                    obj.put("bottom", annotation.bottom.toDouble())
                    obj.put("strokeWidth", annotation.strokeWidth.toDouble())
                    putErasures(obj, annotation.erasures)
                }
                is MarkupAnnotation.Arrow -> {
                    obj.put("type", "arrow")
                    obj.put("startX", annotation.startX.toDouble())
                    obj.put("startY", annotation.startY.toDouble())
                    obj.put("endX", annotation.endX.toDouble())
                    obj.put("endY", annotation.endY.toDouble())
                    obj.put("strokeWidth", annotation.strokeWidth.toDouble())
                    putErasures(obj, annotation.erasures)
                }
                is MarkupAnnotation.Freehand -> {
                    obj.put("type", "freehand")
                    obj.put("strokeWidth", annotation.strokeWidth.toDouble())
                    val points = JSONArray()
                    annotation.points.forEach { point ->
                        points.put(JSONObject().put("x", point.x.toDouble()).put("y", point.y.toDouble()))
                    }
                    obj.put("points", points)
                    putErasures(obj, annotation.erasures)
                }
                is MarkupAnnotation.TextCallout -> {
                    obj.put("type", "text")
                    obj.put("x", annotation.x.toDouble())
                    obj.put("y", annotation.y.toDouble())
                    obj.put("text", annotation.text)
                    obj.put("scale", annotation.scale.toDouble())
                    obj.put("textColor", annotation.color)
                    obj.put("backgroundColor", annotation.backgroundColor)
                    obj.put("bold", annotation.bold)
                    obj.put("italic", annotation.italic)
                    obj.put("underline", annotation.underline)
                    obj.put("font", MarkupFonts.normalize(annotation.font))
                    obj.put("boxWidth", annotation.boxWidth.toDouble())
                    putErasures(obj, annotation.erasures)
                }
            }
            array.put(obj)
        }
        return array.toString()
    }

    fun decode(json: String): List<MarkupAnnotation> {
        if (json.isBlank()) return emptyList()
        val array = JSONArray(json)
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val color = obj.optInt("color", MarkupColors.red)
                val id = obj.optString("id").ifBlank { UUID.randomUUID().toString() }
                val stroke = obj.optDouble("strokeWidth", MarkupStroke.DEFAULT.toDouble()).toFloat()
                when (obj.optString("type")) {
                    "oval" -> add(
                        MarkupAnnotation.Oval(
                            color,
                            obj.getDouble("left").toFloat(),
                            obj.getDouble("top").toFloat(),
                            obj.getDouble("right").toFloat(),
                            obj.getDouble("bottom").toFloat(),
                            stroke,
                            readErasures(obj),
                            id,
                        ),
                    )
                    "rect" -> add(
                        MarkupAnnotation.Rect(
                            color,
                            obj.getDouble("left").toFloat(),
                            obj.getDouble("top").toFloat(),
                            obj.getDouble("right").toFloat(),
                            obj.getDouble("bottom").toFloat(),
                            stroke,
                            readErasures(obj),
                            id,
                        ),
                    )
                    "triangle" -> add(
                        MarkupAnnotation.Triangle(
                            color,
                            obj.getDouble("left").toFloat(),
                            obj.getDouble("top").toFloat(),
                            obj.getDouble("right").toFloat(),
                            obj.getDouble("bottom").toFloat(),
                            stroke,
                            readErasures(obj),
                            id,
                        ),
                    )
                    "cloud" -> add(
                        MarkupAnnotation.Cloud(
                            color,
                            obj.getDouble("left").toFloat(),
                            obj.getDouble("top").toFloat(),
                            obj.getDouble("right").toFloat(),
                            obj.getDouble("bottom").toFloat(),
                            stroke,
                            readErasures(obj),
                            id,
                        ),
                    )
                    "arrow" -> add(
                        MarkupAnnotation.Arrow(
                            color,
                            obj.getDouble("startX").toFloat(),
                            obj.getDouble("startY").toFloat(),
                            obj.getDouble("endX").toFloat(),
                            obj.getDouble("endY").toFloat(),
                            stroke,
                            readErasures(obj),
                            id,
                        ),
                    )
                    "freehand" -> {
                        val pointsJson = obj.getJSONArray("points")
                        val points = buildList {
                            for (p in 0 until pointsJson.length()) {
                                val point = pointsJson.getJSONObject(p)
                                add(MarkupPoint(point.getDouble("x").toFloat(), point.getDouble("y").toFloat()))
                            }
                        }
                        add(MarkupAnnotation.Freehand(color, points, stroke, readErasures(obj), id))
                    }
                    "text" -> {
                        val modern = obj.has("textColor") || obj.has("backgroundColor")
                        val textColor = if (modern) obj.optInt("textColor", color) else MarkupText.contrastingText(color)
                        val background = if (modern) obj.optInt("backgroundColor", MarkupBackgrounds.darkTranslucent) else color
                        add(
                            MarkupAnnotation.TextCallout(
                                color = textColor,
                                x = obj.getDouble("x").toFloat(),
                                y = obj.getDouble("y").toFloat(),
                                text = obj.optString("text"),
                                scale = obj.optDouble("scale", 1.0).toFloat(),
                                backgroundColor = background,
                                bold = obj.optBoolean("bold", false),
                                italic = obj.optBoolean("italic", false),
                                underline = obj.optBoolean("underline", false),
                                font = MarkupFonts.normalize(obj.optString("font", MarkupFonts.SANS)),
                                boxWidth = obj.optDouble("boxWidth", 0.0).toFloat(),
                                erasures = readErasures(obj),
                                id = id,
                            ),
                        )
                    }
                }
            }
        }
    }

    fun flatten(source: Bitmap, annotations: List<MarkupAnnotation>): Bitmap {
        val output = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        draw(canvas, output.width.toFloat(), output.height.toFloat(), annotations)
        return output
    }

    fun flattenToJpeg(sourceFile: File, destination: File, annotations: List<MarkupAnnotation>) {
        val bitmap = android.graphics.BitmapFactory.decodeFile(sourceFile.absolutePath)
            ?: error("Unable to decode photo for markup")
        val flattened = flatten(bitmap, annotations)
        destination.parentFile?.mkdirs()
        FileOutputStream(destination).use { out ->
            flattened.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        if (flattened !== bitmap) flattened.recycle()
        bitmap.recycle()
    }

    fun draw(
        canvas: Canvas,
        width: Float,
        height: Float,
        annotations: List<MarkupAnnotation>,
        selectedId: String? = null,
    ) {
        annotations.forEach { annotation ->
            val stroke = MarkupStroke.px(strokeOf(annotation), width)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = annotation.color
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val erasures = annotation.erasures()
            if (erasures.isNotEmpty()) {
                canvas.saveLayer(0f, 0f, width, height, null)
            }
            when (annotation) {
                is MarkupAnnotation.Oval -> {
                    canvas.drawOval(
                        RectF(
                            annotation.left * width,
                            annotation.top * height,
                            annotation.right * width,
                            annotation.bottom * height,
                        ),
                        paint,
                    )
                }
                is MarkupAnnotation.Rect -> {
                    canvas.drawRect(
                        min(annotation.left, annotation.right) * width,
                        min(annotation.top, annotation.bottom) * height,
                        max(annotation.left, annotation.right) * width,
                        max(annotation.top, annotation.bottom) * height,
                        paint,
                    )
                }
                is MarkupAnnotation.Triangle -> {
                    val points = MarkupCloud.trianglePoints(annotation.left, annotation.top, annotation.right, annotation.bottom)
                    val path = Path().apply {
                        moveTo(points[0].x * width, points[0].y * height)
                        lineTo(points[1].x * width, points[1].y * height)
                        lineTo(points[2].x * width, points[2].y * height)
                        close()
                    }
                    canvas.drawPath(path, paint)
                }
                is MarkupAnnotation.Cloud -> {
                    canvas.drawPath(
                        MarkupCloud.path(annotation.left, annotation.top, annotation.right, annotation.bottom, width, height),
                        paint,
                    )
                }
                is MarkupAnnotation.Arrow -> {
                    val x1 = annotation.startX * width
                    val y1 = annotation.startY * height
                    val x2 = annotation.endX * width
                    val y2 = annotation.endY * height
                    canvas.drawLine(x1, y1, x2, y2, paint)
                    val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                    val head = stroke * 4f
                    val path = Path().apply {
                        moveTo(x2, y2)
                        lineTo(
                            (x2 - head * cos(angle - Math.PI / 6)).toFloat(),
                            (y2 - head * sin(angle - Math.PI / 6)).toFloat(),
                        )
                        moveTo(x2, y2)
                        lineTo(
                            (x2 - head * cos(angle + Math.PI / 6)).toFloat(),
                            (y2 - head * sin(angle + Math.PI / 6)).toFloat(),
                        )
                    }
                    canvas.drawPath(path, paint)
                }
                is MarkupAnnotation.Freehand -> {
                    if (annotation.points.size >= 2) {
                        val path = Path()
                        val first = annotation.points.first()
                        path.moveTo(first.x * width, first.y * height)
                        annotation.points.drop(1).forEach { point ->
                            path.lineTo(point.x * width, point.y * height)
                        }
                        canvas.drawPath(path, paint)
                    }
                }
                is MarkupAnnotation.TextCallout -> MarkupText.draw(canvas, annotation, width, height)
            }
            if (erasures.isNotEmpty()) {
                val clear = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                    style = Paint.Style.FILL
                }
                erasures.forEach { erase ->
                    canvas.drawCircle(erase.x * width, erase.y * height, erase.radius * width, clear)
                }
                canvas.restore()
            }
            if (annotation.id == selectedId) {
                drawSelection(canvas, annotation, width, height, stroke)
            }
        }
    }

    private fun drawSelection(
        canvas: Canvas,
        annotation: MarkupAnnotation,
        width: Float,
        height: Float,
        stroke: Float,
    ) {
        val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F97316")
            style = Paint.Style.STROKE
            strokeWidth = max(3f, stroke * 0.6f)
        }
        val box = selectionRect(annotation, width, height)
        canvas.drawRect(box, highlight)
        val handle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F97316")
            style = Paint.Style.FILL
        }
        val radius = max(10f, width / 80f)
        listOf(
            box.left to box.top,
            box.left to box.bottom,
            box.right to box.bottom,
            box.right to (box.top + box.bottom) / 2f,
            box.left to (box.top + box.bottom) / 2f,
            (box.left + box.right) / 2f to box.top,
            (box.left + box.right) / 2f to box.bottom,
        ).forEach { (x, y) -> canvas.drawCircle(x, y, radius, handle) }
        if (annotation is MarkupAnnotation.Arrow) {
            canvas.drawCircle(annotation.startX * width, annotation.startY * height, radius, handle)
            canvas.drawCircle(annotation.endX * width, annotation.endY * height, radius, handle)
        }
        val deleteX = box.right
        val deleteY = box.top
        val deleteRadius = MarkupDeleteHit.radiusPx(width)
        val deleteFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E53935")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(deleteX, deleteY, deleteRadius * 0.72f, deleteFill)
        val cross = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = max(3f, deleteRadius * 0.16f)
            strokeCap = Paint.Cap.ROUND
        }
        val arm = deleteRadius * 0.32f
        canvas.drawLine(deleteX - arm, deleteY - arm, deleteX + arm, deleteY + arm, cross)
        canvas.drawLine(deleteX + arm, deleteY - arm, deleteX - arm, deleteY + arm, cross)
    }

    private fun putErasures(obj: JSONObject, erasures: List<MarkupErase>) {
        if (erasures.isEmpty()) return
        val array = JSONArray()
        erasures.forEach { erase ->
            array.put(
                JSONObject()
                    .put("x", erase.x.toDouble())
                    .put("y", erase.y.toDouble())
                    .put("radius", erase.radius.toDouble()),
            )
        }
        obj.put("erasures", array)
    }

    private fun readErasures(obj: JSONObject): List<MarkupErase> {
        if (!obj.has("erasures")) return emptyList()
        val array = obj.optJSONArray("erasures") ?: return emptyList()
        return buildList {
            for (i in 0 until array.length()) {
                val erase = array.getJSONObject(i)
                add(
                    MarkupErase(
                        erase.getDouble("x").toFloat(),
                        erase.getDouble("y").toFloat(),
                        erase.optDouble("radius", MarkupEraser.DEFAULT_RADIUS.toDouble()).toFloat(),
                    ),
                )
            }
        }
    }

    fun selectionRect(annotation: MarkupAnnotation, width: Float, height: Float): RectF = when (annotation) {
        is MarkupAnnotation.Oval -> RectF(
            min(annotation.left, annotation.right) * width,
            min(annotation.top, annotation.bottom) * height,
            max(annotation.left, annotation.right) * width,
            max(annotation.top, annotation.bottom) * height,
        )
        is MarkupAnnotation.Rect -> RectF(
            min(annotation.left, annotation.right) * width,
            min(annotation.top, annotation.bottom) * height,
            max(annotation.left, annotation.right) * width,
            max(annotation.top, annotation.bottom) * height,
        )
        is MarkupAnnotation.Triangle -> RectF(
            min(annotation.left, annotation.right) * width,
            min(annotation.top, annotation.bottom) * height,
            max(annotation.left, annotation.right) * width,
            max(annotation.top, annotation.bottom) * height,
        )
        is MarkupAnnotation.Cloud -> RectF(
            min(annotation.left, annotation.right) * width,
            min(annotation.top, annotation.bottom) * height,
            max(annotation.left, annotation.right) * width,
            max(annotation.top, annotation.bottom) * height,
        )
        is MarkupAnnotation.Arrow -> RectF(
            min(annotation.startX, annotation.endX) * width,
            min(annotation.startY, annotation.endY) * height,
            max(annotation.startX, annotation.endX) * width,
            max(annotation.startY, annotation.endY) * height,
        )
        is MarkupAnnotation.Freehand -> {
            val xs = annotation.points.map { it.x }
            val ys = annotation.points.map { it.y }
            RectF(
                (xs.minOrNull() ?: 0f) * width,
                (ys.minOrNull() ?: 0f) * height,
                (xs.maxOrNull() ?: 0f) * width,
                (ys.maxOrNull() ?: 0f) * height,
            )
        }
        is MarkupAnnotation.TextCallout -> MarkupText.boundsPx(annotation, width, height)
    }

    fun strokeOf(annotation: MarkupAnnotation): Float = when (annotation) {
        is MarkupAnnotation.Oval -> annotation.strokeWidth
        is MarkupAnnotation.Rect -> annotation.strokeWidth
        is MarkupAnnotation.Triangle -> annotation.strokeWidth
        is MarkupAnnotation.Cloud -> annotation.strokeWidth
        is MarkupAnnotation.Arrow -> annotation.strokeWidth
        is MarkupAnnotation.Freehand -> annotation.strokeWidth
        is MarkupAnnotation.TextCallout -> MarkupStroke.DEFAULT
    }
}
