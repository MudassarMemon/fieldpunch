package com.example.markup

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

enum class MarkupTool(val label: String) {
    SELECT("Select"),
    PAN("Pan"),
    DRAW("Draw"),
    SHAPES("Shapes"),
    TEXT("Text"),
    ERASER("Eraser"),
}

enum class MarkupShape(val label: String) {
    CIRCLE("Oval"),
    ARROW("Arrow"),
    RECTANGLE("Rect"),
    TRIANGLE("Triangle"),
    CLOUD("Cloud"),
}

enum class MarkupHandle {
    BODY,
    DELETE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    START,
    END,
}

enum class MarkupFontFamily(val wire: String, val label: String) {
    HAND("hand", "Hand"),
    SANS("sans", "Sans"),
    SERIF("serif", "Serif"),
    MONO("mono", "Mono");

    companion object {
        fun parse(value: String): MarkupFontFamily =
            entries.firstOrNull { it.wire == value } ?: HAND
    }
}

data class MarkupPoint(val x: Float, val y: Float)

data class MarkupErase(val x: Float, val y: Float, val radius: Float)

const val DEFAULT_STROKE_WIDTH = 1f / 180f
const val DEFAULT_ERASER_RADIUS = 0.032f
const val MIN_ERASER_RADIUS = 0.012f
const val MAX_ERASER_RADIUS = 0.08f

val MARKUP_COLORS: List<Pair<String, String>> = listOf(
    "Red" to "#E53935",
    "Yellow" to "#FDD835",
    "Blue" to "#1E88E5",
    "White" to "#FFFFFF",
    "Orange" to "#F97316",
    "Black" to "#000000",
)

val MARKUP_BACKGROUNDS: List<Pair<String, String>> = listOf(
    "None" to "transparent",
    "Dark" to "#CC111317",
    "Black" to "#000000",
    "White" to "#FFFFFF",
    "Yellow" to "#FDD835",
    "Red" to "#E53935",
    "Orange" to "#F97316",
    "Blue" to "#1E88E5",
)

sealed interface MarkupAnnotation {
    val id: String
    val colorHex: String
    val erasures: List<MarkupErase>

    data class Oval(
        override val id: String,
        override val colorHex: String,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float = DEFAULT_STROKE_WIDTH,
        override val erasures: List<MarkupErase> = emptyList(),
    ) : MarkupAnnotation

    data class Rect(
        override val id: String,
        override val colorHex: String,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float = DEFAULT_STROKE_WIDTH,
        override val erasures: List<MarkupErase> = emptyList(),
    ) : MarkupAnnotation

    data class Triangle(
        override val id: String,
        override val colorHex: String,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float = DEFAULT_STROKE_WIDTH,
        override val erasures: List<MarkupErase> = emptyList(),
    ) : MarkupAnnotation

    data class Cloud(
        override val id: String,
        override val colorHex: String,
        val left: Float,
        val top: Float,
        val right: Float,
        val bottom: Float,
        val strokeWidth: Float = DEFAULT_STROKE_WIDTH,
        override val erasures: List<MarkupErase> = emptyList(),
    ) : MarkupAnnotation

    data class Arrow(
        override val id: String,
        override val colorHex: String,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val strokeWidth: Float = DEFAULT_STROKE_WIDTH,
        override val erasures: List<MarkupErase> = emptyList(),
    ) : MarkupAnnotation

    data class Freehand(
        override val id: String,
        override val colorHex: String,
        val points: List<MarkupPoint>,
        val strokeWidth: Float = DEFAULT_STROKE_WIDTH,
        override val erasures: List<MarkupErase> = emptyList(),
    ) : MarkupAnnotation

    data class Text(
        override val id: String,
        override val colorHex: String,
        val x: Float,
        val y: Float,
        val text: String,
        val scale: Float = 1f,
        val backgroundColorHex: String = "#CC111317",
        val bold: Boolean = false,
        val italic: Boolean = false,
        val underline: Boolean = false,
        val font: MarkupFontFamily = MarkupFontFamily.HAND,
        override val erasures: List<MarkupErase> = emptyList(),
    ) : MarkupAnnotation
}

fun createMarkupId(): String = "m_${UUID.randomUUID().toString().replace("-", "").take(10)}"

fun parseColorHex(hex: String, fallback: Int = Color.RED): Int {
    if (hex == "transparent" || hex.isBlank()) return Color.TRANSPARENT
    if (hex.startsWith("rgba(")) {
        return runCatching {
            val parts = hex.removePrefix("rgba(").removeSuffix(")").split(",").map { it.trim() }
            val r = parts[0].toInt()
            val g = parts[1].toInt()
            val b = parts[2].toInt()
            val a = (parts[3].toFloat() * 255f).toInt().coerceIn(0, 255)
            Color.argb(a, r, g, b)
        }.getOrDefault(fallback)
    }
    return runCatching { Color.parseColor(hex) }.getOrDefault(fallback)
}

fun encodeMarkup(annotations: List<MarkupAnnotation>): String {
    val arr = JSONArray()
    for (ann in annotations) {
        val obj = JSONObject()
        obj.put("id", ann.id)
        obj.put("color", ann.colorHex)
        val erArr = JSONArray()
        for (e in ann.erasures) {
            erArr.put(JSONObject().put("x", e.x).put("y", e.y).put("radius", e.radius))
        }
        obj.put("erasures", erArr)
        when (ann) {
            is MarkupAnnotation.Oval -> {
                obj.put("type", "oval")
                obj.put("left", ann.left).put("top", ann.top).put("right", ann.right).put("bottom", ann.bottom)
                obj.put("strokeWidth", ann.strokeWidth)
            }
            is MarkupAnnotation.Rect -> {
                obj.put("type", "rect")
                obj.put("left", ann.left).put("top", ann.top).put("right", ann.right).put("bottom", ann.bottom)
                obj.put("strokeWidth", ann.strokeWidth)
            }
            is MarkupAnnotation.Triangle -> {
                obj.put("type", "triangle")
                obj.put("left", ann.left).put("top", ann.top).put("right", ann.right).put("bottom", ann.bottom)
                obj.put("strokeWidth", ann.strokeWidth)
            }
            is MarkupAnnotation.Cloud -> {
                obj.put("type", "cloud")
                obj.put("left", ann.left).put("top", ann.top).put("right", ann.right).put("bottom", ann.bottom)
                obj.put("strokeWidth", ann.strokeWidth)
            }
            is MarkupAnnotation.Arrow -> {
                obj.put("type", "arrow")
                obj.put("startX", ann.startX).put("startY", ann.startY)
                obj.put("endX", ann.endX).put("endY", ann.endY)
                obj.put("strokeWidth", ann.strokeWidth)
            }
            is MarkupAnnotation.Freehand -> {
                obj.put("type", "freehand")
                val pts = JSONArray()
                for (p in ann.points) pts.put(JSONObject().put("x", p.x).put("y", p.y))
                obj.put("points", pts)
                obj.put("strokeWidth", ann.strokeWidth)
            }
            is MarkupAnnotation.Text -> {
                obj.put("type", "text")
                obj.put("x", ann.x).put("y", ann.y)
                obj.put("text", ann.text)
                obj.put("scale", ann.scale)
                obj.put("backgroundColor", ann.backgroundColorHex)
                obj.put("bold", ann.bold)
                obj.put("italic", ann.italic)
                obj.put("underline", ann.underline)
                obj.put("font", ann.font.wire)
            }
        }
        arr.put(obj)
    }
    return arr.toString()
}

fun decodeMarkup(json: String): List<MarkupAnnotation> {
    if (json.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(json)
        val result = mutableListOf<MarkupAnnotation>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val id = obj.optString("id", createMarkupId())
            val color = obj.optString("color", "#E53935")
            val erasures = mutableListOf<MarkupErase>()
            val erArr = obj.optJSONArray("erasures")
            if (erArr != null) {
                for (j in 0 until erArr.length()) {
                    val eo = erArr.getJSONObject(j)
                    erasures.add(
                        MarkupErase(
                            x = eo.optDouble("x", 0.0).toFloat(),
                            y = eo.optDouble("y", 0.0).toFloat(),
                            radius = eo.optDouble("radius", DEFAULT_ERASER_RADIUS.toDouble()).toFloat(),
                        )
                    )
                }
            }
            val sw = obj.optDouble("strokeWidth", DEFAULT_STROKE_WIDTH.toDouble()).toFloat()
            when (obj.optString("type")) {
                "oval" -> result.add(
                    MarkupAnnotation.Oval(
                        id, color,
                        obj.optDouble("left").toFloat(),
                        obj.optDouble("top").toFloat(),
                        obj.optDouble("right").toFloat(),
                        obj.optDouble("bottom").toFloat(),
                        sw, erasures,
                    )
                )
                "rect" -> result.add(
                    MarkupAnnotation.Rect(
                        id, color,
                        obj.optDouble("left").toFloat(),
                        obj.optDouble("top").toFloat(),
                        obj.optDouble("right").toFloat(),
                        obj.optDouble("bottom").toFloat(),
                        sw, erasures,
                    )
                )
                "triangle" -> result.add(
                    MarkupAnnotation.Triangle(
                        id, color,
                        obj.optDouble("left").toFloat(),
                        obj.optDouble("top").toFloat(),
                        obj.optDouble("right").toFloat(),
                        obj.optDouble("bottom").toFloat(),
                        sw, erasures,
                    )
                )
                "cloud" -> result.add(
                    MarkupAnnotation.Cloud(
                        id, color,
                        obj.optDouble("left").toFloat(),
                        obj.optDouble("top").toFloat(),
                        obj.optDouble("right").toFloat(),
                        obj.optDouble("bottom").toFloat(),
                        sw, erasures,
                    )
                )
                "arrow" -> result.add(
                    MarkupAnnotation.Arrow(
                        id, color,
                        obj.optDouble("startX").toFloat(),
                        obj.optDouble("startY").toFloat(),
                        obj.optDouble("endX").toFloat(),
                        obj.optDouble("endY").toFloat(),
                        sw, erasures,
                    )
                )
                "freehand" -> {
                    val ptsArr = obj.optJSONArray("points")
                    val pts = mutableListOf<MarkupPoint>()
                    if (ptsArr != null) {
                        for (k in 0 until ptsArr.length()) {
                            val po = ptsArr.getJSONObject(k)
                            pts.add(MarkupPoint(po.optDouble("x").toFloat(), po.optDouble("y").toFloat()))
                        }
                    }
                    result.add(MarkupAnnotation.Freehand(id, color, pts, sw, erasures))
                }
                "text" -> result.add(
                    MarkupAnnotation.Text(
                        id = id,
                        colorHex = color,
                        x = obj.optDouble("x").toFloat(),
                        y = obj.optDouble("y").toFloat(),
                        text = obj.optString("text", ""),
                        scale = obj.optDouble("scale", 1.0).toFloat(),
                        backgroundColorHex = obj.optString("backgroundColor", "#CC111317"),
                        bold = obj.optBoolean("bold", false),
                        italic = obj.optBoolean("italic", false),
                        underline = obj.optBoolean("underline", false),
                        font = MarkupFontFamily.parse(obj.optString("font", "hand")),
                        erasures = erasures,
                    )
                )
            }
        }
        result
    }.getOrDefault(emptyList())
}

fun annotationBounds(ann: MarkupAnnotation): RectF = when (ann) {
    is MarkupAnnotation.Oval -> RectF(min(ann.left, ann.right), min(ann.top, ann.bottom), max(ann.left, ann.right), max(ann.top, ann.bottom))
    is MarkupAnnotation.Rect -> RectF(min(ann.left, ann.right), min(ann.top, ann.bottom), max(ann.left, ann.right), max(ann.top, ann.bottom))
    is MarkupAnnotation.Triangle -> RectF(min(ann.left, ann.right), min(ann.top, ann.bottom), max(ann.left, ann.right), max(ann.top, ann.bottom))
    is MarkupAnnotation.Cloud -> RectF(min(ann.left, ann.right), min(ann.top, ann.bottom), max(ann.left, ann.right), max(ann.top, ann.bottom))
    is MarkupAnnotation.Arrow -> RectF(min(ann.startX, ann.endX), min(ann.startY, ann.endY), max(ann.startX, ann.endX), max(ann.startY, ann.endY))
    is MarkupAnnotation.Freehand -> {
        if (ann.points.isEmpty()) RectF(0f, 0f, 0f, 0f)
        else RectF(
            ann.points.minOf { it.x },
            ann.points.minOf { it.y },
            ann.points.maxOf { it.x },
            ann.points.maxOf { it.y },
        )
    }
    is MarkupAnnotation.Text -> {
        val lines = ann.text.ifBlank { "Text" }.split("\n")
        val maxChars = lines.maxOf { it.length }.coerceAtLeast(3)
        val w = (maxChars * 0.024f * ann.scale).coerceIn(0.14f, 0.72f)
        val h = (lines.size * 0.055f * ann.scale).coerceIn(0.06f, 0.4f)
        RectF(ann.x, ann.y, (ann.x + w).coerceAtMost(1f), (ann.y + h).coerceAtMost(1f))
    }
}

fun hitTestAnnotation(ann: MarkupAnnotation, x: Float, y: Float, tolerance: Float = 0.045f): Boolean {
    val b = annotationBounds(ann)
    return x >= b.left - tolerance && x <= b.right + tolerance && y >= b.top - tolerance && y <= b.bottom + tolerance
}

fun hitTestList(annotations: List<MarkupAnnotation>, x: Float, y: Float): MarkupAnnotation? =
    annotations.asReversed().firstOrNull { hitTestAnnotation(it, x, y) }

fun handleAtPoint(ann: MarkupAnnotation, x: Float, y: Float, tol: Float = 0.045f): MarkupHandle? {
    val b = annotationBounds(ann)
    // Delete badge sits at top-right outside corner
    if (hypot(x - (b.right + 0.015f), y - (b.top - 0.015f)) <= tol) return MarkupHandle.DELETE
    if (ann is MarkupAnnotation.Arrow) {
        if (hypot(x - ann.startX, y - ann.startY) <= tol) return MarkupHandle.START
        if (hypot(x - ann.endX, y - ann.endY) <= tol) return MarkupHandle.END
    } else if (ann !is MarkupAnnotation.Freehand && ann !is MarkupAnnotation.Text) {
        if (hypot(x - b.left, y - b.top) <= tol) return MarkupHandle.TOP_LEFT
        if (hypot(x - b.right, y - b.top) <= tol) return MarkupHandle.TOP_RIGHT
        if (hypot(x - b.left, y - b.bottom) <= tol) return MarkupHandle.BOTTOM_LEFT
        if (hypot(x - b.right, y - b.bottom) <= tol) return MarkupHandle.BOTTOM_RIGHT
    }
    return if (hitTestAnnotation(ann, x, y, tol)) MarkupHandle.BODY else null
}

fun moveAnnotation(ann: MarkupAnnotation, dx: Float, dy: Float): MarkupAnnotation = when (ann) {
    is MarkupAnnotation.Oval -> ann.copy(left = ann.left + dx, top = ann.top + dy, right = ann.right + dx, bottom = ann.bottom + dy)
    is MarkupAnnotation.Rect -> ann.copy(left = ann.left + dx, top = ann.top + dy, right = ann.right + dx, bottom = ann.bottom + dy)
    is MarkupAnnotation.Triangle -> ann.copy(left = ann.left + dx, top = ann.top + dy, right = ann.right + dx, bottom = ann.bottom + dy)
    is MarkupAnnotation.Cloud -> ann.copy(left = ann.left + dx, top = ann.top + dy, right = ann.right + dx, bottom = ann.bottom + dy)
    is MarkupAnnotation.Arrow -> ann.copy(startX = ann.startX + dx, startY = ann.startY + dy, endX = ann.endX + dx, endY = ann.endY + dy)
    is MarkupAnnotation.Freehand -> ann.copy(points = ann.points.map { MarkupPoint(it.x + dx, it.y + dy) })
    is MarkupAnnotation.Text -> ann.copy(x = (ann.x + dx).coerceIn(0f, 0.92f), y = (ann.y + dy).coerceIn(0f, 0.92f))
}

fun resizeAnnotationHandle(ann: MarkupAnnotation, handle: MarkupHandle, x: Float, y: Float): MarkupAnnotation {
    val cx = x.coerceIn(0f, 1f)
    val cy = y.coerceIn(0f, 1f)
    return when (ann) {
        is MarkupAnnotation.Arrow -> when (handle) {
            MarkupHandle.START -> ann.copy(startX = cx, startY = cy)
            MarkupHandle.END -> ann.copy(endX = cx, endY = cy)
            else -> ann
        }
        is MarkupAnnotation.Oval -> when (handle) {
            MarkupHandle.TOP_LEFT -> ann.copy(left = cx, top = cy)
            MarkupHandle.TOP_RIGHT -> ann.copy(right = cx, top = cy)
            MarkupHandle.BOTTOM_LEFT -> ann.copy(left = cx, bottom = cy)
            MarkupHandle.BOTTOM_RIGHT -> ann.copy(right = cx, bottom = cy)
            else -> ann
        }
        is MarkupAnnotation.Rect -> when (handle) {
            MarkupHandle.TOP_LEFT -> ann.copy(left = cx, top = cy)
            MarkupHandle.TOP_RIGHT -> ann.copy(right = cx, top = cy)
            MarkupHandle.BOTTOM_LEFT -> ann.copy(left = cx, bottom = cy)
            MarkupHandle.BOTTOM_RIGHT -> ann.copy(right = cx, bottom = cy)
            else -> ann
        }
        is MarkupAnnotation.Triangle -> when (handle) {
            MarkupHandle.TOP_LEFT -> ann.copy(left = cx, top = cy)
            MarkupHandle.TOP_RIGHT -> ann.copy(right = cx, top = cy)
            MarkupHandle.BOTTOM_LEFT -> ann.copy(left = cx, bottom = cy)
            MarkupHandle.BOTTOM_RIGHT -> ann.copy(right = cx, bottom = cy)
            else -> ann
        }
        is MarkupAnnotation.Cloud -> when (handle) {
            MarkupHandle.TOP_LEFT -> ann.copy(left = cx, top = cy)
            MarkupHandle.TOP_RIGHT -> ann.copy(right = cx, top = cy)
            MarkupHandle.BOTTOM_LEFT -> ann.copy(left = cx, bottom = cy)
            MarkupHandle.BOTTOM_RIGHT -> ann.copy(right = cx, bottom = cy)
            else -> ann
        }
        else -> ann
    }
}

fun eraseAtPoint(
    annotations: List<MarkupAnnotation>,
    x: Float,
    y: Float,
    radius: Float,
): List<MarkupAnnotation> {
    val erase = MarkupErase(x, y, radius)
    return annotations.mapNotNull { ann ->
        val b = annotationBounds(ann)
        val expanded = RectF(b.left - radius, b.top - radius, b.right + radius, b.bottom + radius)
        if (!expanded.contains(x, y)) return@mapNotNull ann
        when (ann) {
            is MarkupAnnotation.Text -> {
                // Erasing a text box removes it if hit directly
                if (b.contains(x, y)) null else ann
            }
            is MarkupAnnotation.Oval -> ann.copy(erasures = ann.erasures + erase)
            is MarkupAnnotation.Rect -> ann.copy(erasures = ann.erasures + erase)
            is MarkupAnnotation.Triangle -> ann.copy(erasures = ann.erasures + erase)
            is MarkupAnnotation.Cloud -> ann.copy(erasures = ann.erasures + erase)
            is MarkupAnnotation.Arrow -> ann.copy(erasures = ann.erasures + erase)
            is MarkupAnnotation.Freehand -> ann.copy(erasures = ann.erasures + erase)
        }
    }
}

internal fun resolveTypeface(context: Context?, font: MarkupFontFamily, bold: Boolean, italic: Boolean): Typeface {
    val style = when {
        bold && italic -> Typeface.BOLD_ITALIC
        bold -> Typeface.BOLD
        italic -> Typeface.ITALIC
        else -> Typeface.NORMAL
    }
    val base = when (font) {
        MarkupFontFamily.HAND -> context?.let {
            runCatching { ResourcesCompat.getFont(it, R.font.patrick_hand_regular) }.getOrNull()
        } ?: Typeface.SANS_SERIF
        MarkupFontFamily.SANS -> Typeface.SANS_SERIF
        MarkupFontFamily.SERIF -> Typeface.SERIF
        MarkupFontFamily.MONO -> Typeface.MONOSPACE
    }
    return if (style == Typeface.NORMAL) base else Typeface.create(base, style)
}

fun buildCloudPath(left: Float, top: Float, right: Float, bottom: Float): Path {
    val path = Path()
    val w = max(12f, abs(right - left))
    val h = max(12f, abs(bottom - top))
    val l = min(left, right)
    val t = min(top, bottom)
    val cx = l + w / 2f
    val cy = t + h / 2f
    val rx = w / 2f
    val ry = h / 2f
    val lobes = max(8, ((w + h) / 48f).toInt().coerceIn(8, 24))
    val step = (2.0 * PI / lobes).toFloat()
    val puff = min(rx, ry) * 0.22f
    for (i in 0 until lobes) {
        val a0 = i * step
        val a1 = (i + 1) * step
        val am = (a0 + a1) / 2f
        val x0 = cx + rx * cos(a0)
        val y0 = cy + ry * sin(a0)
        val x1 = cx + rx * cos(a1)
        val y1 = cy + ry * sin(a1)
        val xc = cx + (rx + puff) * cos(am)
        val yc = cy + (ry + puff) * sin(am)
        if (i == 0) path.moveTo(x0, y0)
        path.quadTo(xc, yc, x1, y1)
    }
    path.close()
    return path
}

fun drawAnnotationsOnAndroidCanvas(
    canvas: Canvas,
    width: Float,
    height: Float,
    annotations: List<MarkupAnnotation>,
    context: Context? = null,
    selectedId: String? = null,
) {
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    val erasePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
    }

    for (ann in annotations) {
        val saveCount = if (ann.erasures.isNotEmpty()) {
            canvas.saveLayer(0f, 0f, width, height, null)
        } else {
            -1
        }
        val colorInt = parseColorHex(ann.colorHex)
        strokePaint.color = colorInt
        fillPaint.color = colorInt

        when (ann) {
            is MarkupAnnotation.Oval -> {
                strokePaint.strokeWidth = max(3f, ann.strokeWidth * width)
                val rect = RectF(
                    min(ann.left, ann.right) * width,
                    min(ann.top, ann.bottom) * height,
                    max(ann.left, ann.right) * width,
                    max(ann.top, ann.bottom) * height,
                )
                canvas.drawOval(rect, strokePaint)
            }
            is MarkupAnnotation.Rect -> {
                strokePaint.strokeWidth = max(3f, ann.strokeWidth * width)
                val rect = RectF(
                    min(ann.left, ann.right) * width,
                    min(ann.top, ann.bottom) * height,
                    max(ann.left, ann.right) * width,
                    max(ann.top, ann.bottom) * height,
                )
                canvas.drawRect(rect, strokePaint)
            }
            is MarkupAnnotation.Triangle -> {
                strokePaint.strokeWidth = max(3f, ann.strokeWidth * width)
                val l = min(ann.left, ann.right) * width
                val r = max(ann.left, ann.right) * width
                val t = min(ann.top, ann.bottom) * height
                val b = max(ann.top, ann.bottom) * height
                val path = Path().apply {
                    moveTo((l + r) / 2f, t)
                    lineTo(r, b)
                    lineTo(l, b)
                    close()
                }
                canvas.drawPath(path, strokePaint)
            }
            is MarkupAnnotation.Cloud -> {
                strokePaint.strokeWidth = max(3f, ann.strokeWidth * width)
                val path = buildCloudPath(ann.left * width, ann.top * height, ann.right * width, ann.bottom * height)
                canvas.drawPath(path, strokePaint)
            }
            is MarkupAnnotation.Arrow -> {
                val sw = max(3f, ann.strokeWidth * width)
                strokePaint.strokeWidth = sw
                val x1 = ann.startX * width
                val y1 = ann.startY * height
                val x2 = ann.endX * width
                val y2 = ann.endY * height
                canvas.drawLine(x1, y1, x2, y2, strokePaint)
                val angle = atan2((y2 - y1).toDouble(), (x2 - x1).toDouble())
                val headLen = max(18f, sw * 4.2f)
                val a1 = angle - PI / 6.0
                val a2 = angle + PI / 6.0
                val headPath = Path().apply {
                    moveTo(x2, y2)
                    lineTo((x2 - headLen * cos(a1)).toFloat(), (y2 - headLen * sin(a1)).toFloat())
                    lineTo((x2 - headLen * cos(a2)).toFloat(), (y2 - headLen * sin(a2)).toFloat())
                    close()
                }
                canvas.drawPath(headPath, fillPaint)
            }
            is MarkupAnnotation.Freehand -> {
                if (ann.points.size >= 2) {
                    strokePaint.strokeWidth = max(3f, ann.strokeWidth * width)
                    val path = Path().apply {
                        moveTo(ann.points[0].x * width, ann.points[0].y * height)
                        for (i in 1 until ann.points.size) {
                            lineTo(ann.points[i].x * width, ann.points[i].y * height)
                        }
                    }
                    canvas.drawPath(path, strokePaint)
                }
            }
            is MarkupAnnotation.Text -> {
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = colorInt
                    textSize = max(18f, width * 0.042f * ann.scale)
                    typeface = resolveTypeface(context, ann.font, ann.bold, ann.italic)
                    isUnderlineText = ann.underline
                }
                val lines = ann.text.ifBlank { "Text" }.split("\n")
                val padX = textPaint.textSize * 0.35f
                val padY = textPaint.textSize * 0.25f
                val lineHeight = textPaint.textSize * 1.25f
                val maxLineW = lines.maxOf { textPaint.measureText(it) }
                val xPx = ann.x * width
                val yPx = ann.y * height
                val bgRect = RectF(
                    xPx,
                    yPx,
                    xPx + maxLineW + padX * 2f,
                    yPx + lineHeight * lines.size + padY * 2f,
                )
                val bgColor = parseColorHex(ann.backgroundColorHex, Color.TRANSPARENT)
                if (bgColor != Color.TRANSPARENT) {
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        style = Paint.Style.FILL
                        color = bgColor
                    }
                    canvas.drawRoundRect(bgRect, 10f, 10f, bgPaint)
                }
                val fm = textPaint.fontMetrics
                lines.forEachIndexed { idx, line ->
                    val baseline = yPx + padY + idx * lineHeight - fm.ascent
                    canvas.drawText(line, xPx + padX, baseline, textPaint)
                }
            }
        }

        if (ann.erasures.isNotEmpty() && saveCount >= 0) {
            for (e in ann.erasures) {
                canvas.drawCircle(e.x * width, e.y * height, e.radius * width, erasePaint)
            }
            canvas.restoreToCount(saveCount)
        }

        // Draw selection handles when selected in editor
        if (selectedId != null && ann.id == selectedId) {
            val b = annotationBounds(ann)
            val l = b.left * width
            val t = b.top * height
            val r = b.right * width
            val bm = b.bottom * height
            val selPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.parseColor("#F97316")
                strokeWidth = 3f
            }
            canvas.drawRect(l - 6f, t - 6f, r + 6f, bm + 6f, selPaint)
            val handleFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.WHITE
            }
            val handleStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                color = Color.parseColor("#F97316")
                strokeWidth = 3f
            }
            val handleRadius = 11f
            if (ann is MarkupAnnotation.Arrow) {
                listOf(ann.startX * width to ann.startY * height, ann.endX * width to ann.endY * height).forEach { (hx, hy) ->
                    canvas.drawCircle(hx, hy, handleRadius, handleFill)
                    canvas.drawCircle(hx, hy, handleRadius, handleStroke)
                }
            } else if (ann !is MarkupAnnotation.Freehand && ann !is MarkupAnnotation.Text) {
                listOf(l to t, r to t, l to bm, r to bm).forEach { (hx, hy) ->
                    canvas.drawCircle(hx, hy, handleRadius, handleFill)
                    canvas.drawCircle(hx, hy, handleRadius, handleStroke)
                }
            }
            // Delete handle at top-right
            val delX = r + 10f
            val delY = t - 10f
            val delBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DC2626") }
            val delXPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                strokeWidth = 3f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawCircle(delX, delY, 14f, delBg)
            canvas.drawLine(delX - 5f, delY - 5f, delX + 5f, delY + 5f, delXPaint)
            canvas.drawLine(delX + 5f, delY - 5f, delX - 5f, delY + 5f, delXPaint)
        }
    }
}

fun renderAnnotatedBitmap(
    original: Bitmap,
    annotations: List<MarkupAnnotation>,
    context: Context? = null,
): Bitmap {
    val result = original.copy(Bitmap.Config.ARGB_8888, true)
    if (annotations.isEmpty()) return result
    val canvas = Canvas(result)
    drawAnnotationsOnAndroidCanvas(
        canvas = canvas,
        width = result.width.toFloat(),
        height = result.height.toFloat(),
        annotations = annotations,
        context = context,
        selectedId = null,
    )
    return result
}
