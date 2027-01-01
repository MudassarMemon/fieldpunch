package com.fieldpunch.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.fieldpunch.app.R
import com.fieldpunch.app.data.PhotoEntity
import com.fieldpunch.app.data.PhotoMetadata
import com.fieldpunch.app.data.PhotoTag
import com.fieldpunch.app.data.ProjectEntity
import com.fieldpunch.app.data.PunchItemEntity
import com.fieldpunch.app.data.PunchItemFormDraft
import com.fieldpunch.app.data.PunchPriority
import com.fieldpunch.app.data.PunchStatus
import com.fieldpunch.app.data.PunchUpdateWithPhotos
import com.fieldpunch.app.data.SessionPhoto
import com.fieldpunch.app.data.formatShortTimestamp
import com.fieldpunch.app.data.historyMetaLine
import com.fieldpunch.app.data.normalizeTagNames
import com.fieldpunch.app.data.partialCompletionLabel
import com.fieldpunch.app.data.photoMetadataSummary
import com.fieldpunch.app.ui.components.JobsiteDateField
import com.fieldpunch.app.ui.components.JobsiteDatePickerDialog
import com.fieldpunch.app.ui.components.JobsiteFilterChip
import com.fieldpunch.app.ui.components.JobsiteInput
import com.fieldpunch.app.ui.components.JobsiteOutlinedButton
import com.fieldpunch.app.ui.components.JobsitePrimaryButton
import com.fieldpunch.app.ui.components.JobsiteTopBar
import com.fieldpunch.app.ui.theme.LocalJobsiteColors
import com.fieldpunch.app.ui.theme.SafetyOrange
import com.fieldpunch.app.ui.theme.SafetyOrangeFilled
import java.io.File

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PunchItemEditScreen(
    project: ProjectEntity,
    existingItem: PunchItemEntity?,
    draft: PunchItemFormDraft,
    onDraftChange: (PunchItemFormDraft) -> Unit,
    savedPhotos: List<PhotoEntity>,
    updates: List<PunchUpdateWithPhotos>,
    sessionPhotos: List<SessionPhoto>,
    projectLocations: List<String>,
    isSaving: Boolean = false,
    userMessage: String? = null,
    onDismissUserMessage: () -> Unit = {},
    onBack: () -> Unit,
    onSaveNew: (
        title: String,
        location: String,
        trades: List<String>,
        subcontractors: List<String>,
        priority: PunchPriority,
        status: PunchStatus,
        dueDateIso: String?,
        notes: String,
        asDraft: Boolean,
    ) -> Unit,
    onUpdateExisting: (
        title: String,
        location: String,
        trades: List<String>,
        subcontractors: List<String>,
        priority: PunchPriority,
        status: PunchStatus,
        dueDateIso: String?,
        notes: String,
    ) -> Unit,
    onUpdateExistingWithNote: (
        (
            title: String,
            location: String,
            trades: List<String>,
            subcontractors: List<String>,
            priority: PunchPriority,
            status: PunchStatus,
            dueDateIso: String?,
            notes: String,
            pendingNote: String,
        ) -> Unit
    )? = null,
    onDeleteExisting: () -> Unit,
    onDiscardCreation: () -> Unit,
    onAddPhotos: () -> Unit,
    onAddRewalk: () -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onPreviewSessionPhoto: (String) -> Unit,
    onMarkupPhoto: (Long) -> Unit,
    onMarkupSessionPhoto: (String) -> Unit,
    onUpdatePhotoMeta: (Long, PhotoTag, String) -> Unit,
    onDeletePhoto: (Long) -> Unit,
    onUpdateSessionPhotoMeta: (String, PhotoTag, String) -> Unit,
    onDeleteSessionPhoto: (String) -> Unit,
    onToggleSubCompleted: (String, Boolean) -> Unit,
    onAddUpdateNote: (String) -> Unit,
    onAddProjectTrade: (String, (String) -> Unit) -> Unit,
    onAddProjectSub: (String, (String) -> Unit) -> Unit,
) {
    val colors = LocalJobsiteColors.current
    val creating = existingItem == null
    val snackbarHostState = remember { SnackbarHostState() }
    val latestDraft by rememberUpdatedState(draft)

    LaunchedEffect(userMessage) {
        if (!userMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(userMessage)
            onDismissUserMessage()
        }
    }

    val title = draft.title
    val location = draft.location
    val selectedTrades = draft.trades.ifEmpty { listOf("General") }
    val selectedSubs = draft.subcontractors
    val priority = draft.priority
    val status = draft.status
    val dueDateIso = draft.dueDateIso
    val notes = draft.notes
    val updateNote = draft.updateNote
    var newTradeInput by remember { mutableStateOf("") }
    var newSubInput by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    var showTradeSheet by remember { mutableStateOf(false) }
    var showSubSheet by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var editingPhoto by remember { mutableStateOf<PhotoEntity?>(null) }
    var editingSessionPhoto by remember { mutableStateOf<SessionPhoto?>(null) }

    val hasUnsavedChanges = remember(
        creating, existingItem, sessionPhotos.size, title, location, notes,
        selectedTrades, selectedSubs, priority, status, dueDateIso, updateNote,
    ) {
        if (creating) {
            sessionPhotos.isNotEmpty() || title.isNotBlank() || location.isNotBlank() ||
                notes.isNotBlank() || selectedTrades != listOf("General") ||
                selectedSubs.isNotEmpty() || priority != PunchPriority.MEDIUM ||
                status != PunchStatus.OPEN || !dueDateIso.isNullOrBlank()
        } else {
            val baseTrades = existingItem.trades.ifEmpty { listOf("General") }.sorted()
            val baseSubs = existingItem.subcontractors.map { it.subcontractorName }.sorted()
            title.trim() != existingItem.title.trim() ||
                location.trim() != existingItem.location.trim() ||
                notes.trim() != existingItem.notes.trim() ||
                selectedTrades.sorted() != baseTrades ||
                selectedSubs.sorted() != baseSubs ||
                priority != existingItem.priority ||
                status != existingItem.status ||
                dueDateIso != existingItem.dueDateIso ||
                updateNote.isNotBlank()
        }
    }

    fun requestBack() {
        if (hasUnsavedChanges) confirmExit = true else onBack()
    }

    BackHandler(onBack = ::requestBack)

    fun performSave(asDraft: Boolean = false) {
        if (isSaving) return
        if (!asDraft && title.trim().isEmpty()) {
            error = "Title is required (or save as Draft)."
            return
        }
        val due = dueDateIso?.trim()?.ifBlank { null }
        if (creating) {
            onSaveNew(title, location, selectedTrades, selectedSubs, priority, status, due, notes, asDraft)
        } else {
            val trimmedNote = updateNote.trim()
            if (onUpdateExistingWithNote != null) {
                onUpdateExistingWithNote(title, location, selectedTrades, selectedSubs, priority, status, due, notes, trimmedNote)
            } else {
                if (trimmedNote.isNotEmpty()) onAddUpdateNote(trimmedNote)
                onUpdateExisting(title, location, selectedTrades, selectedSubs, priority, status, due, notes)
            }
        }
    }

    Scaffold(
        containerColor = colors.canvas,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            JobsiteTopBar(
                title = {
                    Text(
                        if (creating) "New Punch Item" else "Punch Item #${existingItem.itemNumber}",
                        maxLines = 1,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = ::requestBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.nav_back))
                    }
                },
                actions = {
                    if (!creating) {
                        IconButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete item", tint = colors.danger)
                        }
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (creating) {
                            JobsiteOutlinedButton(
                                text = "Save as Draft",
                                enabled = !isSaving,
                                onClick = { performSave(asDraft = true) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_draft_button"),
                            )
                        }
                        JobsitePrimaryButton(
                            text = if (isSaving) "Saving…" else if (creating) "Save Punch Item" else "Save Changes",
                            enabled = !isSaving,
                            onClick = { performSave(asDraft = false) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_item_button"),
                        )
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
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Photos Section
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    val photoTotal = if (creating) sessionPhotos.size else savedPhotos.size
                    Text("Photos ($photoTotal)", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)
                    JobsiteOutlinedButton(
                        text = "Add Photos",
                        leadingIcon = { Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        onClick = onAddPhotos,
                        modifier = Modifier.testTag("add_photos_button"),
                    )
                }

                if (creating && sessionPhotos.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(sessionPhotos, key = { it.id }) { sp ->
                            PhotoActionCard(
                                path = sp.displayPath,
                                title = sp.tag.label,
                                subtitle = sp.caption.ifBlank { photoMetadataSummary(sp.metadata) },
                                onPreview = { onPreviewSessionPhoto(sp.id) },
                                onMarkup = { onMarkupSessionPhoto(sp.id) },
                                onEdit = { editingSessionPhoto = sp },
                                onDelete = { onDeleteSessionPhoto(sp.id) },
                            )
                        }
                    }
                } else if (!creating && savedPhotos.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(savedPhotos, key = { it.id }) { photo ->
                            PhotoActionCard(
                                path = photo.displayPath,
                                title = photo.tag.label,
                                subtitle = photo.caption.ifBlank {
                                    photoMetadataSummary(PhotoMetadata.fromPhotoEntity(photo))
                                },
                                onPreview = { onOpenPhoto(photo.id) },
                                onMarkup = { onMarkupPhoto(photo.id) },
                                onEdit = { editingPhoto = photo },
                                onDelete = { onDeletePhoto(photo.id) },
                            )
                        }
                    }
                }
            }

            // Core Details
            JobsiteInput(
                label = "Title *",
                value = title,
                onValueChange = { onDraftChange(draft.copy(title = it)); error = null },
                placeholder = "e.g. Exam 214 door closer slams and does not latch",
                modifier = Modifier.testTag("item_title_input"),
            )

            JobsiteInput(
                label = "Location / Room",
                value = location,
                onValueChange = { onDraftChange(draft.copy(location = it)) },
                placeholder = "e.g. Exam Room 214",
                modifier = Modifier.testTag("item_location_input"),
            )
            if (projectLocations.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    projectLocations.take(6).forEach { loc ->
                        JobsiteFilterChip(
                            label = loc,
                            selected = location.equals(loc, ignoreCase = true),
                            onClick = { onDraftChange(draft.copy(location = loc)) },
                        )
                    }
                }
            }

            // Priority Segmented Button Row
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Priority", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PunchPriority.entries.forEachIndexed { idx, p ->
                        SegmentedButton(
                            selected = priority == p,
                            onClick = { onDraftChange(draft.copy(priority = p)) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = PunchPriority.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = p.color().copy(alpha = 0.22f),
                                activeContentColor = if (colors.isDark) Color.White else p.color(),
                                activeBorderColor = p.color(),
                                inactiveContainerColor = colors.input,
                                inactiveContentColor = colors.muted,
                                inactiveBorderColor = colors.hairline,
                            ),
                        ) {
                            Text(
                                text = if (p == PunchPriority.MEDIUM) "Med" else p.label,
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Status Segmented Button Row
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Status", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    PunchStatus.entries.forEachIndexed { idx, st ->
                        SegmentedButton(
                            selected = status == st,
                            onClick = { onDraftChange(draft.copy(status = st)) },
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = PunchStatus.entries.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = st.color().copy(alpha = 0.22f),
                                activeContentColor = if (colors.isDark) Color.White else st.color(),
                                activeBorderColor = st.color(),
                                inactiveContainerColor = colors.input,
                                inactiveContentColor = colors.muted,
                                inactiveBorderColor = colors.hairline,
                            ),
                        ) {
                            Text(
                                text = if (st == PunchStatus.IN_PROGRESS) "In Prog" else st.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Native M3 Date Picker Field
            JobsiteDateField(
                label = "Due date",
                isoDate = dueDateIso,
                onClick = { showDatePicker = true },
                onClear = { onDraftChange(draft.copy(dueDateIso = null)) },
                modifier = Modifier.testTag("due_date_field"),
            )

            // Trades
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Trades", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    TextButton(onClick = { showTradeSheet = true }) {
                        Text("Edit trades", color = SafetyOrange)
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    selectedTrades.forEach { t ->
                        JobsiteFilterChip(label = t, selected = true, onClick = { showTradeSheet = true })
                    }
                }
            }

            // Subcontractors
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Subcontractors", style = MaterialTheme.typography.labelMedium, color = colors.muted)
                    TextButton(onClick = { showSubSheet = true }) {
                        Text("Assign subs", color = SafetyOrange)
                    }
                }
                if (selectedSubs.isEmpty()) {
                    Text("Unassigned", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        selectedSubs.forEach { s ->
                            JobsiteFilterChip(label = s, selected = true, onClick = { showSubSheet = true })
                        }
                    }
                }
            }

            JobsiteInput(
                label = "Notes",
                value = notes,
                onValueChange = { onDraftChange(draft.copy(notes = it)) },
                placeholder = "Inspection details, repair instructions...",
                singleLine = false,
                minLines = 3,
                modifier = Modifier.testTag("item_notes_input"),
            )

            if (error != null) {
                Text(error!!, color = colors.danger, style = MaterialTheme.typography.bodyMedium)
            }

            // Subcontractor Sign-off (existing item)
            if (existingItem != null && existingItem.subcontractors.isNotEmpty()) {
                HorizontalDivider(color = colors.hairline)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Subcontractor Sign-off", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)
                    Text(
                        partialCompletionLabel(existingItem.subcontractors),
                        style = MaterialTheme.typography.bodySmall,
                        color = SafetyOrange,
                    )
                    existingItem.subcontractors.forEach { sub ->
                        Surface(
                            onClick = { onToggleSubCompleted(sub.subcontractorName, !sub.isCompleted) },
                            shape = RoundedCornerShape(14.dp),
                            color = colors.card,
                            border = BorderStroke(1.dp, colors.hairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = sub.isCompleted,
                                    onCheckedChange = { onToggleSubCompleted(sub.subcontractorName, it) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = SafetyOrangeFilled,
                                        checkmarkColor = Color.White,
                                    ),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sub.subcontractorName, style = MaterialTheme.typography.bodyMedium, color = colors.onCanvas)
                                    sub.completedAt?.let { at ->
                                        Text(
                                            "Completed ${formatShortTimestamp(at)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.muted,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Re-walk & Updates Timeline (existing item)
            if (existingItem != null) {
                HorizontalDivider(color = colors.hairline)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Updates & History (${updates.size})", style = MaterialTheme.typography.titleSmall, color = colors.onCanvas)
                        JobsiteOutlinedButton(
                            text = "Add Re-walk",
                            onClick = onAddRewalk,
                            modifier = Modifier.testTag("add_rewalk_button"),
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        JobsiteInput(
                            label = "Add field note",
                            value = updateNote,
                            onValueChange = { onDraftChange(draft.copy(updateNote = it)) },
                            placeholder = "Log follow-up note...",
                            modifier = Modifier.weight(1f),
                        )
                        JobsitePrimaryButton(
                            text = "Post",
                            enabled = updateNote.isNotBlank() && !isSaving,
                            onClick = {
                                onAddUpdateNote(updateNote.trim())
                                onDraftChange(draft.copy(updateNote = ""))
                            },
                        )
                    }

                    updates.forEach { upd ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = colors.card,
                            border = BorderStroke(1.dp, colors.hairline),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = historyMetaLine(
                                        formatShortTimestamp(upd.update.createdAt),
                                        upd.update.kind.label,
                                        upd.update.authorName,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.muted,
                                )
                                if (upd.update.body.isNotBlank()) {
                                    Text(upd.update.body, style = MaterialTheme.typography.bodyMedium, color = colors.onCanvas)
                                }
                                if (upd.photos.isNotEmpty()) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(upd.photos, key = { it.id }) { photo ->
                                            AsyncImage(
                                                model = File(photo.displayPath),
                                                contentDescription = photo.caption.ifBlank { "Update photo" },
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(76.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { onOpenPhoto(photo.id) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // Native M3 Date Picker Dialog
    if (showDatePicker) {
        JobsiteDatePickerDialog(
            initialIsoDate = dueDateIso,
            onDismiss = { showDatePicker = false },
            onConfirm = { iso ->
                onDraftChange(draft.copy(dueDateIso = iso))
                showDatePicker = false
            },
        )
    }

    // Native M3 Trade Picker Bottom Sheet
    if (showTradeSheet) {
        ModalBottomSheet(
            onDismissRequest = { showTradeSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Select Trades", style = MaterialTheme.typography.titleLarge, color = colors.onCanvas)
                val all = (project.trades + selectedTrades).distinct()
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    all.forEach { t ->
                        val isSel = t in selectedTrades
                        JobsiteFilterChip(
                            label = t,
                            selected = isSel,
                            showCheckmark = true,
                            onClick = {
                                val nextTrades = if (isSel) {
                                    (selectedTrades - t).ifEmpty { listOf("General") }
                                } else {
                                    normalizeTagNames(selectedTrades + t)
                                }
                                onDraftChange(draft.copy(trades = nextTrades))
                            },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobsiteInput(
                        label = "Add new trade",
                        value = newTradeInput,
                        onValueChange = { newTradeInput = it },
                        placeholder = "Trade name",
                        modifier = Modifier.weight(1f),
                    )
                    JobsitePrimaryButton(
                        text = "Add",
                        onClick = {
                            if (newTradeInput.isNotBlank()) {
                                val candidate = newTradeInput.trim()
                                newTradeInput = ""
                                onAddProjectTrade(candidate) { cleaned ->
                                    onDraftChange(
                                        latestDraft.copy(
                                            trades = normalizeTagNames(latestDraft.trades + cleaned)
                                        )
                                    )
                                }
                            }
                        },
                    )
                }
                JobsitePrimaryButton(
                    text = "Done",
                    onClick = { showTradeSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Native M3 Subcontractor Picker Bottom Sheet
    if (showSubSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSubSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = colors.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Assign Subcontractors", style = MaterialTheme.typography.titleLarge, color = colors.onCanvas)
                val all = (project.subcontractors + selectedSubs).distinct()
                if (all.isEmpty()) {
                    Text("Add subcontractors below to assign them to this item.", color = colors.muted)
                } else {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        all.forEach { s ->
                            val isSel = s in selectedSubs
                            JobsiteFilterChip(
                                label = s,
                                selected = isSel,
                                showCheckmark = true,
                                onClick = {
                                    val nextSubs = if (isSel) selectedSubs - s else normalizeTagNames(selectedSubs + s)
                                    onDraftChange(draft.copy(subcontractors = nextSubs))
                                },
                            )
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    JobsiteInput(
                        label = "Add new subcontractor",
                        value = newSubInput,
                        onValueChange = { newSubInput = it },
                        placeholder = "Company name",
                        modifier = Modifier.weight(1f),
                    )
                    JobsitePrimaryButton(
                        text = "Add",
                        onClick = {
                            if (newSubInput.isNotBlank()) {
                                val candidate = newSubInput.trim()
                                newSubInput = ""
                                onAddProjectSub(candidate) { cleaned ->
                                    onDraftChange(
                                        latestDraft.copy(
                                            subcontractors = normalizeTagNames(latestDraft.subcontractors + cleaned)
                                        )
                                    )
                                }
                            }
                        },
                    )
                }
                JobsitePrimaryButton(
                    text = "Done",
                    onClick = { showSubSheet = false },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    // Photo Metadata Bottom Sheet
    editingPhoto?.let { photo ->
        PhotoMetaSheet(
            initialTag = photo.tag,
            initialCaption = photo.caption,
            onDismiss = { editingPhoto = null },
            onSave = { tag, cap ->
                onUpdatePhotoMeta(photo.id, tag, cap)
                editingPhoto = null
            },
        )
    }
    editingSessionPhoto?.let { sp ->
        PhotoMetaSheet(
            initialTag = sp.tag,
            initialCaption = sp.caption,
            onDismiss = { editingSessionPhoto = null },
            onSave = { tag, cap ->
                onUpdateSessionPhotoMeta(sp.id, tag, cap)
                editingSessionPhoto = null
            },
        )
    }

    // Delete Confirmation
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = colors.card,
            title = { Text("Delete punch item?", color = colors.onCanvas) },
            text = { Text("This item will move to Recently Deleted for 30 days.", color = colors.muted) },
            confirmButton = {
                TextButton(enabled = !isSaving, onClick = { confirmDelete = false; onDeleteExisting() }) {
                    Text("Delete", color = colors.danger)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancel", color = colors.muted) }
            },
        )
    }

    // Unsaved Exit Guard
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            containerColor = colors.card,
            title = { Text("Unsaved changes", color = colors.onCanvas) },
            text = {
                Text(
                    if (creating) "Save this punch item as a draft, discard it, or continue editing?"
                    else "Save your changes, discard them, or continue editing?",
                    color = colors.muted,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        confirmExit = false
                        performSave(asDraft = creating || status == PunchStatus.DRAFT)
                    },
                ) {
                    Text(
                        if (creating || status == PunchStatus.DRAFT) "Save as Draft" else "Save changes",
                        color = SafetyOrange,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { confirmExit = false }) { Text("Cancel", color = colors.muted) }
                    TextButton(
                        onClick = {
                            confirmExit = false
                            if (creating) onDiscardCreation() else onBack()
                        },
                    ) { Text("Discard", color = colors.danger) }
                }
            },
        )
    }
}

@Composable
private fun PhotoActionCard(
    path: String,
    title: String,
    subtitle: String,
    onPreview: () -> Unit,
    onMarkup: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalJobsiteColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.card,
        border = BorderStroke(1.dp, colors.hairline),
        modifier = Modifier.width(192.dp),
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            AsyncImage(
                model = File(path),
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(108.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.input)
                    .clickable(onClick = onPreview),
            )
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, color = colors.onCanvas, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.height(30.dp),
            )
            HorizontalDivider(color = colors.hairline, modifier = Modifier.padding(vertical = 4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
            ) {
                IconButton(onClick = onPreview) {
                    Icon(Icons.Default.Visibility, contentDescription = "Preview", tint = colors.onCanvas, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onMarkup) {
                    Icon(Icons.Default.Edit, contentDescription = "Mark up", tint = SafetyOrange, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onEdit) {
                    Icon(Icons.Default.Label, contentDescription = "Edit tag", tint = colors.onCanvas, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete photo", tint = colors.danger, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun PhotoMetaSheet(
    initialTag: PhotoTag,
    initialCaption: String,
    onDismiss: () -> Unit,
    onSave: (PhotoTag, String) -> Unit,
) {
    val colors = LocalJobsiteColors.current
    var tag by remember { mutableStateOf(initialTag) }
    var caption by remember { mutableStateOf(initialCaption) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.card,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Edit photo details", style = MaterialTheme.typography.titleLarge, color = colors.onCanvas)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PhotoTag.entries.forEach { t ->
                    JobsiteFilterChip(label = t.label, selected = tag == t, showCheckmark = true, onClick = { tag = t })
                }
            }
            JobsiteInput(
                label = "Caption",
                value = caption,
                onValueChange = { caption = it },
                placeholder = "Photo caption...",
            )
            JobsitePrimaryButton(
                text = "Save photo details",
                onClick = { onSave(tag, caption) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }
    }
}
