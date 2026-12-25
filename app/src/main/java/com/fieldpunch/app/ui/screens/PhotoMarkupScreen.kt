package com.fieldpunch.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsitePrimaryButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.theme.JobsiteColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.markup.MarkupAnnotation
import com.fieldpunch.app.data.markup.MarkupColors
import com.fieldpunch.app.data.markup.MarkupPoint
import com.fieldpunch.app.data.markup.MarkupTool
import com.fieldpunch.app.data.markup.PhotoMarkup
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoMarkupScreen(
    viewModel: PhotoMarkupViewModel,
    onBack: () -> Unit,
    onSessionFinished: () -> Unit,
    onSavedPhoto: () -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }
    var moving by remember { mutableStateOf(false) }
    val freehand = remember { mutableStateListOf<MarkupPoint>() }

    fun norm(offset: Offset): Pair<Float, Float> {
        val w = canvasSize.width.coerceAtLeast(1).toFloat()
        val h = canvasSize.height.coerceAtLeast(1).toFloat()
        return (offset.x / w).coerceIn(0f, 1f) to (offset.y / h).coerceIn(0f, 1f)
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ToolIcon(Icons.Default.Create, "Pen", ui.tool == MarkupTool.FREEHAND) { viewModel.setTool(MarkupTool.FREEHAND) }
                ToolIcon(Icons.Default.Circle, "Circle", ui.tool == MarkupTool.OVAL) { viewModel.setTool(MarkupTool.OVAL) }
                ToolIcon(Icons.Default.NorthEast, "Arrow", ui.tool == MarkupTool.ARROW) { viewModel.setTool(MarkupTool.ARROW) }
                ToolIcon(Icons.Default.TextFields, "Text", ui.tool == MarkupTool.TEXT) { viewModel.setTool(MarkupTool.TEXT) }
                ToolIcon(Icons.Default.OpenWith, "Move", ui.tool == MarkupTool.SELECT) { viewModel.setTool(MarkupTool.SELECT) }
                IconButton(onClick = { viewModel.undo() }) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(onClick = { viewModel.clear() }) {
                    Icon(Icons.Default.Clear, contentDescription = "Clear")
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                MarkupColors.all.forEach { (_, color) ->
                    val selected = ui.color == color
                    Box(
                        modifier = Modifier
                            .size(if (selected) 36.dp else 30.dp)
                            .border(if (selected) 3.dp else 1.dp, if (selected) JobsiteColors.SafetyOrange else JobsiteColors.Hairline, CircleShape)
                            .padding(3.dp)
                            .background(Color(color), CircleShape)
                            .clickable { viewModel.setColor(color) },
                    )
                }
            }
            if (ui.editingTextId != null) {
                var textValue by remember(ui.editingTextId) { mutableStateOf(ui.textDraft) }
                AlertDialog(
                    onDismissRequest = { viewModel.cancelTextEdit() },
                    containerColor = JobsiteColors.Card,
                    title = { Text("Edit Text Box") },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            JobsiteOutlinedTextField(
                                value = textValue,
                                onValueChange = { textValue = it },
                                label = { Text("Text") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Font Size: ${(ui.textScale * 100).toInt()}%")
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    JobsitePrimaryButton(onClick = { viewModel.decreaseScale() }) { Text("A-") }
                                    JobsitePrimaryButton(onClick = { viewModel.increaseScale() }) { Text("A+") }
                                }
                            }
                        }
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
                    .pointerInput(ui.tool, ui.selectedId, ui.annotations) {
                        detectTapGestures { offset ->
                            val (x, y) = norm(offset)
                            viewModel.tapAt(x, y)
                        }
                    }
                    .pointerInput(ui.tool, ui.color, ui.selectedId) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                dragStart = offset
                                dragCurrent = offset
                                freehand.clear()
                                val (x, y) = norm(offset)
                                freehand += MarkupPoint(x, y)
                                val selected = ui.annotations.firstOrNull { it.id == ui.selectedId }
                                moving = selected != null && (
                                    ui.tool == MarkupTool.SELECT ||
                                        com.fieldpunch.app.data.markup.MarkupEditor.hits(selected, x, y)
                                    )
                            },
                            onDrag = { change, dragAmount ->
                                dragCurrent = change.position
                                if (moving) {
                                    val w = canvasSize.width.coerceAtLeast(1).toFloat()
                                    val h = canvasSize.height.coerceAtLeast(1).toFloat()
                                    viewModel.moveSelected(dragAmount.x / w, dragAmount.y / h)
                                } else {
                                    val (x, y) = norm(change.position)
                                    freehand += MarkupPoint(x, y)
                                }
                            },
                            onDragEnd = {
                                if (!moving) {
                                    val start = dragStart
                                    val end = dragCurrent
                                    if (start != null && end != null) {
                                        val (sx, sy) = norm(start)
                                        val (ex, ey) = norm(end)
                                        markupFromDrag(ui.tool, ui.color, sx, sy, ex, ey, freehand.toList())
                                            ?.let(viewModel::addAnnotation)
                                    }
                                }
                                dragStart = null
                                dragCurrent = null
                                freehand.clear()
                                moving = false
                            },
                        )
                    },
            ) {
                val image = ui.image
                Canvas(Modifier.fillMaxSize()) {
                    if (image != null) {
                        drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                    }
                    ui.annotations.forEach { annotation ->
                        drawComposeAnnotation(annotation, size.width, size.height, annotation.id == ui.selectedId)
                    }
                    val start = dragStart
                    val current = dragCurrent
                    if (!moving && start != null && current != null && ui.tool != MarkupTool.TEXT && ui.tool != MarkupTool.SELECT) {
                        val (sx, sy) = (start.x / size.width) to (start.y / size.height)
                        val (ex, ey) = (current.x / size.width) to (current.y / size.height)
                        markupFromDrag(ui.tool, ui.color, sx, sy, ex, ey, freehand.toList())
                            ?.let { drawComposeAnnotation(it, size.width, size.height, false) }
                    }
                }
                val selected = ui.annotations.firstOrNull { it.id == ui.selectedId }
                if (selected != null && canvasSize.width > 0) {
                    val rect = PhotoMarkup.selectionRect(selected, canvasSize.width.toFloat(), canvasSize.height.toFloat())
                    Row(
                        modifier = Modifier.offset {
                            IntOffset(
                                (rect.right.roundToInt() - if (selected is MarkupAnnotation.TextCallout) 160 else 40).coerceAtLeast(0),
                                (rect.top.roundToInt() - 24).coerceAtLeast(0)
                            )
                        },
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selected is MarkupAnnotation.TextCallout) {
                            IconButton(onClick = { viewModel.startEditing(selected) }) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit text", tint = Color.White)
                            }
                            IconButton(onClick = { viewModel.increaseScale() }) {
                                Icon(Icons.Default.Add, contentDescription = "Increase size", tint = Color.White)
                            }
                            IconButton(onClick = { viewModel.decreaseScale() }) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease size", tint = Color.White)
                            }
                        }
                        IconButton(onClick = { viewModel.deleteSelected() }) {
                            Icon(Icons.Default.Close, contentDescription = "Delete markup", tint = Color.White)
                        }
                    }
                }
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

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawComposeAnnotation(
    annotation: MarkupAnnotation,
    width: Float,
    height: Float,
    selected: Boolean,
) {
    val color = Color(annotation.color)
    val stroke = Stroke(width = (width / 180f).coerceAtLeast(4f), cap = StrokeCap.Round)
    when (annotation) {
        is MarkupAnnotation.Oval -> drawOval(
            color = color,
            topLeft = Offset(annotation.left * width, annotation.top * height),
            size = Size((annotation.right - annotation.left) * width, (annotation.bottom - annotation.top) * height),
            style = stroke,
        )
        is MarkupAnnotation.Arrow -> {
            val start = Offset(annotation.startX * width, annotation.startY * height)
            val end = Offset(annotation.endX * width, annotation.endY * height)
            drawLine(color, start, end, strokeWidth = stroke.width, cap = StrokeCap.Round)
            val angle = atan2((end.y - start.y).toDouble(), (end.x - start.x).toDouble())
            val head = stroke.width * 4f
            val path = Path().apply {
                moveTo(end.x, end.y)
                lineTo(
                    (end.x - head * cos(angle - Math.PI / 6)).toFloat(),
                    (end.y - head * sin(angle - Math.PI / 6)).toFloat(),
                )
                moveTo(end.x, end.y)
                lineTo(
                    (end.x - head * cos(angle + Math.PI / 6)).toFloat(),
                    (end.y - head * sin(angle + Math.PI / 6)).toFloat(),
                )
            }
            drawPath(path, color, style = stroke)
        }
        is MarkupAnnotation.Freehand -> {
            if (annotation.points.size >= 2) {
                val path = Path()
                val first = annotation.points.first()
                path.moveTo(first.x * width, first.y * height)
                annotation.points.drop(1).forEach { path.lineTo(it.x * width, it.y * height) }
                drawPath(path, color, style = stroke)
            }
        }
        is MarkupAnnotation.TextCallout -> {
            drawIntoCanvas { canvas ->
                PhotoMarkup.draw(canvas.nativeCanvas, width, height, listOf(annotation), if (selected) annotation.id else null)
            }
        }
    }
    if (selected && annotation !is MarkupAnnotation.TextCallout) {
        val rect = PhotoMarkup.selectionRect(annotation, width, height)
        drawRect(
            color = Color(0xFFFFEB3B),
            topLeft = Offset(rect.left, rect.top),
            size = Size(rect.width(), rect.height()),
            style = Stroke(width = 3f),
        )
    }
}
