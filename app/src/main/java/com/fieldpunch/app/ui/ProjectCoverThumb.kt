package com.fieldpunch.app.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
fun ProjectCoverThumb(
    cover: File?,
    projectId: Long,
    projectName: String,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
) {
    val bitmap = remember(cover?.absolutePath, cover?.lastModified()) {
        cover?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }
    val shape = RoundedCornerShape(8.dp)
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Project cover",
            modifier = modifier
                .size(size)
                .clip(shape),
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(Color(ProjectAvatar.color(projectId, projectName))),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = ProjectAvatar.letter(projectName),
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
            )
        }
    }
}
