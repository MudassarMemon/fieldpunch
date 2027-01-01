package com.fieldpunch.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fieldpunch.app.R
import com.fieldpunch.app.data.SEEDED_CONSTRUCTION_TRADES
import com.fieldpunch.app.data.normalizeTagNames
import com.fieldpunch.app.ui.components.JobsiteFilterChip
import com.fieldpunch.app.ui.components.JobsiteInput
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsitePrimaryButton
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.components.ProjectCoverThumb
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import kotlinx.coroutines.launch

private val WIZARD_STEPS = listOf(
    "Project name",
    "Jobsite details",
    "Cover photo",
    "Trades",
    "Subcontractors",
)

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ProjectCreateWizardScreen(
    isSaving: Boolean = false,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onBack: () -> Unit,
    onImportCover: suspend (Uri) -> String?,
    onSave: (
        name: String,
        siteAddress: String,
        clientName: String,
        projectCode: String,
        notes: String,
        coverPath: String,
        trades: List<String>,
        subcontractors: List<String>,
    ) -> Unit,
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

    var step by remember { mutableIntStateOf(1) }
    var name by remember { mutableStateOf("") }
    var siteAddress by remember { mutableStateOf("") }
    var clientName by remember { mutableStateOf("") }
    var projectCode by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var coverPath by remember { mutableStateOf("") }
    var trades by remember { mutableStateOf(SEEDED_CONSTRUCTION_TRADES) }
    var subcontractors by remember { mutableStateOf(emptyList<String>()) }
    var newTrade by remember { mutableStateOf("") }
    var newSub by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = onImportCover(uri)
                if (saved != null) coverPath = saved
                else error = "Unable to load selected image."
            }
        }
    }

    BackHandler {
        if (step > 1) step-- else onBack()
    }

    val canAdvance = step > 1 || name.trim().isNotEmpty()
    val canSkip = step == 2 || step == 3

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            JobsiteTopBar(
                title = { Text(stringResource(R.string.title_new_project)) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("wizard_close_button")) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(R.string.nav_close))
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = colors.card, tonalElevation = 3.dp) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                ) {
                    HorizontalDivider(color = colors.hairline)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (step > 1) {
                            JobsiteOutlinedButton(
                                text = "Back",
                                onClick = { step-- },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (canSkip) {
                            JobsiteOutlinedButton(
                                text = "Skip",
                                onClick = { step++ },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (step == WIZARD_STEPS.size) {
                            JobsitePrimaryButton(
                                text = if (isSaving) "Saving…" else "Save Project",
                                enabled = name.trim().isNotEmpty() && !isSaving,
                                onClick = {
                                    if (name.trim().isEmpty()) {
                                        error = "Project name is required"
                                        step = 1
                                    } else {
                                        onSave(name, siteAddress, clientName, projectCode, notes, coverPath, trades, subcontractors)
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wizard_save_button"),
                            )
                        } else {
                            JobsitePrimaryButton(
                                text = "Next",
                                enabled = canAdvance,
                                onClick = { step++ },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wizard_next_button"),
                            )
                        }
                    }
                }
            }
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
            Text(
                text = "Step $step of ${WIZARD_STEPS.size} · ${WIZARD_STEPS[step - 1]}",
                style = MaterialTheme.typography.labelMedium,
                color = colors.muted,
            )
            LinearProgressIndicator(
                progress = { step.toFloat() / WIZARD_STEPS.size.toFloat() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = SafetyOrange,
                trackColor = colors.hairline,
            )
            Spacer(Modifier.height(4.dp))

            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (targetState > initialState) {
                        (slideInHorizontally(tween(200)) { it / 3 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it / 3 } + fadeOut(tween(150)))
                    } else {
                        (slideInHorizontally(tween(200)) { -it / 3 } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(200)) { it / 3 } + fadeOut(tween(150)))
                    }
                },
                label = "wizard_step",
            ) { currentStep ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    when (currentStep) {
                        1 -> {
                            JobsiteInput(
                                label = "Project name *",
                                value = name,
                                onValueChange = {
                                    name = it
                                    error = null
                                },
                                placeholder = "e.g. Riverside Medical Office TI",
                                modifier = Modifier.testTag("wizard_name_input"),
                            )
                        }
                        2 -> {
                            JobsiteInput(
                                label = "Site address",
                                value = siteAddress,
                                onValueChange = { siteAddress = it },
                                placeholder = "1840 Harbor Way, Suite 200",
                            )
                            JobsiteInput(
                                label = "Client / GC name",
                                value = clientName,
                                onValueChange = { clientName = it },
                                placeholder = "Northline General Contractors",
                            )
                            JobsiteInput(
                                label = "Project code",
                                value = projectCode,
                                onValueChange = { projectCode = it },
                                placeholder = "RMO-TI-2026",
                            )
                            JobsiteInput(
                                label = "Notes",
                                value = notes,
                                onValueChange = { notes = it },
                                placeholder = "Scope, walk schedule, occupancy notes...",
                                singleLine = false,
                                minLines = 3,
                            )
                        }
                        3 -> {
                            Text(
                                text = "Project cover photo",
                                style = MaterialTheme.typography.titleSmall,
                                color = colors.onCanvas,
                            )
                            ProjectCoverThumb(
                                coverPath = coverPath,
                                projectId = 0L,
                                projectName = name.ifBlank { "Project" },
                                size = 96.dp,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                JobsiteOutlinedButton(
                                    text = "Choose Photo",
                                    onClick = {
                                        coverPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                )
                                if (coverPath.isNotBlank()) {
                                    JobsiteOutlinedButton(
                                        text = "Remove",
                                        onClick = { coverPath = "" },
                                    )
                                }
                            }
                        }
                        4 -> {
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
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                JobsiteInput(
                                    label = "Add new trade",
                                    value = newTrade,
                                    onValueChange = { newTrade = it },
                                    placeholder = "e.g. Low Voltage",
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
                        }
                        5 -> {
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
                                    text = "No subcontractors yet. Add the trades' companies used on this job.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.muted,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                JobsiteInput(
                                    label = "Add new subcontractor",
                                    value = newSub,
                                    onValueChange = { newSub = it },
                                    placeholder = "e.g. Brightline Electric",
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
                        }
                    }
                }
            }

            if (error != null) {
                Text(text = error!!, style = MaterialTheme.typography.bodyMedium, color = colors.danger)
            }
        }
    }
}
