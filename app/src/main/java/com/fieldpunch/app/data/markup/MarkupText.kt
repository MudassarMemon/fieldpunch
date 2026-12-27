package com.fieldpunch.app.data.markup

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object MarkupText {
    val SCALE_STEPS = floatArrayOf(0.7f, 0.85f, 1.0f, 1.25f, 1.55f, 1.9f, 2.3f, 2.8f)

    fun nextScale(current: Float, grow: Boolean): Float {
        val index = SCALE_STEPS.indexOfFirst { it >= current - 0.001f }.let { found ->
            if (found < 0) SCALE_STEPS.lastIndex else found
        }
        val next = if (grow) (index + 1).coerceAtMost(SCALE_STEPS.lastIndex) else (index - 1).coerceAtLeast(0)
        return SCALE_STEPS[next]
    }

    fun fontSizePx(imageHeight: Float, scale: Float): Float =
        (imageHeight * 0.042f * scale).coerceAtLeast(14f)

    fun sizePt(scale: Float): Int = (scale * 16f).roundToInt().coerceAtLeast(1)

    fun maxTextWidthPx(imageWidth: Float, x: Float): Float {
        val remaining = (1f - x.coerceIn(0f, 0.92f)) * imageWidth
        return min(imageWidth * 0.72f, remaining).coerceAtLeast(imageWidth * 0.18f)
    }

    fun boxWidthPx(annotation: MarkupAnnotation.TextCallout, imageWidth: Float, imageHeight: Float): Float {
        val paint = paint(annotation, imageHeight)
        val padding = paint.textSize * 0.35f
        val maxWidth = maxTextWidthPx(imageWidth, annotation.x)
        if (annotation.boxWidth > 0f) {
            return (annotation.boxWidth * imageWidth).coerceIn(imageWidth * 0.12f, imageWidth * 0.92f)
        }
        val measured = paint.measureText(annotation.text.ifBlank { "Text" }) + padding * 2f
        return measured.coerceIn(imageWidth * 0.12f, maxWidth)
    }

    fun paint(annotation: MarkupAnnotation.TextCallout, imageHeight: Float): TextPaint {
        return TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = annotation.color
            textSize = fontSizePx(imageHeight, annotation.scale)
            typeface = MarkupFonts.typeface(annotation.font, annotation.bold, annotation.italic)
            isUnderlineText = annotation.underline
        }
    }

    fun layout(annotation: MarkupAnnotation.TextCallout, imageWidth: Float, imageHeight: Float): StaticLayout {
        val paint = paint(annotation, imageHeight)
        val padding = paint.textSize * 0.35f
        val maxWidth = (boxWidthPx(annotation, imageWidth, imageHeight) - padding * 2f).toInt().coerceAtLeast(24)
        return StaticLayout.Builder
            .obtain(annotation.text.ifBlank { " " }, 0, annotation.text.ifBlank { " " }.length, paint, maxWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setIncludePad(false)
            .setLineSpacing(0f, 1.05f)
            .build()
    }

    fun boundsPx(annotation: MarkupAnnotation.TextCallout, imageWidth: Float, imageHeight: Float): RectF {
        val paint = paint(annotation, imageHeight)
        val padding = paint.textSize * 0.35f
        val layout = layout(annotation, imageWidth, imageHeight)
        val left = annotation.x * imageWidth
        val top = annotation.y * imageHeight
        val width = if (annotation.boxWidth > 0f) {
            boxWidthPx(annotation, imageWidth, imageHeight)
        } else {
            layout.width + padding * 2f
        }
        return RectF(
            left,
            top,
            left + width,
            top + layout.height + padding * 2f,
        )
    }

    fun boundsNorm(annotation: MarkupAnnotation.TextCallout, imageWidth: Float = 1000f, imageHeight: Float = 1000f): FloatArray {
        val box = boundsPx(annotation, imageWidth, imageHeight)
        return floatArrayOf(
            box.left / imageWidth,
            box.top / imageHeight,
            box.right / imageWidth,
            box.bottom / imageHeight,
        )
    }

    fun draw(canvas: Canvas, annotation: MarkupAnnotation.TextCallout, imageWidth: Float, imageHeight: Float) {
        val paint = paint(annotation, imageHeight)
        val padding = paint.textSize * 0.35f
        val layout = layout(annotation, imageWidth, imageHeight)
        val box = boundsPx(annotation, imageWidth, imageHeight)
        if (annotation.backgroundColor != 0) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = annotation.backgroundColor
                style = Paint.Style.FILL
            }
            canvas.drawRoundRect(box, padding, padding, fill)
        }
        canvas.save()
        canvas.translate(box.left + padding, box.top + padding)
        layout.draw(canvas)
        canvas.restore()
    }

    fun contrastingText(background: Int): Int {
        val r = (background shr 16) and 0xFF
        val g = (background shr 8) and 0xFF
        val b = background and 0xFF
        val luminance = (0.299 * r + 0.587 * g + 0.114 * b)
        return if (luminance > 160) android.graphics.Color.BLACK else android.graphics.Color.WHITE
    }
}

object MarkupStroke {
    const val DEFAULT = 1f / 180f
    val PRESETS = listOf(
        "Thin" to 0.004f,
        "Medium" to 0.008f,
        "Thick" to 0.014f,
        "Extra-Thick" to 0.022f,
    )

    fun px(normalized: Float, imageWidth: Float): Float =
        max(3f, normalized.coerceAtLeast(0.002f) * imageWidth)
}

object MarkupBackgrounds {
    const val NONE = 0
    val darkTranslucent = 0xCC111317.toInt()
    val black = android.graphics.Color.BLACK
    val white = android.graphics.Color.WHITE
    val yellow = android.graphics.Color.parseColor("#FDD835")
    val red = android.graphics.Color.parseColor("#E53935")
    val orange = android.graphics.Color.parseColor("#F97316")
    val blue = android.graphics.Color.parseColor("#1E88E5")
    val all = listOf(
        "None" to NONE,
        "Dark" to darkTranslucent,
        "Black" to black,
        "White" to white,
        "Yellow" to yellow,
        "Red" to red,
        "Orange" to orange,
        "Blue" to blue,
    )
}
