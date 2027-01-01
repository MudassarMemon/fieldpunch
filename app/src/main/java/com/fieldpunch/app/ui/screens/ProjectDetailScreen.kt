package com.fieldpunch.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.fieldpunch.app.R
import com.fieldpunch.app.data.CaptureSessionState
import com.fieldpunch.app.data.PhotoEntity
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.PunchGroupBy
import com.fieldpunch.app.data.PunchItemEntity
import com.fieldpunch.app.data.PunchListRow
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import com.fieldpunch.app.data.RecentlyDeletedNotice
import com.fieldpunch.app.data.buildPunchListRowsWithPlaceholders
import com.fieldpunch.app.data.countsForItems
import com.fieldpunch.app.data.deletedCompactLabel
import com.fieldpunch.app.data.displayPunchTitle
import com.fieldpunch.app.data.extractProjectLocations
import com.fieldpunch.app.data.formatNoticeMessage
import com.fieldpunch.app.data.groupPunchItems
import com.fieldpunch.app.data.partialCompletionLabel
import com.fieldpunch.app.data.shouldShowDeletedPlaceholders
import com.fieldpunch.app.data.summarizeCardTrades
import com.fieldpunch.app.export.ExportOptions
import com.fieldpunch.app.export.ExportResult
import com.fieldpunch.app.export.buildExportFileName
import com.fieldpunch.app.export.openExportFile
import com.fieldpunch.app.export.saveExportFileToUri
import com.fieldpunch.app.export.shareExportFile
import com.fieldpunch.app.ui.components.JobsiteDatePickerDialog
import com.fieldpunch.app.ui.components.JobsiteFilterChip
import com.fieldpunch.app.ui.components.JobsiteInput
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsitePrimaryButton
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.components.PriorityPill
import com.fieldpunch.app.ui.components.RecoveredPhotosBanner
import com.fieldpunch.app.ui.components.StatusPill
import com.fieldpunch.app.ui.theme.JetBrainsMonoFontFamily
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import com.fieldpunch.app.ui.theme.SafetyOrangeFilled
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

private enum class BulkDialogKind {
    STATUS, PRIORITY, LOCATION, TRADES, SUBS, DUE_DATE, DELETE
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProjectDetailScreen(
    project: ProjectEntity,
    items: List<PunchItemEntity>,
    photos: List<PhotoEntity>,
    deletedNotice: RecentlyDeletedNotice?,
    isSaving: Boolean = false,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    recoveredSession: CaptureSessionState? = null,
    onResumeRecovered: () -> Unit = {},
    onDiscardRecovered: () -> Unit = {},
    onBack: () -> Unit,
    onEditProject: () -> Unit,
    onNewItem: () -> Unit,
    onOpenItem: (Long) -> Unit,
    onCycleStatus: (Long) -> Unit,
    onRestoreItems: (List<Long>) -> Unit,
    onDismissNotice: () -> Unit,
    onOpenRecentlyDeleted: () -> Unit,
    onBulkUpdate: (
        itemIds: List<Long>,
        location: String?,
        priority: PunchPriority?,
        status: PunchStatus?,
        trades: List<String>?,
        subcontractors: List<String>?,
        dueDateIso: String?,
        updateDueDate: Boolean,
    ) -> Unit,
    onBulkDelete: (List<Long>) -> Unit,
    onExportPdf: suspend (ExportOptions) -> ExportResult?,
    onExportCsv: suspend (ExportOptions) -> ExportResult?,
) {
    val colors = LocalJobsiteColors.current
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val listState = rememberLazyListState()
    val expandedFab by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 40 }
    }

    var query by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<PunchStatus?>(null) }
    var priorityFilter by remember { mutableStateOf<PunchPriority?>(null) }
    var tradeFilter by remember { mutableStateOf<String?>(null) }
    var groupBy by remember { mutableStateOf(PunchGroupBy.NONE) }
    var showDeleted by remember { mutableStateOf(false) }

    var showFilterSheet by remember { mutableStateOf(false) }
    var showExportSheet by remember { mutableStateOf(false) }
    var exportFileName by remember { mutableStateOf("") }
    var exportOpenOnly by remember { mutableStateOf(false) }
    var exportIncludeDrafts by remember { mutableStateOf(false) }
    var exportTrade by remember { mutableStateOf<String?>(null) }
    var exportShowDeleted by remember { mutableStateOf(false) }
    var exportShowHistory by remember { mutableStateOf(true) }
    var exporting by remember { mutableStateOf(false) }
    var exportReady by remember { mutableStateOf<ExportResult?>(null) }
    var exportFeedback by remember { mutableStateOf<String?>(null) }
    var exportError by remember { mutableStateOf<String?>(null) }

    fun handleSaveDocumentUri(uri: android.net.Uri?) {
        val current = exportReady ?: return
        if (uri == null) return
        scope.launch {
            val saved = saveExportFileToUri(context, current.file, uri)
            if (saved) {
                exportError = null
                exportFeedback = "Saved ${current.file.name}"
            } else {
                exportFeedback = null
                exportError = "Couldn't save the file to the selected location. Please try again."
            }
        }
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri -> handleSaveDocumentUri(uri) }

    val saveCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> handleSaveDocumentUri(uri) }

    var selectionMode by remember { mutableStateOf(false) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var bulkMenuExpanded by remember { mutableStateOf(false) }
    var bulkDialog by remember { mutableStateOf<BulkDialogKind?>(null) }
    var locationDraft by remember { mutableStateOf("") }
    var tradesDraft by remember { mutableStateOf<Set<String>>(setOf("General")) }
    var subsDraft by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Show general error / status messages
    LaunchedEffect(userMessage) {
        if (!userMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(userMessage)
            onDismissUserMessage()
        }
    }

    // Show native M3 Snackbar when items are moved to Recently Deleted
    LaunchedEffect(deletedNotice) {
        if (deletedNotice != null && deletedNotice.projectId == project.id) {
            val res = snackbarHostState.showSnackbar(
                message = formatNoticeMessage(deletedNotice),
                actionLabel = "Undo",
                withDismissAction = true,
                duration = SnackbarDuration.Long,
            )
            if (res == SnackbarResult.ActionPerformed) {
                onRestoreItems(deletedNotice.itemIds)
            } else {
                onDismissNotice()
            }
        }
    }

    val activeItems = remember(items) { items.filter { it.deletedAt == null } }
    val deletedItems = remember(items) { items.filter { it.deletedAt != null } }
    val counts = remember(items) { countsForItems(items) }
    val projectLocations = remember(activeItems) { extractProjectLocations(activeItems) }
    val allTrades = remember(project.trades, activeItems) {
        (project.trades + activeItems.flatMap { it.trades }).distinct().sorted()
    }

    val filteredItems = remember(items, activeItems, showDeleted, statusFilter, priorityFilter, tradeFilter, query) {
        val q = query.trim().lowercase()
        val base = if (showDeleted) items else activeItems
        base.filter { item ->
            if (item.deletedAt != null) return@filter true
            if (statusFilter != null && item.status != statusFilter) return@filter false
            if (priorityFilter != null && item.priority != priorityFilter) return@filter false
            if (tradeFilter != null && tradeFilter !in item.trades && item.trade != tradeFilter) return@filter false
            if (q.isNotEmpty()) {
                val hay = listOf(
                    "#${item.itemNumber}", item.title, item.location, item.trade, item.assignee, item.notes
                ).joinToString(" ").lowercase()
                if (!hay.contains(q)) return@filter false
            }
            true
        }.sortedBy { it.itemNumber }
    }

    val groups = remember(filteredItems, groupBy) { groupPunchItems(filteredItems, groupBy) }

    val showPlaceholders = remember(showDeleted, groupBy, query, statusFilter, priorityFilter, tradeFilter) {
        shouldShowDeletedPlaceholders(
            showDeleted = showDeleted,
            groupBy = groupBy,
            query = query,
            statusFilter = statusFilter,
            priorityFilter = priorityFilter,
            tradeFilter = tradeFilter,
        )
    }

    val plainRows = remember(items, project.nextItemNumber, showPlaceholders) {
        if (showPlaceholders) {
            buildPunchListRowsWithPlaceholders(
                items = items,
                nextItemNumber = project.nextItemNumber,
            )
        } else {
            emptyList()
        }
    }

    val hasAnyAllocatedItems = items.isNotEmpty() || project.nextItemNumber > 1
    val isListEmpty = if (showPlaceholders) plainRows.isEmpty() else filteredItems.isEmpty()

    val leadPhotoByItem = remember(photos) {
        val map = HashMap<Long, PhotoEntity>()
        for (p in photos) {
            val itemId = p.punchItemId ?: continue
            val existing = map[itemId]
            if (existing == null) {
                map[itemId] = p
            } else {
                val existingPrimary = existing.updateId == null
                val currentPrimary = p.updateId == null
                if ((currentPrimary && !existingPrimary) ||
                    (currentPrimary == existingPrimary && p.sortOrder < existing.sortOrder)
                ) {
                    map[itemId] = p
                }
            }
        }
        map
    }

    val photoCountByItem = remember(photos) {
        photos.mapNotNull { it.punchItemId }.groupingBy { it }.eachCount()
    }

    fun exitSelection() {
        selectionMode = false
        selectedIds = emptySet()
    }

    fun toggleSelection(id: Long) {
        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
        if (selectedIds.isEmpty()) selectionMode = false
    }

    BackHandler {
        if (selectionMode) exitSelection() else onBack()
    }

    val hasActiveFilters = statusFilter != null || tradeFilter != null || priorityFilter != null ||
        groupBy != PunchGroupBy.NONE || showDeleted

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (selectionMode) {
                JobsiteTopBar(
                    title = { Text("${selectedIds.size} selected", maxLines = 1) },
                    navigationIcon = {
                        IconButton(onClick = ::exitSelection) {
                            Icon(Icons.Default.Close, contentDescription = "Exit selection")
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                val selectable = filteredItems.filter { it.deletedAt == null }.map { it.id }.toSet()
                                selectedIds = if (selectedIds.size == selectable.size) emptySet() else selectable
                                if (selectedIds.isEmpty()) selectionMode = false
                            },
                        ) {
                            Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                        }
                        Box {
                            IconButton(onClick = { bulkMenuExpanded = true }) {
                                Icon(Icons.Default.Edit, contentDescription = "Bulk edit")
                            }
                            DropdownMenu(
                                expanded = bulkMenuExpanded,
                                onDismissRequest = { bulkMenuExpanded = false },
                                containerColor = colors.card,
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Set Status", color = colors.onCanvas) },
                                    onClick = { bulkMenuExpanded = false; bulkDialog = BulkDialogKind.STATUS },
                                )
                                DropdownMenuItem(
                                    text = { Text("Set Priority", color = colors.onCanvas) },
                                    onClick = { bulkMenuExpanded = false; bulkDialog = BulkDialogKind.PRIORITY },
                                )
                                DropdownMenuItem(
                                    text = { Text("Set Location", color = colors.onCanvas) },
                                    onClick = {
                                        bulkMenuExpanded = false
                                        locationDraft = ""
                                        bulkDialog = BulkDialogKind.LOCATION
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Set Trades", color = colors.onCanvas) },
                                    onClick = {
                                        bulkMenuExpanded = false
                                        tradesDraft = setOf("General")
                                        bulkDialog = BulkDialogKind.TRADES
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Assign Subcontractors", color = colors.onCanvas) },
                                    onClick = {
                                        bulkMenuExpanded = false
                                        subsDraft = emptySet()
                                        bulkDialog = BulkDialogKind.SUBS
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Set Due Date", color = colors.onCanvas) },
                                    onClick = {
                                        bulkMenuExpanded = false
                                        bulkDialog = BulkDialogKind.DUE_DATE
                                    },
                                )
                            }
                        }
                        IconButton(onClick = { bulkDialog = BulkDialogKind.DELETE }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = colors.danger)
                        }
                    },
                )
            } else {
                JobsiteTopBar(
                    scrollBehavior = scrollBehavior,
                    title = {
                        Column {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (project.projectCode.isNotBlank()) {
                                Text(
                                    text = project.projectCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = colors.muted,
                                    maxLines = 1,
                                )
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = {
                                exportFileName = buildExportFileName(project.name, "pdf")
                                exportReady = null
                                exportFeedback = null
                                exportError = null
                                showExportSheet = true
                            },
                            modifier = Modifier.testTag("export_button"),
                        ) {
                            Icon(Icons.Default.IosShare, contentDescription = stringResource(R.string.action_export))
                        }
                        IconButton(
                            onClick = onEditProject,
                            modifier = Modifier.testTag("project_settings_button"),
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.title_project_settings))
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!selectionMode) {
                ExtendedFloatingActionButton(
                    onClick = onNewItem,
                    expanded = expandedFab,
                    icon = { Icon(Icons.Default.Add, contentDescription = "New punch item") },
                    text = { Text("Add item", fontWeight = FontWeight.SemiBold) },
                    containerColor = SafetyOrangeFilled,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("new_punch_item_fab"),
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 700.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Summary Progress Card
                if (recoveredSession != null && recoveredSession.projectId == project.id && recoveredSession.photos.isNotEmpty()) {
                    item(key = "recovered_photos_banner") {
                        RecoveredPhotosBanner(
                            photoCount = recoveredSession.photos.size,
                            projectName = null,
                            onResume = onResumeRecovered,
                            onDiscard = onDiscardRecovered,
                            modifier = Modifier.testTag("recovered_photos_banner"),
                        )
                    }
                }

                item(key = "summary_card") {
                    val pct = (counts.completionFraction * 100f).roundToInt()
                    ElevatedCard(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = colors.card),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${counts.total} punch items",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.onCanvas,
                                )
                                Text(
                                    text = "$pct% closed",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = SafetyOrange,
                                )
                            }
                            LinearProgressIndicator(
                                progress = { counts.completionFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = SafetyOrange,
                                trackColor = colors.hairline,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                StatusCountChip(
                                    status = PunchStatus.DRAFT,
                                    count = counts.draft,
                                    active = statusFilter == PunchStatus.DRAFT,
                                    dimmed = statusFilter != null && statusFilter != PunchStatus.DRAFT,
                                    onClick = {
                                        statusFilter = if (statusFilter == PunchStatus.DRAFT) null else PunchStatus.DRAFT
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StatusCountChip(
                                    status = PunchStatus.OPEN,
                                    count = counts.open,
                                    active = statusFilter == PunchStatus.OPEN,
                                    dimmed = statusFilter != null && statusFilter != PunchStatus.OPEN,
                                    onClick = {
                                        statusFilter = if (statusFilter == PunchStatus.OPEN) null else PunchStatus.OPEN
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StatusCountChip(
                                    status = PunchStatus.IN_PROGRESS,
                                    count = counts.inProgress,
                                    active = statusFilter == PunchStatus.IN_PROGRESS,
                                    dimmed = statusFilter != null && statusFilter != PunchStatus.IN_PROGRESS,
                                    onClick = {
                                        statusFilter = if (statusFilter == PunchStatus.IN_PROGRESS) null else PunchStatus.IN_PROGRESS
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                StatusCountChip(
                                    status = PunchStatus.CLOSED,
                                    count = counts.closed,
                                    active = statusFilter == PunchStatus.CLOSED,
                                    dimmed = statusFilter != null && statusFilter != PunchStatus.CLOSED,
                                    onClick = {
                                        statusFilter = if (statusFilter == PunchStatus.CLOSED) null else PunchStatus.CLOSED
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Search + Filter row
                item(key = "search_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = {
                                Text(
                                    text = "Search items",
                                    color = colors.muted,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = colors.muted) },
                            trailingIcon = if (query.isNotEmpty()) {
                                {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search", tint = colors.muted)
                                    }
                                }
                            } else null,
                            singleLine = true,
                            maxLines = 1,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = colors.input,
                                unfocusedContainerColor = colors.input,
                                focusedBorderColor = SafetyOrange,
                                unfocusedBorderColor = colors.hairline,
                                focusedTextColor = colors.onCanvas,
                                unfocusedTextColor = colors.onCanvas,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("search_items_input"),
                        )
                        Surface(
                            onClick = { showFilterSheet = true },
                            shape = RoundedCornerShape(14.dp),
                            color = if (hasActiveFilters) SafetyOrange.copy(alpha = 0.2f) else colors.card,
                            border = BorderStroke(1.dp, if (hasActiveFilters) SafetyOrange else colors.hairline),
                            modifier = Modifier
                                .size(54.dp)
                                .testTag("filter_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.FilterList,
                                    contentDescription = "Filter and group",
                                    tint = if (hasActiveFilters) SafetyOrange else colors.onCanvas,
                                )
                            }
                        }
                    }
                }

                // Active filter chips indicator
                if (hasActiveFilters) {
                    item(key = "active_filters") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (groupBy != PunchGroupBy.NONE) {
                                JobsiteFilterChip(
                                    label = "Group: ${groupBy.label} ×",
                                    selected = true,
                                    onClick = { groupBy = PunchGroupBy.NONE },
                                )
                            }
                            if (tradeFilter != null) {
                                JobsiteFilterChip(
                                    label = "Trade: $tradeFilter ×",
                                    selected = true,
                                    onClick = { tradeFilter = null },
                                )
                            }
                            if (priorityFilter != null) {
                                JobsiteFilterChip(
                                    label = "Priority: ${priorityFilter!!.label} ×",
                                    selected = true,
                                    onClick = { priorityFilter = null },
                                )
                            }
                            if (showDeleted) {
                                JobsiteFilterChip(
                                    label = "Showing Deleted ×",
                                    selected = true,
                                    onClick = { showDeleted = false },
                                )
                            }
                        }
                    }
                }

                // Items or empty state
                if (isListEmpty) {
                    item(key = "empty_list") {
                        ElevatedCard(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.elevatedCardColors(containerColor = colors.card),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (!hasAnyAllocatedItems) "No punch items yet" else "No matching punch items",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onCanvas,
                                )
                                Text(
                                    text = if (!hasAnyAllocatedItems) {
                                        "Tap Add item to capture a jobsite photo and log your first punch item."
                                    } else {
                                        "Try adjusting your search or clearing active filters."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.muted,
                                )
                                if (hasActiveFilters || query.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    JobsiteOutlinedButton(
                                        text = "Clear filters",
                                        onClick = {
                                            query = ""
                                            statusFilter = null
                                            priorityFilter = null
                                            tradeFilter = null
                                            groupBy = PunchGroupBy.NONE
                                            showDeleted = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                } else if (showPlaceholders) {
                    items(
                        items = plainRows,
                        key = { row ->
                            when (row) {
                                is PunchListRow.Item -> "item_${row.item.id}"
                                is PunchListRow.DeletedPlaceholder ->
                                    "deleted_placeholder_${row.startNumber}_${row.endNumber}"
                            }
                        },
                    ) { row ->
                        when (row) {
                            is PunchListRow.Item -> {
                                PunchItemCardRow(
                                    item = row.item,
                                    isSelected = row.item.id in selectedIds,
                                    selectionMode = selectionMode,
                                    leadPhoto = leadPhotoByItem[row.item.id],
                                    photoCount = photoCountByItem[row.item.id] ?: 0,
                                    onOpenItem = onOpenItem,
                                    onCycleStatus = onCycleStatus,
                                    onRestoreItems = onRestoreItems,
                                    onBulkDelete = onBulkDelete,
                                    onToggleSelection = ::toggleSelection,
                                    onEnterSelection = { id ->
                                        selectionMode = true
                                        toggleSelection(id)
                                    },
                                )
                            }
                            is PunchListRow.DeletedPlaceholder -> {
                                DeletedPlaceholderRow(
                                    placeholder = row,
                                    selectionMode = selectionMode,
                                    onClick = {
                                        if (row.hasRestorable) {
                                            onOpenRecentlyDeleted()
                                        } else {
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    message = "Permanently deleted",
                                                    duration = SnackbarDuration.Short,
                                                )
                                            }
                                        }
                                    },
                                )
                            }
                        }
                    }
                } else {
                    for (group in groups) {
                        if (group.header != null) {
                            item(key = "hdr_${group.header}") {
                                Text(
                                    text = "${group.header.uppercase()} · ${group.items.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = SafetyOrange,
                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp, bottom = 2.dp),
                                )
                            }
                        }
                        items(group.items, key = { "${group.header}_${it.id}" }) { item ->
                            PunchItemCardRow(
                                item = item,
                                isSelected = item.id in selectedIds,
                                selectionMode = selectionMode,
                                leadPhoto = leadPhotoByItem[item.id],
                                photoCount = photoCountByItem[item.id] ?: 0,
                                onOpenItem = onOpenItem,
                                onCycleStatus = onCycleStatus,
                                onRestoreItems = onRestoreItems,
                                onBulkDelete = onBulkDelete,
                                onToggleSelection = ::toggleSelection,
                                onEnterSelection = { id ->
                                    selectionMode = true
                                    toggleSelection(id)
                                },
                            )
                        }
                    }
                }

                if (deletedItems.isNotEmpty() && !showDeleted) {
                    item(key = "trash_shortcut") {
                        TextButton(
                            onClick = onOpenRecentlyDeleted,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                "View Recently Deleted (${deletedItems.size})",
                                color = colors.muted,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }
        }
    }

    // Native M3 Filter & Group Bottom Sheet
    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Filter & Group", style = MaterialTheme.typography.titleLarge, color = colors.onCanvas)
                    TextButton(
                        onClick = {
                            statusFilter = null
                            priorityFilter = null
                            tradeFilter = null
                            groupBy = PunchGroupBy.NONE
                            showDeleted = false
                        },
                    ) {
                        Text("Reset all", color = SafetyOrange)
                    }
                }

                Text("Group by", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PunchGroupBy.entries.forEach { g ->
                        JobsiteFilterChip(
                            label = g.label,
                            selected = groupBy == g,
                            showCheckmark = true,
                            onClick = { groupBy = g },
                        )
                    }
                }

                Text("Priority", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    JobsiteFilterChip(
                        label = "All",
                        selected = priorityFilter == null,
                        onClick = { priorityFilter = null },
                    )
                    PunchPriority.entries.forEach { p ->
                        JobsiteFilterChip(
                            label = p.label,
                            selected = priorityFilter == p,
                            showCheckmark = true,
                            onClick = { priorityFilter = if (priorityFilter == p) null else p },
                        )
                    }
                }

                Text("Trade", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    JobsiteFilterChip(
                        label = "All",
                        selected = tradeFilter == null,
                        onClick = { tradeFilter = null },
                    )
                    allTrades.forEach { t ->
                        JobsiteFilterChip(
                            label = t,
                            selected = tradeFilter == t,
                            showCheckmark = true,
                            onClick = { tradeFilter = if (tradeFilter == t) null else t },
                        )
                    }
                }

                ToggleRow("Show recently deleted items", showDeleted) { showDeleted = it }

                JobsitePrimaryButton(
                    text = "Apply Filters",
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Native M3 Export PDF / CSV Bottom Sheet
    if (showExportSheet) {
        var exportTradesExpanded by remember { mutableStateOf(false) }
        val consumeUpwardOverscroll = remember {
            object : NestedScrollConnection {
                override fun onPostScroll(
                    consumed: Offset,
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    // Consume leftover upward scroll past the bottom so it does not fight the sheet drag.
                    return if (available.y < 0f) Offset(0f, available.y) else Offset.Zero
                }

                override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                    return if (available.y < 0f) Velocity(0f, available.y) else Velocity.Zero
                }
            }
        }

        ModalBottomSheet(
            onDismissRequest = { if (!exporting) showExportSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.card,
        ) {
            CompositionLocalProvider(LocalOverscrollFactory provides null) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nestedScroll(consumeUpwardOverscroll)
                        .navigationBarsPadding(),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item(key = "export_header") {
                        Text("Export Punch List", style = MaterialTheme.typography.titleLarge, color = colors.onCanvas)
                    }
                    item(key = "export_filename") {
                        JobsiteInput(
                            label = "File name",
                            value = exportFileName,
                            onValueChange = {
                                exportFileName = it
                                exportError = null
                            },
                            placeholder = buildExportFileName(project.name, "pdf"),
                            modifier = Modifier.testTag("export_filename_input"),
                        )
                    }
                    item(key = "export_toggles") {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            ToggleRow("Open & In Progress only", exportOpenOnly) { exportOpenOnly = it }
                            ToggleRow("Include draft items", exportIncludeDrafts) { exportIncludeDrafts = it }
                            ToggleRow("Include deleted items", exportShowDeleted) { exportShowDeleted = it }
                            ToggleRow("Include Updates & History in PDF", exportShowHistory) { exportShowHistory = it }
                        }
                    }
                    item(key = "export_trades") {
                        val selectedTradeCount = if (exportTrade != null) 1 else 0
                        val chevronRotation by animateFloatAsState(
                            targetValue = if (exportTradesExpanded) 180f else 0f,
                            label = "export_trades_chevron",
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { exportTradesExpanded = !exportTradesExpanded }
                                    .padding(vertical = 8.dp)
                                    .testTag("export_trade_filter_header"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Filter by trade (optional)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.muted,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    if (!exportTradesExpanded && selectedTradeCount > 0) {
                                        Text(
                                            text = "$selectedTradeCount selected",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SafetyOrange,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.ExpandMore,
                                        contentDescription = if (exportTradesExpanded) "Collapse trade filter" else "Expand trade filter",
                                        tint = colors.muted,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .rotate(chevronRotation),
                                    )
                                }
                            }
                            AnimatedVisibility(visible = exportTradesExpanded) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    JobsiteFilterChip(
                                        label = "All trades",
                                        selected = exportTrade == null,
                                        onClick = { exportTrade = null },
                                    )
                                    allTrades.forEach { t ->
                                        JobsiteFilterChip(
                                            label = t,
                                            selected = exportTrade == t,
                                            showCheckmark = true,
                                            onClick = { exportTrade = if (exportTrade == t) null else t },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (exportError != null) {
                        item(key = "export_error") {
                            Text(
                                text = exportError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.danger,
                            )
                        }
                    }

                    if (exportFeedback != null) {
                        item(key = "export_feedback") {
                            Text(
                                text = exportFeedback!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = SafetyOrange,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }

                    if (exportReady != null) {
                        item(key = "export_ready") {
                            val r = exportReady!!
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SafetyOrange.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, SafetyOrange.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(r.file.name, style = MaterialTheme.typography.labelMedium, color = colors.onCanvas)
                                    Text(
                                        buildString {
                                            append("${r.itemCount} items")
                                            if (r.pageCount != null) append(" · ${r.pageCount} pages")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )
                                    JobsitePrimaryButton(
                                        text = "Save to Device",
                                        leadingIcon = { Icon(Icons.Default.SaveAlt, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                        onClick = {
                                            exportError = null
                                            exportFeedback = null
                                            if (r.mimeType == "application/pdf") {
                                                savePdfLauncher.launch(r.file.name)
                                            } else {
                                                saveCsvLauncher.launch(r.file.name)
                                            }
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("export_save_device_button"),
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        JobsiteOutlinedButton(
                                            text = "Share",
                                            leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                exportFeedback = null
                                                val ok = shareExportFile(context, r)
                                                exportError = if (ok) null else "Couldn't open the share sheet."
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("export_share_button"),
                                        )
                                        JobsiteOutlinedButton(
                                            text = "Open",
                                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                            onClick = {
                                                exportFeedback = null
                                                val opened = openExportFile(context, r)
                                                if (!opened) {
                                                    val kind = if (r.mimeType == "application/pdf") "PDF" else "CSV"
                                                    exportError = "No app installed to open $kind files. Use Save to Device or Share instead."
                                                } else {
                                                    exportError = null
                                                }
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("export_open_button"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "export_actions") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            JobsiteOutlinedButton(
                                text = if (exporting) "Working…" else "Export CSV",
                                enabled = !exporting && !isSaving,
                                onClick = {
                                    scope.launch {
                                        exporting = true
                                        exportError = null
                                        exportFeedback = null
                                        try {
                                            val opts = ExportOptions(
                                                openOnly = exportOpenOnly,
                                                includeDrafts = exportIncludeDrafts,
                                                tradeFilter = exportTrade,
                                                includeDeleted = exportShowDeleted,
                                                showHistory = exportShowHistory,
                                                fileName = exportFileName,
                                            )
                                            val res = runCatching { onExportCsv(opts) }.getOrNull()
                                            if (res != null) {
                                                exportReady = res
                                            } else {
                                                exportError = "Couldn't generate CSV file. Please try again."
                                            }
                                        } finally {
                                            exporting = false
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_csv_button"),
                            )
                            JobsitePrimaryButton(
                                text = if (exporting) "Working…" else "Export PDF",
                                enabled = !exporting && !isSaving,
                                onClick = {
                                    scope.launch {
                                        exporting = true
                                        exportError = null
                                        exportFeedback = null
                                        try {
                                            val opts = ExportOptions(
                                                openOnly = exportOpenOnly,
                                                includeDrafts = exportIncludeDrafts,
                                                tradeFilter = exportTrade,
                                                includeDeleted = exportShowDeleted,
                                                showHistory = exportShowHistory,
                                                fileName = exportFileName,
                                            )
                                            val res = runCatching { onExportPdf(opts) }.getOrNull()
                                            if (res != null) {
                                                exportReady = res
                                            } else {
                                                exportError = "Couldn't generate PDF file. Please try again."
                                            }
                                        } finally {
                                            exporting = false
                                        }
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("export_pdf_button"),
                            )
                        }
                    }
                    item(key = "export_bottom_spacer") {
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
    }

    // Bulk Dialogs (including native DatePickerDialog for Bulk Due Date!)
    when (bulkDialog) {
        BulkDialogKind.STATUS -> AlertDialog(
            onDismissRequest = { bulkDialog = null },
            containerColor = colors.card,
            title = { Text("Set status for ${selectedIds.size} items", color = colors.onCanvas) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PunchStatus.entries.forEach { st ->
                        JobsiteOutlinedButton(
                            text = st.label,
                            enabled = !isSaving,
                            onClick = {
                                onBulkUpdate(selectedIds.toList(), null, null, st, null, null, null, false)
                                bulkDialog = null
                                exitSelection()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { bulkDialog = null }) { Text("Cancel", color = colors.muted) } },
        )

        BulkDialogKind.PRIORITY -> AlertDialog(
            onDismissRequest = { bulkDialog = null },
            containerColor = colors.card,
            title = { Text("Set priority for ${selectedIds.size} items", color = colors.onCanvas) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PunchPriority.entries.forEach { pr ->
                        JobsiteOutlinedButton(
                            text = pr.label,
                            enabled = !isSaving,
                            onClick = {
                                onBulkUpdate(selectedIds.toList(), null, pr, null, null, null, null, false)
                                bulkDialog = null
                                exitSelection()
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { bulkDialog = null }) { Text("Cancel", color = colors.muted) } },
        )

        BulkDialogKind.LOCATION -> AlertDialog(
            onDismissRequest = { bulkDialog = null },
            containerColor = colors.card,
            title = { Text("Set location", color = colors.onCanvas) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    JobsiteInput(
                        label = "Location / Room",
                        value = locationDraft,
                        onValueChange = { locationDraft = it },
                        placeholder = "e.g. Exam Room 214",
                    )
                    if (projectLocations.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            projectLocations.take(6).forEach { loc ->
                                JobsiteFilterChip(
                                    label = loc,
                                    selected = locationDraft.equals(loc, ignoreCase = true),
                                    onClick = { locationDraft = loc },
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        onBulkUpdate(selectedIds.toList(), locationDraft.trim(), null, null, null, null, null, false)
                        bulkDialog = null
                        exitSelection()
                    },
                ) { Text("Apply", color = SafetyOrange) }
            },
            dismissButton = { TextButton(onClick = { bulkDialog = null }) { Text("Cancel", color = colors.muted) } },
        )

        BulkDialogKind.TRADES -> AlertDialog(
            onDismissRequest = { bulkDialog = null },
            containerColor = colors.card,
            title = { Text("Set trades", color = colors.onCanvas) },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allTrades.forEach { t ->
                        JobsiteFilterChip(
                            label = t,
                            selected = t in tradesDraft,
                            showCheckmark = true,
                            onClick = {
                                tradesDraft = if (t in tradesDraft) tradesDraft - t else tradesDraft + t
                            },
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        onBulkUpdate(
                            selectedIds.toList(), null, null, null,
                            tradesDraft.toList().ifEmpty { listOf("General") },
                            null, null, false,
                        )
                        bulkDialog = null
                        exitSelection()
                    },
                ) { Text("Apply", color = SafetyOrange) }
            },
            dismissButton = { TextButton(onClick = { bulkDialog = null }) { Text("Cancel", color = colors.muted) } },
        )

        BulkDialogKind.SUBS -> AlertDialog(
            onDismissRequest = { bulkDialog = null },
            containerColor = colors.card,
            title = { Text("Assign subcontractors", color = colors.onCanvas) },
            text = {
                if (project.subcontractors.isEmpty()) {
                    Text("No subcontractors configured in Project Settings yet.", color = colors.muted)
                } else {
                    Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                        project.subcontractors.forEach { sub ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Checkbox(
                                    checked = sub in subsDraft,
                                    onCheckedChange = { checked ->
                                        subsDraft = if (checked) subsDraft + sub else subsDraft - sub
                                    },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = SafetyOrangeFilled,
                                        checkmarkColor = Color.White,
                                    ),
                                )
                                Text(sub, color = colors.onCanvas)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        onBulkUpdate(selectedIds.toList(), null, null, null, null, subsDraft.toList(), null, false)
                        bulkDialog = null
                        exitSelection()
                    },
                ) { Text("Apply", color = SafetyOrange) }
            },
            dismissButton = { TextButton(onClick = { bulkDialog = null }) { Text("Cancel", color = colors.muted) } },
        )

        BulkDialogKind.DUE_DATE -> JobsiteDatePickerDialog(
            initialIsoDate = null,
            onDismiss = { bulkDialog = null },
            onConfirm = { iso ->
                onBulkUpdate(selectedIds.toList(), null, null, null, null, null, iso, true)
                bulkDialog = null
                exitSelection()
            },
        )

        BulkDialogKind.DELETE -> AlertDialog(
            onDismissRequest = { bulkDialog = null },
            containerColor = colors.card,
            title = {
                Text(
                    if (selectedIds.size == 1) "Delete 1 item?" else "Delete ${selectedIds.size} items?",
                    color = colors.onCanvas,
                )
            },
            text = {
                Text(
                    if (selectedIds.size == 1) "This item will move to Recently Deleted for 30 days."
                    else "These ${selectedIds.size} items will move to Recently Deleted for 30 days.",
                    color = colors.muted,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        val ids = selectedIds.toList()
                        bulkDialog = null
                        onBulkDelete(ids)
                        exitSelection()
                    },
                ) { Text("Delete", color = colors.danger) }
            },
            dismissButton = { TextButton(onClick = { bulkDialog = null }) { Text("Cancel", color = colors.muted) } },
        )

        null -> Unit
    }
}

@Composable
private fun StatusCountChip(
    status: PunchStatus,
    count: Int,
    active: Boolean,
    dimmed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalJobsiteColors.current
    val col = status.color()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (active) col.copy(alpha = 0.2f) else Color.Transparent,
        border = BorderStroke(1.dp, if (active) col.copy(alpha = 0.6f) else Color.Transparent),
        modifier = modifier.alpha(if (dimmed) 0.55f else 1f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontFamily = JetBrainsMonoFontFamily,
                color = col,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
            )
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val colors = LocalJobsiteColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = colors.onCanvas, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = SafetyOrangeFilled),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PunchItemCardRow(
    item: PunchItemEntity,
    isSelected: Boolean,
    selectionMode: Boolean,
    leadPhoto: PhotoEntity?,
    photoCount: Int,
    onOpenItem: (Long) -> Unit,
    onCycleStatus: (Long) -> Unit,
    onRestoreItems: (List<Long>) -> Unit,
    onBulkDelete: (List<Long>) -> Unit,
    onToggleSelection: (Long) -> Unit,
    onEnterSelection: (Long) -> Unit,
) {
    val colors = LocalJobsiteColors.current
    val haptic = LocalHapticFeedback.current
    val isDeleted = item.deletedAt != null
    val (tradesVisible, tradesMore) = summarizeCardTrades(item.trades, item.trade)

    val cardContent: @Composable () -> Unit = {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isSelected) SafetyOrange.copy(alpha = 0.14f) else colors.card,
            tonalElevation = if (isSelected) 4.dp else 1.dp,
            border = BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) SafetyOrange else colors.hairline,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (isDeleted) 0.65f else 1f)
                .clip(RoundedCornerShape(16.dp))
                .combinedClickable(
                    onClick = {
                        if (selectionMode && !isDeleted) {
                            onToggleSelection(item.id)
                        } else if (!isDeleted) {
                            onOpenItem(item.id)
                        }
                    },
                    onLongClick = {
                        if (!isDeleted) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onEnterSelection(item.id)
                        }
                    },
                )
                .testTag("punch_item_card_${item.itemNumber}"),
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                if (selectionMode && !isDeleted) {
                    Box(
                        modifier = Modifier
                            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(
                                role = Role.Checkbox,
                                onClickLabel = if (isSelected) "Deselect item" else "Select item",
                                onClick = { onToggleSelection(item.id) },
                            )
                            .semantics {
                                contentDescription = if (isSelected) {
                                    "Selected item #${item.itemNumber}"
                                } else {
                                    "Select item #${item.itemNumber}"
                                }
                            }
                            .testTag("punch_item_checkbox_${item.itemNumber}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) SafetyOrangeFilled else Color.Transparent)
                                .border(
                                    1.5.dp,
                                    if (isSelected) SafetyOrangeFilled else colors.muted,
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }

                // Photo thumb
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(colors.input)
                        .border(1.dp, colors.hairline, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    val file = leadPhoto?.displayPath?.takeIf { it.isNotBlank() }?.let { File(it) }
                    if (file != null && file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = displayPunchTitle(item.title),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Icon(
                            Icons.Default.PhotoCamera,
                            contentDescription = null,
                            tint = colors.muted.copy(alpha = 0.5f),
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    if (photoCount > 1) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(4.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.Black.copy(alpha = 0.72f))
                                .padding(horizontal = 5.dp, vertical = 1.dp),
                        ) {
                            Text(
                                text = "+${photoCount - 1}",
                                color = Color.White,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "#${item.itemNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = SafetyOrange,
                        )
                        Text(
                            text = displayPunchTitle(item.title),
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.onCanvas,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (isDeleted) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = colors.danger.copy(alpha = 0.16f),
                                modifier = Modifier.weight(1f, fill = false),
                            ) {
                                Text(
                                    text = "Deleted · ${deletedCompactLabel(item.deletedAt)}",
                                    color = colors.danger,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            TextButton(
                                onClick = { onRestoreItems(listOf(item.id)) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            ) {
                                Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    "Restore",
                                    color = SafetyOrange,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        } else {
                            StatusPill(
                                status = item.status,
                                onClick = if (!selectionMode) {
                                    {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onCycleStatus(item.id)
                                    }
                                } else null,
                            )
                            PriorityPill(priority = item.priority)
                            if (item.dueDateIso != null) {
                                Text(
                                    text = item.dueDateIso,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = colors.muted,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                            }
                        }
                    }

                    if (item.location.isNotBlank()) {
                        Text(
                            text = "Room: ${item.location}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = if (tradesMore > 0) "Trade: $tradesVisible +$tradesMore" else "Trade: $tradesVisible",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (item.subcontractors.isNotEmpty()) {
                        Text(
                            text = partialCompletionLabel(item.subcontractors),
                            style = MaterialTheme.typography.labelSmall,
                            color = SafetyOrange.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    if (!isDeleted && !selectionMode) {
        val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
                if (value == SwipeToDismissBoxValue.EndToStart) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onBulkDelete(listOf(item.id))
                    true
                } else {
                    false
                }
            },
        )
        SwipeToDismissBox(
            state = dismissState,
            enableDismissFromStartToEnd = false,
            backgroundContent = {
                val bgColor by animateColorAsState(
                    targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                        colors.danger
                    } else {
                        colors.danger.copy(alpha = 0.25f)
                    },
                    label = "swipe_bg",
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(16.dp))
                        .background(bgColor)
                        .padding(horizontal = 20.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Delete item",
                        tint = Color.White,
                    )
                }
            },
        ) {
            cardContent()
        }
    } else {
        cardContent()
    }
}

@Composable
private fun DeletedPlaceholderRow(
    placeholder: PunchListRow.DeletedPlaceholder,
    selectionMode: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalJobsiteColors.current
    val shape = RoundedCornerShape(10.dp)
    val bgColor = if (colors.isDark) {
        colors.input.copy(alpha = 0.65f)
    } else {
        colors.card.copy(alpha = 0.65f)
    }
    val borderColor = colors.hairline.copy(alpha = if (colors.isDark) 0.9f else 1f)
    val textColor = colors.muted.copy(alpha = 0.78f)
    val dashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }

    val labelText = remember(placeholder.startNumber, placeholder.endNumber) {
        buildAnnotatedString {
            withStyle(
                SpanStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Medium,
                )
            ) {
                append(placeholder.numberPart)
            }
            append(" \u00B7 Deleted")
        }
    }

    val interactionModifier = if (selectionMode) {
        Modifier
    } else {
        Modifier.clickable(onClick = onClick)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(bgColor)
            .drawBehind {
                val strokePx = 1.dp.toPx()
                val half = strokePx / 2f
                val cornerPx = 10.dp.toPx()
                drawRoundRect(
                    color = borderColor,
                    topLeft = Offset(half, half),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(cornerPx, cornerPx),
                    style = Stroke(width = strokePx, pathEffect = dashEffect),
                )
            }
            .then(interactionModifier)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("deleted_placeholder_${placeholder.startNumber}_${placeholder.endNumber}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = labelText,
            style = MaterialTheme.typography.bodySmall,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (placeholder.hasRestorable && !selectionMode) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.muted.copy(alpha = 0.55f),
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
