package com.fieldpunch.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.theme.JobsiteColors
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.capture.SessionPhoto
import com.fieldpunch.app.ui.rememberSampledBitmap
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCaptureScreen(
    viewModel: PhotoCaptureViewModel,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onAttached: (Long) -> Unit,
    onMarkupSessionPhoto: (String) -> Unit,
    onExitToProject: () -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissionMessage by remember { mutableStateOf<String?>(null) }
    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var confirmExit by remember { mutableStateOf(false) }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }

    val locationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { viewModel.refreshHud() }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        cameraGranted = granted
        if (!granted) permissionMessage = "Camera permission is required to capture jobsite photos."
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia()) { uris ->
        if (uris.isNotEmpty()) viewModel.addGalleryPhotos(uris)
    }

    LaunchedEffect(Unit) {
        if (!cameraGranted) cameraPermission.launch(Manifest.permission.CAMERA)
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
            viewModel.refreshHud()
            viewModel.refreshPhotos()
            delay(750.milliseconds)
        }
    }

    fun requestExit() {
        if (viewModel.hasUnsavedCreation()) confirmExit = true else onBack()
    }

    BackHandler { requestExit() }

    JobsiteScaffold(
        topBar = {
            JobsiteTopAppBar(
                title = { Text("Capture") },
                navigationIcon = {
                    IconButton(onClick = { requestExit() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            if (cameraGranted) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                            cameraProviderFuture.addListener(
                                {
                                    val cameraProvider = cameraProviderFuture.get()
                                    val preview = Preview.Builder().build().also {
                                        it.surfaceProvider = surfaceProvider
                                    }
                                    try {
                                        cameraProvider.unbindAll()
                                        cameraProvider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            imageCapture,
                                        )
                                    } catch (_: Exception) {
                                        permissionMessage = "Unable to start the in-app camera."
                                    }
                                },
                                ContextCompat.getMainExecutor(ctx),
                            )
                        }
                    },
                )
                DisposableEffect(Unit) {
                    onDispose {
                        try {
                            ProcessCameraProvider.getInstance(context).get().unbindAll()
                        } catch (_: Exception) {
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Camera permission is needed for the live viewfinder.", color = Color.White)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0x99000000))
                    .padding(10.dp),
            ) {
                ui.hudLines.forEach { line ->
                    Text(line, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color(0xCC000000))
                    .padding(12.dp),
            ) {
                if (ui.photos.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ui.photos, key = { it.id }) { photo ->
                            SessionFilmThumb(
                                photo = photo,
                                onClick = { onMarkupSessionPhoto(photo.id) },
                                onRemove = { viewModel.removePhoto(photo.id) },
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                permissionMessage?.let { Text(it, color = Color(0xFFFFCDD2)) }
                ui.error?.let { Text(it, color = Color(0xFFFFCDD2)) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = {
                            gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
                    }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(4.dp, JobsiteColors.SafetyOrange, CircleShape)
                            .clickable(enabled = cameraGranted && !ui.saving) {
                                val file = viewModel.cameraCaptureFile()
                                val output = ImageCapture.OutputFileOptions.Builder(file).build()
                                imageCapture.takePicture(
                                    output,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                            viewModel.addCapturedPhoto(file)
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            permissionMessage = exception.message ?: "Unable to capture photo"
                                        }
                                    },
                                )
                            },
                    )
                    val attaching = ui.attachToItemId != null || ui.rewalkItemId != null
                    IconButton(
                        onClick = { viewModel.finishCapture(onContinue, onAttached) },
                        enabled = !ui.saving && (!attaching || ui.photos.isNotEmpty()),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next",
                            tint = if (!ui.saving && (!attaching || ui.photos.isNotEmpty())) Color.White else Color.Gray,
                        )
                    }
                }
            }
        }
    }

    if (confirmExit) {
        val attaching = ui.attachToItemId != null
        val rewalking = ui.rewalkItemId != null
        UnsavedCreationDialog(
            title = when {
                attaching -> "Unsaved photos"
                rewalking -> "Unsaved re-walk photos"
                else -> "Unsaved punch item"
            },
            message = when {
                attaching -> "Save these photos to the punch item, discard them, or keep capturing."
                rewalking -> "Save these re-walk photos to the punch item, discard them, or keep capturing."
                else -> "Save this as a draft, discard it, or keep editing."
            },
            confirmLabel = when {
                attaching || rewalking -> "Save photos"
                else -> "Save as Draft"
            },
            onSaveDraft = {
                confirmExit = false
                viewModel.saveDraft {
                    val itemId = ui.attachToItemId ?: ui.rewalkItemId
                    if (itemId != null) onAttached(itemId) else onExitToProject()
                }
            },
            onDiscard = {
                confirmExit = false
                viewModel.discardSession()
                val itemId = ui.attachToItemId ?: ui.rewalkItemId
                if (itemId != null) onAttached(itemId) else onExitToProject()
            },
            onCancel = { confirmExit = false },
        )
    }
}

@Composable
fun UnsavedCreationDialog(
    onSaveDraft: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit,
    title: String = "Unsaved punch item",
    message: String = "Save this as a draft, discard it, or keep editing.",
    confirmLabel: String = "Save as Draft",
) {
    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = JobsiteColors.Card,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onSaveDraft) { Text(confirmLabel) } },
        dismissButton = {
            Row {
                TextButton(onClick = onDiscard) { Text("Discard") }
                TextButton(onClick = onCancel) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun SessionFilmThumb(photo: SessionPhoto, onClick: () -> Unit, onRemove: () -> Unit) {
    val bitmap by rememberSampledBitmap(photo.displayFile, maxEdge = 256)
    Box(modifier = Modifier.size(80.dp)) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = "Captured photo",
                modifier = Modifier
                    .size(72.dp)
                    .align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onClick),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF2A303C)),
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(32.dp)
                .clip(CircleShape)
                .background(Color(0xE6111317))
                .border(1.dp, Color.White, CircleShape)
                .clickable(onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Text("×", color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}
