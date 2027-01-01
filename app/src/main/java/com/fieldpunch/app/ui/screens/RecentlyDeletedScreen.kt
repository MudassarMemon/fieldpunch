// Lists soft-deleted items with restore and permanent delete actions.
package com.fieldpunch.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fieldpunch.app.R
import com.fieldpunch.app.data.PunchItemEntity
import com.fieldpunch.app.data.deletedRemainingLabel
import com.fieldpunch.app.data.displayPunchTitle
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsitePrimaryButton
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.theme.LocalJobsiteColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentlyDeletedScreen(
    deletedItems: List<PunchItemEntity>,
    onBack: () -> Unit,
    onRestore: (Long) -> Unit,
    onDeletePermanently: (Long) -> Unit,
    onEmptyTrash: () -> Unit,
) {
    val colors = LocalJobsiteColors.current
    var confirmPermanentId by remember { mutableStateOf<Long?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = colors.canvas,
        topBar = {
            JobsiteTopBar(
                title = { Text(stringResource(R.string.title_recently_deleted)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (deletedItems.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 380.dp)
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("No recently deleted items", style = MaterialTheme.typography.titleMedium, color = colors.onCanvas)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Deleted punch items stay recoverable for 30 days before they are permanently removed along with their photos and markup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.muted,
                        textAlign = TextAlign.Center,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            "Items stay recoverable for 30 days, then they are permanently deleted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.muted,
                        )
                    }
                    items(deletedItems, key = { it.id }) { item ->
                        val subtitle = listOf(item.trade, item.location).filter { it.isNotBlank() }.joinToString(" · ")
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = colors.card,
                            border = BorderStroke(1.dp, colors.hairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    "#${item.itemNumber} ${displayPunchTitle(item.title)}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.onCanvas,
                                )
                                if (subtitle.isNotBlank()) {
                                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.muted)
                                }
                                item.deletedAt?.let { deletedAt ->
                                    Text(
                                        deletedRemainingLabel(deletedAt),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.muted,
                                    )
                                }
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    JobsitePrimaryButton(
                                        text = "Restore",
                                        onClick = { onRestore(item.id) },
                                        modifier = Modifier.testTag("restore_item_${item.id}"),
                                    )
                                    JobsiteOutlinedButton(
                                        text = "Delete permanently",
                                        onClick = { confirmPermanentId = item.id },
                                        danger = true,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        JobsiteOutlinedButton(
                            text = "Empty Recently Deleted",
                            onClick = { confirmEmpty = true },
                            danger = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("empty_trash_button"),
                        )
                    }
                }
            }
        }
    }

    if (confirmPermanentId != null) {
        AlertDialog(
            onDismissRequest = { confirmPermanentId = null },
            containerColor = colors.card,
            title = { Text("Delete permanently?", color = colors.onCanvas) },
            text = {
                Text(
                    "This punch item, its photos, and markup will be removed and cannot be restored.",
                    color = colors.muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = confirmPermanentId
                        confirmPermanentId = null
                        if (id != null) onDeletePermanently(id)
                    },
                ) {
                    Text("Delete permanently", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmPermanentId = null }) {
                    Text("Cancel", color = colors.muted)
                }
            },
        )
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            containerColor = colors.card,
            title = { Text("Empty Recently Deleted?", color = colors.onCanvas) },
            text = {
                Text(
                    "All recently deleted items in this project will be permanently removed, including photos and markup.",
                    color = colors.muted,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmEmpty = false
                        onEmptyTrash()
                    },
                ) {
                    Text("Empty", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEmpty = false }) {
                    Text("Cancel", color = colors.muted)
                }
            },
        )
    }
}
