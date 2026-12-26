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
        assertThat(decoded[0].id).isEqualTo(annotations[0].id)
        assertThat(decoded[1].id).isEqualTo(annotations[1].id)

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

    @Test
    fun hitTestMoveDeleteAndFlattenKeepObjectMarkupConsistent() {
        val oval = MarkupAnnotation.Oval(MarkupColors.red, 0.2f, 0.2f, 0.5f, 0.5f, id = "oval-1")
        val text = MarkupAnnotation.TextCallout(MarkupColors.blue, 0.6f, 0.1f, "Issue", id = "text-1")
        val annotations = listOf(oval, text)

        assertThat(MarkupEditor.hitTest(annotations, 0.35f, 0.35f)?.id).isEqualTo("oval-1")
        assertThat(MarkupEditor.hitTest(annotations, 0.62f, 0.12f)?.id).isEqualTo("text-1")
        assertThat(MarkupEditor.hitTest(annotations, 0.95f, 0.95f)).isNull()

        val moved = MarkupEditor.move(oval, 0.1f, 0.05f) as MarkupAnnotation.Oval
        assertThat(moved.left).isWithin(0.0001f).of(0.3f)
        assertThat(moved.top).isWithin(0.0001f).of(0.25f)
        assertThat(moved.id).isEqualTo("oval-1")

        val remaining = MarkupEditor.delete(annotations, "oval-1")
        assertThat(remaining.map { it.id }).containsExactly("text-1")

        val source = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val flattened = PhotoMarkup.flatten(source, remaining)
        val changed = (0 until 200).any { x ->
            (0 until 200).any { y -> flattened.getPixel(x, y) != Color.WHITE }
        }
        assertThat(changed).isTrue()
        source.recycle()
        flattened.recycle()
    }

    @Test
    fun textMarkupScalesFontColorBackgroundAndWrapsWithoutClipping() {
        val small = MarkupAnnotation.TextCallout(
            color = MarkupColors.white,
            x = 0.08f,
            y = 0.08f,
            text = "Short",
            scale = 0.7f,
        )
        val large = small.copy(scale = 2.3f, id = "large")
        val smallBounds = MarkupText.boundsPx(small, 400f, 400f)
        val largeBounds = MarkupText.boundsPx(large, 400f, 400f)
        assertThat(largeBounds.height()).isGreaterThan(smallBounds.height() * 1.6f)
        assertThat(MarkupText.fontSizePx(400f, 2.3f)).isGreaterThan(MarkupText.fontSizePx(400f, 0.7f) * 2f)

        val wrapped = MarkupAnnotation.TextCallout(
            color = MarkupColors.yellow,
            x = 0.1f,
            y = 0.1f,
            text = "Replace damaged closer and realign the door hardware before inspection",
            scale = 1.25f,
            backgroundColor = MarkupBackgrounds.black,
            italic = true,
            underline = true,
        )
        val wrappedLayout = MarkupText.layout(wrapped, 320f, 480f)
        assertThat(wrappedLayout.lineCount).isGreaterThan(1)
        val wrappedBounds = MarkupText.boundsPx(wrapped, 320f, 480f)
        assertThat(wrappedBounds.right).isAtMost(320.1f)
        assertThat(wrappedBounds.bottom).isAtMost(480.1f)
        assertThat(wrappedBounds.height()).isGreaterThan(MarkupText.fontSizePx(480f, 1.25f) * 1.8f)

        val source = Bitmap.createBitmap(320, 480, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val flattened = PhotoMarkup.flatten(source, listOf(wrapped))
        val painted = (0 until 320).any { x ->
            (0 until 480).any { y -> flattened.getPixel(x, y) != Color.WHITE }
        }
        assertThat(painted).isTrue()
        source.recycle()
        flattened.recycle()

        val encoded = PhotoMarkup.decode(PhotoMarkup.encode(listOf(wrapped))).single() as MarkupAnnotation.TextCallout
        assertThat(encoded.color).isEqualTo(MarkupColors.yellow)
        assertThat(encoded.backgroundColor).isEqualTo(MarkupBackgrounds.black)
        assertThat(encoded.italic).isTrue()
        assertThat(encoded.underline).isTrue()
        assertThat(encoded.scale).isEqualTo(1.25f)
    }

    @Test
    fun circleResizeAndStrokeThicknessPersistThroughEncodeDecode() {
        val oval = MarkupAnnotation.Oval(
            color = MarkupColors.red,
            left = 0.2f,
            top = 0.2f,
            right = 0.4f,
            bottom = 0.4f,
            strokeWidth = MarkupStroke.PRESETS.last().second,
            id = "circle-1",
        )
        val resized = MarkupEditor.resizeOval(oval, 0.7f, 0.65f)
        assertThat(resized.right).isWithin(0.0001f).of(0.7f)
        assertThat(resized.bottom).isWithin(0.0001f).of(0.65f)
        assertThat(resized.strokeWidth).isEqualTo(MarkupStroke.PRESETS.last().second)

        val grown = MarkupEditor.scaleOval(resized, 1.15f)
        assertThat(grown.right - grown.left).isGreaterThan(resized.right - resized.left)

        val decoded = PhotoMarkup.decode(PhotoMarkup.encode(listOf(grown))).single() as MarkupAnnotation.Oval
        assertThat(decoded.strokeWidth).isWithin(0.0001f).of(MarkupStroke.PRESETS.last().second)
        assertThat(decoded.right).isWithin(0.0001f).of(grown.right)
        assertThat(decoded.bottom).isWithin(0.0001f).of(grown.bottom)
        assertThat(MarkupEditor.hitsResizeHandle(decoded, decoded.right, decoded.bottom)).isTrue()
    }
}
