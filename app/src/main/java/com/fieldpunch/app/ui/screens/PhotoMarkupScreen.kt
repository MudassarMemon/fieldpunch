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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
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
import com.fieldpunch.app.data.markup.MarkupEditor
import com.fieldpunch.app.data.markup.MarkupFit
import com.fieldpunch.app.data.markup.MarkupFonts
import com.fieldpunch.app.data.markup.MarkupGestureEnd
import com.fieldpunch.app.data.markup.MarkupGestureTracker
import com.fieldpunch.app.data.markup.MarkupPoint
import com.fieldpunch.app.data.markup.MarkupShape
import com.fieldpunch.app.data.markup.MarkupStroke
import com.fieldpunch.app.data.markup.MarkupTool
import com.fieldpunch.app.data.markup.PhotoMarkup
import com.fieldpunch.app.ui.JobsiteFilterChip
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsitePrimaryButton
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
    var resizing by remember { mutableStateOf(false) }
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
            .background(JobsiteColors.Canvas),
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
                        resizing = false
                        viewModel.beginGesture()
                        val startMapped = norm(down.position)
                        if (startMapped != null) {
                            freehand += MarkupPoint(startMapped.first, startMapped.second)
                            val selected = currentUi.annotations.firstOrNull { it.id == currentUi.selectedId }
                            if (currentUi.tool == MarkupTool.MOVE && selected != null &&
                                MarkupEditor.hitsResizeHandle(
                                    selected,
                                    startMapped.first,
                                    startMapped.second,
                                    imageWidth = currentUi.image?.width?.toFloat() ?: 1000f,
                                    imageHeight = currentUi.image?.height?.toFloat() ?: 1000f,
                                )
                            ) {
                                resizing = true
                            } else if (currentUi.tool == MarkupTool.MOVE) {
                                val hit = MarkupEditor.hitTest(
                                    currentUi.annotations,
                                    startMapped.first,
                                    startMapped.second,
                                    imageWidth = currentUi.image?.width?.toFloat() ?: 1000f,
                                    imageHeight = currentUi.image?.height?.toFloat() ?: 1000f,
                                )
                                if (hit != null) {
                                    moving = true
                                    viewModel.tapAt(startMapped.first, startMapped.second)
                                }
                            } else if (currentUi.tool == MarkupTool.ERASER) {
                                viewModel.eraseAt(startMapped.first, startMapped.second)
                            }
                        }
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            tracker.onPointerCount(pressed.size)
                            if (MarkupGestureTracker.shouldPanAndZoom(pressed.size)) {
                                moving = false
                                resizing = false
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
                                    val mapped = norm(change.position)
                                    if (resizing && mapped != null) {
                                        viewModel.resizeSelected(mapped.first, mapped.second)
                                    } else if (moving && mapped != null) {
                                        val previous = norm(change.previousPosition)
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
                                    val mapped = norm(down.position)
                                    if (mapped != null && latest.tool != MarkupTool.ERASER) {
                                        viewModel.tapAt(mapped.first, mapped.second)
                                    }
                                } else if (!moving && !resizing && latest.tool != MarkupTool.ERASER && latest.tool != MarkupTool.MOVE) {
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
                        resizing = false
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
                        if (ui.tool == MarkupTool.MOVE) ui.selectedId else null,
                    )
                    canvas.nativeCanvas.restore()
                }
                val start = dragStart
                val current = dragCurrent
                if (!moving && !resizing && start != null && current != null &&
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
        }
        if (ui.optionsOpen && ui.tool != null) {
            ToolOptions(
                ui = ui,
                onShape = viewModel::setShape,
                onColor = viewModel::setColor,
                onStroke = viewModel::setStrokeWidth,
                onFont = viewModel::setTextFont,
                onTextScale = viewModel::setTextScale,
                onBackground = viewModel::setTextBackground,
                onBold = viewModel::toggleBold,
                onItalic = viewModel::toggleItalic,
                onUnderline = viewModel::toggleUnderline,
                onEditText = viewModel::startEditingSelected,
                onDecrease = viewModel::decreaseScale,
                onIncrease = viewModel::increaseScale,
                onDelete = viewModel::deleteSelected,
            )
        }
        ui.error?.let {
            Text(it, color = JobsiteColors.Open, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(JobsiteColors.Card)
                .padding(horizontal = 8.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolBarItem("Draw", ui.tool == MarkupTool.DRAW, { viewModel.toggleTool(MarkupTool.DRAW) }) {
                Icon(Icons.Default.Create, contentDescription = "Draw", tint = it)
            }
            ToolBarItem("Shapes", ui.tool == MarkupTool.SHAPES, { viewModel.toggleTool(MarkupTool.SHAPES) }) {
                Canvas(Modifier.size(22.dp)) {
                    drawCircle(color = it, style = Stroke(width = 2.4.dp.toPx()))
                }
            }
            ToolBarItem("Text", ui.tool == MarkupTool.TEXT, { viewModel.toggleTool(MarkupTool.TEXT) }) {
                Icon(Icons.Default.TextFields, contentDescription = "Text", tint = it)
            }
            ToolBarItem("Eraser", ui.tool == MarkupTool.ERASER, { viewModel.toggleTool(MarkupTool.ERASER) }) {
                Canvas(Modifier.size(22.dp)) {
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
            ToolBarItem("Move", ui.tool == MarkupTool.MOVE, { viewModel.toggleTool(MarkupTool.MOVE) }) {
                Icon(Icons.Default.OpenWith, contentDescription = "Move", tint = it)
            }
        }
    }

    if (ui.editingTextId != null) {
        var textValue by remember(ui.editingTextId) { mutableStateOf(ui.textDraft) }
        AlertDialog(
            onDismissRequest = { viewModel.cancelTextEdit() },
            containerColor = JobsiteColors.Card,
            title = { Text("Edit text") },
            text = {
                JobsiteOutlinedTextField(
                    value = textValue,
                    onValueChange = { textValue = it },
                    label = { Text("Text") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 3,
                )
            },
            confirmButton = {
                JobsitePrimaryButton(onClick = { viewModel.commitTextEdit(textValue) }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.cancelTextEdit() }) {
                    Text("Cancel")
                }
            },
        )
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
private fun ToolBarItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    icon: @Composable (Color) -> Unit,
) {
    val tint = if (selected) JobsiteColors.SafetyOrange else JobsiteColors.OnCanvas
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        icon(tint)
        Spacer(Modifier.height(4.dp))
        Text(label, color = tint, fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolOptions(
    ui: PhotoMarkupUi,
    onShape: (MarkupShape) -> Unit,
    onColor: (Int) -> Unit,
    onStroke: (Float) -> Unit,
    onFont: (String) -> Unit,
    onTextScale: (Float) -> Unit,
    onBackground: (Int) -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onEditText: () -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onDelete: () -> Unit,
) {
    val selected = ui.annotations.firstOrNull { it.id == ui.selectedId }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(JobsiteColors.Card)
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
                    ShapeChip("Circle", ui.shape == MarkupShape.CIRCLE) { onShape(MarkupShape.CIRCLE) }
                    ShapeChip("Arrow", ui.shape == MarkupShape.ARROW) { onShape(MarkupShape.ARROW) }
                    ShapeChip("Rectangle", ui.shape == MarkupShape.RECTANGLE) { onShape(MarkupShape.RECTANGLE) }
                    ShapeChip("Triangle", ui.shape == MarkupShape.TRIANGLE) { onShape(MarkupShape.TRIANGLE) }
                    ShapeChip("Cloud", ui.shape == MarkupShape.CLOUD) { onShape(MarkupShape.CLOUD) }
                }
                ColorRow(ui.color, onColor)
                ThicknessSlider(ui.strokeWidth, onStroke)
            }
            MarkupTool.TEXT -> {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MarkupFonts.all.forEach { (label, font) ->
                        JobsiteFilterChip(selected = ui.textFont == font, onClick = { onFont(font) }, label = label)
                    }
                }
                Text("Size", color = JobsiteColors.Muted)
                Slider(
                    value = ui.textScale,
                    onValueChange = onTextScale,
                    valueRange = 0.7f..2.8f,
                    colors = SliderDefaults.colors(
                        thumbColor = JobsiteColors.SafetyOrange,
                        activeTrackColor = JobsiteColors.SafetyOrange,
                    ),
                )
                ColorRow(ui.color, onColor)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobsiteFilterChip(selected = ui.textBold, onClick = onBold, label = "Bold")
                    JobsiteFilterChip(selected = ui.textItalic, onClick = onItalic, label = "Italic")
                    JobsiteFilterChip(selected = ui.textUnderline, onClick = onUnderline, label = "Underline")
                }
                Text("Background", color = JobsiteColors.Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    MarkupBackgrounds.all.forEach { (_, color) ->
                        BackgroundSwatch(color, ui.textBackground == color) { onBackground(color) }
                    }
                }
            }
            MarkupTool.ERASER -> {
                Text("Tap or drag over markup to remove it.", color = JobsiteColors.Muted)
            }
            MarkupTool.MOVE -> {
                Text("Drag markup to move it. Use the handle to resize.", color = JobsiteColors.Muted)
                if (selected != null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onDecrease) { Text("−", color = JobsiteColors.OnCanvas) }
                        TextButton(onClick = onIncrease) { Text("+", color = JobsiteColors.OnCanvas) }
                        if (selected is MarkupAnnotation.TextCallout) {
                            TextButton(onClick = onEditText) { Text("Edit text", color = JobsiteColors.SafetyOrange) }
                        }
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = onDelete) { Text("Delete", color = JobsiteColors.Open) }
                    }
                    if (selected is MarkupAnnotation.TextCallout) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MarkupFonts.all.forEach { (label, font) ->
                                JobsiteFilterChip(selected = selected.font == font, onClick = { onFont(font) }, label = label)
                            }
                        }
                        ColorRow(selected.color, onColor)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            JobsiteFilterChip(selected = selected.bold, onClick = onBold, label = "Bold")
                            JobsiteFilterChip(selected = selected.italic, onClick = onItalic, label = "Italic")
                            JobsiteFilterChip(selected = selected.underline, onClick = onUnderline, label = "Underline")
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            MarkupBackgrounds.all.forEach { (_, color) ->
                                BackgroundSwatch(color, selected.backgroundColor == color) { onBackground(color) }
                            }
                        }
                    } else {
                        ColorRow(selected.color, onColor)
                        ThicknessSlider(PhotoMarkup.strokeOf(selected), onStroke)
                    }
                }
            }
            null -> Unit
        }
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
private fun ShapeChip(label: String, selected: Boolean, onClick: () -> Unit) {
    JobsiteFilterChip(selected = selected, onClick = onClick, label = label)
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
