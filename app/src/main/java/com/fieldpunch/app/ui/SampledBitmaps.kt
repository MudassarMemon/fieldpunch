package com.fieldpunch.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.fieldpunch.app.data.files.PhotoProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun rememberSampledBitmap(file: File?, maxEdge: Int = 512): State<ImageBitmap?> {
    return produceState<ImageBitmap?>(initialValue = null, file?.absolutePath, file?.lastModified(), maxEdge) {
        value = if (file == null || !file.exists()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                PhotoProcessor.decodeSampled(file, maxEdge)?.asImageBitmap()
            }
        }
    }
}
