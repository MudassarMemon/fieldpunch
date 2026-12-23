package com.fieldpunch.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.ExposedDropdownMenuAnchorType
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.model.ConstructionTrades
import com.fieldpunch.app.data.model.PhotoTag
import com.fieldpunch.app.data.model.PunchPriority
import com.fieldpunch.app.data.model.PunchStatus
import com.fieldpunch.app.ui.Formatters
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PunchItemEditScreen(
    viewModel: PunchItemEditViewModel,
    onBack: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onDeleted: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var tradeMenu by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var captureFile by remember { mutableStateOf<File?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var editingPhoto by remember { mutableStateOf<PhotoEntity?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) viewModel.flushAutosave()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.flushAutosave()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = captureFile
        if (success && file != null && file.exists()) {
            viewModel.addCapturedPhoto(file)
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val file = viewModel.cameraCaptureFile()
            captureFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            takePicture.launch(uri)
        } else {
            permissionMessage = "Camera permission is required to capture jobsite photos."
        }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) viewModel.addGalleryPhotos(uris)
    }

    fun launchCamera() {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val file = viewModel.cameraCaptureFile()
            captureFile = file
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            takePicture.launch(uri)
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (state.itemId == 0L) "New punch item" else "Edit punch item") },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.flushAutosave()
                        onBack()
                    }) {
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
            ExposedDropdownMenuBox(expanded = tradeMenu, onExpandedChange = { tradeMenu = it }) {
                OutlinedTextField(
                    value = if (state.useCustomTrade) "Custom" else state.trade,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Trade") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(tradeMenu) },
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )
                ExposedDropdownMenu(expanded = tradeMenu, onDismissRequest = { tradeMenu = false }) {
                    ConstructionTrades.seeded.forEach { trade ->
                        DropdownMenuItem(
                            text = { Text(trade) },
                            onClick = {
                                viewModel.update { it.copy(trade = trade, useCustomTrade = false) }
                                tradeMenu = false
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Custom trade") },
                        onClick = {
                            viewModel.update { it.copy(useCustomTrade = true) }
                            tradeMenu = false
                        },
                    )
                }
            }
            if (state.useCustomTrade) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = state.customTrade,
                    onValueChange = { value -> viewModel.update { it.copy(customTrade = value) } },
                    label = { Text("Custom trade") },
                    modifier = Modifier.fillMaxWidth(),
                )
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
            OutlinedTextField(
                value = state.assignee,
                onValueChange = { value -> viewModel.update { it.copy(assignee = value) } },
                label = { Text("Assigned subcontractor") },
                modifier = Modifier.fillMaxWidth(),
            )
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
            Text("Photos", style = MaterialTheme.typography.titleMedium)
            Text("Choose a tag and optional caption, then capture or pick photos. Files stay in app-private storage.")
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhotoTag.entries.forEach { tag ->
                    FilterChip(
                        selected = state.pendingTag == tag,
                        onClick = { viewModel.update { it.copy(pendingTag = tag) } },
                        label = { Text(tag.label) },
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = state.pendingCaption,
                onValueChange = { value -> viewModel.update { it.copy(pendingCaption = value) } },
                label = { Text("Caption for next photos") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { launchCamera() }, modifier = Modifier.weight(1f)) { Text("Take photo") }
                Button(
                    onClick = {
                        gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f),
                ) { Text("Add from gallery") }
            }
            permissionMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(12.dp))
            state.photos.forEach { photo ->
                PhotoRow(
                    photo = photo,
                    file = viewModel.photoFile(photo),
                    onOpen = { onOpenPhoto(photo.id) },
                    onEdit = { editingPhoto = photo },
                    onDelete = { viewModel.deletePhoto(photo.id) },
                )
                Spacer(Modifier.height(8.dp))
            }
            state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            state.savedMessage?.let { Text(it) }
            Spacer(Modifier.height(16.dp))
            Button(onClick = { viewModel.save { onBack() } }, modifier = Modifier.fillMaxWidth()) {
                Text("Save punch item")
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { confirmDelete = true }, modifier = Modifier.fillMaxWidth()) {
                Text(if (state.itemId == 0L) "Discard" else "Delete punch item")
            }
        }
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
            title = { Text(if (state.itemId == 0L) "Discard item?" else "Delete punch item?") },
            text = { Text("Photos attached to this item will also be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    viewModel.deleteItem(onDeleted)
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PhotoRow(
    photo: PhotoEntity,
    file: File,
    onOpen: () -> Unit,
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
            TextButton(onClick = onOpen) { Text("Preview") }
            TextButton(onClick = onEdit) { Text("Edit tag / caption") }
            TextButton(onClick = onDelete) { Text("Delete photo") }
        }
    }
}
