package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.R
import com.example.data.PhotoMetadata
import com.example.data.SessionPhoto
import com.example.data.formatCompassHeading
import com.example.data.formatShortTimestamp
import com.example.ui.components.JobsiteOutlinedButton
import com.example.ui.components.JobsiteTopBar
import com.example.ui.theme.LocalJobsiteColors
import com.example.ui.theme.SafetyOrange
import com.google.android.gms.location.LocationServices
import java.io.File
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCaptureScreen(
    sessionPhotos: List<SessionPhoto>,
    attachMode: Boolean,
    rewalkMode: Boolean,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onAddUris: (List<Uri>, PhotoMetadata) -> Unit,
    onAddCapturedFile: (File, PhotoMetadata) -> Unit,
    onRemoveSessionPhoto: (String) -> Unit,
    onMarkupSessionPhoto: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onSaveDraftAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalJobsiteColors.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userMessage) {
        if (!userMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(userMessage)
            onDismissUserMessage()
        }
    }

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }

    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var compassHeading by remember { mutableStateOf<Float?>(null) }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPerm = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            val meta = PhotoMetadata(
                capturedAtMillis = System.currentTimeMillis(),
                latitude = latitude,
                longitude = longitude,
                compassHeadingDegrees = compassHeading,
            )
            onAddUris(uris, meta)
        }
    }

    // Best-effort GPS stamp if permission already granted
    LaunchedEffect(Unit) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            runCatching {
                LocationServices.getFusedLocationProviderClient(context).lastLocation
                    .addOnSuccessListener { loc ->
                        if (loc != null) {
                            latitude = loc.latitude
                            longitude = loc.longitude
                        }
                    }
            }
        }
    }

    // Live compass sensor
    DisposableEffect(Unit) {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val rotSensor = sm?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val listener = object : SensorEventListener {
            val rotMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotMatrix, event.values)
                SensorManager.getOrientation(rotMatrix, orientation)
                val deg = Math.toDegrees(orientation[0].toDouble()).toFloat()
                compassHeading = (deg + 360f) % 360f
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (sm != null && rotSensor != null) {
            sm.registerListener(listener, rotSensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            sm?.unregisterListener(listener)
        }
    }

    fun requestExit() {
        if (sessionPhotos.isNotEmpty()) confirmExit = true else onBack()
    }

    BackHandler(onBack = ::requestExit)

    val attaching = attachMode || rewalkMode
    val canContinue = !capturing && (!attaching || sessionPhotos.isNotEmpty())

    Scaffold(
        containerColor = Color.Black,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            JobsiteTopBar(
                title = {
                    Text(
                        when {
                            rewalkMode -> "Capture Re-walk Photos"
                            attachMode -> "Add Photos"
                            else -> "Capture"
                        },
                        color = Color.White,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = ::requestExit) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                            tint = Color.White,
                        )
                    }
                },
                containerColor = Color(0xFF111317),
                contentColor = Color.White,
                dividerColor = Color.White.copy(alpha = 0.14f),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(Color.Black),
        ) {
            if (hasCameraPerm && cameraError == null) {
                AndroidView(
                    factory = { ctx ->
                        val previewView = PreviewView(ctx)
                        val providerFuture = ProcessCameraProvider.getInstance(ctx)
                        providerFuture.addListener({
                            runCatching {
                                val provider = providerFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                provider.unbindAll()
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    imageCapture,
                                )
                            }.onFailure {
                                cameraError = "Camera unavailable on this device. Import photos from your gallery or skip to details."
                            }
                        }, ContextCompat.getMainExecutor(ctx))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF1B1F26),
                        border = BorderStroke(1.dp, Color(0xFF374151)),
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, tint = SafetyOrange, modifier = Modifier.size(32.dp))
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = cameraError ?: "Allow camera access to shoot jobsite photos, or import existing photos from your gallery.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFD1D5DB),
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        JobsiteOutlinedButton(
                            text = "Import Gallery",
                            onClick = {
                                galleryLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            contentColor = Color.White,
                            borderColor = Color.White.copy(alpha = 0.55f),
                            containerColor = Color.White.copy(alpha = 0.08f),
                            modifier = Modifier.testTag("capture_import_gallery_button"),
                        )
                        if (!attaching) {
                            JobsiteOutlinedButton(
                                text = "Skip to Details",
                                onClick = onContinue,
                                contentColor = Color.White,
                                borderColor = Color.White.copy(alpha = 0.55f),
                                containerColor = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.testTag("capture_skip_button"),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    TextButton(
                        onClick = {
                            cameraError = null
                            permLauncher.launch(
                                arrayOf(
                                    Manifest.permission.CAMERA,
                                    Manifest.permission.ACCESS_COARSE_LOCATION,
                                )
                            )
                        },
                    ) {
                        Text("Grant Camera Permission", color = SafetyOrange)
                    }
                }
            }

            // Metadata HUD top-left
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                    Text(
                        formatShortTimestamp(System.currentTimeMillis()),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    val gpsLine = if (latitude != null && longitude != null) {
                        String.format(Locale.US, "GPS %.5f, %.5f", latitude, longitude)
                    } else "GPS optional"
                    Text(gpsLine, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                    compassHeading?.let {
                        Text("Heading ${formatCompassHeading(it)}", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Bottom filmstrip & controls
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.84f))
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (sessionPhotos.isNotEmpty()) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 6.dp),
                    ) {
                        items(sessionPhotos, key = { it.id }) { sp ->
                            Box(modifier = Modifier.size(78.dp)) {
                                AsyncImage(
                                    model = File(sp.displayPath),
                                    contentDescription = "Captured photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(70.dp)
                                        .align(Alignment.BottomStart)
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                        .clickable { onMarkupSessionPhoto(sp.id) },
                                )
                                Surface(
                                    onClick = { onRemoveSessionPhoto(sp.id) },
                                    shape = CircleShape,
                                    color = Color(0xFF111317),
                                    border = BorderStroke(1.dp, Color.White),
                                    modifier = Modifier
                                        .size(24.dp)
                                        .align(Alignment.TopEnd),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Remove photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Surface(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
                        }
                    }

                    // Shutter button
                    Surface(
                        onClick = {
                            if (hasCameraPerm && cameraError == null && !capturing) {
                                capturing = true
                                val tmpFile = File(context.cacheDir, "shot_${System.currentTimeMillis()}.jpg")
                                val opts = ImageCapture.OutputFileOptions.Builder(tmpFile).build()
                                imageCapture.takePicture(
                                    opts,
                                    ContextCompat.getMainExecutor(context),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                            capturing = false
                                            onAddCapturedFile(
                                                tmpFile,
                                                PhotoMetadata(
                                                    capturedAtMillis = System.currentTimeMillis(),
                                                    latitude = latitude,
                                                    longitude = longitude,
                                                    compassHeadingDegrees = compassHeading,
                                                ),
                                            )
                                        }
                                        override fun onError(exc: ImageCaptureException) {
                                            capturing = false
                                            cameraError = "Capture failed. Try importing from gallery."
                                        }
                                    },
                                )
                            }
                        },
                        enabled = hasCameraPerm && cameraError == null && !capturing,
                        shape = CircleShape,
                        color = if (hasCameraPerm && cameraError == null) Color.White else Color.White.copy(alpha = 0.3f),
                        border = BorderStroke(4.dp, SafetyOrange),
                        modifier = Modifier
                            .size(70.dp)
                            .testTag("camera_shutter_button"),
                    ) {}

                    Surface(
                        onClick = onContinue,
                        enabled = canContinue,
                        shape = RoundedCornerShape(12.dp),
                        color = if (canContinue) SafetyOrange else Color.White.copy(alpha = 0.12f),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("capture_continue_button"),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Continue",
                                tint = if (canContinue) Color.White else Color.White.copy(alpha = 0.35f),
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            containerColor = colors.card,
            title = {
                Text(
                    when {
                        attachMode -> "Unsaved photos"
                        rewalkMode -> "Unsaved re-walk photos"
                        else -> "Unsaved punch item"
                    },
                    color = colors.onCanvas,
                )
            },
            text = {
                Text(
                    when {
                        attachMode -> "Save these photos to the punch item, discard them, or keep capturing."
                        rewalkMode -> "Save these re-walk photos to the punch item, discard them, or keep capturing."
                        else -> "Save this as a draft, discard it, or keep capturing."
                    },
                    color = colors.muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmExit = false
                        onSaveDraftAndExit()
                    },
                ) {
                    Text(
                        if (attaching) "Save photos" else "Save as Draft",
                        color = SafetyOrange,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmExit = false }) { Text("Cancel", color = colors.muted) }
                    TextButton(
                        onClick = {
                            confirmExit = false
                            onDiscardAndExit()
                        },
                    ) { Text("Discard", color = colors.danger) }
                }
            },
        )
    }
}
