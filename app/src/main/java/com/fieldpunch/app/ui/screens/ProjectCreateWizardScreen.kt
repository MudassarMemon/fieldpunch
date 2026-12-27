package com.fieldpunch.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.ui.JobsiteFilterChip
import com.fieldpunch.app.ui.JobsiteOutlinedButton
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsitePrimaryButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.ProjectCoverThumb
import com.fieldpunch.app.ui.ProjectCreateWizard
import com.fieldpunch.app.ui.theme.JobsiteColors
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProjectCreateWizardScreen(
    viewModel: ProjectEditViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var newTrade by remember { mutableStateOf("") }
    var newSub by remember { mutableStateOf("") }
    var coverCapture by remember { mutableStateOf<File?>(null) }
    val step = state.wizardStep
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.setCoverFromUri(uri)
    }
    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = coverCapture
        if (success && file != null && file.exists()) viewModel.setCoverFromFile(file)
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val file = viewModel.cameraCaptureFile()
            coverCapture = file
            takePicture.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
        }
    }

    JobsiteScaffold(
        topBar = {
            JobsiteTopAppBar(
                title = { Text("New project") },
                navigationIcon = {
                    IconButton(onClick = {
                        if (step == ProjectCreateWizard.NAME) onBack() else viewModel.setWizardStep(ProjectCreateWizard.back(step))
                    }) {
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
                .imePadding()
                .padding(16.dp),
        ) {
            Text(
                "Step $step of ${ProjectCreateWizard.STEP_COUNT} · ${ProjectCreateWizard.title(step)}",
                color = JobsiteColors.Muted,
                style = MaterialTheme.typography.labelLarge,
            )
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { ProjectCreateWizard.progress(step) },
                modifier = Modifier.fillMaxWidth(),
                color = JobsiteColors.SafetyOrange,
                trackColor = JobsiteColors.Hairline,
            )
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                when (step) {
                    ProjectCreateWizard.NAME -> {
                        JobsiteOutlinedTextField(
                            value = state.name,
                            onValueChange = { value -> viewModel.update { it.copy(name = value, error = null) } },
                            label = { Text("Project name *") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                    }
                    ProjectCreateWizard.DETAILS -> {
                        JobsiteOutlinedTextField(
                            value = state.siteAddress,
                            onValueChange = { value -> viewModel.update { it.copy(siteAddress = value) } },
                            label = { Text("Site address") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        JobsiteOutlinedTextField(
                            value = state.clientName,
                            onValueChange = { value -> viewModel.update { it.copy(clientName = value) } },
                            label = { Text("Client / GC name") },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(12.dp))
                        JobsiteOutlinedTextField(
                            value = state.projectCode,
                            onValueChange = { value -> viewModel.update { it.copy(projectCode = value) } },
                            label = { Text("Project code") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        Spacer(Modifier.height(12.dp))
                        JobsiteOutlinedTextField(
                            value = state.notes,
                            onValueChange = { value -> viewModel.update { it.copy(notes = value) } },
                            label = { Text("Notes") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                        )
                    }
                    ProjectCreateWizard.COVER -> {
                        Text("Project cover photo", color = JobsiteColors.OnCanvas)
                        Spacer(Modifier.height(8.dp))
                        ProjectCoverThumb(
                            cover = viewModel.coverFile(),
                            projectId = state.id,
                            projectName = state.name,
                            size = 96.dp,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            JobsiteOutlinedButton(onClick = {
                                gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) { Text("Gallery") }
                            JobsiteOutlinedButton(onClick = {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                    PackageManager.PERMISSION_GRANTED
                                if (granted) {
                                    val file = viewModel.cameraCaptureFile()
                                    coverCapture = file
                                    takePicture.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                                } else {
                                    cameraPermission.launch(Manifest.permission.CAMERA)
                                }
                            }) { Text("Camera") }
                            if (viewModel.coverFile() != null) {
                                JobsiteOutlinedButton(onClick = { viewModel.clearCover() }) { Text("Remove") }
                            }
                        }
                    }
                    ProjectCreateWizard.TRADES -> {
                        Text("Project Config · Trades", color = JobsiteColors.Muted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.trades.forEach { trade ->
                                JobsiteFilterChip(
                                    selected = true,
                                    onClick = { viewModel.removeTrade(trade) },
                                    label = "$trade  ×",
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            JobsiteOutlinedTextField(
                                value = newTrade,
                                onValueChange = { newTrade = it },
                                label = { Text("+ Add new Trade") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            JobsitePrimaryButton(onClick = {
                                viewModel.addTrade(newTrade)
                                newTrade = ""
                            }) { Text("Add") }
                        }
                    }
                    else -> {
                        Text("Project Config · Subcontractors", color = JobsiteColors.Muted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.subcontractors.forEach { sub ->
                                JobsiteFilterChip(
                                    selected = true,
                                    onClick = { viewModel.removeSubcontractor(sub) },
                                    label = "$sub  ×",
                                )
                            }
                        }
                        if (state.subcontractors.isEmpty()) {
                            Text("No subcontractors yet. Add the trades' companies used on this job.", color = JobsiteColors.Muted)
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            JobsiteOutlinedTextField(
                                value = newSub,
                                onValueChange = { newSub = it },
                                label = { Text("+ Add new Subcontractor") },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                            )
                            JobsitePrimaryButton(onClick = {
                                viewModel.addSubcontractor(newSub)
                                newSub = ""
                            }) { Text("Add") }
                        }
                    }
                }
                state.error?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (step > ProjectCreateWizard.NAME) {
                    JobsiteOutlinedButton(
                        onClick = { viewModel.setWizardStep(ProjectCreateWizard.back(step)) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Back") }
                }
                if (ProjectCreateWizard.canSkip(step)) {
                    JobsiteOutlinedButton(
                        onClick = { viewModel.setWizardStep(ProjectCreateWizard.next(step)) },
                        modifier = Modifier.weight(1f),
                    ) { Text("Skip") }
                }
                if (ProjectCreateWizard.isLast(step)) {
                    JobsitePrimaryButton(
                        onClick = { viewModel.save { onSaved() } },
                        enabled = !state.saving && ProjectCreateWizard.canAdvance(ProjectCreateWizard.NAME, state.name),
                        modifier = Modifier.weight(1f),
                    ) { Text("Save Project") }
                } else {
                    JobsitePrimaryButton(
                        onClick = { viewModel.setWizardStep(ProjectCreateWizard.next(step)) },
                        enabled = ProjectCreateWizard.canAdvance(step, state.name),
                        modifier = Modifier.weight(1f),
                    ) { Text("Next") }
                }
            }
        }
    }
}
