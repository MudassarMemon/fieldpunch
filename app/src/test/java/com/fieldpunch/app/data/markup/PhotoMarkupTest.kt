package com.fieldpunch.app.data.markup

import android.graphics.Bitmap
import android.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoMarkupTest {
    @Test
    fun flattenDrawsOvalArrowFreehandAndCalloutOntoBitmap() {
        val source = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val annotations = listOf(
            MarkupAnnotation.Oval(MarkupColors.red, 0.2f, 0.2f, 0.8f, 0.8f),
            MarkupAnnotation.Arrow(MarkupColors.blue, 0.1f, 0.1f, 0.9f, 0.9f),
            MarkupAnnotation.Freehand(
                MarkupColors.yellow,
                listOf(MarkupPoint(0.1f, 0.5f), MarkupPoint(0.5f, 0.55f), MarkupPoint(0.9f, 0.5f)),
            ),
            MarkupAnnotation.TextCallout(MarkupColors.red, 0.15f, 0.05f, "Issue"),
        )
        val flattened = PhotoMarkup.flatten(source, annotations)
        assertThat(flattened.width).isEqualTo(200)
        assertThat(flattened.height).isEqualTo(200)
        val changed = (0 until 200).any { x ->
            (0 until 200).any { y -> flattened.getPixel(x, y) != Color.WHITE }
        }
        assertThat(changed).isTrue()
        source.recycle()
        flattened.recycle()
    }

    @Test
    fun encodeDecodeRoundTripAndJpegFlattenWritesFile() {
        val annotations = listOf(
            MarkupAnnotation.Oval(MarkupColors.red, 0.1f, 0.1f, 0.4f, 0.4f),
            MarkupAnnotation.TextCallout(MarkupColors.blue, 0.2f, 0.2f, "NW"),
        )
        val decoded = PhotoMarkup.decode(PhotoMarkup.encode(annotations))
        assertThat(decoded).hasSize(2)
        assertThat(decoded[0]).isInstanceOf(MarkupAnnotation.Oval::class.java)
        assertThat((decoded[1] as MarkupAnnotation.TextCallout).text).isEqualTo("NW")

        val dir = File(System.getProperty("java.io.tmpdir"), "fieldpunch-markup").apply { mkdirs() }
        val source = File(dir, "source.jpg")
        val dest = File(dir, "flat.jpg")
        val bitmap = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.LTGRAY)
        source.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bitmap.recycle()
        PhotoMarkup.flattenToJpeg(source, dest, annotations)
        assertThat(dest.exists()).isTrue()
        assertThat(dest.length()).isGreaterThan(0L)
        dir.deleteRecursively()
    }
}
