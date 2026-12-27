package com.fieldpunch.app.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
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
import com.fieldpunch.app.ui.JobsiteOutlinedIconButton
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteStatusPill
import com.fieldpunch.app.ui.JobsiteThumbShape
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.PunchGroupBy
import com.fieldpunch.app.ui.PunchTitles
import com.fieldpunch.app.ui.jobsiteCardBorder
import com.fieldpunch.app.ui.rememberSampledBitmap
import com.fieldpunch.app.ui.theme.JobsiteColors
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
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
    val snackbarHostState = remember { SnackbarHostState() }
    val projectId = ui.project?.id

    LaunchedEffect(notice, projectId) {
        val current = notice ?: return@LaunchedEffect
        if (projectId == null || current.projectId != projectId) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Item #${current.itemNumber} moved to Recently Deleted",
            actionLabel = "Undo",
            duration = SnackbarDuration.Long,
        )
        if (result == SnackbarResult.ActionPerformed) {
            viewModel.restoreItem(current.itemId)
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

    Box(Modifier.fillMaxSize()) {
    JobsiteScaffold(
        topBar = {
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
        },
        floatingActionButton = {
            JobsiteFab(
                onClick = onAddItem,
                contentDescription = "Add punch item",
                icon = Icons.Default.Add,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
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
                    .fillMaxSize()
                    .background(JobsiteColors.Canvas),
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
                                onOpen = { onOpenItem(item.id) },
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
    onOpen: () -> Unit,
    onCycleStatus: () -> Unit,
) {
    val status = PunchStatus.fromStorage(item.status)
    val bitmap by rememberSampledBitmap(leadPhoto, maxEdge = 320)
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = JobsiteCardShape,
        colors = CardDefaults.cardColors(containerColor = JobsiteColors.Card),
        border = jobsiteCardBorder(),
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
                    JobsiteStatusPill(status = status, onClick = onCycleStatus)
                }
            }
        }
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
