package com.fieldpunch.app.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fieldpunch.app.R
import com.fieldpunch.app.data.CaptureSessionState
import com.fieldpunch.app.data.ProjectWithCounts
import com.fieldpunch.app.ui.components.EmptyStateHintText
import com.fieldpunch.app.ui.components.FieldPunchLogo
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsitePrimaryButton
import com.fieldpunch.app.ui.components.ProjectCoverThumb
import com.fieldpunch.app.ui.components.RecoveredPhotosBanner
import com.fieldpunch.app.ui.theme.JetBrainsMonoFontFamily
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import com.fieldpunch.app.ui.theme.SafetyOrangeFilled
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectListScreen(
    projects: List<ProjectWithCounts>,
    loaded: Boolean,
    seeding: Boolean,
    recoveredSession: CaptureSessionState? = null,
    recoveredProjectName: String? = null,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onResumeRecovered: () -> Unit = {},
    onDiscardRecovered: () -> Unit = {},
    onOpenProject: (Long) -> Unit,
    onCreateProject: () -> Unit,
    onOpenSettings: () -> Unit,
    onLoadSample: () -> Unit,
) {
    val colors = LocalJobsiteColors.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val listState = rememberLazyListState()
    val expandedFab by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 40 }
    }

    LaunchedEffect(userMessage) {
        if (!userMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(userMessage)
            onDismissUserMessage()
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FieldPunchLogo()
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("settings_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Settings,
                                contentDescription = stringResource(R.string.nav_settings),
                            )
                        }
                    },
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = colors.canvas,
                        scrolledContainerColor = colors.card,
                        titleContentColor = colors.onCanvas,
                        actionIconContentColor = colors.onCanvas,
                    ),
                )
                HorizontalDivider(color = colors.hairline.copy(alpha = 0.6f), thickness = 0.5.dp)
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onCreateProject,
                expanded = expandedFab,
                icon = {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.action_new_project),
                    )
                },
                text = { Text(stringResource(R.string.action_new_project), fontWeight = FontWeight.SemiBold) },
                containerColor = SafetyOrangeFilled,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("new_project_fab"),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                !loaded -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(color = SafetyOrange)
                    }
                }
                projects.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 420.dp)
                            .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        FieldPunchLogo(size = 56.dp)
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = stringResource(R.string.empty_projects_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.onCanvas,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = stringResource(R.string.empty_projects_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.muted,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(24.dp))
                        JobsitePrimaryButton(
                            text = stringResource(R.string.action_create_project),
                            onClick = onCreateProject,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("create_project_button"),
                        )
                        Spacer(Modifier.height(12.dp))
                        JobsiteOutlinedButton(
                            text = if (seeding) {
                                stringResource(R.string.action_loading_sample)
                            } else {
                                stringResource(R.string.action_load_sample)
                            },
                            onClick = onLoadSample,
                            enabled = !seeding,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("load_sample_button"),
                        )
                        Spacer(Modifier.height(28.dp))
                        EmptyStateHintText(text = stringResource(R.string.hint_tap_new_project))
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (recoveredSession != null && recoveredSession.photos.isNotEmpty()) {
                            item(key = "recovered_photos_banner") {
                                RecoveredPhotosBanner(
                                    photoCount = recoveredSession.photos.size,
                                    projectName = recoveredProjectName,
                                    onResume = onResumeRecovered,
                                    onDiscard = onDiscardRecovered,
                                    modifier = Modifier.testTag("recovered_photos_banner"),
                                )
                            }
                        }
                        item(key = "section_header") {
                            Text(
                                text = "${projects.size} ${if (projects.size == 1) "JOBSITE" else "JOBSITES"}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = colors.muted,
                                modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                            )
                        }
                        items(projects, key = { it.project.id }) { entry ->
                            val project = entry.project
                            val counts = entry.counts
                            val pct = (counts.completionFraction * 100f).roundToInt()

                            ElevatedCard(
                                onClick = { onOpenProject(project.id) },
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.elevatedCardColors(
                                    containerColor = colors.card,
                                ),
                                elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("project_card_${project.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    ProjectCoverThumb(
                                        coverPath = project.coverPath,
                                        projectId = project.id,
                                        projectName = project.name,
                                        size = 72.dp,
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = project.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.onCanvas,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (project.siteAddress.isNotBlank()) {
                                            Text(
                                                text = project.siteAddress,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (project.clientName.isNotBlank()) {
                                            Text(
                                                text = project.clientName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        Spacer(Modifier.height(10.dp))
                                        LinearProgressIndicator(
                                            progress = { counts.completionFraction },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(7.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = SafetyOrange,
                                            trackColor = colors.hairline,
                                        )
                                        Spacer(Modifier.height(6.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = if (counts.total == 0) {
                                                    "No punch items yet"
                                                } else {
                                                    "$pct% closed (${counts.closed}/${counts.total})"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                color = colors.muted,
                                            )
                                            if (counts.open + counts.inProgress > 0) {
                                                Text(
                                                    text = "${counts.open + counts.inProgress} active",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = SafetyOrange,
                                                    fontWeight = FontWeight.SemiBold,
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.ChevronRight,
                                        contentDescription = null,
                                        tint = colors.muted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
