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
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

enum class MarkupTool { OVAL, ARROW, FREEHAND, TEXT }

data class MarkupPoint(val x: Float, val y: Float)

sealed class MarkupAnnotation {
    abstract val color: Int

    data class Oval(
        override val color: Int,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
    ) : MarkupAnnotation()

    data class Arrow(
        override val color: Int,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
    ) : MarkupAnnotation()

    data class Freehand(
        override val color: Int,
        val points: List<MarkupPoint>,
    ) : MarkupAnnotation()

    data class TextCallout(
        override val color: Int,
        val x: Float,
        val y: Float,
        val text: String,
    ) : MarkupAnnotation()
}

object MarkupColors {
    val red = Color.parseColor("#E53935")
    val yellow = Color.parseColor("#FDD835")
    val blue = Color.parseColor("#1E88E5")
    val white = Color.WHITE
    val all = listOf("Red" to red, "Yellow" to yellow, "Blue" to blue, "White" to white)
}

object PhotoMarkup {
    fun encode(annotations: List<MarkupAnnotation>): String {
        val array = JSONArray()
        annotations.forEach { annotation ->
            val obj = JSONObject()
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
                when (obj.optString("type")) {
                    "oval" -> add(
                        MarkupAnnotation.Oval(
                            color,
                            obj.getDouble("left").toFloat(),
                            obj.getDouble("top").toFloat(),
                            obj.getDouble("right").toFloat(),
                            obj.getDouble("bottom").toFloat(),
                        ),
                    )
                    "arrow" -> add(
                        MarkupAnnotation.Arrow(
                            color,
                            obj.getDouble("startX").toFloat(),
                            obj.getDouble("startY").toFloat(),
                            obj.getDouble("endX").toFloat(),
                            obj.getDouble("endY").toFloat(),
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
                        add(MarkupAnnotation.Freehand(color, points))
                    }
                    "text" -> add(
                        MarkupAnnotation.TextCallout(
                            color,
                            obj.getDouble("x").toFloat(),
                            obj.getDouble("y").toFloat(),
                            obj.optString("text"),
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

    fun draw(canvas: Canvas, width: Float, height: Float, annotations: List<MarkupAnnotation>) {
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
        }
    }
}
