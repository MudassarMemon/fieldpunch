package com.fieldpunch.app.export.pdf

import android.graphics.RectF
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PdfThumbFitTest {
    @Test
    fun portraitThumbnailLetterboxesInsideLandscapeSlot() {
        val dest = RectF(10f, 20f, 170f, 130f)
        val fitted = PdfThumbFit.fitCenter(900f, 1600f, dest)
        assertThat(fitted.height()).isWithin(0.01f).of(110f)
        assertThat(fitted.width()).isWithin(0.05f).of(61.875f)
        assertThat(fitted.top).isWithin(0.01f).of(20f)
        assertThat(fitted.left).isGreaterThan(dest.left)
        assertThat(fitted.right).isLessThan(dest.right)
        assertThat(fitted.width() / fitted.height()).isWithin(0.001f).of(900f / 1600f)
    }
}
