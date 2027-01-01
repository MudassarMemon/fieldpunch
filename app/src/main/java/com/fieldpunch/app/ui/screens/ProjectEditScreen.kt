package com.fieldpunch.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fieldpunch.app.R
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.normalizeTagNames
import com.fieldpunch.app.ui.components.JobsiteFilterChip
import com.fieldpunch.app.ui.components.JobsiteInput
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsitePrimaryButton
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.components.ProjectCoverThumb
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProjectEditScreen(
    project: ProjectEntity,
    deletedCount: Int,
    isSaving: Boolean = false,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onBack: () -> Unit,
    onImportCover: suspend (Uri) -> String?,
    onSave: (ProjectEntity) -> Unit,
    onDelete: () -> Unit,
    onOpenRecentlyDeleted: () -> Unit,
) {
    val colors = LocalJobsiteColors.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(userMessage) {
        if (!userMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(userMessage)
            onDismissUserMessage()
        }
    }

    var name by remember(project.id) { mutableStateOf(project.name) }
    var siteAddress by remember(project.id) { mutableStateOf(project.siteAddress) }
    var clientName by remember(project.id) { mutableStateOf(project.clientName) }
    var projectCode by remember(project.id) { mutableStateOf(project.projectCode) }
    var notes by remember(project.id) { mutableStateOf(project.notes) }
    var coverPath by remember(project.id) { mutableStateOf(project.coverPath) }
    var trades by remember(project.id) { mutableStateOf(project.trades) }
    var subcontractors by remember(project.id) { mutableStateOf(project.subcontractors) }
    var newTrade by remember { mutableStateOf("") }
    var newSub by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = onImportCover(uri)
                if (saved != null) coverPath = saved
                else error = "Unable to load image."
            }
        }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            JobsiteTopBar(
                title = { Text(stringResource(R.string.title_project_settings)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            JobsiteInput(
                label = "Project name *",
                value = name,
                onValueChange = {
                    name = it
                    error = null
                },
            )
            JobsiteInput(label = "Site address", value = siteAddress, onValueChange = { siteAddress = it })
            JobsiteInput(label = "Client / GC name", value = clientName, onValueChange = { clientName = it })
            JobsiteInput(label = "Project code", value = projectCode, onValueChange = { projectCode = it })
            JobsiteInput(label = "Notes", value = notes, onValueChange = { notes = it }, singleLine = false, minLines = 3)

            Spacer(Modifier.height(4.dp))
            Text("Project cover photo", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)
            ProjectCoverThumb(coverPath = coverPath, projectId = project.id, projectName = name, size = 72.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                JobsiteOutlinedButton(
                    text = "Choose Photo",
                    onClick = {
                        coverPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                )
                if (coverPath.isNotBlank()) {
                    JobsiteOutlinedButton(text = "Remove", onClick = { coverPath = "" })
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("Trades", style = MaterialTheme.typography.labelMedium, color = colors.muted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                trades.forEach { trade ->
                    JobsiteFilterChip(
                        label = "$trade  ×",
                        selected = true,
                        onClick = { trades = trades.filterNot { it == trade } },
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JobsiteInput(
                    label = "+ Add new Trade",
                    value = newTrade,
                    onValueChange = { newTrade = it },
                    placeholder = "Trade name",
                    modifier = Modifier.weight(1f),
                )
                JobsitePrimaryButton(
                    text = "Add",
                    onClick = {
                        if (newTrade.isNotBlank()) {
                            trades = normalizeTagNames(trades + newTrade)
                            newTrade = ""
                        }
                    },
                )
            }

            Spacer(Modifier.height(4.dp))
            Text("Subcontractors", style = MaterialTheme.typography.labelMedium, color = colors.muted)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                subcontractors.forEach { sub ->
                    JobsiteFilterChip(
                        label = "$sub  ×",
                        selected = true,
                        onClick = { subcontractors = subcontractors.filterNot { it == sub } },
                    )
                }
            }
            if (subcontractors.isEmpty()) {
                Text(
                    "No subcontractors yet. Add the trades' companies used on this job.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.muted,
                )
            }
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                JobsiteInput(
                    label = "+ Add new Subcontractor",
                    value = newSub,
                    onValueChange = { newSub = it },
                    placeholder = "Subcontractor company",
                    modifier = Modifier.weight(1f),
                )
                JobsitePrimaryButton(
                    text = "Add",
                    onClick = {
                        if (newSub.isNotBlank()) {
                            subcontractors = normalizeTagNames(subcontractors + newSub)
                            newSub = ""
                        }
                    },
                )
            }

            if (error != null) {
                Text(error!!, color = colors.danger, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(Modifier.height(8.dp))
            JobsitePrimaryButton(
                text = if (isSaving) "Saving…" else stringResource(R.string.action_save_project),
                enabled = !isSaving,
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = "Project name is required"
                    } else {
                        onSave(
                            project.copy(
                                name = name.trim(),
                                siteAddress = siteAddress.trim(),
                                clientName = clientName.trim(),
                                projectCode = projectCode.trim(),
                                notes = notes.trim(),
                                coverPath = coverPath,
                                trades = normalizeTagNames(trades, fallback = "General"),
                                subcontractors = normalizeTagNames(subcontractors),
                            )
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("save_project_button"),
            )
            JobsiteOutlinedButton(
                text = if (deletedCount > 0) "Recently Deleted ($deletedCount)" else "Recently Deleted",
                onClick = onOpenRecentlyDeleted,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_recently_deleted_button"),
            )
            JobsiteOutlinedButton(
                text = stringResource(R.string.action_delete_project),
                enabled = !isSaving,
                onClick = { confirmDelete = true },
                danger = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("delete_project_button"),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.card,
            title = { Text("Delete project?", color = colors.onCanvas) },
            text = {
                Text(
                    "Punch items and private photos for this project will be permanently removed.",
                    color = colors.muted,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        confirmDelete = false
                        onDelete()
                    },
                ) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text("Cancel", color = colors.muted)
                }
            },
        )
    }
}
