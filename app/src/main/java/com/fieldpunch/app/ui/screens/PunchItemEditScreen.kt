package com.fieldpunch.app.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.UpdateKind
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.ui.Formatters
import com.fieldpunch.app.ui.PunchItemEditorActions
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PunchItemEditScreen(
    viewModel: PunchItemEditViewModel,
    onBack: () -> Unit,
    onFinished: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onMarkupPhoto: (Long) -> Unit,
    onMarkupSessionPhoto: (String) -> Unit,
    onAddPhotos: () -> Unit,
    onAddRewalk: () -> Unit,
    onDeleted: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var tradePicker by remember { mutableStateOf(false) }
    var subPicker by remember { mutableStateOf(false) }
    var editingPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    val creating = state.itemId == 0L

    fun requestBack() {
        if (creating && viewModel.hasUnsavedCreation()) {
            confirmExit = true
        } else {
            viewModel.flushAutosave()
            onBack()
        }
    }

    BackHandler { requestBack() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refreshSessionPhotos()
            if (event == Lifecycle.Event.ON_STOP) viewModel.flushAutosave()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.flushAutosave()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(Unit) { viewModel.refreshSessionPhotos() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (creating) "Details" else "Edit punch item") },
                navigationIcon = {
                    IconButton(onClick = { requestBack() }) {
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("Photos", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Button(onClick = onAddPhotos, modifier = Modifier.fillMaxWidth()) { Text("Add photos") }
            Spacer(Modifier.height(12.dp))
            state.sessionPhotos.forEach { photo ->
                SessionPhotoRow(
                    photo = photo,
                    onMarkup = { onMarkupSessionPhoto(photo.id) },
                    onDelete = { viewModel.deleteSessionPhoto(photo.id) },
                )
                Spacer(Modifier.height(8.dp))
            }
            state.photos.forEach { photo ->
                PhotoRow(
                    photo = photo,
                    file = viewModel.photoFile(photo),
                    onOpen = { onOpenPhoto(photo.id) },
                    onMarkup = { onMarkupPhoto(photo.id) },
                    onEdit = { editingPhoto = photo },
                    onDelete = { viewModel.deletePhoto(photo.id) },
                )
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.title,
                onValueChange = { value -> viewModel.update { it.copy(title = value, error = null) } },
                label = { Text("Title *") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.location,
                onValueChange = { value -> viewModel.update { it.copy(location = value) } },
                label = { Text("Location / room") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { tradePicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Trades: ${state.selectedTrades.joinToString(", ").ifBlank { "Select trades" }}")
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { subPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Subcontractors: ${state.selectedSubs.joinToString(", ").ifBlank { "Select subcontractors" }}")
            }
            if (state.assignedSubs.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(FieldPunchRepository.partialCompletionLabel(state.assignedSubs), style = MaterialTheme.typography.bodyMedium)
                state.assignedSubs.forEach { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = sub.isCompleted,
                            onCheckedChange = { viewModel.setSubCompleted(sub.subcontractorName, it) },
                        )
                        Text(
                            sub.subcontractorName,
                            textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Priority")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PunchPriority.entries.forEach { priority ->
                    FilterChip(
                        selected = state.priority == priority,
                        onClick = { viewModel.update { it.copy(priority = priority) } },
                        label = { Text(priority.label) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Status")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PunchStatus.entries.forEach { status ->
                    FilterChip(
                        selected = state.status == status,
                        onClick = { viewModel.update { it.copy(status = status) } },
                        label = { Text(status.label) },
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Due date: ${Formatters.epochDay(state.dueDateEpochDay)}")
            }
            if (state.dueDateEpochDay != null) {
                TextButton(onClick = { viewModel.update { it.copy(dueDateEpochDay = null) } }) {
                    Text("Clear due date")
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = state.notes,
                onValueChange = { value -> viewModel.update { it.copy(notes = value) } },
                label = { Text("Notes") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )
            state.createdAt?.let {
                Spacer(Modifier.height(8.dp))
                Text("Created ${Formatters.timestamp(it)}", style = MaterialTheme.typography.bodySmall)
            }
            state.updatedAt?.let {
                Text("Updated ${Formatters.timestamp(it)}", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.height(16.dp))
            Text("Updates & History", style = MaterialTheme.typography.titleMedium)
            if (!creating) {
                OutlinedTextField(
                    value = state.updateNote,
                    onValueChange = { value -> viewModel.update { it.copy(updateNote = value) } },
                    label = { Text("Add a note or comment") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { viewModel.addUpdateNote() }, modifier = Modifier.weight(1f)) { Text("Add note") }
                    Button(onClick = onAddRewalk, modifier = Modifier.weight(1f)) { Text("Add re-walk photos") }
                }
            } else {
                Text("Save the item to start the history log.")
            }
            Spacer(Modifier.height(8.dp))
            state.updates.forEach { row ->
                Text(
                    "${Formatters.timestamp(row.update.createdAt)} · ${UpdateKind.fromStorage(row.update.kind).label}",
                    style = MaterialTheme.typography.labelLarge,
                )
                Text(row.update.body)
                row.photos.forEach { photo ->
                    PhotoRow(
                        photo = photo,
                        file = viewModel.photoFile(photo),
                        onOpen = { onOpenPhoto(photo.id) },
                        onMarkup = { onMarkupPhoto(photo.id) },
                        onEdit = { editingPhoto = photo },
                        onDelete = { viewModel.deletePhoto(photo.id) },
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.savedMessage?.let { Text(it) }
            Spacer(Modifier.height(16.dp))
            Button(onClick = { viewModel.save { onFinished() } }, modifier = Modifier.fillMaxWidth()) {
                Text("Save")
            }
            if (PunchItemEditorActions.showSaveDraft(state.itemId)) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { viewModel.saveDraft { onFinished() } }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save Draft")
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (creating) "Discard" else "Delete punch item")
            }
        }
    }

    if (tradePicker) {
        MultiSelectDialog(
            title = "Trades",
            options = state.availableTrades,
            selected = state.selectedTrades,
            addLabel = "+ Add new Trade",
            onToggle = viewModel::toggleTrade,
            onAdd = viewModel::addTrade,
            onDismiss = { tradePicker = false },
        )
    }
    if (subPicker) {
        MultiSelectDialog(
            title = "Subcontractors",
            options = state.availableSubs,
            selected = state.selectedSubs,
            addLabel = "+ Add new Subcontractor",
            onToggle = viewModel::toggleSub,
            onAdd = viewModel::addSub,
            onDismiss = { subPicker = false },
        )
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = state.dueDateEpochDay?.let {
                LocalDate.ofEpochDay(it).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli()
            },
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        val day = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                        viewModel.update { it.copy(dueDateEpochDay = day) }
                    }
                    showDatePicker = false
                }) { Text("Set date") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancel") } },
        ) {
            DatePicker(state = pickerState)
        }
    }

    editingPhoto?.let { photo ->
        var tag by remember(photo.id) { mutableStateOf(PhotoTag.fromStorage(photo.tag)) }
        var caption by remember(photo.id) { mutableStateOf(photo.caption) }
        AlertDialog(
            onDismissRequest = { editingPhoto = null },
            title = { Text("Edit photo") },
            text = {
                Column {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhotoTag.entries.forEach { value ->
                            FilterChip(selected = tag == value, onClick = { tag = value }, label = { Text(value.label) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Caption") })
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.updatePhotoMeta(photo, tag, caption)
                    editingPhoto = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingPhoto = null }) { Text("Cancel") } },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (creating) "Discard item?" else "Delete punch item?") },
            text = { Text(if (creating) "Captured photos and details for this item will be discarded." else "Photos attached to this item will also be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteItem(onDeleted)
                }) { Text(if (creating) "Discard" else "Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    if (confirmExit) {
        UnsavedCreationDialog(
            onSaveDraft = {
                confirmExit = false
                viewModel.saveDraft { onFinished() }
            },
            onDiscard = {
                confirmExit = false
                viewModel.discardCreation()
                onFinished()
            },
            onCancel = { confirmExit = false },
        )
    }
}

@Composable
private fun MultiSelectDialog(
    title: String,
    options: List<String>,
    selected: List<String>,
    addLabel: String,
    onToggle: (String) -> Unit,
    onAdd: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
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
                        Checkbox(checked = option in selected, onCheckedChange = { onToggle(option) })
                        Text(option)
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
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
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun SessionPhotoRow(
    photo: SessionPhoto,
    onMarkup: () -> Unit,
    onDelete: () -> Unit,
) {
    val bitmap = remember(photo.displayFile.absolutePath, photo.displayFile.lastModified()) {
        if (photo.displayFile.exists()) BitmapFactory.decodeFile(photo.displayFile.absolutePath) else null
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "Captured photo",
                modifier = Modifier
                    .size(84.dp)
                    .clickable(onClick = onMarkup),
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.weight(1f)) {
            Text(photo.metadata.summary(), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onMarkup) { Text("Edit markup") }
            TextButton(onClick = onDelete) { Text("Delete photo") }
        }
    }
}

@Composable
private fun PhotoRow(
    photo: PhotoEntity,
    file: File,
    onOpen: () -> Unit,
    onMarkup: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val bitmap = remember(file.absolutePath, file.lastModified()) {
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = photo.caption.ifBlank { photo.tag },
                modifier = Modifier
                    .size(84.dp)
                    .clickable(onClick = onOpen),
                contentScale = ContentScale.Crop,
            )
        }
        Column(Modifier.weight(1f)) {
            Text("${PhotoTag.fromStorage(photo.tag).label}${if (photo.caption.isNotBlank()) " · ${photo.caption}" else ""}")
            Text(photoMetadataSummary(photo), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = onOpen) { Text("Preview") }
            TextButton(onClick = onMarkup) { Text("Mark up photo") }
            TextButton(onClick = onEdit) { Text("Edit tag / caption") }
            TextButton(onClick = onDelete) { Text("Delete photo") }
        }
    }
}

private fun photoMetadataSummary(photo: PhotoEntity): String =
    com.fieldpunch.app.data.model.PhotoMetadata(
        photo.capturedAtMillis,
        photo.latitude,
        photo.longitude,
        photo.compassHeadingDegrees,
    ).summary()
