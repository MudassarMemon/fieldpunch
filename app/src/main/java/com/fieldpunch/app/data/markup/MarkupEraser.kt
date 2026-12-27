package com.fieldpunch.app.data.markup

data class MarkupErase(
    val x: Float,
    val y: Float,
    val radius: Float,
)

object MarkupEraser {
    const val DEFAULT_RADIUS = 0.028f
    const val MIN_RADIUS = 0.012f
    const val MAX_RADIUS = 0.08f

    fun brush(
        annotations: List<MarkupAnnotation>,
        x: Float,
        y: Float,
        radius: Float,
        imageWidth: Float = 1000f,
        imageHeight: Float = 1000f,
    ): List<MarkupAnnotation> {
        val size = radius.coerceIn(MIN_RADIUS, MAX_RADIUS)
        return annotations.map { annotation ->
            if (MarkupEditor.hits(annotation, x, y, slop = size, imageWidth = imageWidth, imageHeight = imageHeight)) {
                annotation.withErasures(annotation.erasures() + MarkupErase(x, y, size))
            } else {
                annotation
            }
        }
    }

    fun translate(erasures: List<MarkupErase>, dx: Float, dy: Float): List<MarkupErase> =
        erasures.map { it.copy(x = it.x + dx, y = it.y + dy) }

    fun map(
        erasures: List<MarkupErase>,
        oldLeft: Float,
        oldTop: Float,
        oldRight: Float,
        oldBottom: Float,
        newLeft: Float,
        newTop: Float,
        newRight: Float,
        newBottom: Float,
    ): List<MarkupErase> {
        val oldW = (oldRight - oldLeft).coerceAtLeast(0.0001f)
        val oldH = (oldBottom - oldTop).coerceAtLeast(0.0001f)
        val scale = ((newRight - newLeft) / oldW + (newBottom - newTop) / oldH) / 2f
        return erasures.map { erase ->
            MarkupErase(
                x = newLeft + ((erase.x - oldLeft) / oldW) * (newRight - newLeft),
                y = newTop + ((erase.y - oldTop) / oldH) * (newBottom - newTop),
                radius = (erase.radius * scale).coerceAtLeast(0.004f),
            )
        }
    }
}

fun MarkupAnnotation.erasures(): List<MarkupErase> = when (this) {
    is MarkupAnnotation.Oval -> erasures
    is MarkupAnnotation.Rect -> erasures
    is MarkupAnnotation.Triangle -> erasures
    is MarkupAnnotation.Cloud -> erasures
    is MarkupAnnotation.Arrow -> erasures
    is MarkupAnnotation.Freehand -> erasures
    is MarkupAnnotation.TextCallout -> erasures
}

fun MarkupAnnotation.withErasures(erasures: List<MarkupErase>): MarkupAnnotation = when (this) {
    is MarkupAnnotation.Oval -> copy(erasures = erasures)
    is MarkupAnnotation.Rect -> copy(erasures = erasures)
    is MarkupAnnotation.Triangle -> copy(erasures = erasures)
    is MarkupAnnotation.Cloud -> copy(erasures = erasures)
    is MarkupAnnotation.Arrow -> copy(erasures = erasures)
    is MarkupAnnotation.Freehand -> copy(erasures = erasures)
    is MarkupAnnotation.TextCallout -> copy(erasures = erasures)
}
