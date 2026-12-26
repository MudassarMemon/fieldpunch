package com.fieldpunch.app.data.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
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
class PhotoProcessorSampleTest {
    @Test
    fun sampledDecodeKeepsHighResolutionPhotosWithinThumbnailBounds() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val file = File(context.cacheDir, "s26-thumb.jpg")
        val bitmap = Bitmap.createBitmap(4000, 3000, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        FileOutputStream(file).use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out))
        }
        bitmap.recycle()

        val sample = PhotoProcessor.sampleSize(4000, 3000, 512)
        assertThat(sample).isAtLeast(4)
        val decoded = PhotoProcessor.decodeSampled(file, 512)
        assertThat(decoded).isNotNull()
        assertThat(maxOf(decoded!!.width, decoded.height)).isAtMost(1000)
        decoded.recycle()
    }
}
