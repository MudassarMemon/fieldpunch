package com.fieldpunch.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.data.model.CompassHeading
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCaptureScreen(
    viewModel: PhotoCaptureViewModel,
    onBack: () -> Unit,
    onSkipPhoto: () -> Unit,
    onContinue: () -> Unit,
    onWalkSaved: () -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var captureFile by remember { mutableStateOf<File?>(null) }
    var permissionMessage by remember { mutableStateOf<String?>(null) }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel.refreshLiveLabels()
    }
    LaunchedEffect(Unit) {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine != PackageManager.PERMISSION_GRANTED && coarse != PackageManager.PERMISSION_GRANTED) {
            locationPermission.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
        while (true) {
            viewModel.refreshLiveLabels()
            delay(750)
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
            takePicture.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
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
            takePicture.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
        } else {
            cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (ui.walkMode) "Quick Photo Walk" else "Capture punch photos") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                .padding(16.dp),
        ) {
            Text("Each photo stores timestamp, GPS when available, and compass heading.")
            Spacer(Modifier.height(8.dp))
            Text("Heading: ${ui.headingLabel}", style = MaterialTheme.typography.bodyMedium)
            Text(ui.gpsLabel, style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { launchCamera() }, modifier = Modifier.fillMaxWidth()) {
                Text("Take photo")
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Pick multiple gallery photos") }
            if (!ui.walkMode) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onSkipPhoto, modifier = Modifier.fillMaxWidth()) {
                    Text("Skip photo")
                }
            }
            permissionMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Spacer(Modifier.height(16.dp))
            Text("${ui.photos.size} photo(s) in this batch", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ui.photos, key = { it.id }) { photo ->
                    SessionThumb(photo = photo, onRemove = { viewModel.removePhoto(photo.id) })
                }
            }
            Spacer(Modifier.weight(1f))
            if (ui.walkMode) {
                Button(
                    onClick = { viewModel.saveWalkQueue(onWalkSaved) },
                    enabled = ui.photos.isNotEmpty() && !ui.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Save to Walk Photos") }
            } else {
                Button(
                    onClick = onContinue,
                    enabled = ui.photos.isNotEmpty() && ui.ready,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Continue to markup") }
            }
        }
    }
}

@Composable
private fun SessionThumb(photo: SessionPhoto, onRemove: () -> Unit) {
    val bitmap = remember(photo.displayFile.absolutePath, photo.displayFile.lastModified()) {
        if (photo.displayFile.exists()) BitmapFactory.decodeFile(photo.displayFile.absolutePath) else null
    }
    Column {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = photo.caption.ifBlank { "Captured photo" },
                modifier = Modifier.size(96.dp),
                contentScale = ContentScale.Crop,
            )
        }
        Text(CompassHeading.format(photo.metadata.compassHeadingDegrees), style = MaterialTheme.typography.labelSmall)
        TextButton(onClick = onRemove) { Text("Remove") }
    }
}
