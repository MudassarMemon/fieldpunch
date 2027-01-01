// Full-screen photo viewer with stamp details and entry to markup.
package com.fieldpunch.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fieldpunch.app.R
import com.fieldpunch.app.data.PhotoEntity
import com.fieldpunch.app.data.PhotoMetadata
import com.fieldpunch.app.data.SessionPhoto
import com.fieldpunch.app.data.photoMetadataSummary
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import java.io.File

@Composable
fun PhotoPreviewScreen(
    photo: PhotoEntity?,
    onBack: () -> Unit,
    onMarkup: (Long) -> Unit,
    onDelete: (Long) -> Unit,
) {
    PhotoPreviewContent(
        title = photo?.tag?.label ?: "Photo",
        displayPath = photo?.displayPath,
        caption = photo?.caption.orEmpty(),
        metadataSummary = photo?.let {
            photoMetadataSummary(PhotoMetadata.fromPhotoEntity(it))
        },
        onBack = onBack,
        onMarkup = photo?.let { p -> { onMarkup(p.id) } },
        onDelete = photo?.let { p -> { onDelete(p.id) } },
    )
}

@Composable
fun SessionPhotoPreviewScreen(
    sessionPhoto: SessionPhoto?,
    onBack: () -> Unit,
    onMarkup: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    PhotoPreviewContent(
        title = sessionPhoto?.tag?.label ?: "Photo",
        displayPath = sessionPhoto?.displayPath,
        caption = sessionPhoto?.caption.orEmpty(),
        metadataSummary = sessionPhoto?.let { photoMetadataSummary(it.metadata) },
        onBack = onBack,
        onMarkup = sessionPhoto?.let { sp -> { onMarkup(sp.id) } },
        onDelete = sessionPhoto?.let { sp -> { onDelete(sp.id) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PhotoPreviewContent(
    title: String,
    displayPath: String?,
    caption: String,
    metadataSummary: String?,
    onBack: () -> Unit,
    onMarkup: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val colors = LocalJobsiteColors.current
    var confirmDelete by remember { mutableStateOf(false) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = Color.Black,
        topBar = {
            JobsiteTopBar(
                title = { Text(title, color = Color.White) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("photo_preview_back")) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.nav_back),
                            tint = Color.White,
                        )
                    }
                },
                actions = {
                    if (onDelete != null) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete photo", tint = colors.danger)
                        }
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
            contentAlignment = Alignment.Center,
        ) {
            if (displayPath == null) {
                Text("Photo not found", color = Color(0xFF9CA3AF))
            } else {
                AsyncImage(
                    model = File(displayPath),
                    contentDescription = caption.ifBlank { "Jobsite photo" },
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                scale = (scale * zoom).coerceIn(1f, 4f)
                                offset = if (scale > 1f) offset + pan else Offset.Zero
                            }
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y,
                        ),
                )

                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.78f))
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        if (caption.isNotBlank()) {
                            Text(caption, color = Color.White, style = MaterialTheme.typography.titleSmall)
                        }
                        if (!metadataSummary.isNullOrBlank()) {
                            Text(
                                text = metadataSummary,
                                color = Color(0xFF9CA3AF),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                    if (onMarkup != null) {
                        TextButton(onClick = onMarkup) {
                            Icon(Icons.Default.Edit, contentDescription = null, tint = SafetyOrange, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark up photo", color = SafetyOrange, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.card,
            title = { Text("Delete photo?", color = colors.onCanvas) },
            text = { Text("The private jobsite photo will be removed from this device.", color = colors.muted) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDelete = false
                        onDelete()
                        onBack()
                    },
                ) { Text("Delete", color = colors.danger) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = colors.muted) }
            },
        )
    }
}
