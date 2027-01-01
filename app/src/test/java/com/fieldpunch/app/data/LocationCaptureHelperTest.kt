package com.fieldpunch.app.data

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.ui.screens.PhotoCaptureScreen
import com.fieldpunch.app.ui.theme.FieldPunchTheme
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocationCaptureHelperTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `camera permission constant requests only CAMERA and location requests FINE and COARSE`() {
        assertEquals(Manifest.permission.CAMERA, CAMERA_PERMISSION)
        assertEquals(
            listOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
            LOCATION_PERMISSIONS.toList(),
        )
        assertFalse(Manifest.permission.CAMERA in LOCATION_PERMISSIONS)
    }

    @Test
    fun `gps permission and UI state resolution covers Off, Rationale, Granted states, and Permanently Denied`() {
        // Initial off state
        val offPerm = resolveGpsPermissionState(
            hasFine = false,
            hasCoarse = false,
            shouldShowRationale = false,
            hasRequestedBefore = false,
        )
        assertEquals(GpsPermissionState.OFF, offPerm)
        val offUi = resolveGpsUiState(offPerm, isFetching = false, latitude = null, longitude = null)
        assertEquals(GpsUiState.Off, offUi)
        assertEquals(GpsChipAction.SHOW_RATIONALE, gpsChipActionFor(offUi))

        // Rationale needed after first denial
        val rationalePerm = resolveGpsPermissionState(
            hasFine = false,
            hasCoarse = false,
            shouldShowRationale = true,
            hasRequestedBefore = true,
        )
        assertEquals(GpsPermissionState.RATIONALE_NEEDED, rationalePerm)
        val rationaleUi = resolveGpsUiState(rationalePerm, isFetching = false, latitude = null, longitude = null)
        assertEquals(GpsUiState.RationaleNeeded, rationaleUi)
        assertEquals(GpsChipAction.SHOW_RATIONALE, gpsChipActionFor(rationaleUi))

        // Permanently denied (denied without rationale after request)
        val deniedPerm = resolveGpsPermissionState(
            hasFine = false,
            hasCoarse = false,
            shouldShowRationale = false,
            hasRequestedBefore = true,
        )
        assertEquals(GpsPermissionState.PERMANENTLY_DENIED, deniedPerm)
        val deniedUi = resolveGpsUiState(deniedPerm, isFetching = false, latitude = null, longitude = null)
        assertEquals(GpsUiState.PermanentlyDenied, deniedUi)
        assertEquals(GpsChipAction.OPEN_SETTINGS, gpsChipActionFor(deniedUi))
        assertTrue(gpsChipLabel(deniedUi).contains("Open settings", ignoreCase = true))

        // Permanently denied after rationale denial
        val deniedAfterRationale = resolveGpsPermissionState(
            hasFine = false,
            hasCoarse = false,
            shouldShowRationale = true,
            hasRequestedBefore = true,
            deniedAfterRationale = true,
        )
        assertEquals(GpsPermissionState.PERMANENTLY_DENIED, deniedAfterRationale)

        // Granted via COARSE only -> Fetching -> Ready -> Unavailable
        val grantedCoarse = resolveGpsPermissionState(
            hasFine = false,
            hasCoarse = true,
            shouldShowRationale = false,
            hasRequestedBefore = true,
        )
        assertEquals(GpsPermissionState.GRANTED, grantedCoarse)

        val fetchingUi = resolveGpsUiState(grantedCoarse, isFetching = true, latitude = null, longitude = null)
        assertEquals(GpsUiState.Fetching, fetchingUi)
        assertEquals(GpsChipAction.REFRESH_LOCATION, gpsChipActionFor(fetchingUi))

        val readyUi = resolveGpsUiState(grantedCoarse, isFetching = false, latitude = 37.7749, longitude = -122.4194)
        assertEquals(GpsUiState.Ready(37.7749, -122.4194), readyUi)
        assertTrue(gpsChipLabel(readyUi).contains("37.77490, -122.41940"))
        assertEquals(GpsChipAction.REFRESH_LOCATION, gpsChipActionFor(readyUi))

        val unavailableUi = resolveGpsUiState(grantedCoarse, isFetching = false, latitude = null, longitude = null)
        assertEquals(GpsUiState.Unavailable, unavailableUi)
        assertEquals(GpsChipAction.REFRESH_LOCATION, gpsChipActionFor(unavailableUi))

        // Camera permanently denied helper
        assertFalse(isCameraPermanentlyDenied(hasCamera = false, shouldShowRationale = false, hasRequestedCamera = false))
        assertFalse(isCameraPermanentlyDenied(hasCamera = false, shouldShowRationale = true, hasRequestedCamera = true))
        assertTrue(isCameraPermanentlyDenied(hasCamera = false, shouldShowRationale = false, hasRequestedCamera = true))
        assertFalse(isCameraPermanentlyDenied(hasCamera = true, shouldShowRationale = false, hasRequestedCamera = true))
    }

    @Test
    fun `photos save cleanly with null latitude and longitude when location is off or denied`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FieldPunchDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = FieldPunchRepository(
                context = context,
                db = db,
                settingsStore = SettingsDataStore(context),
                photoStorage = PhotoFileStorage(context),
            )
            val projectId = repo.createProject(name = "No GPS Site")
            val photoWithoutGps = SessionPhoto(
                id = "sp_nogps",
                originalPath = "/tmp/no_gps.jpg",
                displayPath = "/tmp/no_gps.jpg",
                metadata = PhotoMetadata(
                    capturedAtMillis = 1_700_000_000_000L,
                    latitude = null,
                    longitude = null,
                    compassHeadingDegrees = 90f,
                ),
            )
            val itemId = repo.createItem(
                projectId = projectId,
                title = "Paint touchup",
                sessionPhotos = listOf(photoWithoutGps),
            )
            val savedPhotos = repo.getPhotosByItem(itemId)
            assertEquals(1, savedPhotos.size)
            assertNull(savedPhotos.first().latitude)
            assertNull(savedPhotos.first().longitude)
            assertEquals(90f, savedPhotos.first().compassHeadingDegrees)
        } finally {
            db.close()
        }
    }

    @Test
    fun `PhotoCaptureScreen shows separate GPS chip and displays in-app rationale before requesting location`() {
        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                PhotoCaptureScreen(
                    sessionPhotos = emptyList(),
                    attachMode = false,
                    rewalkMode = false,
                    onAddUris = {},
                    onAddCapturedFile = { _, _ -> },
                    onRemoveSessionPhoto = {},
                    onMarkupSessionPhoto = {},
                    onBack = {},
                    onContinue = {},
                    onSaveDraftAndExit = {},
                    onDiscardAndExit = {},
                )
            }
        }

        // Camera button and optional GPS chip are separate controls
        composeRule.onNodeWithTag("grant_camera_permission_button").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_gps_chip").assertIsDisplayed()

        // Tapping GPS chip opens the in-app rationale dialog first
        composeRule.onNodeWithTag("capture_gps_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(GPS_RATIONALE_MESSAGE).assertIsDisplayed()
        composeRule.onNodeWithTag("gps_rationale_allow_button").assertIsDisplayed()

        // Dismissing rationale leaves screen intact
        composeRule.onNodeWithTag("gps_rationale_cancel_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(GPS_RATIONALE_MESSAGE).assertDoesNotExist()
    }

    @Test
    fun `usesSystemLocationButton returns false below API 37 and true for API 37 and above`() {
        assertFalse(usesSystemLocationButton(24))
        assertFalse(usesSystemLocationButton(36))
        assertTrue(usesSystemLocationButton(37))
        assertTrue(usesSystemLocationButton(38))
    }

    @Test
    fun `PhotoCaptureScreen on API 37 branch shows system location button and rationale without old chip`() {
        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                PhotoCaptureScreen(
                    sessionPhotos = emptyList(),
                    attachMode = false,
                    rewalkMode = false,
                    onAddUris = {},
                    onAddCapturedFile = { _, _ -> },
                    onRemoveSessionPhoto = {},
                    onMarkupSessionPhoto = {},
                    onBack = {},
                    onContinue = {},
                    onSaveDraftAndExit = {},
                    onDiscardAndExit = {},
                    useSystemLocationButton = true,
                )
            }
        }

        composeRule.onNodeWithTag("grant_camera_permission_button").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_location_button")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText(GPS_RATIONALE_MESSAGE).assertIsDisplayed()
        composeRule.onNodeWithTag("capture_gps_chip").assertDoesNotExist()
        composeRule.onNodeWithTag("gps_rationale_allow_button").assertDoesNotExist()
    }

    @Test
    fun `PhotoCaptureScreen on API 37 branch keeps approximate chip and still offers system location button when only COARSE is granted`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_COARSE_LOCATION)

        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                PhotoCaptureScreen(
                    sessionPhotos = emptyList(),
                    attachMode = false,
                    rewalkMode = false,
                    onAddUris = {},
                    onAddCapturedFile = { _, _ -> },
                    onRemoveSessionPhoto = {},
                    onMarkupSessionPhoto = {},
                    onBack = {},
                    onContinue = {},
                    onSaveDraftAndExit = {},
                    onDiscardAndExit = {},
                    useSystemLocationButton = true,
                )
            }
        }

        composeRule.onNodeWithTag("capture_gps_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_location_button")
            .assertIsDisplayed()
            .assertWidthIsAtLeast(48.dp)
            .assertHeightIsAtLeast(48.dp)
        composeRule.onNodeWithText(GPS_RATIONALE_MESSAGE).assertIsDisplayed()

        // Tapping the approximate chip refreshes without opening the legacy rationale or settings dialog
        composeRule.onNodeWithTag("capture_gps_chip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("gps_rationale_allow_button").assertDoesNotExist()
        composeRule.onNodeWithTag("gps_open_settings_button").assertDoesNotExist()
    }

    @Test
    fun `PhotoCaptureScreen on API 37 branch shows GPS chip and hides system location button when FINE is granted`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.ACCESS_FINE_LOCATION)

        composeRule.setContent {
            FieldPunchTheme(darkTheme = true) {
                PhotoCaptureScreen(
                    sessionPhotos = emptyList(),
                    attachMode = false,
                    rewalkMode = false,
                    onAddUris = {},
                    onAddCapturedFile = { _, _ -> },
                    onRemoveSessionPhoto = {},
                    onMarkupSessionPhoto = {},
                    onBack = {},
                    onContinue = {},
                    onSaveDraftAndExit = {},
                    onDiscardAndExit = {},
                    useSystemLocationButton = true,
                )
            }
        }

        composeRule.onNodeWithTag("capture_gps_chip").assertIsDisplayed()
        composeRule.onNodeWithTag("capture_location_button").assertDoesNotExist()
    }
}
