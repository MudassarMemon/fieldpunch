package com.fieldpunch.app.data.markup

import android.graphics.Bitmap
import android.graphics.Color
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MarkupEditorBehaviorTest {
    @Test
    fun newShapesEncodeDecodeFlattenAndStayOutlined() {
        val shapes = listOf(
            MarkupAnnotation.Oval(MarkupColors.red, 0.1f, 0.1f, 0.4f, 0.4f, id = "circle"),
            MarkupAnnotation.Arrow(MarkupColors.blue, 0.1f, 0.8f, 0.8f, 0.2f, id = "arrow"),
            MarkupAnnotation.Rect(MarkupColors.yellow, 0.5f, 0.5f, 0.9f, 0.85f, id = "rect"),
            MarkupAnnotation.Triangle(MarkupColors.orange, 0.15f, 0.55f, 0.45f, 0.9f, id = "triangle"),
            MarkupAnnotation.Cloud(MarkupColors.white, 0.55f, 0.1f, 0.92f, 0.42f, id = "cloud"),
        )
        val decoded = PhotoMarkup.decode(PhotoMarkup.encode(shapes))
        assertThat(decoded.map { it.id }).containsExactly("circle", "arrow", "rect", "triangle", "cloud").inOrder()
        assertThat(decoded[2]).isInstanceOf(MarkupAnnotation.Rect::class.java)
        assertThat(decoded[3]).isInstanceOf(MarkupAnnotation.Triangle::class.java)
        assertThat(decoded[4]).isInstanceOf(MarkupAnnotation.Cloud::class.java)
        assertThat(MarkupCloud.normalizedPoints(0.55f, 0.1f, 0.92f, 0.42f).size).isGreaterThan(16)

        val source = Bitmap.createBitmap(240, 240, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val flattened = PhotoMarkup.flatten(source, decoded)
        val painted = (0 until 240).any { x -> (0 until 240).any { y -> flattened.getPixel(x, y) != Color.WHITE } }
        assertThat(painted).isTrue()
        val interior = flattened.getPixel(168, 162)
        assertThat(interior).isEqualTo(Color.WHITE)
        source.recycle()
        flattened.recycle()
    }

    @Test
    fun existingOvalAndLegacyTextMarkupStillLoad() {
        val json = """
            [
              {"id":"old-oval","type":"oval","color":-123456,"left":0.2,"top":0.2,"right":0.5,"bottom":0.5},
              {"id":"old-text","type":"text","color":-65536,"x":0.1,"y":0.1,"text":"Legacy"}
            ]
        """.trimIndent()
        val decoded = PhotoMarkup.decode(json)
        assertThat(decoded).hasSize(2)
        assertThat(decoded[0]).isInstanceOf(MarkupAnnotation.Oval::class.java)
        val text = decoded[1] as MarkupAnnotation.TextCallout
        assertThat(text.text).isEqualTo("Legacy")
        assertThat(text.font).isEqualTo(MarkupFonts.SANS)
    }

    @Test
    fun eraserRemovesOnlyTheBrushedPartAndLeavesOtherMarkup() {
        val keep = MarkupAnnotation.Rect(MarkupColors.blue, 0.7f, 0.7f, 0.9f, 0.9f, id = "keep")
        val drawing = MarkupAnnotation.Freehand(
            MarkupColors.red,
            listOf(MarkupPoint(0.1f, 0.1f), MarkupPoint(0.3f, 0.12f), MarkupPoint(0.35f, 0.3f)),
            id = "erase",
        )
        val afterTap = MarkupEditor.eraseAt(listOf(drawing, keep), 0.3f, 0.12f, radius = 0.03f)
        assertThat(afterTap.map { it.id }).containsExactly("erase", "keep").inOrder()
        val erased = afterTap.first { it.id == "erase" } as MarkupAnnotation.Freehand
        assertThat(erased.erasures).isNotEmpty()
        assertThat((afterTap.first { it.id == "keep" } as MarkupAnnotation.Rect).erasures).isEmpty()

        val afterMiss = MarkupEditor.eraseAt(listOf(drawing, keep), 0.95f, 0.05f)
        assertThat(afterMiss.map { it.id }).containsExactly("erase", "keep")
        assertThat((afterMiss.first() as MarkupAnnotation.Freehand).erasures).isEmpty()
    }

    @Test
    fun partialErasePersistsMovesResizesAndShowsInTheFlattenedImage() {
        val line = MarkupAnnotation.Freehand(
            MarkupColors.red,
            listOf(MarkupPoint(0.1f, 0.5f), MarkupPoint(0.9f, 0.5f)),
            strokeWidth = 0.02f,
            id = "line",
        )
        val erased = MarkupEditor.eraseAt(listOf(line), 0.5f, 0.5f, radius = 0.06f).single() as MarkupAnnotation.Freehand
        assertThat(erased.erasures).hasSize(1)

        val decoded = PhotoMarkup.decode(PhotoMarkup.encode(listOf(erased))).single() as MarkupAnnotation.Freehand
        assertThat(decoded.erasures).hasSize(1)
        assertThat(decoded.erasures.first().x).isWithin(0.0001f).of(0.5f)

        val moved = MarkupEditor.move(decoded, 0.1f, 0.05f) as MarkupAnnotation.Freehand
        assertThat(moved.erasures.first().x).isWithin(0.0001f).of(0.6f)
        assertThat(moved.erasures.first().y).isWithin(0.0001f).of(0.55f)

        val resized = MarkupEditor.resize(moved, 1.0f, 0.8f) as MarkupAnnotation.Freehand
        assertThat(resized.erasures).hasSize(1)
        assertThat(resized.erasures.first().x).isGreaterThan(moved.erasures.first().x)

        val source = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888)
        source.eraseColor(Color.WHITE)
        val intact = PhotoMarkup.flatten(source, listOf(line))
        val punched = PhotoMarkup.flatten(source, listOf(erased))
        assertThat(intact.getPixel(100, 100)).isNotEqualTo(Color.WHITE)
        assertThat(punched.getPixel(100, 100)).isEqualTo(Color.WHITE)
        assertThat(punched.getPixel(30, 100)).isNotEqualTo(Color.WHITE)
        source.recycle()
        intact.recycle()
        punched.recycle()
    }

    @Test
    fun textBrushEraseKeepsTheBoxAndIsUndoable() {
        val history = MarkupHistory()
        val text = MarkupAnnotation.TextCallout(MarkupColors.white, 0.1f, 0.1f, "Rework flashing", id = "note")
        history.reset(listOf(text))
        val erased = MarkupEditor.eraseAt(listOf(text), 0.18f, 0.14f, radius = 0.04f)
        history.commit(erased)
        val callout = erased.single() as MarkupAnnotation.TextCallout
        assertThat(callout.text).isEqualTo("Rework flashing")
        assertThat(callout.erasures).isNotEmpty()
        assertThat(history.undo()!!.single().let { (it as MarkupAnnotation.TextCallout).erasures }).isEmpty()
    }

    @Test
    fun selectionWorksWithoutAMoveToolAndPanIsFirst() {
        assertThat(MarkupTool.entries.map { it.name }).containsExactly("PAN", "DRAW", "SHAPES", "TEXT", "ERASER").inOrder()
        assertThat(MarkupTools.toggle(MarkupTool.DRAW, true, MarkupTool.DRAW)).isEqualTo(MarkupTool.DRAW to false)
        assertThat(MarkupTools.toggle(MarkupTool.DRAW, false, MarkupTool.DRAW)).isEqualTo(MarkupTool.DRAW to true)

        assertThat(MarkupInteraction.action(null, "a", null, null, dragged = false)).isEqualTo(MarkupAction.SELECT)
        assertThat(MarkupInteraction.action(null, null, "a", null, dragged = false)).isEqualTo(MarkupAction.DESELECT)
        assertThat(MarkupInteraction.action(MarkupTool.DRAW, "a", null, null, dragged = true)).isEqualTo(MarkupAction.DRAW)
        assertThat(MarkupInteraction.action(MarkupTool.DRAW, "a", null, null, dragged = false)).isEqualTo(MarkupAction.SELECT)
        assertThat(MarkupInteraction.action(MarkupTool.SHAPES, "a", "a", MarkupHandle.BODY, dragged = true)).isEqualTo(MarkupAction.MOVE)
        assertThat(MarkupInteraction.action(MarkupTool.SHAPES, null, null, null, dragged = true)).isEqualTo(MarkupAction.PLACE_SHAPE)
        assertThat(MarkupInteraction.action(MarkupTool.TEXT, "t", "t", MarkupHandle.BODY, dragged = false)).isEqualTo(MarkupAction.EDIT_TEXT)
        assertThat(MarkupInteraction.action(MarkupTool.ERASER, "a", "a", null, dragged = true)).isEqualTo(MarkupAction.ERASE)
        assertThat(MarkupInteraction.action(MarkupTool.PAN, "a", null, null, dragged = true)).isEqualTo(MarkupAction.PAN)
        assertThat(MarkupInteraction.action(MarkupTool.PAN, "a", null, null, dragged = false)).isEqualTo(MarkupAction.SELECT)
        assertThat(MarkupInteraction.action(null, "a", "a", MarkupHandle.DELETE, dragged = false)).isEqualTo(MarkupAction.DELETE)
    }

    @Test
    fun selectedMarkupExposesResizeHandlesArrowEndsAndDelete() {
        val rect = MarkupAnnotation.Rect(MarkupColors.yellow, 0.2f, 0.2f, 0.5f, 0.5f, id = "rect")
        assertThat(MarkupEditor.handleAt(rect, 0.5f, 0.5f)).isEqualTo(MarkupHandle.BOTTOM_RIGHT)
        assertThat(MarkupEditor.handleAt(rect, 0.2f, 0.2f)).isEqualTo(MarkupHandle.TOP_LEFT)
        assertThat(MarkupEditor.handleAt(rect, 0.5f, 0.137f)).isEqualTo(MarkupHandle.DELETE)

        val resized = MarkupEditor.resizeHandle(rect, MarkupHandle.BOTTOM_RIGHT, 0.8f, 0.7f) as MarkupAnnotation.Rect
        assertThat(resized.right).isWithin(0.0001f).of(0.8f)
        assertThat(resized.bottom).isWithin(0.0001f).of(0.7f)

        val arrow = MarkupAnnotation.Arrow(MarkupColors.blue, 0.1f, 0.8f, 0.7f, 0.2f, id = "arrow")
        assertThat(MarkupEditor.handleAt(arrow, 0.1f, 0.8f)).isEqualTo(MarkupHandle.START)
        assertThat(MarkupEditor.handleAt(arrow, 0.7f, 0.2f)).isEqualTo(MarkupHandle.END)
        val movedEnd = MarkupEditor.resizeHandle(arrow, MarkupHandle.END, 0.9f, 0.3f) as MarkupAnnotation.Arrow
        assertThat(movedEnd.endX).isWithin(0.0001f).of(0.9f)
        assertThat(movedEnd.startX).isWithin(0.0001f).of(0.1f)
    }

    @Test
    fun textBoxFitsTypedTextWrapsAndReflowsWhenWidthChanges() {
        val short = MarkupAnnotation.TextCallout(MarkupColors.white, 0.1f, 0.1f, "Hi", id = "short")
        val longer = short.copy(text = "Longer note", id = "longer")
        val shortBounds = MarkupText.boundsPx(short, 400f, 400f)
        val longerBounds = MarkupText.boundsPx(longer, 400f, 400f)
        assertThat(longerBounds.width()).isGreaterThan(shortBounds.width())

        val wrapping = MarkupAnnotation.TextCallout(
            MarkupColors.white,
            0.1f,
            0.1f,
            "Replace damaged closer and realign the door hardware before inspection",
            id = "wrap",
        )
        assertThat(MarkupText.layout(wrapping, 320f, 480f).lineCount).isGreaterThan(1)

        val narrow = wrapping.copy(boxWidth = 0.28f)
        val wide = wrapping.copy(boxWidth = 0.62f)
        assertThat(MarkupText.layout(narrow, 400f, 400f).lineCount)
            .isGreaterThan(MarkupText.layout(wide, 400f, 400f).lineCount)
        assertThat(MarkupText.boundsPx(narrow, 400f, 400f).width())
            .isLessThan(MarkupText.boundsPx(wide, 400f, 400f).width())
        assertThat(MarkupText.sizePt(1.0f)).isEqualTo(16)
        assertThat(MarkupText.sizePt(1.5f)).isEqualTo(24)
    }

    @Test
    fun moveResizeAndDeleteWorkForDrawingsShapesAndText() {
        val drawing = MarkupAnnotation.Freehand(
            MarkupColors.red,
            listOf(MarkupPoint(0.1f, 0.1f), MarkupPoint(0.2f, 0.2f)),
            id = "draw",
        )
        val moved = MarkupEditor.move(drawing, 0.1f, 0.05f) as MarkupAnnotation.Freehand
        assertThat(moved.points.first().x).isWithin(0.0001f).of(0.2f)
        assertThat(moved.points.first().y).isWithin(0.0001f).of(0.15f)

        val rect = MarkupAnnotation.Rect(MarkupColors.yellow, 0.2f, 0.2f, 0.4f, 0.4f, id = "rect")
        val resized = MarkupEditor.resize(rect, 0.7f, 0.65f) as MarkupAnnotation.Rect
        assertThat(resized.right).isWithin(0.0001f).of(0.7f)
        assertThat(resized.bottom).isWithin(0.0001f).of(0.65f)
        assertThat(MarkupEditor.hitsResizeHandle(resized, 0.7f, 0.65f)).isTrue()

        val remaining = MarkupEditor.delete(listOf(moved, resized), "draw")
        assertThat(remaining.map { it.id }).containsExactly("rect")
    }

    @Test
    fun undoRedoAndClearAllCoverEdits() {
        val history = MarkupHistory()
        val first = MarkupAnnotation.Oval(MarkupColors.red, 0.1f, 0.1f, 0.3f, 0.3f, id = "a")
        val second = MarkupAnnotation.Rect(MarkupColors.blue, 0.4f, 0.4f, 0.6f, 0.6f, id = "b")
        history.commit(listOf(first))
        history.commit(listOf(first, second))
        assertThat(history.canUndo).isTrue()
        assertThat(history.undo()!!.map { it.id }).containsExactly("a")
        assertThat(history.redo()!!.map { it.id }).containsExactly("a", "b").inOrder()
        history.clearAll()
        assertThat(history.current).isEmpty()
        assertThat(history.undo()).isNotNull()
        assertThat(history.current.map { it.id }).containsExactly("a", "b").inOrder()
    }

    @Test
    fun textStylingPersistsFontSizeColorAndBackground() {
        val styled = MarkupAnnotation.TextCallout(
            color = MarkupColors.yellow,
            x = 0.1f,
            y = 0.1f,
            text = "Rework flashing",
            scale = 1.55f,
            backgroundColor = MarkupBackgrounds.NONE,
            bold = true,
            italic = true,
            underline = true,
            font = MarkupFonts.SERIF,
        )
        val decoded = PhotoMarkup.decode(PhotoMarkup.encode(listOf(styled))).single() as MarkupAnnotation.TextCallout
        assertThat(decoded.font).isEqualTo(MarkupFonts.SERIF)
        assertThat(decoded.scale).isEqualTo(1.55f)
        assertThat(decoded.color).isEqualTo(MarkupColors.yellow)
        assertThat(decoded.backgroundColor).isEqualTo(MarkupBackgrounds.NONE)
        assertThat(decoded.bold).isTrue()
        assertThat(decoded.italic).isTrue()
        assertThat(decoded.underline).isTrue()
        assertThat(MarkupText.paint(decoded, 400f).typeface).isNotNull()
        assertThat(MarkupFonts.typeface(MarkupFonts.MONO, bold = false, italic = false).isBold).isFalse()
        assertThat(MarkupText.fontSizePx(400f, 1.55f)).isGreaterThan(MarkupText.fontSizePx(400f, 0.7f))
    }

    @Test
    fun secondFingerDiscardsInProgressStrokeOrShape() {
        val tracker = MarkupGestureTracker()
        tracker.onDown()
        tracker.onPointerCount(1)
        tracker.onPointerCount(2)
        assertThat(tracker.transforming).isTrue()
        assertThat(MarkupGestureTracker.shouldPanAndZoom(2)).isTrue()
        assertThat(MarkupGestureTracker.shouldDiscardInProgressMark(true)).isTrue()
        assertThat(tracker.onUp()).isEqualTo(MarkupGestureEnd.TRANSFORM)

        tracker.onDown()
        tracker.onPointerCount(1)
        assertThat(tracker.onUp()).isEqualTo(MarkupGestureEnd.COMMIT)
    }
}
