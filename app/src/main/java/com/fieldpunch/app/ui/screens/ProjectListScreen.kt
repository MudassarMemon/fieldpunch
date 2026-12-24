package com.fieldpunch.app.ui.screens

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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.data.db.ProjectWithCounts

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(
    viewModel: ProjectListViewModel,
    onOpenProject: (Long) -> Unit,
    onCreateProject: () -> Unit,
    onEditProject: (Long) -> Unit,
    onOpenSettings: () -> Unit,
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<ProjectWithCounts?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("FieldPunch") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateProject) {
                Icon(Icons.Default.Add, contentDescription = "New project")
            }
        },
    ) { padding ->
        val loaded = projects
        if (loaded == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("Loading projects…")
            }
        } else if (loaded.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No projects yet", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Create a jobsite project or load a sample punch walk to try PDF and CSV export immediately.",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Spacer(Modifier.height(20.dp))
                Button(onClick = onCreateProject) { Text("Create project") }
                Spacer(Modifier.height(12.dp))
                Button(onClick = { viewModel.loadSample(onOpenProject) }) {
                    Text("Load Sample Jobsite Project")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(loaded, key = { it.project.id }) { row ->
                    ProjectCard(
                        row = row,
                        onOpen = { onOpenProject(row.project.id) },
                        onEdit = { onEditProject(row.project.id) },
                        onDelete = { pendingDelete = row },
                    )
                }
            }
        }
    }

    pendingDelete?.let { row ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete project?") },
            text = { Text("This removes ${row.project.name}, its punch items, and all private jobsite photos.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteProject(row.project.id)
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ProjectCard(
    row: ProjectWithCounts,
    onOpen: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(row.project.name, style = MaterialTheme.typography.titleMedium)
                    if (row.project.siteAddress.isNotBlank()) {
                        Text(row.project.siteAddress, style = MaterialTheme.typography.bodySmall)
                    }
                    if (row.project.clientName.isNotBlank()) {
                        Text(row.project.clientName, style = MaterialTheme.typography.bodySmall)
                    }
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete project")
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "Draft ${row.counts.draft}  ·  Open ${row.counts.open}  ·  Partial ${row.counts.partiallyCompleted}  ·  Closed ${row.counts.closed}",
                style = MaterialTheme.typography.bodyMedium,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { row.counts.completionFraction },
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                if (row.counts.total == 0) "No punch items yet" else "${(row.counts.completionFraction * 100).toInt()}% closed",
                style = MaterialTheme.typography.labelMedium,
            )
            TextButton(onClick = onEdit) { Text("Edit project") }
        }
    }
}
