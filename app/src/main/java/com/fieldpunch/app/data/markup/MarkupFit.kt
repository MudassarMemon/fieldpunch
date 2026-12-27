package com.fieldpunch.app.data.markup

data class FittedImageRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = left + width
    val bottom: Float get() = top + height

    fun contains(x: Float, y: Float): Boolean =
        x in left..right && y in top..bottom
}

object MarkupFit {
    fun fitCenter(
        canvasWidth: Float,
        canvasHeight: Float,
        imageWidth: Float,
        imageHeight: Float,
    ): FittedImageRect {
        val safeCanvasW = canvasWidth.coerceAtLeast(1f)
        val safeCanvasH = canvasHeight.coerceAtLeast(1f)
        val safeImageW = imageWidth.coerceAtLeast(1f)
        val safeImageH = imageHeight.coerceAtLeast(1f)
        val scale = minOf(safeCanvasW / safeImageW, safeCanvasH / safeImageH)
        val width = safeImageW * scale
        val height = safeImageH * scale
        return FittedImageRect(
            left = (safeCanvasW - width) / 2f,
            top = (safeCanvasH - height) / 2f,
            width = width,
            height = height,
        )
    }

    fun toNormalized(x: Float, y: Float, rect: FittedImageRect): Pair<Float, Float>? {
        if (rect.width <= 0f || rect.height <= 0f || !rect.contains(x, y)) return null
        return ((x - rect.left) / rect.width).coerceIn(0f, 1f) to
            ((y - rect.top) / rect.height).coerceIn(0f, 1f)
    }

    fun toCanvas(normalizedX: Float, normalizedY: Float, rect: FittedImageRect): Pair<Float, Float> =
        rect.left + normalizedX * rect.width to rect.top + normalizedY * rect.height

    fun applyViewport(
        x: Float,
        y: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): Pair<Float, Float> {
        val cx = canvasWidth / 2f
        val cy = canvasHeight / 2f
        val safeZoom = zoom.coerceAtLeast(0.01f)
        return cx + (x - cx) * safeZoom + panX to cy + (y - cy) * safeZoom + panY
    }

    fun invertViewport(
        x: Float,
        y: Float,
        canvasWidth: Float,
        canvasHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): Pair<Float, Float> {
        val cx = canvasWidth / 2f
        val cy = canvasHeight / 2f
        val safeZoom = zoom.coerceAtLeast(0.01f)
        return cx + (x - panX - cx) / safeZoom to cy + (y - panY - cy) / safeZoom
    }

    fun toNormalizedThroughViewport(
        x: Float,
        y: Float,
        rect: FittedImageRect,
        canvasWidth: Float,
        canvasHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): Pair<Float, Float>? {
        val unzoomed = invertViewport(x, y, canvasWidth, canvasHeight, zoom, panX, panY)
        return toNormalized(unzoomed.first, unzoomed.second, rect)
    }

    fun toNormalizedThroughViewportUnclamped(
        x: Float,
        y: Float,
        rect: FittedImageRect,
        canvasWidth: Float,
        canvasHeight: Float,
        zoom: Float,
        panX: Float,
        panY: Float,
    ): Pair<Float, Float>? {
        if (rect.width <= 0f || rect.height <= 0f) return null
        val unzoomed = invertViewport(x, y, canvasWidth, canvasHeight, zoom, panX, panY)
        return ((unzoomed.first - rect.left) / rect.width) to ((unzoomed.second - rect.top) / rect.height)
    }
}
