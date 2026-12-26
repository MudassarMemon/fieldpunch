package com.fieldpunch.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.ui.JobsiteCardShape
import com.fieldpunch.app.ui.JobsiteOutlinedButton
import com.fieldpunch.app.ui.JobsitePrimaryButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.jobsiteCardBorder
import com.fieldpunch.app.ui.theme.JobsiteColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecentlyDeletedScreen(
    viewModel: RecentlyDeletedViewModel,
    onBack: () -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    var confirmPermanentId by remember { mutableStateOf<Long?>(null) }
    var confirmEmpty by remember { mutableStateOf(false) }

    JobsiteScaffold(
        topBar = {
            JobsiteTopAppBar(
                title = { Text("Recently Deleted") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(JobsiteColors.Canvas),
        ) {
            if (ui.rows.isEmpty()) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        "Recently Deleted is empty",
                        style = MaterialTheme.typography.titleMedium,
                        color = JobsiteColors.OnCanvas,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Deleted punch items stay here for 30 days, then they are permanently removed along with their photos and markup.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JobsiteColors.Muted,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            "Items stay recoverable for 30 days, then they are permanently deleted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = JobsiteColors.Muted,
                        )
                    }
                    items(ui.rows, key = { it.item.id }) { row ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = JobsiteCardShape,
                            colors = CardDefaults.cardColors(containerColor = JobsiteColors.Card),
                            border = jobsiteCardBorder(),
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    "#${row.item.itemNumber}  ${row.title}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = JobsiteColors.OnCanvas,
                                )
                                if (row.subtitle.isNotBlank()) {
                                    Text(row.subtitle, style = MaterialTheme.typography.bodySmall, color = JobsiteColors.Muted)
                                }
                                Text(row.remainingLabel, style = MaterialTheme.typography.bodySmall, color = JobsiteColors.Muted)
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    JobsitePrimaryButton(onClick = { viewModel.restore(row.item.id) }) {
                                        Text("Restore")
                                    }
                                    JobsiteOutlinedButton(onClick = { confirmPermanentId = row.item.id }) {
                                        Text("Delete permanently")
                                    }
                                }
                            }
                        }
                    }
                    item {
                        JobsiteOutlinedButton(
                            onClick = { confirmEmpty = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text("Empty Recently Deleted") }
                    }
                }
            }
        }
    }

    confirmPermanentId?.let { itemId ->
        AlertDialog(
            onDismissRequest = { confirmPermanentId = null },
            containerColor = JobsiteColors.Card,
            title = { Text("Delete permanently?") },
            text = { Text("This punch item, its photos, and markup will be removed and cannot be restored.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePermanently(itemId)
                    confirmPermanentId = null
                }) { Text("Delete permanently") }
            },
            dismissButton = { TextButton(onClick = { confirmPermanentId = null }) { Text("Cancel") } },
        )
    }

    if (confirmEmpty) {
        AlertDialog(
            onDismissRequest = { confirmEmpty = false },
            containerColor = JobsiteColors.Card,
            title = { Text("Empty Recently Deleted?") },
            text = { Text("All recently deleted items in this project will be permanently removed, including photos and markup.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.emptyRecentlyDeleted()
                    confirmEmpty = false
                }) { Text("Empty") }
            },
            dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("Cancel") } },
        )
    }
}
