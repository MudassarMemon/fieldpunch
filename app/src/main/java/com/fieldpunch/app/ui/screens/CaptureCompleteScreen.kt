package com.fieldpunch.app.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.ui.Formatters
import com.fieldpunch.app.ui.JobsiteOutlinedButton
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsitePrimaryButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.theme.JobsiteColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureCompleteScreen(
    viewModel: CaptureCompleteViewModel,
    onBack: () -> Unit,
    onFillDetails: () -> Unit,
    onSavedItem: (Long) -> Unit,
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    LaunchedEffect(ui.attachToItemId) {
        if (ui.attachToItemId != null && ui.rewalkItemId == null) {
            viewModel.attachToExisting(onSavedItem)
        }
    }

    JobsiteScaffold(
        topBar = {
            JobsiteTopAppBar(
                title = { Text("Photos ready") },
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
                .padding(16.dp),
        ) {
            Text(
                "${Formatters.photoCount(ui.photoCount)} captured with timestamp, GPS, and compass when available.",
                color = JobsiteColors.Muted,
            )
            Spacer(Modifier.height(16.dp))
            when {
                ui.rewalkItemId != null -> {
                    Text("Add a re-walk note, then save the update.", color = JobsiteColors.OnCanvas)
                    Spacer(Modifier.height(8.dp))
                    JobsiteOutlinedTextField(
                        value = ui.note,
                        onValueChange = viewModel::setNote,
                        label = { Text("Re-walk note") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                    )
                    Spacer(Modifier.height(12.dp))
                    JobsitePrimaryButton(
                        onClick = { viewModel.saveRewalk(onSavedItem) },
                        enabled = !ui.saving,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save re-walk update") }
                }
                ui.attachToItemId != null -> {
                    Text("Attaching photos to the punch item…", color = JobsiteColors.Muted)
                }
                else -> {
                    Text("Save a draft now and finish details later, or fill in the punch item details.", color = JobsiteColors.OnCanvas)
                    Spacer(Modifier.height(12.dp))
                    JobsitePrimaryButton(
                        onClick = { viewModel.saveDraft(onSavedItem) },
                        enabled = !ui.saving,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Save Draft") }
                    Spacer(Modifier.height(8.dp))
                    JobsiteOutlinedButton(onClick = onFillDetails, modifier = Modifier.fillMaxWidth()) {
                        Text("Fill details")
                    }
                }
            }
            ui.error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
