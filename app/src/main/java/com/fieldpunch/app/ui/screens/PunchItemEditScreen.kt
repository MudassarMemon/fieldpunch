package com.fieldpunch.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Label
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.db.PunchUpdateWithPhotos
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.data.model.UpdateKind
import com.fieldpunch.app.data.repo.FieldPunchRepository
import com.fieldpunch.app.ui.Formatters
import com.fieldpunch.app.ui.JobsiteCardShape
import com.fieldpunch.app.ui.JobsiteFilterChip
import com.fieldpunch.app.ui.JobsiteOutlinedButton
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsitePrimaryButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteThumbShape
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.ProjectLocations
import com.fieldpunch.app.ui.PunchItemEditorActions
import com.fieldpunch.app.ui.jobsiteCardBorder
import com.fieldpunch.app.ui.jobsiteCheckboxColors
import com.fieldpunch.app.ui.rememberSampledBitmap
import com.fieldpunch.app.ui.theme.JobsiteColors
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
    var locationFocused by remember { mutableStateOf(false) }
    var locationSuggestionsOpen by remember { mutableStateOf(false) }
    var editingPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var editingSessionPhoto by remember { mutableStateOf<SessionPhoto?>(null) }
    var previewSessionPhoto by remember { mutableStateOf<SessionPhoto?>(null) }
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

    JobsiteScaffold(
        topBar = {
            JobsiteTopAppBar(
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
            Text("Photos", style = MaterialTheme.typography.titleMedium, color = JobsiteColors.OnCanvas)
            Spacer(Modifier.height(8.dp))
            JobsitePrimaryButton(onClick = onAddPhotos, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PhotoCamera, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Add photos")
            }
            Spacer(Modifier.height(12.dp))
            if (state.sessionPhotos.isNotEmpty() || state.photos.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.sessionPhotos, key = { "session-${it.id}" }) { photo ->
                        SessionPhotoCard(
                            photo = photo,
                            onPreview = { previewSessionPhoto = photo },
                            onMarkup = { onMarkupSessionPhoto(photo.id) },
                            onEdit = { editingSessionPhoto = photo },
                            onDelete = { viewModel.deleteSessionPhoto(photo.id) },
                        )
                    }
                    items(state.photos, key = { "photo-${it.id}" }) { photo ->
                        SavedPhotoCard(
                            photo = photo,
                            file = viewModel.photoFile(photo),
                            onPreview = { onOpenPhoto(photo.id) },
                            onMarkup = { onMarkupPhoto(photo.id) },
                            onEdit = { editingPhoto = photo },
                            onDelete = { viewModel.deletePhoto(photo.id) },
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            JobsiteOutlinedTextField(
                value = state.title,
                onValueChange = { value -> viewModel.update { it.copy(title = value, error = null) } },
                label = { Text("Title *") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            LocationRoomField(
                value = state.location,
                projectLocations = state.projectLocations,
                suggestionsOpen = locationFocused && locationSuggestionsOpen,
                onValueChange = { value ->
                    locationSuggestionsOpen = true
                    viewModel.update { it.copy(location = value) }
                },
                onFocusChanged = { focused ->
                    locationFocused = focused
                    if (focused) locationSuggestionsOpen = true
                },
                onPickLocation = { location ->
                    locationSuggestionsOpen = false
                    viewModel.update { it.copy(location = location) }
                },
            )
            Spacer(Modifier.height(12.dp))
            JobsiteOutlinedButton(onClick = { tradePicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Trades: ${state.selectedTrades.joinToString(", ").ifBlank { "Select trades" }}")
            }
            Spacer(Modifier.height(12.dp))
            JobsiteOutlinedButton(onClick = { subPicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Subcontractors: ${state.selectedSubs.joinToString(", ").ifBlank { "Select subcontractors" }}")
            }
            if (state.assignedSubs.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    FieldPunchRepository.partialCompletionLabel(state.assignedSubs),
                    style = MaterialTheme.typography.bodyMedium,
                    color = JobsiteColors.Muted,
                )
                state.assignedSubs.forEach { sub ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = sub.isCompleted,
                            onCheckedChange = { viewModel.setSubCompleted(sub.subcontractorName, it) },
                            colors = jobsiteCheckboxColors(),
                        )
                        Text(
                            sub.subcontractorName,
                            color = JobsiteColors.OnCanvas,
                            textDecoration = if (sub.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Priority", color = JobsiteColors.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PunchPriority.entries.forEach { priority ->
                    JobsiteFilterChip(
                        selected = state.priority == priority,
                        onClick = { viewModel.update { it.copy(priority = priority) } },
                        label = priority.label,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Text("Status", color = JobsiteColors.Muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PunchStatus.entries.forEach { status ->
                    JobsiteFilterChip(
                        selected = state.status == status,
                        onClick = { viewModel.update { it.copy(status = status) } },
                        label = status.label,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            JobsiteOutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Due date: ${Formatters.epochDay(state.dueDateEpochDay)}")
            }
            if (state.dueDateEpochDay != null) {
                TextButton(onClick = { viewModel.update { it.copy(dueDateEpochDay = null) } }) {
                    Text("Clear due date")
                }
            }
            Spacer(Modifier.height(12.dp))
            JobsiteOutlinedTextField(
                value = state.notes,
                onValueChange = { value -> viewModel.update { it.copy(notes = value) } },
                label = { Text("Notes") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
            )
            state.createdAt?.let {
                Spacer(Modifier.height(8.dp))
                Text("Created ${Formatters.timestamp(it)}", style = MaterialTheme.typography.bodySmall, color = JobsiteColors.Muted)
            }
            state.updatedAt?.let {
                Text("Updated ${Formatters.timestamp(it)}", style = MaterialTheme.typography.bodySmall, color = JobsiteColors.Muted)
            }
            Spacer(Modifier.height(16.dp))
            Text("Updates & History", style = MaterialTheme.typography.titleMedium, color = JobsiteColors.OnCanvas)
            if (!creating) {
                Spacer(Modifier.height(8.dp))
                JobsiteOutlinedTextField(
                    value = state.updateNote,
                    onValueChange = { value -> viewModel.update { it.copy(updateNote = value) } },
                    label = { Text("Add a note or comment") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobsitePrimaryButton(onClick = { viewModel.addUpdateNote() }, modifier = Modifier.weight(1f)) {
                        Text("Add note", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    JobsitePrimaryButton(onClick = onAddRewalk, modifier = Modifier.weight(1f)) {
                        Text("Add re-walk photos", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else {
                Text("Save the item to start the history log.", color = JobsiteColors.Muted)
            }
            Spacer(Modifier.height(12.dp))
            state.updates.forEachIndexed { index, row ->
                HistoryTimelineEntry(
                    row = row,
                    isLast = index == state.updates.lastIndex,
                    photoFile = viewModel::photoFile,
                    onOpenPhoto = onOpenPhoto,
                    onMarkupPhoto = onMarkupPhoto,
                    onEditPhoto = { editingPhoto = it },
                    onDeletePhoto = { viewModel.deletePhoto(it) },
                )
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.savedMessage?.let { Text(it, color = JobsiteColors.Closed) }
            Spacer(Modifier.height(16.dp))
            JobsitePrimaryButton(onClick = { viewModel.save { onFinished() } }, modifier = Modifier.fillMaxWidth()) {
                Text("Save")
            }
            if (PunchItemEditorActions.showSaveDraft(state.itemId)) {
                Spacer(Modifier.height(8.dp))
                JobsiteOutlinedButton(onClick = { viewModel.saveDraft { onFinished() } }, modifier = Modifier.fillMaxWidth()) {
                    Text("Save Draft")
                }
            }
            Spacer(Modifier.height(8.dp))
            JobsiteOutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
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
        PhotoMetaDialog(
            initialTag = PhotoTag.fromStorage(photo.tag),
            initialCaption = photo.caption,
            onDismiss = { editingPhoto = null },
            onSave = { tag, caption ->
                viewModel.updatePhotoMeta(photo, tag, caption)
                editingPhoto = null
            },
        )
    }

    editingSessionPhoto?.let { photo ->
        PhotoMetaDialog(
            initialTag = photo.tag,
            initialCaption = photo.caption,
            onDismiss = { editingSessionPhoto = null },
            onSave = { tag, caption ->
                viewModel.updateSessionPhotoMeta(photo.id, tag, caption)
                editingSessionPhoto = null
            },
        )
    }

    previewSessionPhoto?.let { photo ->
        SessionPhotoPreviewDialog(photo = photo, onDismiss = { previewSessionPhoto = null })
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = JobsiteColors.Card,
            title = { Text(if (creating) "Discard item?" else "Delete punch item?") },
            text = { Text(if (creating) "Captured photos and details for this item will be discarded." else "This item will move to Recently Deleted for 30 days. Photos stay attached until it is permanently deleted.") },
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LocationRoomField(
    value: String,
    projectLocations: List<String>,
    suggestionsOpen: Boolean,
    onValueChange: (String) -> Unit,
    onFocusChanged: (Boolean) -> Unit,
    onPickLocation: (String) -> Unit,
) {
    val matches = remember(projectLocations, value) {
        ProjectLocations.matching(projectLocations, value)
    }
    val recentChips = remember(projectLocations) {
        ProjectLocations.recentChips(projectLocations)
    }
    val showSuggestions = suggestionsOpen && matches.isNotEmpty()

    Column(Modifier.fillMaxWidth()) {
        JobsiteOutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text("Location / room") },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { onFocusChanged(it.isFocused) },
        )
        if (showSuggestions) {
            Spacer(Modifier.height(4.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(JobsiteCardShape)
                    .background(JobsiteColors.Card)
                    .border(BorderStroke(1.dp, JobsiteColors.Hairline), JobsiteCardShape),
            ) {
                matches.forEach { suggestion ->
                    Text(
                        text = suggestion,
                        color = JobsiteColors.OnCanvas,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable { onPickLocation(suggestion) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
        }
        if (recentChips.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                recentChips.forEach { room ->
                    JobsiteFilterChip(
                        selected = ProjectLocations.matchesCurrent(value, room),
                        onClick = { onPickLocation(room) },
                        label = room,
                    )
                }
            }
        }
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
                        Checkbox(
                            checked = option in selected,
                            onCheckedChange = { onToggle(option) },
                            colors = jobsiteCheckboxColors(),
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
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhotoMetaDialog(
    initialTag: PhotoTag,
    initialCaption: String,
    onDismiss: () -> Unit,
    onSave: (PhotoTag, String) -> Unit,
) {
    var tag by remember { mutableStateOf(initialTag) }
    var caption by remember { mutableStateOf(initialCaption) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JobsiteColors.Card,
        title = { Text("Edit photo") },
        text = {
            Column {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoTag.entries.forEach { value ->
                        JobsiteFilterChip(selected = tag == value, onClick = { tag = value }, label = value.label)
                    }
                }
                Spacer(Modifier.height(8.dp))
                JobsiteOutlinedTextField(value = caption, onValueChange = { caption = it }, label = { Text("Caption") })
            }
        },
        confirmButton = { TextButton(onClick = { onSave(tag, caption) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SessionPhotoPreviewDialog(photo: SessionPhoto, onDismiss: () -> Unit) {
    val bitmap by rememberSampledBitmap(photo.displayFile, maxEdge = 1280)
    Dialog(onDismissRequest = onDismiss) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(JobsiteColors.Canvas)
                .padding(12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = "Preview photo",
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Fit,
                )
            } else {
                Text("Unable to load photo", color = JobsiteColors.OnCanvas)
            }
        }
    }
}

@Composable
private fun SessionPhotoCard(
    photo: SessionPhoto,
    onPreview: () -> Unit,
    onMarkup: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    PhotoActionCard(
        file = photo.displayFile,
        title = photo.tag.label + if (photo.caption.isNotBlank()) " · ${photo.caption}" else "",
        caption = photo.metadata.summary(),
        onPreview = onPreview,
        onMarkup = onMarkup,
        onEdit = onEdit,
        onDelete = onDelete,
    )
}

@Composable
private fun SavedPhotoCard(
    photo: PhotoEntity,
    file: File,
    onPreview: () -> Unit,
    onMarkup: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    PhotoActionCard(
        file = file,
        title = PhotoTag.fromStorage(photo.tag).label + if (photo.caption.isNotBlank()) " · ${photo.caption}" else "",
        caption = photoMetadataSummary(photo),
        onPreview = onPreview,
        onMarkup = onMarkup,
        onEdit = onEdit,
        onDelete = onDelete,
    )
}

@Composable
private fun PhotoActionCard(
    file: File,
    title: String,
    caption: String,
    onPreview: () -> Unit,
    onMarkup: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val bitmap by rememberSampledBitmap(file, maxEdge = 512)
    Card(
        modifier = Modifier.width(196.dp),
        shape = JobsiteCardShape,
        colors = CardDefaults.cardColors(containerColor = JobsiteColors.Card),
        border = jobsiteCardBorder(),
    ) {
        Column(Modifier.padding(8.dp)) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!,
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(JobsiteThumbShape)
                        .clickable(onClick = onPreview),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp)
                        .clip(JobsiteThumbShape)
                        .background(JobsiteColors.Input),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.labelLarge, color = JobsiteColors.OnCanvas, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(caption, style = MaterialTheme.typography.bodySmall, color = JobsiteColors.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                IconButton(onClick = onPreview) {
                    Icon(Icons.Default.Visibility, contentDescription = "Preview photo", tint = JobsiteColors.OnCanvas)
                }
                IconButton(onClick = onMarkup) {
                    Icon(Icons.Default.Edit, contentDescription = "Mark up photo", tint = JobsiteColors.OnCanvas)
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.AutoMirrored.Filled.Label, contentDescription = "Edit tag and caption", tint = JobsiteColors.OnCanvas)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete photo", tint = JobsiteColors.Open)
                }
            }
        }
    }
}

@Composable
private fun HistoryTimelineEntry(
    row: PunchUpdateWithPhotos,
    isLast: Boolean,
    photoFile: (PhotoEntity) -> File,
    onOpenPhoto: (Long) -> Unit,
    onMarkupPhoto: (Long) -> Unit,
    onEditPhoto: (PhotoEntity) -> Unit,
    onDeletePhoto: (Long) -> Unit,
) {
    val kind = UpdateKind.fromStorage(row.update.kind)
    val nodeColor = when (kind) {
        UpdateKind.STATUS_CHANGE -> JobsiteColors.InProgress
        UpdateKind.REWALK -> JobsiteColors.SafetyOrange
        UpdateKind.SUB_CHECKOFF -> JobsiteColors.Closed
        UpdateKind.SUB_REOPEN -> JobsiteColors.Open
        else -> JobsiteColors.Muted
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .padding(bottom = 8.dp),
    ) {
        Column(
            modifier = Modifier
                .width(20.dp)
                .fillMaxHeight(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(nodeColor),
            )
            if (!isLast) {
                Box(
                    Modifier
                        .width(2.dp)
                        .weight(1f)
                        .background(JobsiteColors.Hairline),
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                com.fieldpunch.app.ui.HistoryAuthor.historyMeta(
                    Formatters.timestamp(row.update.createdAt),
                    kind.label,
                    row.update.authorName,
                ),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = JobsiteColors.OnCanvas,
            )
            Text(row.update.body, color = JobsiteColors.Muted)
            if (row.photos.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(row.photos, key = { it.id }) { photo ->
                        SavedPhotoCard(
                            photo = photo,
                            file = photoFile(photo),
                            onPreview = { onOpenPhoto(photo.id) },
                            onMarkup = { onMarkupPhoto(photo.id) },
                            onEdit = { onEditPhoto(photo) },
                            onDelete = { onDeletePhoto(photo.id) },
                        )
                    }
                }
            }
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
