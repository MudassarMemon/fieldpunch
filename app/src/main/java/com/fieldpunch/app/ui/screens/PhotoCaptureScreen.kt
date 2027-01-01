package com.fieldpunch.app.ui.screens

import android.content.Context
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsNotFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.locationbutton.compose.LocationButton
import androidx.core.locationbutton.compose.LocationButtonTextType
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.fieldpunch.app.R
import com.fieldpunch.app.data.CAMERA_PERMISSION
import com.fieldpunch.app.data.GPS_LOCATION_BUTTON_UNAVAILABLE_MESSAGE
import com.fieldpunch.app.data.GPS_RATIONALE_MESSAGE
import com.fieldpunch.app.data.GpsChipAction
import com.fieldpunch.app.data.GpsPermissionState
import com.fieldpunch.app.data.GpsUiState
import com.fieldpunch.app.data.LOCATION_PERMISSIONS
import com.fieldpunch.app.data.PhotoMetadata
import com.fieldpunch.app.data.SessionPhoto
import com.fieldpunch.app.data.fetchCurrentLocation
import com.fieldpunch.app.data.formatCompassHeading
import com.fieldpunch.app.data.formatShortTimestamp
import com.fieldpunch.app.data.gpsChipActionFor
import com.fieldpunch.app.data.gpsChipLabel
import com.fieldpunch.app.data.hasCameraPermission
import com.fieldpunch.app.data.hasCoarseLocationPermission
import com.fieldpunch.app.data.hasFineLocationPermission
import com.fieldpunch.app.data.isCameraPermanentlyDenied
import com.fieldpunch.app.data.openAppSettings
import com.fieldpunch.app.data.resolveGpsPermissionState
import com.fieldpunch.app.data.resolveGpsUiState
import com.fieldpunch.app.data.shouldShowCameraRationale
import com.fieldpunch.app.data.shouldShowLocationRationale
import com.fieldpunch.app.data.usesSystemLocationButton
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import com.fieldpunch.app.ui.theme.SafetyOrangeFilled
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoCaptureScreen(
    sessionPhotos: List<SessionPhoto>,
    attachMode: Boolean,
    rewalkMode: Boolean,
    isSaving: Boolean = false,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onAddUris: (List<Uri>) -> Unit,
    onAddCapturedFile: (File, PhotoMetadata) -> Unit,
    onRemoveSessionPhoto: (String) -> Unit,
    onMarkupSessionPhoto: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onSaveDraftAndExit: () -> Unit,
    onDiscardAndExit: () -> Unit,
    useSystemLocationButton: Boolean = usesSystemLocationButton(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalJobsiteColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userMessage) {
        if (!userMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(userMessage)
            onDismissUserMessage()
        }
    }

    var hasCameraPerm by remember { mutableStateOf(hasCameraPermission(context)) }
    var hasRequestedCamera by remember { mutableStateOf(false) }
    var cameraPermanentlyDenied by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var capturing by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }

    var hasRequestedLocation by remember { mutableStateOf(false) }
    var requestedLocationAfterRationale by remember { mutableStateOf(false) }
    var deniedLocationAfterRationale by remember { mutableStateOf(false) }
    var hasFineLocation by remember { mutableStateOf(hasFineLocationPermission(context)) }
    var hasCoarseLocation by remember { mutableStateOf(hasCoarseLocationPermission(context)) }
    var locationButtonError by remember { mutableStateOf(false) }
    var gpsPermissionState by remember {
        mutableStateOf(
            resolveGpsPermissionState(
                hasFine = hasFineLocation,
                hasCoarse = hasCoarseLocation,
                shouldShowRationale = if (useSystemLocationButton) false else shouldShowLocationRationale(context),
                hasRequestedBefore = false,
            )
        )
    }
    var showGpsRationaleDialog by remember { mutableStateOf(false) }
    var showGpsSettingsDialog by remember { mutableStateOf(false) }
    var isFetchingLocation by remember { mutableStateOf(false) }
    var locationFetchToken by remember { mutableIntStateOf(0) }

    var latitude by remember { mutableStateOf<Double?>(null) }
    var longitude by remember { mutableStateOf<Double?>(null) }
    var compassHeading by remember { mutableStateOf<Float?>(null) }

    fun refreshPermissionStates() {
        val camGranted = hasCameraPermission(context)
        hasCameraPerm = camGranted
        if (camGranted) {
            cameraPermanentlyDenied = false
        } else {
            cameraPermanentlyDenied = isCameraPermanentlyDenied(
                hasCamera = false,
                shouldShowRationale = shouldShowCameraRationale(context),
                hasRequestedCamera = hasRequestedCamera,
            )
        }

        val fine = hasFineLocationPermission(context)
        val coarse = hasCoarseLocationPermission(context)
        val wasGranted = gpsPermissionState == GpsPermissionState.GRANTED
        val wasFine = hasFineLocation
        hasFineLocation = fine
        hasCoarseLocation = coarse
        if (fine || coarse) {
            deniedLocationAfterRationale = false
        }
        if (fine) {
            locationButtonError = false
        }
        val nextGps = resolveGpsPermissionState(
            hasFine = fine,
            hasCoarse = coarse,
            shouldShowRationale = if (useSystemLocationButton) false else shouldShowLocationRationale(context),
            hasRequestedBefore = if (useSystemLocationButton) false else hasRequestedLocation,
            deniedAfterRationale = if (useSystemLocationButton) false else deniedLocationAfterRationale,
        )
        gpsPermissionState = nextGps
        if (nextGps == GpsPermissionState.GRANTED && (!wasGranted || (!wasFine && fine) || (latitude == null && longitude == null))) {
            locationFetchToken++
        } else if (nextGps != GpsPermissionState.GRANTED) {
            latitude = null
            longitude = null
            isFetchingLocation = false
        }
    }

    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    // Camera-only permission launcher (never bundles location)
    val cameraPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasRequestedCamera = true
        val camGranted = granted || hasCameraPermission(context)
        hasCameraPerm = camGranted
        cameraPermanentlyDenied = isCameraPermanentlyDenied(
            hasCamera = camGranted,
            shouldShowRationale = shouldShowCameraRationale(context),
            hasRequestedCamera = true,
        )
    }

    // Separate optional location permission launcher (FINE + COARSE so Android 12+ offers Precise/Approximate)
    val locationPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasRequestedLocation = true
        val fine = grants[android.Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            hasFineLocationPermission(context)
        val coarse = grants[android.Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            hasCoarseLocationPermission(context)
        hasFineLocation = fine
        hasCoarseLocation = coarse
        val granted = fine || coarse
        if (granted) {
            deniedLocationAfterRationale = false
        } else if (requestedLocationAfterRationale) {
            deniedLocationAfterRationale = true
        }
        val next = resolveGpsPermissionState(
            hasFine = fine,
            hasCoarse = coarse,
            shouldShowRationale = shouldShowLocationRationale(context),
            hasRequestedBefore = true,
            deniedAfterRationale = deniedLocationAfterRationale,
        )
        gpsPermissionState = next
        if (granted) {
            // Immediately fetch a fresh location without leaving the camera screen
            locationFetchToken++
        } else {
            latitude = null
            longitude = null
            isFetchingLocation = false
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onAddUris(uris)
        }
    }

    // Re-check permissions on ON_RESUME (e.g. when returning from Android Settings)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionStates()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Immediately fetch location whenever granted (initial entry, post-grant, post-Settings, or manual retry)
    LaunchedEffect(gpsPermissionState, locationFetchToken) {
        if (gpsPermissionState == GpsPermissionState.GRANTED) {
            isFetchingLocation = true
            try {
                val coords = fetchCurrentLocation(context)
                if (coords != null) {
                    latitude = coords.first
                    longitude = coords.second
                }
            } finally {
                isFetchingLocation = false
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

    val gpsUiState = resolveGpsUiState(
        permissionState = gpsPermissionState,
        isFetching = isFetchingLocation,
        latitude = latitude,
        longitude = longitude,
    )

    fun handleGpsChipTap() {
        if (useSystemLocationButton) {
            val fine = hasFineLocationPermission(context)
            val coarse = hasCoarseLocationPermission(context)
            hasFineLocation = fine
            hasCoarseLocation = coarse
            if (fine || coarse) {
                gpsPermissionState = GpsPermissionState.GRANTED
                if (!isFetchingLocation) {
                    locationFetchToken++
                }
            } else {
                gpsPermissionState = GpsPermissionState.OFF
                latitude = null
                longitude = null
                isFetchingLocation = false
            }
            return
        }
        when (gpsChipActionFor(gpsUiState)) {
            GpsChipAction.SHOW_RATIONALE -> showGpsRationaleDialog = true
            GpsChipAction.OPEN_SETTINGS -> showGpsSettingsDialog = true
            GpsChipAction.REFRESH_LOCATION -> {
                if (!isFetchingLocation) {
                    locationFetchToken++
                }
            }
        }
    }

    fun requestExit() {
        if (sessionPhotos.isNotEmpty()) confirmExit = true else onBack()
    }

    BackHandler(onBack = ::requestExit)

    val attaching = attachMode || rewalkMode
    val canContinue = !capturing && !isSaving && (!attaching || sessionPhotos.isNotEmpty())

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
                        text = when {
                            cameraError != null -> cameraError!!
                            cameraPermanentlyDenied -> "Camera permission is disabled in Android Settings. Open settings to enable it, or import photos from your gallery."
                            else -> "Allow camera access to shoot jobsite photos, or import existing photos from your gallery."
                        },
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
                                enabled = !isSaving,
                                contentColor = Color.White,
                                borderColor = Color.White.copy(alpha = 0.55f),
                                containerColor = Color.White.copy(alpha = 0.08f),
                                modifier = Modifier.testTag("capture_skip_button"),
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (cameraPermanentlyDenied) {
                        TextButton(
                            onClick = {
                                if (!openAppSettings(context)) {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Couldn't open app settings.")
                                    }
                                }
                            },
                            modifier = Modifier.testTag("camera_open_settings_button"),
                        ) {
                            Icon(
                                Icons.Default.Settings,
                                contentDescription = null,
                                tint = SafetyOrange,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.size(6.dp))
                            Text("Open settings", color = SafetyOrange)
                        }
                    } else {
                        TextButton(
                            onClick = {
                                cameraError = null
                                cameraPermLauncher.launch(CAMERA_PERMISSION)
                            },
                            modifier = Modifier.testTag("grant_camera_permission_button"),
                        ) {
                            Text("Grant Camera Permission", color = SafetyOrange)
                        }
                    }
                }
            }

            // Metadata HUD top-left with interactive optional GPS chip
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.Black.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        formatShortTimestamp(System.currentTimeMillis()),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                    )
                    val showGpsChip = !useSystemLocationButton || hasFineLocation || hasCoarseLocation
                    if (showGpsChip) {
                        val gpsIcon = when (gpsUiState) {
                            is GpsUiState.Ready -> Icons.Default.GpsFixed
                            GpsUiState.Fetching, GpsUiState.Unavailable -> Icons.Default.GpsNotFixed
                            GpsUiState.Off, GpsUiState.RationaleNeeded, GpsUiState.PermanentlyDenied -> Icons.Default.GpsOff
                        }
                        val gpsAccent = when (gpsUiState) {
                            is GpsUiState.Ready -> Color(0xFF22C55E)
                            GpsUiState.Fetching -> SafetyOrange
                            GpsUiState.PermanentlyDenied -> Color(0xFFFCA5A5)
                            else -> Color.White.copy(alpha = 0.85f)
                        }
                        Surface(
                            onClick = ::handleGpsChipTap,
                            shape = RoundedCornerShape(8.dp),
                            color = if (gpsUiState is GpsUiState.Ready) {
                                Color(0xFF22C55E).copy(alpha = 0.16f)
                            } else {
                                Color.White.copy(alpha = 0.12f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (gpsUiState is GpsUiState.Ready) {
                                    Color(0xFF22C55E).copy(alpha = 0.5f)
                                } else {
                                    Color.White.copy(alpha = 0.26f)
                                },
                            ),
                            modifier = Modifier.testTag("capture_gps_chip"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = gpsIcon,
                                    contentDescription = null,
                                    tint = gpsAccent,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = gpsChipLabel(gpsUiState),
                                    color = gpsAccent,
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                        }
                    }
                    if (useSystemLocationButton && !hasFineLocation) {
                        if (locationButtonError) {
                            Text(
                                text = GPS_LOCATION_BUTTON_UNAVAILABLE_MESSAGE,
                                color = Color(0xFFFCA5A5),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .widthIn(max = 240.dp)
                                    .testTag("capture_location_button_error"),
                            )
                        } else {
                            LocationButton(
                                modifier = Modifier
                                    .widthIn(min = 216.dp, max = 240.dp)
                                    .height(48.dp)
                                    .testTag("capture_location_button"),
                                backgroundColor = SafetyOrangeFilled,
                                cornerRadius = 10.dp,
                                iconTint = Color.White,
                                textType = LocationButtonTextType.UsePreciseLocation,
                                textColor = Color.White,
                                onRequestPermissions = {},
                                onError = {
                                    locationButtonError = true
                                },
                                onPermissionResult = { granted ->
                                    if (granted) {
                                        locationButtonError = false
                                        hasFineLocation = true
                                        hasCoarseLocation = hasCoarseLocationPermission(context)
                                        gpsPermissionState = GpsPermissionState.GRANTED
                                        locationFetchToken++
                                    } else {
                                        val fine = hasFineLocationPermission(context)
                                        val coarse = hasCoarseLocationPermission(context)
                                        hasFineLocation = fine
                                        hasCoarseLocation = coarse
                                        if (fine || coarse) {
                                            gpsPermissionState = GpsPermissionState.GRANTED
                                        } else {
                                            gpsPermissionState = GpsPermissionState.OFF
                                            latitude = null
                                            longitude = null
                                            isFetchingLocation = false
                                        }
                                    }
                                },
                            )
                            Text(
                                text = GPS_RATIONALE_MESSAGE,
                                color = Color.White.copy(alpha = 0.85f),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier
                                    .widthIn(max = 240.dp)
                                    .testTag("capture_location_rationale"),
                            )
                        }
                    }
                    compassHeading?.let {
                        Text(
                            "Heading ${formatCompassHeading(it)}",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall,
                        )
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
                            .semantics {
                                contentDescription = "Take photo"
                                role = Role.Button
                            }
                            .testTag("camera_shutter_button"),
                    ) {}

                    Surface(
                        onClick = onContinue,
                        enabled = canContinue,
                        shape = RoundedCornerShape(12.dp),
                        color = if (canContinue) SafetyOrangeFilled else Color.White.copy(alpha = 0.12f),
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

    // Optional GPS rationale dialog shown before requesting runtime location permission (below API 37 only)
    if (!useSystemLocationButton && showGpsRationaleDialog) {
        AlertDialog(
            onDismissRequest = { showGpsRationaleDialog = false },
            containerColor = colors.card,
            title = { Text("Enable optional GPS?", color = colors.onCanvas) },
            text = {
                Text(
                    GPS_RATIONALE_MESSAGE,
                    color = colors.muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showGpsRationaleDialog = false
                        requestedLocationAfterRationale = gpsPermissionState == GpsPermissionState.RATIONALE_NEEDED
                        locationPermLauncher.launch(LOCATION_PERMISSIONS)
                    },
                    modifier = Modifier.testTag("gps_rationale_allow_button"),
                ) {
                    Text("Allow GPS", color = SafetyOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showGpsRationaleDialog = false },
                    modifier = Modifier.testTag("gps_rationale_cancel_button"),
                ) {
                    Text("Not now", color = colors.muted)
                }
            },
        )
    }

    // Permanently denied GPS settings dialog (below API 37 only)
    if (!useSystemLocationButton && showGpsSettingsDialog) {
        AlertDialog(
            onDismissRequest = { showGpsSettingsDialog = false },
            containerColor = colors.card,
            title = { Text("Location permission disabled", color = colors.onCanvas) },
            text = {
                Text(
                    "Location access was denied. Open Android Settings to enable GPS for photo stamps. Photos still save normally without GPS.",
                    color = colors.muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showGpsSettingsDialog = false
                        if (!openAppSettings(context)) {
                            scope.launch {
                                snackbarHostState.showSnackbar("Couldn't open app settings.")
                            }
                        }
                    },
                    modifier = Modifier.testTag("gps_open_settings_button"),
                ) {
                    Text("Open settings", color = SafetyOrange, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showGpsSettingsDialog = false }) {
                    Text("Cancel", color = colors.muted)
                }
            },
        )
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
                    enabled = !isSaving,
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
                        enabled = !isSaving,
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
