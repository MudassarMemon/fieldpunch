package com.fieldpunch.app.ui.screens

import android.content.Intent
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.db.PunchItemEntity
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.export.ExportKind
import com.fieldpunch.app.export.pdf.PdfExportOptions
import com.fieldpunch.app.ui.Formatters
import com.fieldpunch.app.ui.PunchGroupBy
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectDetailScreen(
    viewModel: ProjectDetailViewModel,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddItem: () -> Unit,
    onOpenItem: (Long) -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showExport by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PunchItemEntity?>(null) }
    var saveMessage by remember { mutableStateOf<String?>(null) }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) {
            scope.launch {
                viewModel.copyExport(uri)
                saveMessage = "Saved to device"
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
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
            FloatingActionButton(onClick = onAddItem) {
                Icon(Icons.Default.Add, contentDescription = "Add punch item")
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Text(
                        "Draft ${ui.counts.draft}   Open ${ui.counts.open}   In Progress ${ui.counts.inProgress}   Closed ${ui.counts.closed}",
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = ui.filters.query,
                            onValueChange = viewModel::setQuery,
                            label = { Text("Search") },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                        )
                        Spacer(Modifier.width(4.dp))
                        IconButton(onClick = { showFilters = true }) {
                            BadgedBox(badge = {
                                if (ui.filters.hasActiveFilters) Badge()
                            }) {
                                Icon(Icons.Default.FilterList, contentDescription = "Filter and group")
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface),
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 32.dp),
                        )
                    }
                }
                ui.groups.forEach { group ->
                    group.header?.let { header ->
                        item(key = "header-$header") {
                            Text(header, style = MaterialTheme.typography.titleSmall)
                        }
                    }
                    items(group.items, key = { "${group.header.orEmpty()}-${it.id}" }) { item ->
                        val photoCount = ui.photos.count { it.punchItemId == item.id && it.updateId == null }
                        PunchItemCard(
                            item = item,
                            photoCount = photoCount,
                            leadPhoto = viewModel.leadPhotoFile(item.id, ui.photos),
                            onOpen = { onOpenItem(item.id) },
                            onCycleStatus = { viewModel.cycleStatus(item.id) },
                            onDelete = { pendingDelete = item },
                        )
                    }
                }
            }
        }
    }

    if (showFilters) {
        ModalBottomSheet(
            onDismissRequest = { showFilters = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            Column(Modifier.padding(16.dp)) {
                Text("Filter & Group By", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(12.dp))
                Text("Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = ui.filters.status == null, onClick = { viewModel.setStatus(null) }, label = { Text("All") })
                    PunchStatus.entries.forEach { status ->
                        FilterChip(
                            selected = ui.filters.status == status,
                            onClick = { viewModel.setStatus(status) },
                            label = { Text(status.label) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Trade", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = ui.filters.trade == null, onClick = { viewModel.setTrade(null) }, label = { Text("All trades") })
                    ui.trades.forEach { trade ->
                        FilterChip(
                            selected = ui.filters.trade == trade,
                            onClick = { viewModel.setTrade(trade) },
                            label = { Text(trade) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Priority", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = ui.filters.priority == null, onClick = { viewModel.setPriority(null) }, label = { Text("All") })
                    PunchPriority.entries.forEach { priority ->
                        FilterChip(
                            selected = ui.filters.priority == priority,
                            onClick = { viewModel.setPriority(priority) },
                            label = { Text(priority.label) },
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Group by", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PunchGroupBy.entries.forEach { group ->
                        FilterChip(
                            selected = ui.filters.groupBy == group,
                            onClick = { viewModel.setGroupBy(group) },
                            label = { Text(group.label) },
                        )
                    }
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

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete punch item?") },
            text = { Text("This removes #${item.itemNumber} ${item.title} and its photos.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteItem(item.id)
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PunchItemCard(
    item: PunchItemEntity,
    photoCount: Int,
    leadPhoto: File?,
    onOpen: () -> Unit,
    onCycleStatus: () -> Unit,
    onDelete: () -> Unit,
) {
    val bitmap = remember(leadPhoto?.absolutePath, leadPhoto?.lastModified()) {
        leadPhoto?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Lead photo",
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                )
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text("#${item.itemNumber}  ${item.title}", style = MaterialTheme.typography.titleMedium)
                Text("${item.trade}  ·  ${item.location.ifBlank { "No location" }}", style = MaterialTheme.typography.bodySmall)
                Text(
                    "${PunchPriority.fromStorage(item.priority).label}  ·  ${item.assignee.ifBlank { "Unassigned" }}  ·  ${Formatters.epochDay(item.dueDateEpochDay)}",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(PunchStatus.fromStorage(item.status).label, style = MaterialTheme.typography.labelMedium)
                Text("$photoCount photos", style = MaterialTheme.typography.labelMedium)
                Spacer(Modifier.height(8.dp))
                AssistChip(
                    onClick = onCycleStatus,
                    label = { Text("Status: ${PunchStatus.fromStorage(item.status).label}") },
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete item")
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
        title = { Text("Export report") },
        text = {
            Column {
                Text("Choose which punch items to include.")
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = !openOnly, onClick = { openOnly = false }, label = { Text("All items") })
                    FilterChip(selected = openOnly, onClick = { openOnly = true }, label = { Text("Open & In Progress") })
                }
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = includeDrafts, onClick = { includeDrafts = true }, label = { Text("Include drafts") })
                    FilterChip(selected = !includeDrafts, onClick = { includeDrafts = false }, label = { Text("Hide drafts") })
                }
                Spacer(Modifier.height(8.dp))
                Text("Trade filter")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = trade == null, onClick = { trade = null }, label = { Text("All trades") })
                    trades.forEach { value ->
                        FilterChip(selected = trade == value, onClick = { trade = value }, label = { Text(value) })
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
