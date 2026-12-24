package com.fieldpunch.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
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
import kotlin.math.sin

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
    var dragStart by remember { mutableStateOf<Offset?>(null) }
    var dragCurrent by remember { mutableStateOf<Offset?>(null) }
    val freehand = remember { mutableStateListOf<MarkupPoint>() }

    fun norm(offset: Offset): Pair<Float, Float> {
        val w = canvasSize.width.coerceAtLeast(1).toFloat()
        val h = canvasSize.height.coerceAtLeast(1).toFloat()
        return (offset.x / w).coerceIn(0f, 1f) to (offset.y / h).coerceIn(0f, 1f)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (ui.savedPhoto) "Mark up photo"
                        else "Markup ${ui.sessionIndex + 1} of ${ui.sessionCount.coerceAtLeast(1)}",
                    )
                },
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkupTool.entries.forEach { tool ->
                    FilterChip(
                        selected = ui.tool == tool,
                        onClick = { viewModel.setTool(tool) },
                        label = {
                            Text(
                                when (tool) {
                                    MarkupTool.OVAL -> "Circle / Oval"
                                    MarkupTool.ARROW -> "Arrow"
                                    MarkupTool.FREEHAND -> "Freehand"
                                    MarkupTool.TEXT -> "Text callout"
                                },
                            )
                        },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MarkupColors.all.forEach { (label, color) ->
                    FilterChip(
                        selected = ui.color == color,
                        onClick = { viewModel.setColor(color) },
                        label = { Text(label) },
                    )
                }
                FilterChip(selected = false, onClick = { viewModel.undo() }, label = { Text("Undo") })
                FilterChip(selected = false, onClick = { viewModel.clear() }, label = { Text("Clear") })
            }
            if (ui.tool == MarkupTool.TEXT) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = ui.textDraft,
                    onValueChange = viewModel::setTextDraft,
                    label = { Text("Callout text") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black)
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(ui.tool, ui.color) {
                        if (ui.tool == MarkupTool.TEXT) {
                            detectTapGestures { offset ->
                                val (x, y) = norm(offset)
                                viewModel.addTextAt(x, y)
                            }
                        } else {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    dragStart = offset
                                    dragCurrent = offset
                                    freehand.clear()
                                    val (x, y) = norm(offset)
                                    freehand += MarkupPoint(x, y)
                                },
                                onDrag = { change, _ ->
                                    dragCurrent = change.position
                                    val (x, y) = norm(change.position)
                                    freehand += MarkupPoint(x, y)
                                },
                                onDragEnd = {
                                    val start = dragStart
                                    val end = dragCurrent
                                    if (start != null && end != null) {
                                        val (sx, sy) = norm(start)
                                        val (ex, ey) = norm(end)
                                        markupFromDrag(ui.tool, ui.color, sx, sy, ex, ey, freehand.toList())
                                            ?.let(viewModel::addAnnotation)
                                    }
                                    dragStart = null
                                    dragCurrent = null
                                    freehand.clear()
                                },
                            )
                        }
                    },
            ) {
                val image = ui.image
                Canvas(Modifier.fillMaxSize()) {
                    if (image != null) {
                        drawImage(image, dstSize = IntSize(size.width.toInt(), size.height.toInt()))
                    }
                    ui.annotations.forEach { annotation ->
                        drawComposeAnnotation(annotation, size.width, size.height)
                    }
                    val start = dragStart
                    val current = dragCurrent
                    if (start != null && current != null && ui.tool != MarkupTool.TEXT) {
                        val (sx, sy) = (start.x / size.width) to (start.y / size.height)
                        val (ex, ey) = (current.x / size.width) to (current.y / size.height)
                        markupFromDrag(ui.tool, ui.color, sx, sy, ex, ey, freehand.toList())
                            ?.let { drawComposeAnnotation(it, size.width, size.height) }
                    }
                }
            }
            ui.error?.let { Text(it, color = Color.Red) }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { viewModel.saveMarkup(onSessionFinished, onSavedPhoto) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (ui.savedPhoto) "Save markup" else "Save markup and continue") }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { viewModel.skipMarkup(onSessionFinished, onSavedPhoto) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Skip markup") }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawComposeAnnotation(
    annotation: MarkupAnnotation,
    width: Float,
    height: Float,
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
                PhotoMarkup.draw(canvas.nativeCanvas, width, height, listOf(annotation))
            }
        }
    }
}
