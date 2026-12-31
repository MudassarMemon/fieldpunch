package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NorthEast
import androidx.compose.material.icons.filled.OpenWith
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.markup.DEFAULT_ERASER_RADIUS
import com.example.markup.DEFAULT_STROKE_WIDTH
import com.example.markup.MARKUP_BACKGROUNDS
import com.example.markup.MARKUP_COLORS
import com.example.markup.MAX_ERASER_RADIUS
import com.example.markup.MIN_ERASER_RADIUS
import com.example.markup.MarkupAnnotation
import com.example.markup.MarkupFontFamily
import com.example.markup.MarkupHandle
import com.example.markup.MarkupPoint
import com.example.markup.MarkupShape
import com.example.markup.MarkupTool
import com.example.markup.createMarkupId
import com.example.markup.decodeMarkup
import com.example.markup.drawAnnotationsOnAndroidCanvas
import com.example.markup.encodeMarkup
import com.example.markup.eraseAtPoint
import com.example.markup.handleAtPoint
import com.example.markup.hitTestList
import com.example.markup.moveAnnotation
import com.example.markup.parseColorHex
import com.example.markup.resizeAnnotationHandle
import com.example.ui.components.JobsiteFilterChip
import com.example.ui.components.JobsiteInput
import com.example.ui.components.JobsiteTopBar
import com.example.ui.theme.LocalJobsiteColors
import com.example.ui.theme.SafetyOrange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoMarkupScreen(
    originalPath: String,
    initialMarkupJson: String,
    onBack: () -> Unit,
    onSave: (List<MarkupAnnotation>) -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalJobsiteColors.current

    val initialList = remember(initialMarkupJson) { decodeMarkup(initialMarkupJson) }
    var annotations by remember(initialMarkupJson) { mutableStateOf(initialList) }
    var previewAnn by remember { mutableStateOf<MarkupAnnotation?>(null) }
    var undoStack by remember { mutableStateOf<List<List<MarkupAnnotation>>>(emptyList()) }
    var redoStack by remember { mutableStateOf<List<List<MarkupAnnotation>>>(emptyList()) }

    var tool by remember { mutableStateOf(MarkupTool.DRAW) }
    var shape by remember { mutableStateOf(MarkupShape.CIRCLE) }
    var colorHex by remember { mutableStateOf("#E53935") }
    var strokeWidth by remember { mutableFloatStateOf(DEFAULT_STROKE_WIDTH) }
    var eraserRadius by remember { mutableFloatStateOf(DEFAULT_ERASER_RADIUS) }

    var textFont by remember { mutableStateOf(MarkupFontFamily.HAND) }
    var textBgHex by remember { mutableStateOf("#CC111317") }
    var textBold by remember { mutableStateOf(false) }
    var textItalic by remember { mutableStateOf(false) }
    var textUnderline by remember { mutableStateOf(false) }
    var textScale by remember { mutableFloatStateOf(1f) }

    var selectedId by remember { mutableStateOf<String?>(null) }
    var pendingTextPoint by remember { mutableStateOf<MarkupPoint?>(null) }
    var editingTextId by remember { mutableStateOf<String?>(null) }
    var textDraft by remember { mutableStateOf("") }

    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(originalPath) {
        bitmap = withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(originalPath) }.getOrNull()
        }
    }

    val isDirty = remember(annotations, initialList) {
        encodeMarkup(annotations) != encodeMarkup(initialList)
    }

    fun pushUndo(snapshot: List<MarkupAnnotation>) {
        undoStack = (undoStack + listOf(snapshot)).takeLast(40)
        redoStack = emptyList()
    }

    fun handleUndo() {
        if (undoStack.isEmpty()) return
        redoStack = redoStack + listOf(annotations)
        annotations = undoStack.last()
        undoStack = undoStack.dropLast(1)
        selectedId = null
    }

    fun handleRedo() {
        if (redoStack.isEmpty()) return
        undoStack = undoStack + listOf(annotations)
        annotations = redoStack.last()
        redoStack = redoStack.dropLast(1)
        selectedId = null
    }

    fun requestBack() {
        if (isDirty) confirmDiscard = true else onBack()
    }

    BackHandler(onBack = ::requestBack)

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            JobsiteTopBar(
                title = { Text("Mark up photo", maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = ::requestBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                actions = {
                    IconButton(onClick = ::handleUndo, enabled = undoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = stringResource(R.string.action_undo))
                    }
                    IconButton(onClick = ::handleRedo, enabled = redoStack.isNotEmpty()) {
                        Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = stringResource(R.string.action_redo))
                    }
                    IconButton(onClick = { confirmClear = true }, enabled = annotations.isNotEmpty()) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = "Clear all")
                    }
                    IconButton(
                        onClick = { onSave(annotations) },
                        modifier = Modifier.testTag("markup_save_button"),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = stringResource(R.string.action_save), tint = SafetyOrange)
                    }
                },
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF15181F))
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Tool options strip
                when (tool) {
                    MarkupTool.SHAPES -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MarkupShape.entries.forEach { sh ->
                                JobsiteFilterChip(
                                    label = sh.label,
                                    selected = shape == sh,
                                    onClick = { shape = sh },
                                )
                            }
                        }
                    }
                    MarkupTool.ERASER -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Eraser", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            Spacer(Modifier.width(8.dp))
                            Slider(
                                value = eraserRadius,
                                onValueChange = { eraserRadius = it },
                                valueRange = MIN_ERASER_RADIUS..MAX_ERASER_RADIUS,
                                colors = SliderDefaults.colors(thumbColor = SafetyOrange, activeTrackColor = SafetyOrange),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    MarkupTool.PAN -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { zoom = (zoom - 0.35f).coerceAtLeast(1f); if (zoom <= 1f) pan = Offset.Zero }) {
                                Icon(Icons.Default.ZoomOut, contentDescription = "Zoom out", tint = Color.White)
                            }
                            Text("${(zoom * 100).roundToInt()}%", color = Color.White, style = MaterialTheme.typography.labelMedium)
                            IconButton(onClick = { zoom = (zoom + 0.35f).coerceAtMost(4f) }) {
                                Icon(Icons.Default.ZoomIn, contentDescription = "Zoom in", tint = Color.White)
                            }
                            TextButton(onClick = { zoom = 1f; pan = Offset.Zero }) {
                                Text("Reset", color = SafetyOrange)
                            }
                        }
                    }
                    MarkupTool.TEXT -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            MarkupFontFamily.entries.forEach { f ->
                                JobsiteFilterChip(label = f.label, selected = textFont == f, onClick = { textFont = f })
                            }
                            JobsiteFilterChip(label = "B", selected = textBold, onClick = { textBold = !textBold })
                            JobsiteFilterChip(label = "I", selected = textItalic, onClick = { textItalic = !textItalic })
                            JobsiteFilterChip(label = "U", selected = textUnderline, onClick = { textUnderline = !textUnderline })
                        }
                    }
                    else -> Unit
                }

                // Color swatches + stroke slider (for Draw, Shapes, Text)
                if (tool == MarkupTool.DRAW || tool == MarkupTool.SHAPES || tool == MarkupTool.TEXT) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MARKUP_COLORS.forEach { (label, hex) ->
                            val isSel = colorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color(parseColorHex(hex)))
                                    .border(
                                        width = if (isSel) 3.dp else 1.dp,
                                        color = if (isSel) SafetyOrange else Color.White.copy(alpha = 0.45f),
                                        shape = CircleShape,
                                    )
                                    .clickable { colorHex = hex },
                            )
                        }
                        if (tool != MarkupTool.TEXT) {
                            Slider(
                                value = strokeWidth,
                                onValueChange = { strokeWidth = it },
                                valueRange = 0.0025f..0.02f,
                                colors = SliderDefaults.colors(thumbColor = SafetyOrange, activeTrackColor = SafetyOrange),
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Primary Tools Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    ToolButton("Draw", Icons.Default.Edit, tool == MarkupTool.DRAW) { tool = MarkupTool.DRAW; selectedId = null }
                    ToolButton("Shapes", Icons.Default.RadioButtonUnchecked, tool == MarkupTool.SHAPES) { tool = MarkupTool.SHAPES; selectedId = null }
                    ToolButton("Text", Icons.Default.TextFields, tool == MarkupTool.TEXT) { tool = MarkupTool.TEXT; selectedId = null }
                    ToolButton("Select", Icons.Default.TouchApp, tool == MarkupTool.SELECT) { tool = MarkupTool.SELECT }
                    ToolButton("Eraser", Icons.Default.AutoFixOff, tool == MarkupTool.ERASER) { tool = MarkupTool.ERASER; selectedId = null }
                    ToolButton("Pan", Icons.Default.PanTool, tool == MarkupTool.PAN) { tool = MarkupTool.PAN; selectedId = null }
                }
            }
        },
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            val bmp = bitmap
            if (bmp == null) {
                Text("Loading photo…", color = Color(0xFF9CA3AF))
            } else {
                val density = LocalDensity.current
                val availW = with(density) { maxWidth.toPx() }
                val availH = with(density) { maxHeight.toPx() }
                val baseScale = min(availW / bmp.width.toFloat(), availH / bmp.height.toFloat())
                val drawW = bmp.width * baseScale * zoom
                val drawH = bmp.height * baseScale * zoom
                val imgLeft = (availW - drawW) / 2f + pan.x
                val imgTop = (availH - drawH) / 2f + pan.y

                fun toNorm(offset: Offset): MarkupPoint = MarkupPoint(
                    x = ((offset.x - imgLeft) / drawW).coerceIn(0f, 1f),
                    y = ((offset.y - imgTop) / drawH).coerceIn(0f, 1f),
                )

                var activeHandle by remember { mutableStateOf<MarkupHandle?>(null) }
                var dragStartNorm by remember { mutableStateOf<MarkupPoint?>(null) }
                var lastNorm by remember { mutableStateOf<MarkupPoint?>(null) }
                var freehandPts by remember { mutableStateOf<List<MarkupPoint>>(emptyList()) }
                var snapshotBeforeDrag by remember { mutableStateOf<List<MarkupAnnotation>?>(null) }

                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(tool, shape, colorHex, strokeWidth, eraserRadius, zoom, pan, annotations, selectedId) {
                            detectTapGestures { pos ->
                                val norm = toNorm(pos)
                                when (tool) {
                                    MarkupTool.TEXT -> {
                                        val hit = hitTestList(annotations, norm.x, norm.y)
                                        if (hit is MarkupAnnotation.Text) {
                                            editingTextId = hit.id
                                            textDraft = hit.text
                                            textFont = hit.font
                                            textBgHex = hit.backgroundColorHex
                                            textBold = hit.bold
                                            textItalic = hit.italic
                                            textUnderline = hit.underline
                                            textScale = hit.scale
                                        } else {
                                            pendingTextPoint = norm
                                            editingTextId = null
                                            textDraft = ""
                                        }
                                    }
                                    MarkupTool.SELECT -> {
                                        val currentSel = annotations.firstOrNull { it.id == selectedId }
                                        if (currentSel != null) {
                                            val h = handleAtPoint(currentSel, norm.x, norm.y)
                                            if (h == MarkupHandle.DELETE) {
                                                pushUndo(annotations)
                                                annotations = annotations.filterNot { it.id == currentSel.id }
                                                selectedId = null
                                                return@detectTapGestures
                                            }
                                        }
                                        val hit = hitTestList(annotations, norm.x, norm.y)
                                        selectedId = hit?.id
                                        if (hit is MarkupAnnotation.Text && hit.id == selectedId) {
                                            editingTextId = hit.id
                                            textDraft = hit.text
                                        }
                                    }
                                    MarkupTool.ERASER -> {
                                        pushUndo(annotations)
                                        annotations = eraseAtPoint(annotations, norm.x, norm.y, eraserRadius)
                                    }
                                    else -> Unit
                                }
                            }
                        }
                        .pointerInput(tool, shape, colorHex, strokeWidth, eraserRadius, zoom, pan, annotations, selectedId) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val norm = toNorm(pos)
                                    dragStartNorm = norm
                                    lastNorm = norm
                                    snapshotBeforeDrag = annotations
                                    when (tool) {
                                        MarkupTool.DRAW -> {
                                            freehandPts = listOf(norm)
                                            previewAnn = MarkupAnnotation.Freehand(
                                                id = createMarkupId(),
                                                colorHex = colorHex,
                                                points = freehandPts,
                                                strokeWidth = strokeWidth,
                                            )
                                        }
                                        MarkupTool.SHAPES -> {
                                            previewAnn = buildShapeAnnotation(shape, createMarkupId(), colorHex, strokeWidth, norm, norm)
                                        }
                                        MarkupTool.SELECT -> {
                                            val currentSel = annotations.firstOrNull { it.id == selectedId }
                                                ?: hitTestList(annotations, norm.x, norm.y)?.also { selectedId = it.id }
                                            activeHandle = currentSel?.let { handleAtPoint(it, norm.x, norm.y) }
                                            if (activeHandle == MarkupHandle.DELETE && currentSel != null) {
                                                pushUndo(annotations)
                                                annotations = annotations.filterNot { it.id == currentSel.id }
                                                selectedId = null
                                                activeHandle = null
                                            }
                                        }
                                        MarkupTool.ERASER -> {
                                            annotations = eraseAtPoint(annotations, norm.x, norm.y, eraserRadius)
                                        }
                                        else -> Unit
                                    }
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    val norm = toNorm(change.position)
                                    when (tool) {
                                        MarkupTool.PAN -> {
                                            pan = Offset(pan.x + dragAmount.x, pan.y + dragAmount.y)
                                        }
                                        MarkupTool.DRAW -> {
                                            freehandPts = freehandPts + norm
                                            previewAnn = (previewAnn as? MarkupAnnotation.Freehand)?.copy(points = freehandPts)
                                        }
                                        MarkupTool.SHAPES -> {
                                            val start = dragStartNorm ?: norm
                                            previewAnn = buildShapeAnnotation(
                                                shape,
                                                previewAnn?.id ?: createMarkupId(),
                                                colorHex,
                                                strokeWidth,
                                                start,
                                                norm,
                                            )
                                        }
                                        MarkupTool.SELECT -> {
                                            val selId = selectedId ?: return@detectDragGestures
                                            val handle = activeHandle ?: return@detectDragGestures
                                            val prev = lastNorm ?: norm
                                            annotations = annotations.map { ann ->
                                                if (ann.id != selId) ann
                                                else if (handle == MarkupHandle.BODY) {
                                                    moveAnnotation(ann, norm.x - prev.x, norm.y - prev.y)
                                                } else {
                                                    resizeAnnotationHandle(ann, handle, norm.x, norm.y)
                                                }
                                            }
                                        }
                                        MarkupTool.ERASER -> {
                                            annotations = eraseAtPoint(annotations, norm.x, norm.y, eraserRadius)
                                        }
                                        else -> Unit
                                    }
                                    lastNorm = norm
                                },
                                onDragEnd = {
                                    when (tool) {
                                        MarkupTool.DRAW, MarkupTool.SHAPES -> {
                                            val finished = previewAnn
                                            previewAnn = null
                                            if (finished != null) {
                                                pushUndo(snapshotBeforeDrag ?: annotations)
                                                annotations = annotations + finished
                                            }
                                        }
                                        MarkupTool.SELECT, MarkupTool.ERASER -> {
                                            val before = snapshotBeforeDrag
                                            if (before != null && encodeMarkup(before) != encodeMarkup(annotations)) {
                                                pushUndo(before)
                                            }
                                        }
                                        else -> Unit
                                    }
                                    activeHandle = null
                                    snapshotBeforeDrag = null
                                },
                                onDragCancel = {
                                    previewAnn = null
                                    activeHandle = null
                                    snapshotBeforeDrag = null
                                },
                            )
                        },
                ) {
                    val imgBmp = bmp.asImageBitmap()
                    drawImage(
                        image = imgBmp,
                        dstOffset = IntOffset(imgLeft.roundToInt(), imgTop.roundToInt()),
                        dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                    )
                    val nc = drawContext.canvas.nativeCanvas
                    nc.save()
                    nc.translate(imgLeft, imgTop)
                    val all = if (previewAnn != null) annotations + previewAnn!! else annotations
                    drawAnnotationsOnAndroidCanvas(
                        canvas = nc,
                        width = drawW,
                        height = drawH,
                        annotations = all,
                        context = context,
                        selectedId = selectedId,
                    )
                    nc.restore()
                }
            }
        }
    }

    // Text Callout Dialog
    if (pendingTextPoint != null || editingTextId != null) {
        AlertDialog(
            onDismissRequest = { pendingTextPoint = null; editingTextId = null },
            containerColor = colors.card,
            title = { Text(if (editingTextId != null) "Edit callout" else "Add text callout", color = colors.onCanvas) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    JobsiteInput(
                        label = "Callout text",
                        value = textDraft,
                        onValueChange = { textDraft = it },
                        placeholder = "e.g. Latch miss",
                        singleLine = false,
                        minLines = 2,
                    )
                    Text("Background", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MARKUP_BACKGROUNDS.forEach { (label, hex) ->
                            JobsiteFilterChip(
                                label = label,
                                selected = textBgHex == hex,
                                onClick = { textBgHex = hex },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val txt = textDraft.trim()
                        if (txt.isNotEmpty()) {
                            pushUndo(annotations)
                            val editId = editingTextId
                            if (editId != null) {
                                annotations = annotations.map { ann ->
                                    if (ann is MarkupAnnotation.Text && ann.id == editId) {
                                        ann.copy(
                                            text = txt,
                                            colorHex = colorHex,
                                            backgroundColorHex = textBgHex,
                                            bold = textBold,
                                            italic = textItalic,
                                            underline = textUnderline,
                                            font = textFont,
                                            scale = textScale,
                                        )
                                    } else ann
                                }
                            } else {
                                val pt = pendingTextPoint ?: MarkupPoint(0.15f, 0.15f)
                                annotations = annotations + MarkupAnnotation.Text(
                                    id = createMarkupId(),
                                    colorHex = colorHex,
                                    x = pt.x,
                                    y = pt.y,
                                    text = txt,
                                    scale = textScale,
                                    backgroundColorHex = textBgHex,
                                    bold = textBold,
                                    italic = textItalic,
                                    underline = textUnderline,
                                    font = textFont,
                                )
                            }
                        }
                        pendingTextPoint = null
                        editingTextId = null
                    },
                ) { Text("Apply", color = SafetyOrange, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingTextPoint = null; editingTextId = null }) {
                    Text("Cancel", color = colors.muted)
                }
            },
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            containerColor = colors.card,
            title = { Text("Clear all markup?", color = colors.onCanvas) },
            text = { Text("Remove every annotation from this photo?", color = colors.muted) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pushUndo(annotations)
                        annotations = emptyList()
                        selectedId = null
                        confirmClear = false
                    },
                ) { Text("Clear", color = colors.danger) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel", color = colors.muted) } },
        )
    }

    if (confirmDiscard) {
        AlertDialog(
            onDismissRequest = { confirmDiscard = false },
            containerColor = colors.card,
            title = { Text("Discard markup changes?", color = colors.onCanvas) },
            text = { Text("Your unsaved annotations will be lost.", color = colors.muted) },
            confirmButton = {
                TextButton(onClick = { confirmDiscard = false; onSave(annotations) }) {
                    Text("Save", color = SafetyOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmDiscard = false }) { Text("Cancel", color = colors.muted) }
                    TextButton(onClick = { confirmDiscard = false; onBack() }) { Text("Discard", color = colors.danger) }
                }
            },
        )
    }
}

private fun buildShapeAnnotation(
    shape: MarkupShape,
    id: String,
    colorHex: String,
    strokeWidth: Float,
    start: MarkupPoint,
    end: MarkupPoint,
): MarkupAnnotation = when (shape) {
    MarkupShape.CIRCLE -> MarkupAnnotation.Oval(id, colorHex, start.x, start.y, end.x, end.y, strokeWidth)
    MarkupShape.RECTANGLE -> MarkupAnnotation.Rect(id, colorHex, start.x, start.y, end.x, end.y, strokeWidth)
    MarkupShape.TRIANGLE -> MarkupAnnotation.Triangle(id, colorHex, start.x, start.y, end.x, end.y, strokeWidth)
    MarkupShape.CLOUD -> MarkupAnnotation.Cloud(id, colorHex, start.x, start.y, end.x, end.y, strokeWidth)
    MarkupShape.ARROW -> MarkupAnnotation.Arrow(id, colorHex, start.x, start.y, end.x, end.y, strokeWidth)
}

@Composable
private fun ToolButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) SafetyOrange.copy(alpha = 0.22f) else Color.Transparent,
        border = BorderStroke(1.dp, if (selected) SafetyOrange else Color.Transparent),
        modifier = Modifier.size(width = 56.dp, height = 50.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) SafetyOrange else Color.White,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) SafetyOrange else Color(0xFF9CA3AF),
            )
        }
    }
}
