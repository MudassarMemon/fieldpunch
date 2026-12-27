package com.fieldpunch.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.markup.FittedImageRect
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.MarkupBackgrounds
import com.fieldpunch.app.data.markup.MarkupCloud
import com.fieldpunch.app.data.markup.MarkupColors
import com.fieldpunch.app.data.markup.MarkupDeleteHit
import com.fieldpunch.app.data.markup.MarkupEditor
import com.fieldpunch.app.data.markup.MarkupEraser
import com.fieldpunch.app.data.markup.MarkupFit
import com.fieldpunch.app.data.markup.MarkupFonts
import com.fieldpunch.app.data.markup.MarkupGestureEnd
import com.fieldpunch.app.data.markup.MarkupGestureTracker
import com.fieldpunch.app.data.markup.MarkupHandle
import com.fieldpunch.app.data.markup.MarkupPoint
import com.fieldpunch.app.data.markup.MarkupShape
import com.fieldpunch.app.data.markup.MarkupStroke
import com.fieldpunch.app.data.markup.MarkupText
import com.fieldpunch.app.data.markup.MarkupTool
import com.fieldpunch.app.data.markup.PhotoMarkup
import com.fieldpunch.app.ui.theme.JobsiteColors
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoMarkupScreen(
    viewModel: PhotoMarkupViewModel,
    onBack: () -> Unit,
    onSessionFinished: () -> Unit,
    onSavedPhoto: () -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }
    var moving by remember { mutableStateOf(false) }
    var resizing by remember { mutableStateOf<MarkupHandle?>(null) }
    var panning by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    val freehand = remember { mutableStateListOf<MarkupPoint>() }
    val uiState = rememberUpdatedState(ui)
    val zoomState = rememberUpdatedState(zoom)
    val panXState = rememberUpdatedState(panX)
    val panYState = rememberUpdatedState(panY)
    val canvasSizeState = rememberUpdatedState(canvasSize)

    fun imageRect(): FittedImageRect {
        val image = uiState.value.image
        val size = canvasSizeState.value
        return MarkupFit.fitCenter(
            canvasWidth = size.width.coerceAtLeast(1).toFloat(),
            canvasHeight = size.height.coerceAtLeast(1).toFloat(),
            imageWidth = image?.width?.toFloat() ?: size.width.coerceAtLeast(1).toFloat(),
            imageHeight = image?.height?.toFloat() ?: size.height.coerceAtLeast(1).toFloat(),
        )
    }

    fun norm(offset: Offset): Pair<Float, Float>? {
        val size = canvasSizeState.value
        return MarkupFit.toNormalizedThroughViewport(
            x = offset.x,
            y = offset.y,
            rect = imageRect(),
            canvasWidth = size.width.coerceAtLeast(1).toFloat(),
            canvasHeight = size.height.coerceAtLeast(1).toFloat(),
            zoom = zoomState.value,
            panX = panXState.value,
            panY = panYState.value,
        )
    }

    fun unclampedNorm(offset: Offset): Pair<Float, Float>? {
        val size = canvasSizeState.value
        return MarkupFit.toNormalizedThroughViewportUnclamped(
            x = offset.x,
            y = offset.y,
            rect = imageRect(),
            canvasWidth = size.width.coerceAtLeast(1).toFloat(),
            canvasHeight = size.height.coerceAtLeast(1).toFloat(),
            zoom = zoomState.value,
            panX = panXState.value,
            panY = panYState.value,
        )
    }

    fun resetZoom() {
        zoom = 1f
        panX = 0f
        panY = 0f
    }

    fun requestLeave() {
        if (viewModel.hasUnsavedChanges()) confirmDiscard = true else onBack()
    }

    BackHandler { requestLeave() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(JobsiteColors.Canvas)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = { requestLeave() }) {
                Text("Cancel", color = JobsiteColors.OnCanvas)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { viewModel.undo() }, enabled = ui.canUndo) {
                Icon(
                    Icons.AutoMirrored.Filled.Undo,
                    contentDescription = "Undo",
                    tint = if (ui.canUndo) JobsiteColors.OnCanvas else JobsiteColors.Muted,
                )
            }
            IconButton(onClick = { viewModel.redo() }, enabled = ui.canRedo) {
                Icon(
                    Icons.AutoMirrored.Filled.Redo,
                    contentDescription = "Redo",
                    tint = if (ui.canRedo) JobsiteColors.OnCanvas else JobsiteColors.Muted,
                )
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { viewModel.clearAll() }, enabled = ui.annotations.isNotEmpty()) {
                Text(
                    "Clear all",
                    color = if (ui.annotations.isNotEmpty()) JobsiteColors.Open else JobsiteColors.Muted,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Text(
                text = "Done",
                color = JobsiteColors.OnAccent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .background(JobsiteColors.SafetyOrange, RoundedCornerShape(50))
                    .clickable {
                        viewModel.commitTextEdit()
                        viewModel.saveMarkup(if (ui.savedPhoto) onSavedPhoto else onSessionFinished)
                    }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black)
                .onSizeChanged { canvasSize = it }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val tracker = MarkupGestureTracker()
                        val currentUi = uiState.value
                        val down = awaitFirstDown(requireUnconsumed = false)
                        tracker.onDown()
                        var dragged = false
                        dragStart = down.position
                        dragCurrent = down.position
                        freehand.clear()
                        moving = false
                        resizing = null
                        panning = false
                        viewModel.beginGesture()
                        val startMapped = norm(down.position)
                        val imageWidth = currentUi.image?.width?.toFloat() ?: 1000f
                        val imageHeight = currentUi.image?.height?.toFloat() ?: 1000f
                        val canvas = canvasSizeState.value
                        val deleteTouchPx = 28.dp.toPx()
                        var deleteHit = false
                        if ((currentUi.tool == MarkupTool.SELECT || currentUi.editingTextId != null) &&
                            currentUi.selectedId != null
                        ) {
                            val selectedForDelete = currentUi.annotations.firstOrNull { it.id == currentUi.selectedId }
                            if (selectedForDelete != null &&
                                MarkupDeleteHit.hitsScreen(
                                    selectedForDelete,
                                    down.position.x,
                                    down.position.y,
                                    canvas.width.coerceAtLeast(1).toFloat(),
                                    canvas.height.coerceAtLeast(1).toFloat(),
                                    imageWidth,
                                    imageHeight,
                                    zoomState.value,
                                    panXState.value,
                                    panYState.value,
                                    deleteTouchPx,
                                )
                            ) {
                                val mappedHandle = (startMapped ?: unclampedNorm(down.position))?.let { point ->
                                    MarkupEditor.handleAt(
                                        selectedForDelete,
                                        point.first,
                                        point.second,
                                        imageWidth = imageWidth,
                                        imageHeight = imageHeight,
                                    )
                                }
                                deleteHit = !MarkupDeleteHit.nearerHandle(
                                    selectedForDelete,
                                    mappedHandle,
                                    down.position.x,
                                    down.position.y,
                                    canvas.width.coerceAtLeast(1).toFloat(),
                                    canvas.height.coerceAtLeast(1).toFloat(),
                                    imageWidth,
                                    imageHeight,
                                    zoomState.value,
                                    panXState.value,
                                    panYState.value,
                                )
                            }
                        }
                        if (startMapped != null) {
                            freehand += MarkupPoint(startMapped.first, startMapped.second)
                        }
                        val selected = currentUi.annotations.firstOrNull { it.id == currentUi.selectedId }
                        val handlePoint = startMapped ?: unclampedNorm(down.position)
                        val handle = if (!deleteHit && handlePoint != null &&
                            (currentUi.tool == MarkupTool.SELECT || currentUi.editingTextId != null)
                        ) {
                            selected?.let {
                                MarkupEditor.handleAt(
                                    it,
                                    handlePoint.first,
                                    handlePoint.second,
                                    imageWidth = imageWidth,
                                    imageHeight = imageHeight,
                                )
                            }
                        } else {
                            null
                        }
                        val hit = startMapped?.let {
                            MarkupEditor.hitTest(
                                currentUi.annotations,
                                it.first,
                                it.second,
                                imageWidth = imageWidth,
                                imageHeight = imageHeight,
                            )
                        }
                        when {
                            deleteHit -> Unit
                            currentUi.tool == MarkupTool.ERASER && startMapped != null -> {
                                viewModel.eraseAt(startMapped.first, startMapped.second)
                            }
                            handle != null && handle != MarkupHandle.BODY && handle != MarkupHandle.DELETE -> {
                                resizing = handle
                            }
                            currentUi.tool == MarkupTool.PAN -> panning = true
                            currentUi.tool == MarkupTool.DRAW -> Unit
                            (currentUi.tool == MarkupTool.SELECT || currentUi.editingTextId != null) &&
                                (handle == MarkupHandle.BODY || hit != null) -> {
                                val target = hit ?: selected
                                if (target != null) {
                                    moving = true
                                    viewModel.select(target)
                                }
                            }
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            tracker.onPointerCount(pressed.size)
                            if (MarkupGestureTracker.shouldPanAndZoom(pressed.size)) {
                                moving = false
                                resizing = null
                                panning = false
                                freehand.clear()
                                dragStart = null
                                dragCurrent = null
                                val zoomChange = event.calculateZoom()
                                val panChange = event.calculatePan()
                                zoom = (zoom * zoomChange).coerceIn(1f, 5f)
                                panX += panChange.x
                                panY += panChange.y
                                event.changes.forEach { it.consume() }
                            } else if (pressed.size == 1 && !tracker.transforming) {
                                val change = pressed.first()
                                if (change.positionChanged()) {
                                    val delta = hypot(
                                        (change.position.x - down.position.x).toDouble(),
                                        (change.position.y - down.position.y).toDouble(),
                                    )
                                    if (delta > 8.0) dragged = true
                                    dragCurrent = change.position
                                    val mapped = norm(change.position) ?: unclampedNorm(change.position)
                                    val activeHandle = resizing
                                    if (panning) {
                                        panX += change.position.x - change.previousPosition.x
                                        panY += change.position.y - change.previousPosition.y
                                    } else if (activeHandle != null && mapped != null) {
                                        viewModel.resizeSelectedHandle(activeHandle, mapped.first, mapped.second)
                                    } else if (moving && mapped != null) {
                                        val previous = norm(change.previousPosition) ?: unclampedNorm(change.previousPosition)
                                        if (previous != null) {
                                            viewModel.moveSelected(mapped.first - previous.first, mapped.second - previous.second)
                                        }
                                    } else if (currentUi.tool == MarkupTool.ERASER && mapped != null) {
                                        viewModel.eraseAt(mapped.first, mapped.second)
                                    } else if (currentUi.tool == MarkupTool.DRAW && mapped != null) {
                                        freehand += MarkupPoint(mapped.first, mapped.second)
                                    }
                                    change.consume()
                                }
                            }
                            if (pressed.isEmpty()) break
                        }
                        when (tracker.onUp()) {
                            MarkupGestureEnd.TRANSFORM -> {
                                viewModel.restoreGesture()
                                viewModel.endGesture()
                            }
                            MarkupGestureEnd.COMMIT -> {
                                val latest = uiState.value
                                if (!dragged) {
                                    val canvas = canvasSizeState.value
                                    val deleted = viewModel.deleteIfHit(
                                        down.position.x,
                                        down.position.y,
                                        canvas.width.coerceAtLeast(1).toFloat(),
                                        canvas.height.coerceAtLeast(1).toFloat(),
                                        zoomState.value,
                                        panXState.value,
                                        panYState.value,
                                        28.dp.toPx(),
                                    )
                                    if (!deleted) {
                                        val mapped = norm(down.position) ?: unclampedNorm(down.position)
                                        if (mapped != null && latest.tool != MarkupTool.ERASER) {
                                            viewModel.tapAt(mapped.first, mapped.second)
                                        }
                                    }
                                } else if (!moving && resizing == null && !panning &&
                                    (latest.tool == MarkupTool.DRAW || latest.tool == MarkupTool.SHAPES)
                                ) {
                                    val start = dragStart
                                    val end = dragCurrent
                                    if (start != null && end != null) {
                                        val startNorm = norm(start)
                                        val endNorm = norm(end)
                                        if (startNorm != null && endNorm != null) {
                                            markupFromDrag(
                                                latest.tool,
                                                latest.shape,
                                                latest.color,
                                                startNorm.first,
                                                startNorm.second,
                                                endNorm.first,
                                                endNorm.second,
                                                freehand.toList(),
                                                latest.strokeWidth,
                                            )?.let(viewModel::addAnnotation)
                                        }
                                    }
                                }
                                viewModel.endGesture()
                            }
                            MarkupGestureEnd.NONE -> viewModel.endGesture()
                        }
                        dragStart = null
                        dragCurrent = null
                        freehand.clear()
                        moving = false
                        resizing = null
                        panning = false
                    }
                },
        ) {
            val image = ui.image
            Canvas(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom
                        scaleY = zoom
                        translationX = panX
                        translationY = panY
                    },
            ) {
                val rect = MarkupFit.fitCenter(
                    canvasWidth = size.width,
                    canvasHeight = size.height,
                    imageWidth = image?.width?.toFloat() ?: size.width,
                    imageHeight = image?.height?.toFloat() ?: size.height,
                )
                if (image != null) {
                    drawImage(
                        image = image,
                        dstOffset = IntOffset(rect.left.roundToInt(), rect.top.roundToInt()),
                        dstSize = IntSize(rect.width.roundToInt().coerceAtLeast(1), rect.height.roundToInt().coerceAtLeast(1)),
                    )
                }
                drawIntoCanvas { canvas ->
                    canvas.nativeCanvas.save()
                    canvas.nativeCanvas.translate(rect.left, rect.top)
                    PhotoMarkup.draw(
                        canvas.nativeCanvas,
                        rect.width,
                        rect.height,
                        ui.annotations,
                        if (ui.tool == MarkupTool.SELECT || ui.editingTextId != null) ui.selectedId else null,
                    )
                    canvas.nativeCanvas.restore()
                }
                val start = dragStart
                val current = dragCurrent
                if (!moving && resizing == null && start != null && current != null &&
                    (ui.tool == MarkupTool.DRAW || ui.tool == MarkupTool.SHAPES)
                ) {
                    val startNorm = norm(start)
                    val endNorm = norm(current)
                    if (startNorm != null && endNorm != null) {
                        markupFromDrag(
                            ui.tool,
                            ui.shape,
                            ui.color,
                            startNorm.first,
                            startNorm.second,
                            endNorm.first,
                            endNorm.second,
                            freehand.toList(),
                            ui.strokeWidth,
                        )?.let { preview ->
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.save()
                                canvas.nativeCanvas.translate(rect.left, rect.top)
                                PhotoMarkup.draw(canvas.nativeCanvas, rect.width, rect.height, listOf(preview))
                                canvas.nativeCanvas.restore()
                            }
                        }
                    }
                }
            }
            val editing = ui.annotations.firstOrNull { it.id == ui.editingTextId } as? MarkupAnnotation.TextCallout
            if (editing != null && canvasSize.width > 0) {
                EditingTextBox(
                    annotation = editing,
                    draft = ui.textDraft,
                    canvasSize = canvasSize,
                    imageWidth = image?.width?.toFloat() ?: canvasSize.width.toFloat(),
                    imageHeight = image?.height?.toFloat() ?: canvasSize.height.toFloat(),
                    zoom = zoom,
                    panX = panX,
                    panY = panY,
                    onDraft = viewModel::updateTextDraft,
                    onMove = viewModel::moveSelected,
                )
            }
            if (zoom > 1.05f) {
                Text(
                    text = "1x / Reset zoom",
                    color = JobsiteColors.OnAccent,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(JobsiteColors.SafetyOrange, RoundedCornerShape(50))
                        .clickable { resetZoom() }
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
            if (ui.optionsOpen && ui.tool != null && ui.tool != MarkupTool.PAN &&
                (ui.tool != MarkupTool.SELECT || ui.selectedId != null)
            ) {
                ToolOptions(
                    ui = ui,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    onShape = viewModel::setShape,
                    onColor = viewModel::setColor,
                    onStroke = viewModel::setStrokeWidth,
                    onEraser = viewModel::setEraserRadius,
                    onFont = viewModel::setTextFont,
                    onTextScale = viewModel::setTextScale,
                    onBackground = viewModel::setTextBackground,
                    onBold = viewModel::toggleBold,
                    onItalic = viewModel::toggleItalic,
                    onUnderline = viewModel::toggleUnderline,
                    onEditText = viewModel::startEditingSelected,
                    onDecrease = viewModel::decreaseScale,
                    onIncrease = viewModel::increaseScale,
                )
            }
        }
        ui.error?.let {
            Text(it, color = JobsiteColors.Open, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(JobsiteColors.Card)
                .padding(horizontal = 2.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolBarItem("Select", ui.tool == MarkupTool.SELECT, { viewModel.toggleTool(MarkupTool.SELECT) }) {
                Canvas(Modifier.size(20.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.22f, size.height * 0.12f)
                        lineTo(size.width * 0.22f, size.height * 0.82f)
                        lineTo(size.width * 0.40f, size.height * 0.64f)
                        lineTo(size.width * 0.58f, size.height * 0.92f)
                        lineTo(size.width * 0.70f, size.height * 0.84f)
                        lineTo(size.width * 0.50f, size.height * 0.56f)
                        lineTo(size.width * 0.78f, size.height * 0.56f)
                        close()
                    }
                    drawPath(path, color = it)
                }
            }
            ToolBarItem("Pan", ui.tool == MarkupTool.PAN, { viewModel.toggleTool(MarkupTool.PAN) }) {
                Icon(Icons.Default.PanTool, contentDescription = "Pan", tint = it, modifier = Modifier.size(20.dp))
            }
            ToolBarItem("Draw", ui.tool == MarkupTool.DRAW, { viewModel.toggleTool(MarkupTool.DRAW) }) {
                Icon(Icons.Default.Create, contentDescription = "Draw", tint = it, modifier = Modifier.size(20.dp))
            }
            ToolBarItem("Shapes", ui.tool == MarkupTool.SHAPES, { viewModel.toggleTool(MarkupTool.SHAPES) }) {
                Canvas(Modifier.size(20.dp)) {
                    drawCircle(color = it, style = Stroke(width = 2.4.dp.toPx()))
                }
            }
            ToolBarItem("Text", ui.tool == MarkupTool.TEXT, { viewModel.toggleTool(MarkupTool.TEXT) }) {
                Icon(Icons.Default.TextFields, contentDescription = "Text", tint = it, modifier = Modifier.size(20.dp))
            }
            ToolBarItem("Eraser", ui.tool == MarkupTool.ERASER, { viewModel.toggleTool(MarkupTool.ERASER) }) {
                Canvas(Modifier.size(20.dp)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.18f, size.height * 0.62f)
                        lineTo(size.width * 0.48f, size.height * 0.22f)
                        lineTo(size.width * 0.82f, size.height * 0.48f)
                        lineTo(size.width * 0.52f, size.height * 0.88f)
                        close()
                    }
                    drawPath(path, color = it, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            containerColor = JobsiteColors.Card,
            title = { Text("Discard markup?") },
            text = { Text("Unsaved markup changes will be lost.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDiscard = false
                    onBack()
                }) { Text("Discard") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDiscard = false }) { Text("Keep editing") }
            },
        )
    }
}

@Composable
private fun EditingTextBox(
    annotation: MarkupAnnotation.TextCallout,
    draft: String,
    canvasSize: IntSize,
    imageWidth: Float,
    imageHeight: Float,
    zoom: Float,
    panX: Float,
    panY: Float,
    onDraft: (String) -> Unit,
    onMove: (Float, Float) -> Unit,
) {
    val rect = MarkupFit.fitCenter(
        canvasWidth = canvasSize.width.coerceAtLeast(1).toFloat(),
        canvasHeight = canvasSize.height.coerceAtLeast(1).toFloat(),
        imageWidth = imageWidth,
        imageHeight = imageHeight,
    )
    val bounds = MarkupText.boundsPx(annotation, rect.width, rect.height)
    val topLeftCanvas = (rect.left + bounds.left) to (rect.top + bounds.top)
    val bottomRightCanvas = (rect.left + bounds.right) to (rect.top + bounds.bottom)
    val topLeft = MarkupFit.applyViewport(
        topLeftCanvas.first,
        topLeftCanvas.second,
        canvasSize.width.toFloat(),
        canvasSize.height.toFloat(),
        zoom,
        panX,
        panY,
    )
    val bottomRight = MarkupFit.applyViewport(
        bottomRightCanvas.first,
        bottomRightCanvas.second,
        canvasSize.width.toFloat(),
        canvasSize.height.toFloat(),
        zoom,
        panX,
        panY,
    )
    val density = LocalDensity.current
    val handleInset = with(density) { 16.dp.toPx() }
    val widthDp = with(density) { (bottomRight.first - topLeft.first - handleInset * 2f).coerceAtLeast(48f).toDp() }
    val heightDp = with(density) { (bottomRight.second - topLeft.second - handleInset * 2f).coerceAtLeast(36f).toDp() }
    BasicTextField(
        value = draft,
        onValueChange = onDraft,
        textStyle = TextStyle(
            color = Color(annotation.color),
            fontSize = (MarkupText.fontSizePx(imageHeight, annotation.scale) * (rect.height / imageHeight) * zoom / density.density).sp,
            fontFamily = when (MarkupFonts.normalize(annotation.font)) {
                MarkupFonts.SERIF -> FontFamily.Serif
                MarkupFonts.MONO -> FontFamily.Monospace
                else -> FontFamily.SansSerif
            },
            fontWeight = if (annotation.bold) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (annotation.italic) FontStyle.Italic else FontStyle.Normal,
            textDecoration = if (annotation.underline) TextDecoration.Underline else TextDecoration.None,
        ),
        cursorBrush = SolidColor(JobsiteColors.SafetyOrange),
        modifier = Modifier
            .offset { IntOffset((topLeft.first + handleInset).roundToInt(), (topLeft.second + handleInset).roundToInt()) }
            .size(widthDp, heightDp)
            .background(Color(annotation.backgroundColor).copy(alpha = 0.35f), RoundedCornerShape(6.dp))
            .padding(6.dp)
            .pointerInput(annotation.id, zoom, rect.width, rect.height) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val safeZoom = zoom.coerceAtLeast(0.01f)
                    onMove(
                        dragAmount.x / safeZoom / rect.width.coerceAtLeast(1f),
                        dragAmount.y / safeZoom / rect.height.coerceAtLeast(1f),
                    )
                }
            },
    )
}

@Composable
private fun RowScope.ToolBarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val tint = if (selected) JobsiteColors.SafetyOrange else JobsiteColors.OnCanvas
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .weight(1f)
            .clickable(onClick = onClick)
            .padding(horizontal = 1.dp, vertical = 2.dp),
    ) {
        icon(tint)
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            color = tint,
            fontSize = 11.sp,
            maxLines = 1,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolOptions(
    ui: PhotoMarkupUi,
    modifier: Modifier = Modifier,
    onShape: (MarkupShape) -> Unit,
    onColor: (Int) -> Unit,
    onStroke: (Float) -> Unit,
    onEraser: (Float) -> Unit,
    onFont: (String) -> Unit,
    onTextScale: (Float) -> Unit,
    onBackground: (Int) -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onEditText: () -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
) {
    val selected = ui.annotations.firstOrNull { it.id == ui.selectedId }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(max = 240.dp)
            .background(JobsiteColors.Card.copy(alpha = 0.96f))
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Final)
                        event.changes.forEach { change ->
                            if (!change.isConsumed) change.consume()
                        }
                    }
                }
            }
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        when (ui.tool) {
            MarkupTool.DRAW -> {
                ColorRow(ui.color, onColor)
                ThicknessSlider(ui.strokeWidth, onStroke)
            }
            MarkupTool.SHAPES -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShapeIconChip(MarkupShape.CIRCLE, "Circle", ui.shape == MarkupShape.CIRCLE) { onShape(MarkupShape.CIRCLE) }
                    ShapeIconChip(MarkupShape.ARROW, "Arrow", ui.shape == MarkupShape.ARROW) { onShape(MarkupShape.ARROW) }
                    ShapeIconChip(MarkupShape.RECTANGLE, "Rectangle", ui.shape == MarkupShape.RECTANGLE) { onShape(MarkupShape.RECTANGLE) }
                    ShapeIconChip(MarkupShape.TRIANGLE, "Triangle", ui.shape == MarkupShape.TRIANGLE) { onShape(MarkupShape.TRIANGLE) }
                    ShapeIconChip(MarkupShape.CLOUD, "Cloud", ui.shape == MarkupShape.CLOUD) { onShape(MarkupShape.CLOUD) }
                }
                ColorRow(ui.color, onColor)
                ThicknessSlider(ui.strokeWidth, onStroke)
            }
            MarkupTool.TEXT -> {
                TextStyleOptions(ui, selected, onFont, onTextScale, onColor, onBold, onItalic, onUnderline, onBackground, onEditText)
            }
            MarkupTool.SELECT -> if (selected is MarkupAnnotation.TextCallout) {
                TextStyleOptions(ui, selected, onFont, onTextScale, onColor, onBold, onItalic, onUnderline, onBackground, onEditText)
            }
            MarkupTool.ERASER -> {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Size", color = JobsiteColors.Muted, modifier = Modifier.width(48.dp))
                    Slider(
                        value = ui.eraserRadius,
                        onValueChange = onEraser,
                        valueRange = MarkupEraser.MIN_RADIUS..MarkupEraser.MAX_RADIUS,
                        modifier = Modifier.weight(1f),
                        colors = SliderDefaults.colors(
                            thumbColor = JobsiteColors.SafetyOrange,
                            activeTrackColor = JobsiteColors.SafetyOrange,
                        ),
                    )
                }
            }
            MarkupTool.PAN, null -> Unit
        }
        if (selected != null && ui.tool == MarkupTool.SELECT && selected !is MarkupAnnotation.TextCallout) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDecrease) { Text("−", color = JobsiteColors.OnCanvas) }
                TextButton(onClick = onIncrease) { Text("+", color = JobsiteColors.OnCanvas) }
            }
            ColorRow(selected.color, onColor)
            ThicknessSlider(PhotoMarkup.strokeOf(selected), onStroke)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TextStyleOptions(
    ui: PhotoMarkupUi,
    selected: MarkupAnnotation?,
    onFont: (String) -> Unit,
    onTextScale: (Float) -> Unit,
    onColor: (Int) -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onBackground: (Int) -> Unit,
    onEditText: () -> Unit,
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MarkupFonts.all.forEach { (label, font) ->
            StyledChip(
                selected = ui.textFont == font,
                onClick = { onFont(font) },
                label = label,
                fontFamily = when (font) {
                    MarkupFonts.SERIF -> FontFamily.Serif
                    MarkupFonts.MONO -> FontFamily.Monospace
                    else -> FontFamily.SansSerif
                },
            )
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Size", color = JobsiteColors.Muted, modifier = Modifier.width(48.dp))
        Slider(
            value = ui.textScale,
            onValueChange = onTextScale,
            valueRange = 0.7f..2.8f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = JobsiteColors.SafetyOrange,
                activeTrackColor = JobsiteColors.SafetyOrange,
            ),
        )
        Text(
            "${MarkupText.sizePt(ui.textScale)} pt",
            color = JobsiteColors.OnCanvas,
            modifier = Modifier.width(52.dp),
        )
    }
    ColorRow(ui.color, onColor)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StyledChip(selected = ui.textBold, onClick = onBold, label = "Bold", fontWeight = FontWeight.Bold)
        StyledChip(selected = ui.textItalic, onClick = onItalic, label = "Italic", fontStyle = FontStyle.Italic)
        StyledChip(
            selected = ui.textUnderline,
            onClick = onUnderline,
            label = "Underline",
            textDecoration = TextDecoration.Underline,
        )
    }
    Text("Background", color = JobsiteColors.Muted)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MarkupBackgrounds.all.forEach { (_, color) ->
            BackgroundSwatch(color, ui.textBackground == color) { onBackground(color) }
        }
    }
    if (selected is MarkupAnnotation.TextCallout) {
        TextButton(onClick = onEditText) { Text("Edit text", color = JobsiteColors.SafetyOrange) }
    }
}

@Composable
private fun ColorRow(selected: Int, onColor: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        MarkupColors.all.forEach { (_, color) ->
            ColorSwatch(color = color, selected = selected == color) { onColor(color) }
        }
    }
}

@Composable
private fun ThicknessSlider(value: Float, onStroke: (Float) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Thickness", color = JobsiteColors.Muted, modifier = Modifier.width(84.dp))
        Slider(
            value = value,
            onValueChange = onStroke,
            valueRange = 0.003f..0.028f,
            modifier = Modifier.weight(1f),
            colors = SliderDefaults.colors(
                thumbColor = JobsiteColors.SafetyOrange,
                activeTrackColor = JobsiteColors.SafetyOrange,
            ),
        )
    }
}

@Composable
private fun ShapeIconChip(shape: MarkupShape, label: String, selected: Boolean, onClick: () -> Unit) {
    val tint = if (selected) JobsiteColors.OnAccent else JobsiteColors.OnCanvas
    Box(
        modifier = Modifier
            .size(44.dp)
            .background(if (selected) JobsiteColors.SafetyOrange else JobsiteColors.Input, RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) JobsiteColors.SafetyOrange else JobsiteColors.Hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp)) {
            val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            when (shape) {
                MarkupShape.CIRCLE -> drawCircle(color = tint, style = stroke)
                MarkupShape.RECTANGLE -> drawRect(color = tint, style = stroke)
                MarkupShape.TRIANGLE -> {
                    val path = Path().apply {
                        moveTo(size.width / 2f, size.height * 0.12f)
                        lineTo(size.width * 0.88f, size.height * 0.86f)
                        lineTo(size.width * 0.12f, size.height * 0.86f)
                        close()
                    }
                    drawPath(path, color = tint, style = stroke)
                }
                MarkupShape.ARROW -> {
                    drawLine(tint, Offset(size.width * 0.15f, size.height * 0.75f), Offset(size.width * 0.78f, size.height * 0.28f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(tint, Offset(size.width * 0.78f, size.height * 0.28f), Offset(size.width * 0.52f, size.height * 0.28f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(tint, Offset(size.width * 0.78f, size.height * 0.28f), Offset(size.width * 0.78f, size.height * 0.54f), strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                }
                MarkupShape.CLOUD -> {
                    drawCircle(tint, radius = size.minDimension * 0.22f, center = Offset(size.width * 0.34f, size.height * 0.58f), style = stroke)
                    drawCircle(tint, radius = size.minDimension * 0.26f, center = Offset(size.width * 0.58f, size.height * 0.46f), style = stroke)
                    drawCircle(tint, radius = size.minDimension * 0.18f, center = Offset(size.width * 0.74f, size.height * 0.60f), style = stroke)
                }
            }
        }
    }
}

@Composable
private fun StyledChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: String,
    fontFamily: FontFamily = FontFamily.SansSerif,
    fontWeight: FontWeight = FontWeight.Normal,
    fontStyle: FontStyle = FontStyle.Normal,
    textDecoration: TextDecoration = TextDecoration.None,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(
                label,
                fontFamily = fontFamily,
                fontWeight = fontWeight,
                fontStyle = fontStyle,
                textDecoration = textDecoration,
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            containerColor = JobsiteColors.Input,
            labelColor = JobsiteColors.OnCanvas,
            selectedContainerColor = JobsiteColors.SafetyOrange,
            selectedLabelColor = JobsiteColors.OnAccent,
        ),
    )
}

@Composable
private fun ColorSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .border(if (selected) 3.dp else 1.dp, if (selected) JobsiteColors.SafetyOrange else JobsiteColors.Hairline, CircleShape)
            .padding(4.dp)
            .background(Color(color), CircleShape)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun BackgroundSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .border(if (selected) 3.dp else 1.dp, if (selected) JobsiteColors.SafetyOrange else JobsiteColors.Hairline, CircleShape)
            .padding(4.dp)
            .background(if (color == 0) JobsiteColors.Input else Color(color), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (color == 0) Text("∅", color = JobsiteColors.OnCanvas)
    }
}
