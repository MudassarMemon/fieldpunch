package com.fieldpunch.app.data.markup

import kotlin.math.hypot
import kotlin.math.max

object MarkupDeleteHit {
    fun radiusPx(drawWidth: Float): Float = max(22f, drawWidth / 28f)

    fun hitsImage(
        annotation: MarkupAnnotation,
        x: Float,
        y: Float,
        imageWidth: Float,
        imageHeight: Float,
    ): Boolean {
        val box = PhotoMarkup.selectionRect(annotation, imageWidth, imageHeight)
        return hypot((x * imageWidth - box.right).toDouble(), (y * imageHeight - box.top).toDouble()) <= radiusPx(imageWidth)
    }

    fun centerScreen(
        annotation: MarkupAnnotation,
        canvasWidth: Float,
        canvasHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): Pair<Float, Float> {
        val rect = MarkupFit.fitCenter(canvasWidth, canvasHeight, imageWidth, imageHeight)
        val box = PhotoMarkup.selectionRect(annotation, rect.width, rect.height)
        return MarkupFit.applyViewport(
            rect.left + box.right,
            rect.top + box.top,
            canvasWidth,
            canvasHeight,
            zoom,
            panX,
            panY,
        )
    }

    fun hitsScreen(
        annotation: MarkupAnnotation,
        screenX: Float,
        screenY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
        touchRadiusPx: Float,
    ): Boolean {
        val rect = MarkupFit.fitCenter(canvasWidth, canvasHeight, imageWidth, imageHeight)
        val screen = centerScreen(
            annotation,
            canvasWidth,
            canvasHeight,
            imageWidth,
            imageHeight,
            zoom,
            panX,
            panY,
        )
        val radius = max(touchRadiusPx, radiusPx(rect.width) * zoom.coerceAtLeast(0.01f))
        return hypot((screenX - screen.first).toDouble(), (screenY - screen.second).toDouble()) <= radius
    }

    fun nearerHandle(
        annotation: MarkupAnnotation,
        handle: MarkupHandle?,
        screenX: Float,
        screenY: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): Boolean {
        if (handle == null || handle == MarkupHandle.BODY || handle == MarkupHandle.DELETE) return false
        val handleScreen = handleScreen(
            annotation,
            handle,
            canvasWidth,
            canvasHeight,
            imageWidth,
            imageHeight,
            zoom,
            panX,
            panY,
        ) ?: return false
        val deleteScreen = centerScreen(
            annotation,
            canvasWidth,
            canvasHeight,
            imageWidth,
            imageHeight,
            zoom,
            panX,
            panY,
        )
        val toHandle = hypot((screenX - handleScreen.first).toDouble(), (screenY - handleScreen.second).toDouble())
        val toDelete = hypot((screenX - deleteScreen.first).toDouble(), (screenY - deleteScreen.second).toDouble())
        return toHandle <= toDelete
    }

    private fun handleScreen(
        annotation: MarkupAnnotation,
        handle: MarkupHandle,
        canvasWidth: Float,
        canvasHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): Pair<Float, Float>? {
        val rect = MarkupFit.fitCenter(canvasWidth, canvasHeight, imageWidth, imageHeight)
        val box = PhotoMarkup.selectionRect(annotation, rect.width, rect.height)
        val point = when (handle) {
            MarkupHandle.START -> if (annotation is MarkupAnnotation.Arrow) {
                (rect.left + annotation.startX * rect.width) to (rect.top + annotation.startY * rect.height)
            } else {
                return null
            }
            MarkupHandle.END -> if (annotation is MarkupAnnotation.Arrow) {
                (rect.left + annotation.endX * rect.width) to (rect.top + annotation.endY * rect.height)
            } else {
                return null
            }
            MarkupHandle.TOP_LEFT -> box.left to box.top
            MarkupHandle.TOP_RIGHT -> box.right to box.top
            MarkupHandle.BOTTOM_LEFT -> box.left to box.bottom
            MarkupHandle.BOTTOM_RIGHT -> box.right to box.bottom
            MarkupHandle.LEFT -> box.left to (box.top + box.bottom) / 2f
            MarkupHandle.RIGHT -> box.right to (box.top + box.bottom) / 2f
            MarkupHandle.TOP -> (box.left + box.right) / 2f to box.top
            MarkupHandle.BOTTOM -> (box.left + box.right) / 2f to box.bottom
            MarkupHandle.BODY, MarkupHandle.DELETE -> return null
        }
        val canvasPoint = if (handle == MarkupHandle.START || handle == MarkupHandle.END) {
            point
        } else {
            (rect.left + point.first) to (rect.top + point.second)
        }
        return MarkupFit.applyViewport(
            canvasPoint.first,
            canvasPoint.second,
            canvasWidth,
            canvasHeight,
            zoom,
            panX,
            panY,
        )
    }
}
