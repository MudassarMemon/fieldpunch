package com.fieldpunch.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.R
import com.fieldpunch.app.data.db.ProjectWithCounts
import com.fieldpunch.app.ui.EmptyStateHintOverlay
import com.fieldpunch.app.ui.EmptyStateHints
import com.fieldpunch.app.ui.JobsiteCardShape
import com.fieldpunch.app.ui.JobsiteFab
import com.fieldpunch.app.ui.JobsitePrimaryButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.ProjectCoverThumb
import com.fieldpunch.app.ui.jobsiteCardBorder
import com.fieldpunch.app.ui.theme.JobsiteColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(
    viewModel: ProjectListViewModel,
    onOpenProject: (Long) -> Unit,
    onCreateProject: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val loaded = projects
    val showHint = EmptyStateHints.showProjectsHint(loaded != null, loaded?.size ?: 0)

    Box(Modifier.fillMaxSize()) {
        JobsiteScaffold(
            topBar = {
                JobsiteTopAppBar(
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.ic_launcher_foreground),
                                contentDescription = "FieldPunch",
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(JobsiteColors.SafetyOrange),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text("FieldPunch")
                        }
                    },
                    actions = {
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Default.Settings, contentDescription = "Settings")
                        }
                    },
                )
            },
            floatingActionButton = {
                JobsiteFab(
                    onClick = onCreateProject,
                    contentDescription = "New project",
                    icon = Icons.Default.Add,
                )
            },
        ) { padding ->
            if (loaded == null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("Loading projects…", color = JobsiteColors.Muted)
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
                    Text("Projects", style = MaterialTheme.typography.headlineSmall, color = JobsiteColors.OnCanvas)
                    Spacer(Modifier.height(8.dp))
                    Text("No projects yet", style = MaterialTheme.typography.titleMedium, color = JobsiteColors.OnCanvas)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Create a jobsite project or load a sample punch walk to try PDF and CSV export immediately.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = JobsiteColors.Muted,
                    )
                    Spacer(Modifier.height(20.dp))
                    JobsitePrimaryButton(onClick = onCreateProject) { Text("Create project") }
                    Spacer(Modifier.height(12.dp))
                    JobsitePrimaryButton(onClick = { viewModel.loadSample(onOpenProject) }) {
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
                    item {
                        Text(
                            "Projects",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = JobsiteColors.OnCanvas,
                        )
                    }
                    items(loaded, key = { it.project.id }) { row ->
                        ProjectCard(
                            row = row,
                            cover = viewModel.coverFile(row.project),
                            onOpen = { onOpenProject(row.project.id) },
                        )
                    }
                }
            }
        }
        EmptyStateHintOverlay(
            visible = showHint,
            text = EmptyStateHints.PROJECTS_HINT,
        )
    }
}

@Composable
private fun ProjectCard(
    row: ProjectWithCounts,
    cover: File?,
    onOpen: () -> Unit,
) {
    Card(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = JobsiteCardShape,
        colors = CardDefaults.cardColors(containerColor = JobsiteColors.Card),
        border = jobsiteCardBorder(),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            ProjectCoverThumb(
                cover = cover,
                projectId = row.project.id,
                projectName = row.project.name,
                size = 72.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    row.project.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = JobsiteColors.OnCanvas,
                )
                if (row.project.siteAddress.isNotBlank()) {
                    Text(row.project.siteAddress, style = MaterialTheme.typography.bodySmall, color = JobsiteColors.Muted)
                }
                if (row.project.clientName.isNotBlank()) {
                    Text(row.project.clientName, style = MaterialTheme.typography.bodySmall, color = JobsiteColors.Muted)
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { row.counts.completionFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = JobsiteColors.SafetyOrange,
                    trackColor = JobsiteColors.Hairline,
                    strokeCap = StrokeCap.Round,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (row.counts.total == 0) "No punch items yet" else "${(row.counts.completionFraction * 100).toInt()}% closed",
                    style = MaterialTheme.typography.labelMedium,
                    color = JobsiteColors.Muted,
                )
            }
        }
    }
}
