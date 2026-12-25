package com.fieldpunch.app.ui.screens

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fieldpunch.app.ui.JobsiteOutlinedButton
import com.fieldpunch.app.ui.JobsiteOutlinedTextField
import com.fieldpunch.app.ui.JobsitePrimaryButton
import com.fieldpunch.app.ui.JobsiteScaffold
import com.fieldpunch.app.ui.JobsiteTopAppBar
import com.fieldpunch.app.ui.theme.JobsiteColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onBack: () -> Unit,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var company by remember(settings.companyName) { mutableStateOf(settings.companyName) }
    var inspector by remember(settings.inspectorName) { mutableStateOf(settings.inspectorName) }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.importLogo(uri)
    }
    val logoFile = viewModel.logoFile()
    val logoBitmap = remember(settings.hasLogo, logoFile?.absolutePath, logoFile?.lastModified()) {
        logoFile?.let { BitmapFactory.decodeFile(it.absolutePath) }
    }

    JobsiteScaffold(
        topBar = {
            JobsiteTopAppBar(
                title = { Text("Branding settings") },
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
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("These defaults appear on exported PDF headers. Everything stays on this device.", color = JobsiteColors.Muted)
            Spacer(Modifier.height(16.dp))
            JobsiteOutlinedTextField(
                value = company,
                onValueChange = { company = it },
                label = { Text("Company name") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            JobsiteOutlinedTextField(
                value = inspector,
                onValueChange = { inspector = it },
                label = { Text("Inspector / PM name") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            JobsitePrimaryButton(
                onClick = {
                    viewModel.setCompanyName(company)
                    viewModel.setInspectorName(inspector)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Save branding") }
            Spacer(Modifier.height(24.dp))
            Text("Company logo", color = JobsiteColors.OnCanvas)
            Spacer(Modifier.height(8.dp))
            if (logoBitmap != null) {
                Image(
                    bitmap = logoBitmap.asImageBitmap(),
                    contentDescription = "Company logo",
                    modifier = Modifier.size(96.dp),
                )
                Spacer(Modifier.height(8.dp))
            } else {
                Text("No logo selected", color = JobsiteColors.Muted)
                Spacer(Modifier.height(8.dp))
            }
            JobsitePrimaryButton(
                onClick = {
                    logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Choose logo from gallery") }
            if (logoFile != null) {
                Spacer(Modifier.height(8.dp))
                JobsiteOutlinedButton(onClick = { viewModel.removeLogo() }, modifier = Modifier.fillMaxWidth()) {
                    Text("Remove logo")
                }
            }
        }
    }
}
