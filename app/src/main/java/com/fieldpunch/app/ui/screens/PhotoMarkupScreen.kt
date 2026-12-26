package com.fieldpunch.app.ui.screens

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.markup.FittedImageRect
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.MarkupBackgrounds
import com.fieldpunch.app.data.markup.MarkupColors
import com.fieldpunch.app.data.markup.MarkupEditor
import com.fieldpunch.app.data.markup.MarkupFit
import com.fieldpunch.app.data.markup.MarkupPoint
import com.fieldpunch.app.data.markup.MarkupStroke
import com.fieldpunch.app.data.markup.MarkupTool
import com.fieldpunch.app.data.markup.PhotoMarkup
import com.fieldpunch.app.ui.JobsiteFilterChip
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsitePrimaryButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.theme.JobsiteColors
import kotlin.math.hypot
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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

    JobsiteScaffold(
        topBar = {
            JobsiteTopAppBar(
                title = { Text("Markup") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(12.dp),
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalArrangement = Arrangement.Center,
            ) {
                ToolIcon(Icons.Default.Create, "Pen", ui.tool == MarkupTool.FREEHAND) { viewModel.setTool(MarkupTool.FREEHAND) }
                CircleToolIcon(selected = ui.tool == MarkupTool.OVAL) { viewModel.setTool(MarkupTool.OVAL) }
                ToolIcon(Icons.Default.NorthEast, "Arrow", ui.tool == MarkupTool.ARROW) { viewModel.setTool(MarkupTool.ARROW) }
                ToolIcon(Icons.Default.TextFields, "Text", ui.tool == MarkupTool.TEXT) { viewModel.setTool(MarkupTool.TEXT) }
                ToolIcon(Icons.Default.OpenWith, "Move", ui.tool == MarkupTool.SELECT) { viewModel.setTool(MarkupTool.SELECT) }
                IconButton(onClick = { viewModel.undo() }) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo", tint = JobsiteColors.OnCanvas)
                }
                IconButton(onClick = { viewModel.clear() }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear", tint = JobsiteColors.OnCanvas)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MarkupColors.all.forEach { (_, color) ->
                    ColorSwatch(color = color, selected = ui.color == color) { viewModel.setColor(color) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Stroke", color = JobsiteColors.Muted)
                MarkupStroke.PRESETS.forEach { (label, width) ->
                    StrokePreset(
                        label = label,
                        selected = ui.strokeWidth == width,
                        thickness = width,
                        onClick = { viewModel.setStrokeWidth(width) },
                    )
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
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val currentUi = uiState.value
                            val down = awaitFirstDown(requireUnconsumed = false)
                            var transforming = false
                            var dragged = false
                            dragStart = down.position
                            dragCurrent = down.position
                            freehand.clear()
                            moving = false
                            resizing = false
                            val startMapped = norm(down.position)
                            if (startMapped != null) {
                                freehand += MarkupPoint(startMapped.first, startMapped.second)
                                val selected = currentUi.annotations.firstOrNull { it.id == currentUi.selectedId }
                                if (selected is MarkupAnnotation.Oval &&
                                    MarkupEditor.hitsResizeHandle(selected, startMapped.first, startMapped.second)
                                ) {
                                    resizing = true
                                } else {
                                    moving = selected != null && (
                                        currentUi.tool == MarkupTool.SELECT ||
                                            MarkupEditor.hits(
                                                selected,
                                                startMapped.first,
                                                startMapped.second,
                                                imageWidth = currentUi.image?.width?.toFloat() ?: 1000f,
                                                imageHeight = currentUi.image?.height?.toFloat() ?: 1000f,
                                            )
                                        )
                                }
                            }
                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.size >= 2) {
                                    transforming = true
                                    moving = false
                                    resizing = false
                                    freehand.clear()
                                    val zoomChange = event.calculateZoom()
                                    val panChange = event.calculatePan()
                                    zoom = (zoom * zoomChange).coerceIn(1f, 5f)
                                    panX += panChange.x
                                    panY += panChange.y
                                    event.changes.forEach { it.consume() }
                                } else if (pressed.size == 1 && !transforming) {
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
                                            viewModel.resizeSelectedCircle(mapped.first, mapped.second)
                                        } else if (moving && mapped != null) {
                                            val previous = norm(change.previousPosition)
                                            if (previous != null) {
                                                viewModel.moveSelected(mapped.first - previous.first, mapped.second - previous.second)
                                            }
                                        } else if (mapped != null) {
                                            freehand += MarkupPoint(mapped.first, mapped.second)
                                        }
                                        change.consume()
                                    }
                                }
                                if (pressed.isEmpty()) break
                            }
                            if (!transforming) {
                                val latest = uiState.value
                                if (!dragged) {
                                    val mapped = norm(down.position)
                                    if (mapped != null) viewModel.tapAt(mapped.first, mapped.second)
                                } else if (!moving && !resizing) {
                                    val start = dragStart
                                    val end = dragCurrent
                                    if (start != null && end != null) {
                                        val startNorm = norm(start)
                                        val endNorm = norm(end)
                                        if (startNorm != null && endNorm != null) {
                                            markupFromDrag(
                                                latest.tool,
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
                            ui.selectedId,
                        )
                        canvas.nativeCanvas.restore()
                    }
                    val start = dragStart
                    val current = dragCurrent
                    if (!moving && !resizing && start != null && current != null &&
                        ui.tool != MarkupTool.TEXT && ui.tool != MarkupTool.SELECT
                    ) {
                        val startNorm = norm(start)
                        val endNorm = norm(current)
                        if (startNorm != null && endNorm != null) {
                            markupFromDrag(
                                ui.tool,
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
            val selected = ui.annotations.firstOrNull { it.id == ui.selectedId }
            if (selected != null) {
                Spacer(Modifier.height(8.dp))
                SelectedMarkupBar(
                    selected = selected,
                    onEditText = { viewModel.startEditingSelected() },
                    onDecrease = {
                        if (selected is MarkupAnnotation.TextCallout) viewModel.decreaseScale()
                        if (selected is MarkupAnnotation.Oval) viewModel.shrinkSelectedCircle()
                    },
                    onIncrease = {
                        if (selected is MarkupAnnotation.TextCallout) viewModel.increaseScale()
                        if (selected is MarkupAnnotation.Oval) viewModel.growSelectedCircle()
                    },
                    onTextColor = viewModel::setColor,
                    onBackground = viewModel::setTextBackground,
                    onBold = viewModel::toggleBold,
                    onItalic = viewModel::toggleItalic,
                    onUnderline = viewModel::toggleUnderline,
                    onStroke = viewModel::setStrokeWidth,
                    onDelete = viewModel::deleteSelected,
                    strokeWidth = ui.strokeWidth,
                )
            }
            ui.error?.let { Text(it, color = JobsiteColors.Open) }
            Spacer(Modifier.height(8.dp))
            JobsitePrimaryButton(
                onClick = {
                    viewModel.commitTextEdit()
                    viewModel.saveMarkup(if (ui.savedPhoto) onSavedPhoto else onSessionFinished)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Done") }
        }
    }
}

@Composable
private fun ToolIcon(icon: ImageVector, label: String, selected: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(
            icon,
            contentDescription = label,
            tint = if (selected) JobsiteColors.SafetyOrange else JobsiteColors.OnCanvas,
        )
    }
}

@Composable
private fun CircleToolIcon(selected: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Canvas(Modifier.size(24.dp)) {
            drawCircle(
                color = if (selected) JobsiteColors.SafetyOrange else JobsiteColors.OnCanvas,
                style = Stroke(width = 2.5.dp.toPx()),
            )
        }
    }
}

@Composable
private fun ColorSwatch(color: Int, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .border(if (selected) 3.dp else 1.dp, if (selected) JobsiteColors.SafetyOrange else JobsiteColors.Hairline, CircleShape)
            .padding(4.dp)
            .background(Color(color), CircleShape)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun StrokePreset(label: String, selected: Boolean, thickness: Float, onClick: () -> Unit) {
    val dot = (8f + thickness * 700f).dp.coerceIn(8.dp, 22.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(onClick = onClick)) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .border(if (selected) 2.dp else 1.dp, if (selected) JobsiteColors.SafetyOrange else JobsiteColors.Hairline, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(dot)
                    .background(if (selected) JobsiteColors.SafetyOrange else JobsiteColors.OnCanvas, CircleShape),
            )
        }
        Text(label, color = if (selected) JobsiteColors.SafetyOrange else JobsiteColors.Muted)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SelectedMarkupBar(
    selected: MarkupAnnotation,
    strokeWidth: Float,
    onEditText: () -> Unit,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    onTextColor: (Int) -> Unit,
    onBackground: (Int) -> Unit,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onStroke: (Float) -> Unit,
    onDelete: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(JobsiteColors.Card, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (selected is MarkupAnnotation.TextCallout) {
                IconButton(onClick = onEditText) {
                    Icon(Icons.Default.Edit, contentDescription = "Edit text", tint = JobsiteColors.OnCanvas)
                }
            }
            if (selected is MarkupAnnotation.TextCallout || selected is MarkupAnnotation.Oval) {
                TextButton(onClick = onDecrease) { Text("−", color = JobsiteColors.OnCanvas) }
                TextButton(onClick = onIncrease) { Text("+", color = JobsiteColors.OnCanvas) }
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Close, contentDescription = "Delete markup", tint = JobsiteColors.OnCanvas)
            }
        }
        if (selected is MarkupAnnotation.TextCallout) {
            Text("Text color", color = JobsiteColors.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkupColors.all.forEach { (_, color) ->
                    ColorSwatch(color, selected.color == color) { onTextColor(color) }
                }
            }
            Text("Background", color = JobsiteColors.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkupBackgrounds.all.forEach { (label, color) ->
                    val selectedBg = selected.backgroundColor == color
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .border(if (selectedBg) 3.dp else 1.dp, if (selectedBg) JobsiteColors.SafetyOrange else JobsiteColors.Hairline, CircleShape)
                            .padding(4.dp)
                            .background(if (color == 0) JobsiteColors.Input else Color(color), CircleShape)
                            .clickable { onBackground(color) },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (color == 0) Text("∅", color = JobsiteColors.OnCanvas)
                    }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JobsiteFilterChip(selected = selected.bold, onClick = onBold, label = "Bold")
                JobsiteFilterChip(selected = selected.italic, onClick = onItalic, label = "Italic")
                JobsiteFilterChip(selected = selected.underline, onClick = onUnderline, label = "Underline")
            }
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkupStroke.PRESETS.forEach { (label, width) ->
                    JobsiteFilterChip(
                        selected = PhotoMarkup.strokeOf(selected) == width || (strokeWidth == width && PhotoMarkup.strokeOf(selected) == width),
                        onClick = { onStroke(width) },
                        label = label,
                    )
                }
            }
        }
    }
}
