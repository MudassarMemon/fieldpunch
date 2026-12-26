package com.fieldpunch.app.export.pdf

import android.graphics.RectF

object PdfThumbFit {
    fun fitCenter(srcWidth: Float, srcHeight: Float, dest: RectF): RectF {
        val safeSrcW = srcWidth.coerceAtLeast(1f)
        val safeSrcH = srcHeight.coerceAtLeast(1f)
        val scale = minOf(dest.width() / safeSrcW, dest.height() / safeSrcH)
        val width = safeSrcW * scale
        val height = safeSrcH * scale
        val left = dest.left + (dest.width() - width) / 2f
        val top = dest.top + (dest.height() - height) / 2f
        return RectF(left, top, left + width, top + height)
    }
}
