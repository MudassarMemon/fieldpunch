package com.fieldpunch.app.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.RecentlyDeleted
import com.fieldpunch.app.data.model.RecentlyDeletedNotices
import com.fieldpunch.app.export.ExportKind
import com.fieldpunch.app.export.pdf.PdfExportOptions
import com.fieldpunch.app.ui.EmptyStateHintOverlay
import com.fieldpunch.app.ui.EmptyStateHints
import com.fieldpunch.app.ui.Formatters
import com.fieldpunch.app.ui.JobsiteCardShape
import com.fieldpunch.app.ui.JobsiteFab
import com.fieldpunch.app.ui.JobsiteFilterChip
import com.fieldpunch.app.ui.JobsiteOutlinedButton
import com.fieldpunch.app.ui.JobsiteOutlinedIconButton
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteStatusPill
import com.fieldpunch.app.ui.JobsiteThumbShape
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.LocationRoomField
import com.fieldpunch.app.ui.MultiSelectDialog
import com.fieldpunch.app.ui.PunchGroupBy
import com.fieldpunch.app.ui.PunchTitles
import com.fieldpunch.app.ui.jobsiteCardBorder
import com.fieldpunch.app.ui.rememberSampledBitmap
import com.fieldpunch.app.ui.theme.JobsiteColors
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ProjectDetailScreen(
    viewModel: ProjectDetailViewModel,
    notices: RecentlyDeletedNotices,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddItem: () -> Unit,
    onOpenItem: (Long) -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val notice by notices.notice.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showExport by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    var showBulkUpdate by remember { mutableStateOf(false) }
    var bulkSheet by remember { mutableStateOf<BulkAction?>(null) }
    var locationDraft by remember { mutableStateOf("") }
    var locationFocused by remember { mutableStateOf(false) }
    var locationSuggestionsOpen by remember { mutableStateOf(false) }
    var tradeDraft by remember { mutableStateOf(listOf("General")) }
    var subDraft by remember { mutableStateOf(emptyList<String>()) }
    var showDatePicker by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val projectId = ui.project?.id

    LaunchedEffect(notice, projectId) {
        val current = notice ?: return@LaunchedEffect
        if (projectId == null || current.projectId != projectId) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = current.message(),
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.restoreItems(current.itemIds)
        }
        notices.clear()
    }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.copyExport(uri)
                saveMessage = "Saved to device"
            }
        }
    }

    BackHandler(enabled = ui.selectionMode) { viewModel.exitSelection() }

    Box(Modifier.fillMaxSize()) {
    JobsiteScaffold(
        topBar = {
            if (ui.selectionMode) {
                JobsiteTopAppBar(
                    title = { Text("${ui.selectedCount} selected") },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.exitSelection() }) {
                            Icon(Icons.Default.Close, contentDescription = "Exit selection")
                        }
                    },
                    actions = {
                        TextButton(onClick = { viewModel.selectAllVisible() }) {
                            Text("Select all", color = JobsiteColors.SafetyOrange)
                        }
                    },
                )
            } else {
                JobsiteTopAppBar(
                    title = { Text(ui.project?.name ?: "Project") },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = "Project settings")
                        }
                        IconButton(onClick = { showExport = true }) {
                            Icon(Icons.Default.IosShare, contentDescription = "Share / Export")
                        }
                    },
                )
            }
        },
        floatingActionButton = {
            if (!ui.selectionMode) {
                JobsiteFab(
                    onClick = onAddItem,
                    contentDescription = "Add punch item",
                    icon = Icons.Default.Add,
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (ui.selectionMode && ui.selectedCount > 0) {
                BulkActionBar(
                    onUpdate = { showBulkUpdate = true },
                    onDelete = { confirmBulkDelete = true },
                )
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(JobsiteColors.Canvas)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    StatusCount("Draft", ui.counts.draft, JobsiteColors.Draft)
                    StatusCount("Open", ui.counts.open, JobsiteColors.Open)
                    StatusCount("In Progress", ui.counts.inProgress, JobsiteColors.InProgress)
                    StatusCount("Closed", ui.counts.closed, JobsiteColors.Closed)
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    JobsiteOutlinedTextField(
                        value = ui.filters.query,
                        onValueChange = viewModel::setQuery,
                        placeholder = { Text("Search") },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                    )
                    Spacer(Modifier.width(8.dp))
                    BadgedBox(badge = {
                        if (ui.filters.hasActiveFilters) Badge(containerColor = JobsiteColors.SafetyOrange)
                    }) {
                        JobsiteOutlinedIconButton(
                            onClick = { showFilters = true },
                            contentDescription = "Filter and group",
                            icon = Icons.Default.FilterList,
                        )
                    }
                }
            }
            HorizontalDivider(color = JobsiteColors.Hairline)
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(JobsiteColors.Canvas)
                    .testTag("punch-list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (ui.items.isEmpty()) {
                    item {
                        val message = if (ui.filters.hasActiveFilters) {
                            "No punch items match the current filters."
                        } else {
                            "No punchlist items to display, click '+' to create a new punchlist item."
                        }
                        Text(
                            text = message,
                            style = MaterialTheme.typography.bodyLarge,
                            color = JobsiteColors.Muted,
                            modifier = Modifier.padding(vertical = 32.dp),
                        )
                    }
                }
                ui.groups.forEach { group ->
                    group.header?.let { header ->
                        item(key = "header-$header") {
                            Text(header, style = MaterialTheme.typography.titleSmall, color = JobsiteColors.Muted)
                        }
                    }
                    items(group.items, key = { "${group.header.orEmpty()}-${it.id}" }) { item ->
                        if (item.deletedAt != null) {
                            DeletedPunchItemRow(
                                item = item,
                                onRestore = { viewModel.restoreItem(item.id) },
                            )
                        } else {
                            val photoCount = ui.photos.count { it.punchItemId == item.id && it.updateId == null }
                            PunchItemCard(
                                item = item,
                                photoCount = photoCount,
                                leadPhoto = viewModel.leadPhotoFile(item.id, ui.photos),
                                selected = item.id in ui.selectedIds,
                                selectionMode = ui.selectionMode,
                                onOpen = { onOpenItem(item.id) },
                                onLongPress = { viewModel.enterSelection(item) },
                                onToggle = { viewModel.toggleSelection(item) },
                                onCycleStatus = { viewModel.cycleStatus(item.id) },
                            )
                        }
                    }
                }
            }
        }
    }
    EmptyStateHintOverlay(
        visible = ui.project != null && EmptyStateHints.showPunchListHint(ui.activeItemCount),
        text = EmptyStateHints.PUNCH_HINT,
    )
    }

    if (showFilters) {
        ModalBottomSheet(
            onDismissRequest = { showFilters = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = JobsiteColors.Card,
            contentColor = JobsiteColors.OnCanvas,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            ) {
                Text("Filter & Group By", style = MaterialTheme.typography.titleMedium, color = JobsiteColors.OnCanvas)
                Spacer(Modifier.height(12.dp))
                Text("Group by", style = MaterialTheme.typography.labelLarge, color = JobsiteColors.Muted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PunchGroupBy.entries.forEach { group ->
                        JobsiteFilterChip(
                            selected = ui.filters.groupBy == group,
                            onClick = { viewModel.setGroupBy(group) },
                            label = group.label,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Status", style = MaterialTheme.typography.labelLarge, color = JobsiteColors.Muted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    JobsiteFilterChip(selected = ui.filters.status == null, onClick = { viewModel.setStatus(null) }, label = "All")
                    PunchStatus.entries.forEach { status ->
                        JobsiteFilterChip(
                            selected = ui.filters.status == status,
                            onClick = { viewModel.setStatus(status) },
                            label = status.label,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Trade", style = MaterialTheme.typography.labelLarge, color = JobsiteColors.Muted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    JobsiteFilterChip(selected = ui.filters.trade == null, onClick = { viewModel.setTrade(null) }, label = "All trades")
                    ui.trades.forEach { trade ->
                        JobsiteFilterChip(
                            selected = ui.filters.trade == trade,
                            onClick = { viewModel.setTrade(trade) },
                            label = trade,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Priority", style = MaterialTheme.typography.labelLarge, color = JobsiteColors.Muted)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    JobsiteFilterChip(selected = ui.filters.priority == null, onClick = { viewModel.setPriority(null) }, label = "All")
                    PunchPriority.entries.forEach { priority ->
                        JobsiteFilterChip(
                            selected = ui.filters.priority == priority,
                            onClick = { viewModel.setPriority(priority) },
                            label = priority.label,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        if (ui.deletedCount > 0) "Show deleted (${ui.deletedCount})" else "Show deleted",
                        style = MaterialTheme.typography.bodyLarge,
                        color = JobsiteColors.OnCanvas,
                    )
                    Switch(
                        checked = ui.filters.showDeleted,
                        onCheckedChange = viewModel::setShowDeleted,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = JobsiteColors.OnAccent,
                            checkedTrackColor = JobsiteColors.SafetyOrange,
                            uncheckedThumbColor = JobsiteColors.Muted,
                            uncheckedTrackColor = JobsiteColors.Input,
                        ),
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showExport) {
        ExportOptionsDialog(
            trades = ui.trades,
            exporting = ui.exporting,
            error = ui.exportError,
            onDismiss = { showExport = false },
            onExport = { kind, options -> viewModel.export(kind, options) },
        )
    }

    ui.lastExport?.let { artifact ->
        AlertDialog(
            onDismissRequest = {
                viewModel.clearExport()
                saveMessage = null
            },
            containerColor = JobsiteColors.Card,
            title = { Text("Export ready") },
            text = {
                Column {
                    Text(artifact.displayName)
                    artifact.pageCount?.let { Text("$it PDF pages") }
                    saveMessage?.let { Text(it) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val uri = viewModel.shareUri(artifact.file)
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = artifact.mimeType
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share ${artifact.displayName}"))
                }) { Text("Share") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { saveLauncher.launch(artifact.displayName) }) { Text("Save to Device") }
                    TextButton(onClick = {
                        viewModel.clearExport()
                        saveMessage = null
                        showExport = false
                    }) { Text("Done") }
                }
            },
        )
    }

    if (confirmBulkDelete) {
        val count = ui.selectedCount
        AlertDialog(
            onDismissRequest = { confirmBulkDelete = false },
            containerColor = JobsiteColors.Card,
            title = { Text(if (count == 1) "Delete 1 item?" else "Delete $count items?") },
            text = {
                Text(
                    if (count == 1) {
                        "This item will move to Recently Deleted for 30 days."
                    } else {
                        "These $count items will move to Recently Deleted for 30 days."
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmBulkDelete = false
                    val currentProjectId = ui.project?.id ?: return@TextButton
                    scope.launch {
                        val deleted = viewModel.deleteSelected()
                        notices.publish(
                            currentProjectId,
                            deleted.map { it.id },
                            deleted.map { it.itemNumber },
                        )
                    }
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmBulkDelete = false }) { Text("Cancel") }
            },
        )
    }

    if (showBulkUpdate) {
        ModalBottomSheet(
            onDismissRequest = { showBulkUpdate = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = JobsiteColors.Card,
            contentColor = JobsiteColors.OnCanvas,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp)
                    .testTag("bulk-update-sheet"),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Update selected", style = MaterialTheme.typography.titleMedium, color = JobsiteColors.OnCanvas)
                JobsiteOutlinedButton(
                    onClick = {
                        showBulkUpdate = false
                        locationDraft = ""
                        bulkSheet = BulkAction.LOCATION
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Location") }
                JobsiteOutlinedButton(
                    onClick = {
                        showBulkUpdate = false
                        bulkSheet = BulkAction.PRIORITY
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Priority") }
                JobsiteOutlinedButton(
                    onClick = {
                        showBulkUpdate = false
                        bulkSheet = BulkAction.STATUS
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Status") }
                JobsiteOutlinedButton(
                    onClick = {
                        showBulkUpdate = false
                        tradeDraft = listOf("General")
                        bulkSheet = BulkAction.TRADES
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Trades") }
                JobsiteOutlinedButton(
                    onClick = {
                        showBulkUpdate = false
                        subDraft = emptyList()
                        bulkSheet = BulkAction.SUBS
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Subcontractors") }
                JobsiteOutlinedButton(
                    onClick = {
                        showBulkUpdate = false
                        showDatePicker = true
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Due date") }
            }
        }
    }

    if (bulkSheet == BulkAction.LOCATION) {
        AlertDialog(
            onDismissRequest = { bulkSheet = null },
            containerColor = JobsiteColors.Card,
            title = { Text("Set location / room") },
            text = {
                LocationRoomField(
                    value = locationDraft,
                    projectLocations = ui.projectLocations,
                    suggestionsOpen = locationFocused && locationSuggestionsOpen,
                    onValueChange = {
                        locationSuggestionsOpen = true
                        locationDraft = it
                    },
                    onFocusChanged = { focused ->
                        locationFocused = focused
                        if (focused) locationSuggestionsOpen = true
                    },
                    onPickLocation = {
                        locationSuggestionsOpen = false
                        locationDraft = it
                    },
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    bulkSheet = null
                    scope.launch { viewModel.setSelectedLocation(locationDraft) }
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { bulkSheet = null }) { Text("Cancel") } },
        )
    }

    if (bulkSheet == BulkAction.PRIORITY) {
        AlertDialog(
            onDismissRequest = { bulkSheet = null },
            containerColor = JobsiteColors.Card,
            title = { Text("Set priority") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PunchPriority.entries.forEach { priority ->
                        JobsiteFilterChip(
                            selected = false,
                            onClick = {
                                bulkSheet = null
                                scope.launch { viewModel.setSelectedPriority(priority) }
                            },
                            label = priority.label,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { bulkSheet = null }) { Text("Cancel") } },
        )
    }

    if (bulkSheet == BulkAction.STATUS) {
        AlertDialog(
            onDismissRequest = { bulkSheet = null },
            containerColor = JobsiteColors.Card,
            title = { Text("Set status") },
            text = {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PunchStatus.entries.forEach { status ->
                        JobsiteFilterChip(
                            selected = false,
                            onClick = {
                                bulkSheet = null
                                scope.launch { viewModel.setSelectedStatus(status) }
                            },
                            label = status.label,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { bulkSheet = null }) { Text("Cancel") } },
        )
    }

    if (bulkSheet == BulkAction.TRADES) {
        BulkNamePickerDialog(
            title = "Set trades",
            options = ui.projectTrades,
            selected = tradeDraft,
            addLabel = "+ Add new Trade",
            onToggle = { name ->
                tradeDraft = tradeDraft.toMutableList().also { next ->
                    if (!next.remove(name)) next += name
                    if (next.isEmpty()) next += "General"
                }
            },
            onAdd = { name ->
                scope.launch {
                    val saved = viewModel.addProjectTrade(name)
                    tradeDraft = (tradeDraft + saved).distinct()
                }
            },
            onApply = {
                bulkSheet = null
                scope.launch { viewModel.setSelectedTrades(tradeDraft) }
            },
            onDismiss = { bulkSheet = null },
        )
    }

    if (bulkSheet == BulkAction.SUBS) {
        BulkNamePickerDialog(
            title = "Set subcontractors",
            options = ui.projectSubs,
            selected = subDraft,
            addLabel = "+ Add new Subcontractor",
            onToggle = { name ->
                subDraft = subDraft.toMutableList().also { next ->
                    if (!next.remove(name)) next += name
                }
            },
            onAdd = { name ->
                scope.launch {
                    val saved = viewModel.addProjectSubcontractor(name)
                    subDraft = (subDraft + saved).distinct()
                }
            },
            onApply = {
                bulkSheet = null
                scope.launch { viewModel.setSelectedSubcontractors(subDraft) }
            },
            onDismiss = { bulkSheet = null },
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        scope.launch { viewModel.setSelectedDueDate(day) }
                    }
                    showDatePicker = false
                }) { Text("Set date") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        showDatePicker = false
                        scope.launch { viewModel.setSelectedDueDate(null) }
                    }) { Text("Clear due date") }
                    TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
                }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun StatusCount(label: String, count: Int, color: androidx.compose.ui.graphics.Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = JobsiteColors.Muted)
        Text(
            count.toString(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = color,
        )
    }
}

@Composable
private fun DeletedPunchItemRow(
    item: PunchItemEntity,
    onRestore: () -> Unit,
) {
    val remaining = item.deletedAt?.let { RecentlyDeleted.compactRemainingLabel(it) } ?: "Deleted"
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(JobsiteColors.Input)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            "#${item.itemNumber} · Deleted · $remaining",
            style = MaterialTheme.typography.bodyMedium,
            color = JobsiteColors.Muted,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onRestore) {
            Text("Restore", color = JobsiteColors.SafetyOrange)
        }
    }
}

@Composable
private fun PunchItemCard(
    item: PunchItemEntity,
    photoCount: Int,
    leadPhoto: File?,
    selected: Boolean,
    selectionMode: Boolean,
    onOpen: () -> Unit,
    onLongPress: () -> Unit,
    onToggle: () -> Unit,
    onCycleStatus: () -> Unit,
) {
    val status = PunchStatus.fromStorage(item.status)
    val bitmap by rememberSampledBitmap(leadPhoto, maxEdge = 320)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = { if (selectionMode) onToggle() else onOpen() },
                onLongClick = onLongPress,
            ),
        shape = JobsiteCardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) JobsiteColors.Input else JobsiteColors.Card,
        ),
        border = if (selected) {
            androidx.compose.foundation.BorderStroke(2.dp, JobsiteColors.SafetyOrange)
        } else {
            jobsiteCardBorder()
        },
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .fillMaxHeight()
                    .background(JobsiteColors.status(status)),
            )
            Row(
                Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (bitmap != null) {
                    Image(
                        bitmap = bitmap!!,
                        contentDescription = "Lead photo",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(JobsiteThumbShape),
                        contentScale = ContentScale.Crop,
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(JobsiteThumbShape)
                            .background(JobsiteColors.Input),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "#${item.itemNumber}  ${PunchTitles.display(item.title)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = JobsiteColors.OnCanvas,
                    )
                    Text(
                        "${item.trade.ifBlank { "General" }}  ·  ${item.location.ifBlank { "No location" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = JobsiteColors.Muted,
                    )
                    Text(
                        "${PunchPriority.fromStorage(item.priority).label}  ·  ${item.assignee.ifBlank { "Unassigned" }}  ·  ${Formatters.photoCount(photoCount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = JobsiteColors.Muted,
                    )
                    Spacer(Modifier.height(8.dp))
                    JobsiteStatusPill(
                        status = status,
                        onClick = { if (selectionMode) onToggle() else onCycleStatus() },
                    )
                }
            }
        }
    }
}

private enum class BulkAction { LOCATION, PRIORITY, STATUS, TRADES, SUBS }

@Composable
private fun BulkNamePickerDialog(
    title: String,
    options: List<String>,
    selected: List<String>,
    addLabel: String,
    onToggle: (String) -> Unit,
    onAdd: (String) -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JobsiteColors.Card,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(option) },
                    ) {
                        androidx.compose.material3.Checkbox(
                            checked = option in selected,
                            onCheckedChange = { onToggle(option) },
                            colors = com.fieldpunch.app.ui.jobsiteCheckboxColors(),
                        )
                        Text(option, color = JobsiteColors.OnCanvas)
                    }
                }
                Spacer(Modifier.height(8.dp))
                JobsiteOutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text(addLabel) },
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(
                    onClick = {
                        if (draft.isNotBlank()) {
                            onAdd(draft)
                            draft = ""
                        }
                    },
                ) { Text(addLabel) }
            }
        },
        confirmButton = { TextButton(onClick = onApply) { Text("Apply") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BulkActionBar(
    onUpdate: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(JobsiteColors.Card)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("bulk-action-bar"),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        JobsiteOutlinedButton(
            onClick = onUpdate,
            modifier = Modifier.weight(1f),
        ) { Text("Update") }
        JobsiteOutlinedButton(
            onClick = onDelete,
            modifier = Modifier.weight(1f),
        ) { Text("Delete") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExportOptionsDialog(
    trades: List<String>,
    exporting: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onExport: (ExportKind, PdfExportOptions) -> Unit,
) {
    var openOnly by remember { mutableStateOf(false) }
    var includeDrafts by remember { mutableStateOf(true) }
    var trade by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JobsiteColors.Card,
        title = { Text("Export report") },
        text = {
            Column {
                Text("Choose which punch items to include.", color = JobsiteColors.Muted)
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobsiteFilterChip(selected = !openOnly, onClick = { openOnly = false }, label = "All items")
                    JobsiteFilterChip(selected = openOnly, onClick = { openOnly = true }, label = "Open & In Progress")
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobsiteFilterChip(selected = includeDrafts, onClick = { includeDrafts = true }, label = "Include drafts")
                    JobsiteFilterChip(selected = !includeDrafts, onClick = { includeDrafts = false }, label = "Hide drafts")
                }
                Spacer(Modifier.height(8.dp))
                Text("Trade filter", color = JobsiteColors.Muted)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobsiteFilterChip(selected = trade == null, onClick = { trade = null }, label = "All trades")
                    trades.forEach { value ->
                        JobsiteFilterChip(selected = trade == value, onClick = { trade = value }, label = value)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                if (exporting) Text("Generating export…")
            }
        },
        confirmButton = {
            TextButton(
                enabled = !exporting,
                onClick = { onExport(ExportKind.PDF, PdfExportOptions(openOnly, includeDrafts, trade)) },
            ) { Text("PDF Report") }
        },
        dismissButton = {
            Row {
                TextButton(
                    enabled = !exporting,
                    onClick = { onExport(ExportKind.CSV, PdfExportOptions(openOnly, includeDrafts, trade)) },
                ) { Text("CSV") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}
