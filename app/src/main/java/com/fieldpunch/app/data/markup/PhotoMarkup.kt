package com.fieldpunch.app.data.markup

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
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

enum class MarkupTool { OVAL, ARROW, FREEHAND, TEXT, SELECT }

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
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class Arrow(
        override val color: Int,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class Freehand(
        override val color: Int,
        val points: List<MarkupPoint>,
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()

    data class TextCallout(
        override val color: Int,
        val x: Float,
        val y: Float,
        val text: String,
        val scale: Float = 1.0f,
        override val id: String = UUID.randomUUID().toString(),
    ) : MarkupAnnotation()
}

object MarkupColors {
    val red = Color.parseColor("#E53935")
    val yellow = Color.parseColor("#FDD835")
    val blue = Color.parseColor("#1E88E5")
    val white = Color.WHITE
    val all = listOf("Red" to red, "Yellow" to yellow, "Blue" to blue, "White" to white)
}

object MarkupEditor {
    fun hitTest(annotations: List<MarkupAnnotation>, x: Float, y: Float, slop: Float = 0.04f): MarkupAnnotation? =
        annotations.asReversed().firstOrNull { hits(it, x, y, slop) }

    fun hits(annotation: MarkupAnnotation, x: Float, y: Float, slop: Float = 0.04f): Boolean = when (annotation) {
        is MarkupAnnotation.Oval -> {
            val cx = (annotation.left + annotation.right) / 2f
            val cy = (annotation.top + annotation.bottom) / 2f
            val rx = max((annotation.right - annotation.left) / 2f, 0.01f) + slop
            val ry = max((annotation.bottom - annotation.top) / 2f, 0.01f) + slop
            val nx = (x - cx) / rx
            val ny = (y - cy) / ry
            nx * nx + ny * ny <= 1.15f
        }
        is MarkupAnnotation.Arrow -> distanceToSegment(x, y, annotation.startX, annotation.startY, annotation.endX, annotation.endY) <= slop
        is MarkupAnnotation.Freehand -> annotation.points.zipWithNext().any { (a, b) ->
            distanceToSegment(x, y, a.x, a.y, b.x, b.y) <= slop
        } || annotation.points.any { hypot((it.x - x).toDouble(), (it.y - y).toDouble()) <= slop }
        is MarkupAnnotation.TextCallout -> {
            val bounds = textBounds(annotation)
            x in (bounds[0] - slop)..(bounds[2] + slop) && y in (bounds[1] - slop)..(bounds[3] + slop)
        }
    }

    fun move(annotation: MarkupAnnotation, dx: Float, dy: Float): MarkupAnnotation = when (annotation) {
        is MarkupAnnotation.Oval -> annotation.copy(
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
    }

    fun delete(annotations: List<MarkupAnnotation>, id: String): List<MarkupAnnotation> =
        annotations.filterNot { it.id == id }

    fun replace(annotations: List<MarkupAnnotation>, updated: MarkupAnnotation): List<MarkupAnnotation> =
        annotations.map { if (it.id == updated.id) updated else it }

    fun textBounds(annotation: MarkupAnnotation.TextCallout): FloatArray {
        val width = max(0.12f * annotation.scale, annotation.text.length * 0.028f * annotation.scale + 0.04f)
        val height = 0.08f * annotation.scale
        return floatArrayOf(annotation.x, annotation.y, annotation.x + width, annotation.y + height)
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
                }
                is MarkupAnnotation.Arrow -> {
                    obj.put("type", "arrow")
                    obj.put("startX", annotation.startX.toDouble())
                    obj.put("startY", annotation.startY.toDouble())
                    obj.put("endX", annotation.endX.toDouble())
                    obj.put("endY", annotation.endY.toDouble())
                }
                is MarkupAnnotation.Freehand -> {
                    obj.put("type", "freehand")
                    val points = JSONArray()
                    annotation.points.forEach { point ->
                        points.put(JSONObject().put("x", point.x.toDouble()).put("y", point.y.toDouble()))
                    }
                    obj.put("points", points)
                }
                is MarkupAnnotation.TextCallout -> {
                    obj.put("type", "text")
                    obj.put("x", annotation.x.toDouble())
                    obj.put("y", annotation.y.toDouble())
                    obj.put("text", annotation.text)
                    obj.put("scale", annotation.scale.toDouble())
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
                when (obj.optString("type")) {
                    "oval" -> add(
                        MarkupAnnotation.Oval(
                            color,
                            obj.getDouble("left").toFloat(),
                            obj.getDouble("top").toFloat(),
                            obj.getDouble("right").toFloat(),
                            obj.getDouble("bottom").toFloat(),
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
                        add(MarkupAnnotation.Freehand(color, points, id))
                    }
                    "text" -> add(
                        MarkupAnnotation.TextCallout(
                            color,
                            obj.getDouble("x").toFloat(),
                            obj.getDouble("y").toFloat(),
                            obj.optString("text"),
                            obj.optDouble("scale", 1.0).toFloat(),
                            id,
                        ),
                    )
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
        val stroke = max(4f, width / 180f)
        annotations.forEach { annotation ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = annotation.color
                style = Paint.Style.STROKE
                strokeWidth = stroke
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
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
                is MarkupAnnotation.TextCallout -> {
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = if (annotation.color == Color.WHITE) Color.BLACK else Color.WHITE
                        textSize = max(28f, width / 22f)
                    }
                    val padding = textPaint.textSize * 0.4f
                    val textWidth = textPaint.measureText(annotation.text)
                    val left = annotation.x * width
                    val top = annotation.y * height
                    val bubble = RectF(
                        left,
                        top,
                        left + textWidth + padding * 2,
                        top + textPaint.textSize + padding * 2,
                    )
                    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = annotation.color
                        style = Paint.Style.FILL
                    }
                    canvas.drawRoundRect(bubble, padding, padding, fill)
                    canvas.drawText(annotation.text, left + padding, top + padding + textPaint.textSize * 0.8f, textPaint)
                }
            }
            if (annotation.id == selectedId) {
                val highlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.parseColor("#FFEB3B")
                    style = Paint.Style.STROKE
                    strokeWidth = stroke * 0.7f
                }
                val box = selectionRect(annotation, width, height)
                canvas.drawRect(box, highlight)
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
        is MarkupAnnotation.TextCallout -> {
            val bounds = MarkupEditor.textBounds(annotation)
            RectF(bounds[0] * width, bounds[1] * height, bounds[2] * width, bounds[3] * height)
        }
    }
}
