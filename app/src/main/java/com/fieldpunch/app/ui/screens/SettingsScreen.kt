package com.fieldpunch.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fieldpunch.app.R
import com.fieldpunch.app.data.AppSettings
import com.fieldpunch.app.data.ThemeMode
import com.fieldpunch.app.ui.components.JobsiteInput
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsitePrimaryButton
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onBack: () -> Unit,
    onImportLogo: suspend (Uri) -> String?,
    onSaveSettings: (companyName: String?, inspectorName: String?, logoPath: String?, theme: ThemeMode?) -> Unit,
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

    var companyName by remember(settings.companyName) { mutableStateOf(settings.companyName) }
    var inspectorName by remember(settings.inspectorName) { mutableStateOf(settings.inspectorName) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val path = onImportLogo(uri)
                if (path != null) {
                    onSaveSettings(null, null, path, null)
                    snackbarHostState.showSnackbar("Company logo updated")
                }
            }
        }
    }

    BackHandler(onBack = onBack)

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            JobsiteTopBar(
                title = { Text(stringResource(R.string.title_settings)) },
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
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Appearance Card
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = colors.card),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Appearance", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)
                    Text(
                        "Switch between dark mode and light mode for indoor or outdoor jobsite visibility.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = settings.theme == ThemeMode.LIGHT,
                            onClick = { onSaveSettings(null, null, null, ThemeMode.LIGHT) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.Default.LightMode, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = SafetyOrange.copy(alpha = 0.22f),
                                activeContentColor = if (colors.isDark) Color.White else Color(0xFFC2410C),
                                activeBorderColor = SafetyOrange,
                                inactiveContainerColor = colors.input,
                                inactiveContentColor = colors.muted,
                                inactiveBorderColor = colors.hairline,
                            ),
                            modifier = Modifier.testTag("theme_light_button"),
                        ) {
                            Text("Light")
                        }
                        SegmentedButton(
                            selected = settings.theme == ThemeMode.DARK,
                            onClick = { onSaveSettings(null, null, null, ThemeMode.DARK) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.Default.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = SafetyOrange.copy(alpha = 0.22f),
                                activeContentColor = if (colors.isDark) Color.White else Color(0xFFC2410C),
                                activeBorderColor = SafetyOrange,
                                inactiveContainerColor = colors.input,
                                inactiveContentColor = colors.muted,
                                inactiveBorderColor = colors.hairline,
                            ),
                            modifier = Modifier.testTag("theme_dark_button"),
                        ) {
                            Text("Dark")
                        }
                    }
                }
            }

            // Branding Card
            ElevatedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.elevatedCardColors(containerColor = colors.card),
                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("Branding & Reports", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)
                    Text(
                        "These defaults appear on exported PDF headers and history entries. Everything stays on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.muted,
                    )
                    JobsiteInput(
                        label = "Company name",
                        value = companyName,
                        onValueChange = { companyName = it },
                        placeholder = "e.g. Northline General Contractors",
                    )
                    JobsiteInput(
                        label = "Inspector / PM name",
                        value = inspectorName,
                        onValueChange = { inspectorName = it },
                        placeholder = "e.g. Alex Rivera",
                    )
                    Spacer(Modifier.height(2.dp))
                    Text("Company logo", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    val logoFile = if (settings.logoPath.isNotBlank()) File(settings.logoPath) else null
                    if (logoFile != null && logoFile.exists()) {
                        AsyncImage(
                            model = logoFile,
                            contentDescription = "Company logo",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.input)
                                .border(1.dp, colors.hairline, RoundedCornerShape(14.dp))
                                .padding(6.dp),
                        )
                    } else {
                        Text("No logo selected", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        JobsiteOutlinedButton(
                            text = "Choose logo",
                            onClick = {
                                logoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        )
                        if (settings.logoPath.isNotBlank()) {
                            JobsiteOutlinedButton(
                                text = "Remove",
                                onClick = {
                                    onSaveSettings(null, null, "", null)
                                    scope.launch { snackbarHostState.showSnackbar("Logo removed") }
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    JobsitePrimaryButton(
                        text = "Save branding",
                        leadingIcon = { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            onSaveSettings(companyName.trim(), inspectorName.trim(), null, null)
                            scope.launch { snackbarHostState.showSnackbar("Branding settings saved") }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("save_branding_button"),
                    )
                }
            }
        }
    }
}
