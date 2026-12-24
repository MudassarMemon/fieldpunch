package com.fieldpunch.app.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.db.PhotoEntity
import com.fieldpunch.app.data.model.CompassHeading
import com.fieldpunch.app.data.model.PhotoMetadata
import com.fieldpunch.app.ui.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalkPhotosScreen(
    viewModel: WalkPhotosViewModel,
    onBack: () -> Unit,
    onStartWalk: () -> Unit,
    onConvert: (List<Long>) -> Unit,
    onOpenPhoto: (Long) -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var attachPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Walk Photos") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text("Uncategorized photos from a Quick Photo Walk. Select one or more, then convert them into a punch item or attach them to an existing item.")
                Spacer(Modifier.height(8.dp))
                Button(onClick = onStartWalk, modifier = Modifier.fillMaxWidth()) { Text("Start Quick Photo Walk") }
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { onConvert(viewModel.selectedIds()) },
                    enabled = ui.selected.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Convert selected to punch item") }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { attachPicker = true },
                    enabled = ui.selected.isNotEmpty() && ui.items.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Attach selected to existing item") }
                if (ui.selected.isNotEmpty()) {
                    TextButton(onClick = { viewModel.deleteSelected() }) { Text("Delete selected walk photos") }
                }
                ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            if (ui.photos.isEmpty()) {
                item { Text("No walk photos yet.") }
            }
            items(ui.photos, key = { it.id }) { photo ->
                WalkPhotoRow(
                    photo = photo,
                    filePath = viewModel.photoFile(photo).absolutePath,
                    selected = photo.id in ui.selected,
                    onToggle = { viewModel.toggle(photo.id) },
                    onOpen = { onOpenPhoto(photo.id) },
                )
            }
        }
    }

    if (attachPicker) {
        AlertDialog(
            onDismissRequest = { attachPicker = false },
            title = { Text("Attach to punch item") },
            text = {
                Column {
                    ui.items.forEach { item ->
                        TextButton(
                            onClick = {
                                attachPicker = false
                                viewModel.attachToItem(item.id) {}
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("#${item.itemNumber}  ${item.title}") }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { attachPicker = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun WalkPhotoRow(
    photo: PhotoEntity,
    filePath: String,
    selected: Boolean,
    onToggle: () -> Unit,
    onOpen: () -> Unit,
) {
    val bitmap = remember(filePath) {
        BitmapFactory.decodeFile(filePath)
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary) else Modifier)
            .clickable(onClick = onToggle),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = photo.caption.ifBlank { "Walk photo" },
                    modifier = Modifier
                        .size(84.dp)
                        .clickable(onClick = onOpen),
                    contentScale = ContentScale.Crop,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(if (selected) "Selected" else "Tap to select", style = MaterialTheme.typography.labelLarge)
                Text(photo.caption.ifBlank { "Walk photo" })
                Text(
                    PhotoMetadata(
                        photo.capturedAtMillis,
                        photo.latitude,
                        photo.longitude,
                        photo.compassHeadingDegrees,
                    ).summary(),
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(Formatters.timestamp(photo.capturedAtMillis), style = MaterialTheme.typography.bodySmall)
                Text(CompassHeading.format(photo.compassHeadingDegrees), style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = onOpen) { Text("Preview") }
            }
        }
    }
}
