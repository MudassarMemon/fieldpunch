package com.fieldpunch.app.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.core.graphics.withTranslation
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoFixOff
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fieldpunch.app.R
import com.fieldpunch.app.markup.DEFAULT_ERASER_RADIUS
import com.fieldpunch.app.markup.DEFAULT_STROKE_WIDTH
import com.fieldpunch.app.markup.MARKUP_BACKGROUNDS
import com.fieldpunch.app.markup.MARKUP_COLORS
import com.fieldpunch.app.markup.MAX_ERASER_RADIUS
import com.fieldpunch.app.markup.MIN_ERASER_RADIUS
import com.fieldpunch.app.markup.MarkupAnnotation
import com.fieldpunch.app.markup.MarkupFontFamily
import com.fieldpunch.app.markup.MarkupHandle
import com.fieldpunch.app.markup.MarkupPoint
import com.fieldpunch.app.markup.MarkupShape
import com.fieldpunch.app.markup.MarkupTool
import com.fieldpunch.app.markup.createMarkupId
import com.fieldpunch.app.markup.decodeMarkup
import com.fieldpunch.app.markup.drawAnnotationsOnAndroidCanvas
import com.fieldpunch.app.markup.encodeMarkup
import com.fieldpunch.app.markup.eraseAtPoint
import com.fieldpunch.app.markup.handleAtPoint
import com.fieldpunch.app.markup.hitTestList
import com.fieldpunch.app.markup.moveAnnotation
import com.fieldpunch.app.markup.parseColorHex
import com.fieldpunch.app.markup.resizeAnnotationHandle
import com.fieldpunch.app.ui.components.JobsiteInput
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import com.fieldpunch.app.ui.theme.SafetyOrangeFilled
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private val MarkupAnnotationsSaver = Saver<List<MarkupAnnotation>, String>(
    save = { encodeMarkup(it) },
    restore = { decodeMarkup(it) },
)

private val MarkupHistoryStackSaver = Saver<List<List<MarkupAnnotation>>, ArrayList<String>>(
    save = { stack -> ArrayList(stack.map { encodeMarkup(it) }) },
    restore = { saved -> saved.map { decodeMarkup(it) } },
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PhotoMarkupScreen(
    originalPath: String,
    initialMarkupJson: String,
    isSaving: Boolean = false,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onBack: () -> Unit,
    onSave: (List<MarkupAnnotation>) -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalJobsiteColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userMessage) {
        if (!userMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(userMessage)
            onDismissUserMessage()
        }
    }

    val initialList = remember(initialMarkupJson) { decodeMarkup(initialMarkupJson) }
    var annotations by rememberSaveable(
        originalPath,
        initialMarkupJson,
        stateSaver = MarkupAnnotationsSaver,
    ) {
        mutableStateOf(initialList)
    }
    var previewAnn by remember { mutableStateOf<MarkupAnnotation?>(null) }
    var undoStack by rememberSaveable(
        originalPath,
        initialMarkupJson,
        stateSaver = MarkupHistoryStackSaver,
    ) {
        mutableStateOf(emptyList())
    }
    var redoStack by rememberSaveable(
        originalPath,
        initialMarkupJson,
        stateSaver = MarkupHistoryStackSaver,
    ) {
        mutableStateOf(emptyList())
    }

    var tool by rememberSaveable(
        originalPath,
        stateSaver = Saver(
            save = { it.name },
            restore = { runCatching { MarkupTool.valueOf(it) }.getOrDefault(MarkupTool.DRAW) },
        ),
    ) {
        mutableStateOf(MarkupTool.DRAW)
    }

    var shape by rememberSaveable(
        originalPath,
        stateSaver = Saver(
            save = { it.name },
            restore = { runCatching { MarkupShape.valueOf(it) }.getOrDefault(MarkupShape.CIRCLE) },
        ),
    ) {
        mutableStateOf(MarkupShape.CIRCLE)
    }

    var colorHex by rememberSaveable(originalPath) { mutableStateOf("#E53935") }
    var strokeWidth by rememberSaveable(originalPath) { mutableFloatStateOf(DEFAULT_STROKE_WIDTH) }
    var eraserRadius by rememberSaveable(originalPath) { mutableFloatStateOf(DEFAULT_ERASER_RADIUS) }

    var textFont by rememberSaveable(
        originalPath,
        stateSaver = Saver(
            save = { it.name },
            restore = { runCatching { MarkupFontFamily.valueOf(it) }.getOrDefault(MarkupFontFamily.SANS) },
        ),
    ) {
        mutableStateOf(MarkupFontFamily.SANS)
    }

    var textBgHex by rememberSaveable(originalPath) { mutableStateOf("#CC111317") }
    var textBold by rememberSaveable(originalPath) { mutableStateOf(false) }
    var textItalic by rememberSaveable(originalPath) { mutableStateOf(false) }
    var textUnderline by rememberSaveable(originalPath) { mutableStateOf(false) }
    var textScale by rememberSaveable(originalPath) { mutableFloatStateOf(1f) }

    var selectedId by rememberSaveable(originalPath) { mutableStateOf<String?>(null) }
    var pendingTextPoint by remember { mutableStateOf<MarkupPoint?>(null) }
    var editingTextId by rememberSaveable(originalPath) { mutableStateOf<String?>(null) }
    var textDraft by rememberSaveable(originalPath) { mutableStateOf("") }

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

    val selectedTextAnn = remember(annotations, selectedId) {
        annotations.firstOrNull { it.id == selectedId } as? MarkupAnnotation.Text
    }

    val isDirty = remember(annotations, initialList) {
        encodeMarkup(annotations) != encodeMarkup(initialList)
    }

    fun pushUndo(snapshot: List<MarkupAnnotation>) {
        undoStack = (undoStack + listOf(snapshot)).takeLast(40)
        redoStack = emptyList()
    }

    fun updateSelectedText(transform: (MarkupAnnotation.Text) -> MarkupAnnotation.Text) {
        val sel = selectedTextAnn ?: return
        val updated = transform(sel)
        if (updated == sel) return
        pushUndo(annotations)
        annotations = annotations.map { if (it.id == sel.id) updated else it }
    }

    fun syncTextStateFrom(ann: MarkupAnnotation.Text) {
        textFont = ann.font
        textBgHex = ann.backgroundColorHex
        textBold = ann.bold
        textItalic = ann.italic
        textUnderline = ann.underline
        textScale = ann.scale
        colorHex = ann.colorHex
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

    val showTextControls = tool == MarkupTool.TEXT || selectedTextAnn != null

    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            JobsiteTopBar(
                title = { Text("Mark up photo", maxLines = 1, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = ::requestBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                            tint = Color.White,
                        )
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
                        enabled = !isSaving,
                        modifier = Modifier.testTag("markup_save_button"),
                    ) {
                        Icon(Icons.Default.Check, contentDescription = stringResource(R.string.action_save), tint = SafetyOrange)
                    }
                },
                containerColor = Color(0xFF111317),
                contentColor = Color.White,
                dividerColor = Color.White.copy(alpha = 0.14f),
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
                when {
                    tool == MarkupTool.SHAPES -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MarkupShape.entries.forEach { sh ->
                                ShapeIconButton(
                                    shape = sh,
                                    selected = shape == sh,
                                    onClick = { shape = sh },
                                )
                            }
                        }
                    }
                    tool == MarkupTool.ERASER -> {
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
                    tool == MarkupTool.PAN -> {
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
                    showTextControls -> {
                        val activeFont = selectedTextAnn?.font ?: textFont
                        val activeBold = selectedTextAnn?.bold ?: textBold
                        val activeItalic = selectedTextAnn?.italic ?: textItalic
                        val activeUnderline = selectedTextAnn?.underline ?: textUnderline
                        val activeBgHex = selectedTextAnn?.backgroundColorHex ?: textBgHex
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Font",
                                    color = Color(0xFFD1D5DB),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(38.dp),
                                )
                                MarkupFontFamily.entries.forEach { f ->
                                    DarkToolbarChip(
                                        label = f.label,
                                        selected = activeFont == f,
                                        fontFamily = f.toComposeFontFamily(),
                                        onClick = {
                                            textFont = f
                                            updateSelectedText { it.copy(font = f) }
                                        },
                                        modifier = Modifier.testTag("markup_font_${f.wire}"),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Style",
                                    color = Color(0xFFD1D5DB),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(38.dp),
                                )
                                StyleToggleChip(
                                    label = "B",
                                    selected = activeBold,
                                    isDarkSurface = true,
                                    fontWeight = FontWeight.Bold,
                                    onClick = {
                                        val next = !activeBold
                                        textBold = next
                                        updateSelectedText { it.copy(bold = next) }
                                    },
                                    modifier = Modifier.testTag("markup_style_bold"),
                                )
                                StyleToggleChip(
                                    label = "I",
                                    selected = activeItalic,
                                    isDarkSurface = true,
                                    fontStyle = FontStyle.Italic,
                                    onClick = {
                                        val next = !activeItalic
                                        textItalic = next
                                        updateSelectedText { it.copy(italic = next) }
                                    },
                                    modifier = Modifier.testTag("markup_style_italic"),
                                )
                                StyleToggleChip(
                                    label = "U",
                                    selected = activeUnderline,
                                    isDarkSurface = true,
                                    textDecoration = TextDecoration.Underline,
                                    onClick = {
                                        val next = !activeUnderline
                                        textUnderline = next
                                        updateSelectedText { it.copy(underline = next) }
                                    },
                                    modifier = Modifier.testTag("markup_style_underline"),
                                )
                                if (selectedTextAnn != null) {
                                    Spacer(Modifier.weight(1f))
                                    DarkToolbarChip(
                                        label = "Edit",
                                        selected = false,
                                        onClick = {
                                            syncTextStateFrom(selectedTextAnn)
                                            editingTextId = selectedTextAnn.id
                                            textDraft = selectedTextAnn.text
                                        },
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Bg",
                                    color = Color(0xFFD1D5DB),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.width(38.dp),
                                )
                                FlowRow(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                                    verticalArrangement = Arrangement.spacedBy(0.dp),
                                ) {
                                    MARKUP_BACKGROUNDS.forEach { (label, hex) ->
                                        BackgroundColorSwatch(
                                            label = label,
                                            hex = hex,
                                            selected = activeBgHex == hex,
                                            isDarkSurface = true,
                                            onClick = {
                                                textBgHex = hex
                                                updateSelectedText { it.copy(backgroundColorHex = hex) }
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                    else -> Unit
                }

                // Color swatches + stroke slider (for Draw, Shapes, Text, or selected Text)
                if (tool == MarkupTool.DRAW || tool == MarkupTool.SHAPES || showTextControls) {
                    val activeColorHex = selectedTextAnn?.colorHex ?: colorHex
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        MARKUP_COLORS.forEach { (label, hex) ->
                            val isSel = activeColorHex == hex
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
                                    .semantics { contentDescription = label }
                                    .clickable {
                                        colorHex = hex
                                        updateSelectedText { it.copy(colorHex = hex) }
                                    },
                            )
                        }
                        if (tool == MarkupTool.DRAW || tool == MarkupTool.SHAPES) {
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
                    ToolButton("Text", Icons.Default.TextFields, tool == MarkupTool.TEXT) { tool = MarkupTool.TEXT }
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
                                            selectedId = hit.id
                                            syncTextStateFrom(hit)
                                            editingTextId = hit.id
                                            textDraft = hit.text
                                        } else {
                                            selectedId = null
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
                                        val wasAlreadySelected = hit != null && hit.id == selectedId
                                        selectedId = hit?.id
                                        if (hit is MarkupAnnotation.Text) {
                                            syncTextStateFrom(hit)
                                            if (wasAlreadySelected) {
                                                editingTextId = hit.id
                                                textDraft = hit.text
                                            }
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
                                                ?: hitTestList(annotations, norm.x, norm.y)?.also {
                                                    selectedId = it.id
                                                    if (it is MarkupAnnotation.Text) syncTextStateFrom(it)
                                                }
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
                    nc.withTranslation(imgLeft, imgTop) {
                        val all = if (previewAnn != null) annotations + previewAnn!! else annotations
                        drawAnnotationsOnAndroidCanvas(
                            canvas = nc,
                            width = drawW,
                            height = drawH,
                            annotations = all,
                            context = context,
                            selectedId = selectedId,
                        )
                    }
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Font", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MarkupFontFamily.entries.forEach { f ->
                                val isSel = textFont == f
                                Surface(
                                    onClick = { textFont = f },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSel) SafetyOrange.copy(alpha = if (colors.isDark) 0.24f else 0.14f) else colors.input,
                                    border = BorderStroke(if (isSel) 1.5.dp else 1.dp, if (isSel) SafetyOrange else colors.hairline),
                                    modifier = Modifier.testTag("dialog_font_${f.wire}"),
                                ) {
                                    Text(
                                        text = f.label,
                                        fontFamily = f.toComposeFontFamily(),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (isSel) {
                                            if (colors.isDark) Color.White else Color(0xFFC2410C)
                                        } else colors.onCanvas,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                        Text("Style", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StyleToggleChip(
                                label = "B",
                                selected = textBold,
                                isDarkSurface = false,
                                fontWeight = FontWeight.Bold,
                                onClick = { textBold = !textBold },
                                modifier = Modifier.testTag("dialog_style_bold"),
                            )
                            StyleToggleChip(
                                label = "I",
                                selected = textItalic,
                                isDarkSurface = false,
                                fontStyle = FontStyle.Italic,
                                onClick = { textItalic = !textItalic },
                                modifier = Modifier.testTag("dialog_style_italic"),
                            )
                            StyleToggleChip(
                                label = "U",
                                selected = textUnderline,
                                isDarkSurface = false,
                                textDecoration = TextDecoration.Underline,
                                onClick = { textUnderline = !textUnderline },
                                modifier = Modifier.testTag("dialog_style_underline"),
                            )
                        }
                    }
                    Text("Background", style = MaterialTheme.typography.labelSmall, color = colors.muted)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(0.dp),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                    ) {
                        MARKUP_BACKGROUNDS.forEach { (label, hex) ->
                            BackgroundColorSwatch(
                                label = label,
                                hex = hex,
                                selected = textBgHex == hex,
                                isDarkSurface = false,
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
                                selectedId = editId
                            } else {
                                val pt = pendingTextPoint ?: MarkupPoint(0.15f, 0.15f)
                                val newId = createMarkupId()
                                annotations = annotations + MarkupAnnotation.Text(
                                    id = newId,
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
                                selectedId = newId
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
                TextButton(enabled = !isSaving, onClick = { confirmDiscard = false; onSave(annotations) }) {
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

private fun MarkupFontFamily.toComposeFontFamily(): FontFamily = when (this) {
    MarkupFontFamily.SANS -> FontFamily.SansSerif
    MarkupFontFamily.SERIF -> FontFamily.Serif
    MarkupFontFamily.MONO -> FontFamily.Monospace
}

private fun MarkupShape.accessibleName(): String = when (this) {
    MarkupShape.CIRCLE -> "Circle"
    MarkupShape.ARROW -> "Arrow"
    MarkupShape.RECTANGLE -> "Rectangle"
    MarkupShape.TRIANGLE -> "Triangle"
    MarkupShape.CLOUD -> "Revision Cloud"
}

@Composable
private fun ShapeIconButton(
    shape: MarkupShape,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val description = shape.accessibleName()
    val strokeColor = if (selected) SafetyOrange else Color.White
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) SafetyOrange.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) SafetyOrange else Color.White.copy(alpha = 0.24f),
        ),
        modifier = Modifier
            .size(width = 48.dp, height = 42.dp)
            .semantics {
                contentDescription = description
                role = Role.Button
                this.selected = selected
            }
            .testTag("markup_shape_${shape.name.lowercase()}"),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.size(24.dp)) {
                val stroke = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                val pad = 2.5.dp.toPx()
                val w = size.width - pad * 2f
                val h = size.height - pad * 2f
                when (shape) {
                    MarkupShape.CIRCLE -> {
                        drawOval(
                            color = strokeColor,
                            topLeft = Offset(pad, pad),
                            size = Size(w, h),
                            style = stroke,
                        )
                    }
                    MarkupShape.RECTANGLE -> {
                        drawRect(
                            color = strokeColor,
                            topLeft = Offset(pad, pad + h * 0.1f),
                            size = Size(w, h * 0.8f),
                            style = stroke,
                        )
                    }
                    MarkupShape.TRIANGLE -> {
                        val path = Path().apply {
                            moveTo(size.width / 2f, pad)
                            lineTo(size.width - pad, size.height - pad)
                            lineTo(pad, size.height - pad)
                            close()
                        }
                        drawPath(path = path, color = strokeColor, style = stroke)
                    }
                    MarkupShape.ARROW -> {
                        val start = Offset(pad, size.height - pad)
                        val end = Offset(size.width - pad, pad)
                        drawLine(
                            color = strokeColor,
                            start = start,
                            end = end,
                            strokeWidth = stroke.width,
                            cap = StrokeCap.Round,
                        )
                        val headLen = size.width * 0.34f
                        val headPath = Path().apply {
                            moveTo(end.x - headLen, end.y)
                            lineTo(end.x, end.y)
                            lineTo(end.x, end.y + headLen)
                        }
                        drawPath(path = headPath, color = strokeColor, style = stroke)
                    }
                    MarkupShape.CLOUD -> {
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val rx = w * 0.38f
                        val ry = h * 0.30f
                        val lobes = 8
                        val step = (2.0 * PI / lobes).toFloat()
                        val puff = min(rx, ry) * 0.45f
                        val path = Path()
                        for (i in 0 until lobes) {
                            val a0 = i * step
                            val a1 = (i + 1) * step
                            val am = (a0 + a1) / 2f
                            val x0 = cx + rx * cos(a0)
                            val y0 = cy + ry * sin(a0)
                            val x1 = cx + rx * cos(a1)
                            val y1 = cy + ry * sin(a1)
                            val xc = cx + (rx + puff) * cos(am)
                            val yc = cy + (ry + puff) * sin(am)
                            if (i == 0) path.moveTo(x0, y0)
                            path.quadraticTo(xc, yc, x1, y1)
                        }
                        path.close()
                        drawPath(path = path, color = strokeColor, style = stroke)
                    }
                }
            }
        }
    }
}

@Composable
private fun StyleToggleChip(
    label: String,
    selected: Boolean,
    isDarkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight = FontWeight.Normal,
    fontStyle: FontStyle = FontStyle.Normal,
    textDecoration: TextDecoration = TextDecoration.None,
) {
    val colors = LocalJobsiteColors.current
    val bgColor = when {
        selected -> SafetyOrangeFilled
        isDarkSurface -> Color.White.copy(alpha = 0.08f)
        else -> colors.input
    }
    val borderColor = when {
        selected -> SafetyOrangeFilled
        isDarkSurface -> Color.White.copy(alpha = 0.24f)
        else -> colors.hairline
    }
    val textColor = when {
        selected -> Color.White
        isDarkSurface -> Color(0xFFE5E7EB)
        else -> colors.onCanvas
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .semantics {
                role = Role.Button
                this.selected = selected
            }
            .clickable(onClick = onClick),
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = bgColor,
            border = BorderStroke(width = if (selected) 1.5.dp else 1.dp, color = borderColor),
            modifier = Modifier
                .widthIn(min = 38.dp)
                .heightIn(min = 34.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontFamily = FontFamily.Serif,
                    fontSize = 14.sp,
                    fontWeight = fontWeight,
                    fontStyle = fontStyle,
                    textDecoration = textDecoration,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BackgroundColorSwatch(
    label: String,
    hex: String,
    selected: Boolean,
    isDarkSurface: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalJobsiteColors.current
    val isNone = hex == "transparent"
    val innerBorderColor = if (isDarkSurface) {
        Color.White.copy(alpha = 0.48f)
    } else {
        colors.onCanvas.copy(alpha = 0.30f)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .semantics {
                contentDescription = label
                role = Role.Button
                this.selected = selected
            }
            .testTag("markup_bg_${label.lowercase()}")
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .then(
                    if (selected) {
                        Modifier.border(width = 2.5.dp, color = SafetyOrange, shape = CircleShape)
                    } else {
                        Modifier
                    }
                )
                .padding(if (selected) 4.dp else 2.dp),
        ) {
            if (isNone) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .border(width = 1.dp, color = innerBorderColor, shape = CircleShape),
                ) {
                    val inset = size.width * 0.18f
                    drawLine(
                        color = Color(0xFFE53935),
                        start = Offset(inset, size.height - inset),
                        end = Offset(size.width - inset, inset),
                        strokeWidth = 2.2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(Color(parseColorHex(hex)))
                        .border(width = 1.dp, color = innerBorderColor, shape = CircleShape),
                )
            }
        }
    }
}

@Composable
private fun DarkToolbarChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    fontFamily: FontFamily? = null,
    fontWeight: FontWeight? = null,
    fontStyle: FontStyle? = null,
    textDecoration: TextDecoration? = null,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) SafetyOrange.copy(alpha = 0.26f) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) SafetyOrange else Color.White.copy(alpha = 0.24f),
        ),
        modifier = modifier,
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else Color(0xFFE5E7EB),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = fontFamily,
            fontWeight = fontWeight,
            fontStyle = fontStyle,
            textDecoration = textDecoration,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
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
