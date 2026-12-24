package com.fieldpunch.app.data.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.exifinterface.media.ExifInterface
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PhotoStorageTest {
    private lateinit var context: Context
    private lateinit var storage: PhotoStorage

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        storage = PhotoStorage(context)
    }

    @After
    fun tearDown() {
        storage.projectsRoot().deleteRecursively()
        storage.cameraCacheDir().deleteRecursively()
    }

    @Test
    fun importResizesToMaxEdgeAndStoresUnderProjectFolder() {
        val source = File(storage.cameraCacheDir(), "wide.jpg")
        writeSolidJpeg(source, 2400, 1200, Color.RED)
        val fileName = storage.importFromFile(42L, source)
        val stored = storage.photoFile(42L, fileName)
        assertThat(stored.exists()).isTrue()
        assertThat(stored.absolutePath).contains("/projects/42/photos/")
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(stored.absolutePath, bounds)
        assertThat(maxOf(bounds.outWidth, bounds.outHeight)).isAtMost(PhotoProcessor.MAX_EDGE_PX)
        assertThat(bounds.outWidth).isGreaterThan(bounds.outHeight)
    }

    @Test
    fun exifRotationIsAppliedDuringImport() {
        val source = File(storage.cameraCacheDir(), "rotated.jpg")
        writeSolidJpeg(source, 800, 400, Color.BLUE)
        ExifInterface(source).apply {
            setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_ROTATE_90.toString())
            saveAttributes()
        }
        val writtenOrientation = ExifInterface(source).getAttributeInt(
            ExifInterface.TAG_ORIENTATION,
            ExifInterface.ORIENTATION_UNDEFINED,
        )
        assertThat(writtenOrientation).isEqualTo(ExifInterface.ORIENTATION_ROTATE_90)
        val sourceBounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(source.absolutePath, sourceBounds)
        assertThat(sourceBounds.outWidth).isEqualTo(800)
        assertThat(sourceBounds.outHeight).isEqualTo(400)

        val fileName = storage.importFromFile(7L, source)
        val stored = storage.photoFile(7L, fileName)
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(stored.absolutePath, bounds)
        assertThat(bounds.outWidth).isEqualTo(400)
        assertThat(bounds.outHeight).isEqualTo(800)
    }

    @Test
    fun deletingPhotoRemovesFileAndOrphanCleanupRemovesUnknownFiles() {
        val projectId = 3L
        val kept = storage.writeGeneratedJpeg(projectId) { dest -> writeSolidJpeg(dest, 200, 200, Color.GREEN) }
        val orphan = File(storage.photosDir(projectId), "orphan.jpg")
        writeSolidJpeg(orphan, 100, 100, Color.YELLOW)
        storage.deletePhoto(projectId, kept)
        assertThat(storage.photoFile(projectId, kept).exists()).isFalse()
        val removed = storage.cleanupOrphans(projectId, emptySet())
        assertThat(removed).isEqualTo(1)
        assertThat(orphan.exists()).isFalse()
    }

    @Test
    fun deletingProjectFolderRemovesAllPhotos() {
        val projectId = 9L
        storage.writeGeneratedJpeg(projectId) { dest -> writeSolidJpeg(dest, 120, 120, Color.CYAN) }
        assertThat(storage.photosDir(projectId).listFiles()?.isNotEmpty()).isTrue()
        val projectPath = storage.projectDir(projectId).absolutePath
        storage.deleteProjectFiles(projectId)
        assertThat(java.io.File(projectPath).exists()).isFalse()
    }

    private fun writeSolidJpeg(file: File, width: Int, height: Int, color: Int) {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)) { "Unable to write JPEG ${file.absolutePath}" }
        }
        bitmap.recycle()
        check(file.exists() && file.length() > 0L) { "JPEG was not written to ${file.absolutePath}" }
    }
}
