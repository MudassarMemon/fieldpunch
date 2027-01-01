package com.fieldpunch.app.data

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fieldpunch.app.export.EXPORT_CACHE_MAX_AGE_MS
import com.fieldpunch.app.export.cleanupOldExportCache
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CaptureSessionPersistenceAndOrphanCleanupTest {

    @Test
    fun `CaptureSessionPersistence survives process death, drops missing files, and clears cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tempDir = File(context.cacheDir, "session_persist_test_${System.nanoTime()}").apply { mkdirs() }
        try {
            val sessionFile = File(tempDir, "pending_capture_session.json")
            val photo1 = File(tempDir, "p1.jpg").apply { writeText("img1") }
            val photo2 = File(tempDir, "p2.jpg").apply { writeText("img2") }
            val photo2Markup = File(tempDir, "p2_markup.jpg").apply { writeText("img2_m") }

            val session = CaptureSessionState(
                projectId = 42L,
                attachToItemId = 99L,
                rewalkItemId = null,
                photos = listOf(
                    SessionPhoto(
                        id = "sp_1",
                        originalPath = photo1.absolutePath,
                        displayPath = photo1.absolutePath,
                        tag = PhotoTag.BEFORE,
                        caption = "North wall",
                        metadata = PhotoMetadata(
                            capturedAtMillis = 1_700_000_000_000L,
                            latitude = 34.0522,
                            longitude = -118.2437,
                            compassHeadingDegrees = 180f,
                        ),
                        markupJson = "[]",
                    ),
                    SessionPhoto(
                        id = "sp_2",
                        originalPath = photo2.absolutePath,
                        displayPath = photo2Markup.absolutePath,
                        tag = PhotoTag.ISSUE,
                        caption = "Crack",
                        metadata = PhotoMetadata.EMPTY,
                        markupJson = "[{\"id\":\"m1\"}]",
                    ),
                ),
            )

            val writer = CaptureSessionPersistence(sessionFile)
            writer.save(session)
            assertTrue(sessionFile.exists())
            assertTrue(
                "No temp files should remain after atomic save",
                tempDir.listFiles().orEmpty().none { it.name.startsWith(".tmp_") },
            )

            // Simulate process death with a brand-new CaptureSessionPersistence instance
            val reader = CaptureSessionPersistence(sessionFile)
            val restored = reader.loadValid()
            assertEquals(session, restored)

            // Delete photo1 from disk -> only photo2 should be restored
            assertTrue(photo1.delete())
            val partial = CaptureSessionPersistence(sessionFile).loadValid()
            assertNotNull(partial)
            assertEquals(1, partial!!.photos.size)
            assertEquals("sp_2", partial.photos.first().id)

            // Delete remaining files -> loadValid returns null and cleans up persistence file
            assertTrue(photo2.delete())
            assertTrue(photo2Markup.delete())
            assertNull(CaptureSessionPersistence(sessionFile).loadValid())
            assertFalse(sessionFile.exists())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `cleanupOrphanPhotos deletes only unreferenced files older than 24h and protects all referenced files`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, FieldPunchDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val photoStorage = PhotoFileStorage(context)
        val settingsStore = SettingsDataStore(context)
        val photosDir = photoStorage.photosDirectory.apply { mkdirs() }
        // Clean slate before test
        photosDir.listFiles()?.forEach { it.delete() }

        try {
            val repo = FieldPunchRepository(
                context = context,
                db = db,
                settingsStore = settingsStore,
                photoStorage = photoStorage,
            )
            val now = 2_000_000_000_000L
            val olderThan24h = now - ORPHAN_PHOTO_MAX_AGE_MS - 60_000L
            val youngerThan24h = now - (ORPHAN_PHOTO_MAX_AGE_MS / 2L)

            fun createPhotoFile(name: String, mtime: Long): File =
                File(photosDir, name).apply {
                    writeText("data:$name")
                    setLastModified(mtime)
                }

            val oldOrphan = createPhotoFile("old_orphan.jpg", olderThan24h)
            val recentOrphan = createPhotoFile("recent_orphan.jpg", youngerThan24h)
            val dbDisplay = createPhotoFile("db_display.jpg", olderThan24h)
            val dbOriginal = createPhotoFile("db_original.jpg", olderThan24h)
            val projectCover = createPhotoFile("project_cover.jpg", olderThan24h)
            val settingsLogo = createPhotoFile("settings_logo.jpg", olderThan24h)
            val recoveredSessionPhoto = createPhotoFile("recovered_session.jpg", olderThan24h)

            val projectId = repo.createProject(
                name = "Orphan Cleanup Site",
                coverPath = projectCover.absolutePath,
            )
            settingsStore.update(logoPath = settingsLogo.absolutePath)
            val itemId = repo.createItem(
                projectId = projectId,
                title = "Referenced item",
                sessionPhotos = listOf(
                    SessionPhoto(
                        id = "sp_ref",
                        originalPath = dbOriginal.absolutePath,
                        displayPath = dbDisplay.absolutePath,
                    )
                ),
            )
            assertTrue(itemId > 0L)

            val deletedCount = repo.cleanupOrphanPhotos(
                protectedPaths = setOf(recoveredSessionPhoto.absolutePath),
                now = now,
            )

            assertEquals("Only the single >24h unreferenced orphan should be deleted", 1, deletedCount)
            assertFalse("Old orphan must be deleted", oldOrphan.exists())
            assertTrue("Recent (<24h) orphan must be preserved", recentOrphan.exists())
            assertTrue("Referenced DB displayPath must be preserved", dbDisplay.exists())
            assertTrue("Referenced DB originalPath must be preserved", dbOriginal.exists())
            assertTrue("Referenced project coverPath must be preserved", projectCover.exists())
            assertTrue("Referenced settings logoPath must be preserved", settingsLogo.exists())
            assertTrue("Protected recovered session photo must be preserved", recoveredSessionPhoto.exists())
        } finally {
            settingsStore.update(logoPath = "")
            photosDir.listFiles()?.forEach { it.delete() }
            db.close()
        }
    }

    @Test
    fun `cleanupOldExportCache removes only exports older than 24h`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
        exportsDir.listFiles()?.forEach { it.delete() }
        try {
            val now = 2_000_000_000_000L
            val oldPdf = File(exportsDir, "old.pdf").apply {
                writeText("old")
                setLastModified(now - EXPORT_CACHE_MAX_AGE_MS - 10_000L)
            }
            val recentCsv = File(exportsDir, "recent.csv").apply {
                writeText("recent")
                setLastModified(now - 60_000L)
            }

            val removed = cleanupOldExportCache(context, now = now)
            assertEquals(1, removed)
            assertFalse(oldPdf.exists())
            assertTrue(recentCsv.exists())
        } finally {
            exportsDir.listFiles()?.forEach { it.delete() }
        }
    }

    @Test
    fun `PhotoFileStorage saves atomically and streams gallery URI imports`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = PhotoFileStorage(context)
        val bmp = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        val sourceFile = File(context.cacheDir, "gallery_source_${System.nanoTime()}.png")
        try {
            val savedPath = storage.saveBitmap(bmp, prefix = "atomic_test")
            val savedFile = File(savedPath)
            assertTrue(savedFile.exists())
            assertTrue(savedFile.length() > 0L)
            assertTrue(
                "No .tmp_ files should remain in photos directory",
                storage.listPhotoFiles().none { it.name.startsWith(".tmp_") },
            )
            storage.deleteFileQuietly(savedPath)

            FileOutputStream(sourceFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val importedPath = storage.importUri(Uri.fromFile(sourceFile), maxDim = 60, prefix = "stream_test")
            assertNotNull("Streaming importUri should succeed", importedPath)
            val importedFile = File(importedPath!!)
            assertTrue(importedFile.exists())
            storage.deleteFileQuietly(importedPath)
        } finally {
            bmp.recycle()
            sourceFile.delete()
        }
    }
}
