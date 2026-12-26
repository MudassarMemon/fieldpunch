package com.fieldpunch.app.data.markup

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MarkupFitTest {
    @Test
    fun landscapePhotoLetterboxesOnTallCanvasAndMapsCenterTouchToImageCenter() {
        val rect = MarkupFit.fitCenter(
            canvasWidth = 400f,
            canvasHeight = 800f,
            imageWidth = 1600f,
            imageHeight = 900f,
        )
        assertThat(rect.width).isEqualTo(400f)
        assertThat(rect.height).isWithin(0.01f).of(225f)
        assertThat(rect.left).isEqualTo(0f)
        assertThat(rect.top).isWithin(0.01f).of(287.5f)

        val center = MarkupFit.toNormalized(200f, 400f, rect)
        assertThat(center).isNotNull()
        assertThat(center!!.first).isWithin(0.001f).of(0.5f)
        assertThat(center.second).isWithin(0.001f).of(0.5f)

        assertThat(MarkupFit.toNormalized(200f, 20f, rect)).isNull()
        val mappedBack = MarkupFit.toCanvas(0.5f, 0.5f, rect)
        assertThat(mappedBack.first).isWithin(0.01f).of(200f)
        assertThat(mappedBack.second).isWithin(0.01f).of(400f)
    }

    @Test
    fun portraitPhotoLetterboxesOnWideCanvasWithoutStretchingSavedMarkup() {
        val rect = MarkupFit.fitCenter(
            canvasWidth = 800f,
            canvasHeight = 400f,
            imageWidth = 900f,
            imageHeight = 1600f,
        )
        assertThat(rect.height).isEqualTo(400f)
        assertThat(rect.width).isWithin(0.01f).of(225f)
        val topLeft = MarkupFit.toNormalized(rect.left, rect.top, rect)
        val bottomRight = MarkupFit.toNormalized(rect.right, rect.bottom, rect)
        assertThat(topLeft!!.first).isWithin(0.001f).of(0f)
        assertThat(topLeft.second).isWithin(0.001f).of(0f)
        assertThat(bottomRight!!.first).isWithin(0.001f).of(1f)
        assertThat(bottomRight.second).isWithin(0.001f).of(1f)
    }
}
