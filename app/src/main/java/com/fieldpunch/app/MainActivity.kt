package com.fieldpunch.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.fieldpunch.app.data.PunchItemFormDraft
import com.fieldpunch.app.data.ThemeMode
import com.fieldpunch.app.data.extractProjectLocations
import com.fieldpunch.app.ui.AppRoute
import com.fieldpunch.app.ui.FieldPunchViewModel
import com.fieldpunch.app.ui.screens.PhotoCaptureScreen
import com.fieldpunch.app.ui.screens.PhotoMarkupScreen
import com.fieldpunch.app.ui.screens.PhotoPreviewScreen
import com.fieldpunch.app.ui.screens.ProjectCreateWizardScreen
import com.fieldpunch.app.ui.screens.ProjectDetailScreen
import com.fieldpunch.app.ui.screens.ProjectEditScreen
import com.fieldpunch.app.ui.screens.ProjectListScreen
import com.fieldpunch.app.ui.screens.PunchItemEditScreen
import com.fieldpunch.app.ui.screens.RecentlyDeletedScreen
import com.fieldpunch.app.ui.screens.SessionPhotoPreviewScreen
import com.fieldpunch.app.ui.screens.SettingsScreen
import com.fieldpunch.app.ui.theme.FieldPunchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: FieldPunchViewModel = viewModel()
            val state by vm.uiState.collectAsStateWithLifecycle()
            val isDark = state.settings.theme == ThemeMode.DARK

            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
            }

            FieldPunchTheme(darkTheme = isDark) {
                FieldPunchApp(vm = vm)
            }
        }
    }
}

@Composable
private fun FieldPunchApp(vm: FieldPunchViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val backStack by vm.backStack.collectAsStateWithLifecycle()
    val captureSession by vm.captureSession.collectAsStateWithLifecycle()
    val recoveredSession by vm.recoveredSession.collectAsStateWithLifecycle()
    val deletedNotice by vm.deletedNotice.collectAsStateWithLifecycle()
    val userMessage by vm.userMessage.collectAsStateWithLifecycle()
    val seedingSample by vm.seedingSample.collectAsStateWithLifecycle()
    val isSaving by vm.isSaving.collectAsStateWithLifecycle()
    val newItemDrafts by vm.newItemDrafts.collectAsStateWithLifecycle()
    val editItemDrafts by vm.editItemDrafts.collectAsStateWithLifecycle()

    val currentRoute = backStack.lastOrNull() ?: AppRoute.Projects
    var previousDepth by remember { mutableIntStateOf(backStack.size) }
    val isForward = backStack.size >= previousDepth
    SideEffect { previousDepth = backStack.size }

    AnimatedContent(
        targetState = currentRoute,
        transitionSpec = {
            if (isForward) {
                (slideInHorizontally(tween(240)) { it / 4 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(240)) { -it / 6 } + fadeOut(tween(180)))
            } else {
                (slideInHorizontally(tween(220)) { -it / 4 } + fadeIn(tween(200))) togetherWith
                    (slideOutHorizontally(tween(220)) { it / 4 } + fadeOut(tween(180)))
            }
        },
        label = "screen_transition",
    ) { route ->
        when (route) {
            AppRoute.Projects -> {
                val recoveredProjectName = recoveredSession?.let { state.projectById(it.projectId)?.name }
                ProjectListScreen(
                    projects = state.projectsWithCounts,
                    loaded = state.loaded,
                    seeding = seedingSample,
                    recoveredSession = recoveredSession?.takeIf { state.projectById(it.projectId) != null },
                    recoveredProjectName = recoveredProjectName,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onResumeRecovered = vm::resumeRecoveredSession,
                    onDiscardRecovered = vm::discardRecoveredSession,
                    onOpenProject = { vm.push(AppRoute.ProjectDetail(it)) },
                    onCreateProject = { vm.push(AppRoute.ProjectNew) },
                    onOpenSettings = { vm.push(AppRoute.Settings) },
                    onLoadSample = vm::loadSampleProject,
                )
            }

            AppRoute.Settings -> {
                SettingsScreen(
                    settings = state.settings,
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onBack = vm::pop,
                    onImportLogo = vm::importLogoImage,
                    onSaveSettings = vm::updateSettings,
                )
            }

            AppRoute.ProjectNew -> {
                ProjectCreateWizardScreen(
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onBack = vm::pop,
                    onImportCover = vm::importCoverImage,
                    onSave = vm::createProject,
                )
            }

            is AppRoute.ProjectDetail -> {
                val project = state.projectById(route.projectId)
                if (project == null) {
                    vm.popToProjects()
                    return@AnimatedContent
                }
                ProjectDetailScreen(
                    project = project,
                    items = state.itemsForProject(project.id),
                    photos = state.photosForProject(project.id),
                    deletedNotice = deletedNotice,
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    recoveredSession = recoveredSession?.takeIf { it.projectId == project.id },
                    onResumeRecovered = vm::resumeRecoveredSession,
                    onDiscardRecovered = vm::discardRecoveredSession,
                    onBack = vm::pop,
                    onEditProject = { vm.push(AppRoute.ProjectEdit(project.id)) },
                    onNewItem = { vm.startNewItemCapture(project.id) },
                    onOpenItem = { itemId -> vm.push(AppRoute.ItemEdit(project.id, itemId)) },
                    onCycleStatus = vm::cycleStatus,
                    onRestoreItems = vm::restoreItems,
                    onDismissNotice = vm::clearDeletedNotice,
                    onOpenRecentlyDeleted = { vm.push(AppRoute.RecentlyDeleted(project.id)) },
                    onBulkUpdate = vm::bulkUpdate,
                    onBulkDelete = { ids -> vm.softDeleteItems(project.id, ids, exitToProject = false) },
                    onExportPdf = { opts -> vm.generatePdf(project.id, opts) },
                    onExportCsv = { opts -> vm.generateCsv(project.id, opts) },
                )
            }

            is AppRoute.ProjectEdit -> {
                val project = state.projectById(route.projectId)
                if (project == null) {
                    vm.popToProjects()
                    return@AnimatedContent
                }
                val deletedCount = state.itemsForProject(project.id).count { it.deletedAt != null }
                ProjectEditScreen(
                    project = project,
                    deletedCount = deletedCount,
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onBack = vm::pop,
                    onImportCover = vm::importCoverImage,
                    onSave = vm::updateProject,
                    onDelete = { vm.deleteProject(project.id) },
                    onOpenRecentlyDeleted = { vm.push(AppRoute.RecentlyDeleted(project.id)) },
                )
            }

            is AppRoute.RecentlyDeleted -> {
                val deletedItems = state.itemsForProject(route.projectId)
                    .filter { it.deletedAt != null }
                    .sortedByDescending { it.deletedAt ?: 0L }
                RecentlyDeletedScreen(
                    deletedItems = deletedItems,
                    onBack = vm::pop,
                    onRestore = { id -> vm.restoreItems(listOf(id)) },
                    onDeletePermanently = vm::permanentlyDeleteItem,
                    onEmptyTrash = { vm.emptyRecentlyDeleted(route.projectId) },
                )
            }

            is AppRoute.Capture -> {
                PhotoCaptureScreen(
                    sessionPhotos = captureSession?.photos.orEmpty(),
                    attachMode = route.attachToItemId != null,
                    rewalkMode = route.rewalkItemId != null,
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onAddUris = vm::addSessionPhotosFromUris,
                    onAddCapturedFile = vm::addSessionPhotoFromFile,
                    onRemoveSessionPhoto = vm::removeSessionPhoto,
                    onMarkupSessionPhoto = { spId ->
                        vm.push(AppRoute.MarkupSession(route.projectId, spId))
                    },
                    onBack = vm::pop,
                    onContinue = { vm.finishCapture(route.projectId, route.attachToItemId, route.rewalkItemId) },
                    onSaveDraftAndExit = { vm.saveCaptureAsDraftAndExit(route.projectId, route.attachToItemId, route.rewalkItemId) },
                    onDiscardAndExit = { vm.discardCaptureAndExit(route.projectId, route.attachToItemId, route.rewalkItemId) },
                )
            }

            is AppRoute.ItemNew -> {
                val project = state.projectById(route.projectId)
                if (project == null) {
                    vm.popToProjects()
                    return@AnimatedContent
                }
                val projectLocations = extractProjectLocations(
                    state.itemsForProject(project.id).filter { it.deletedAt == null }
                )
                val draft = newItemDrafts[project.id] ?: PunchItemFormDraft()
                PunchItemEditScreen(
                    project = project,
                    existingItem = null,
                    draft = draft,
                    onDraftChange = { vm.updateNewItemDraft(project.id, it) },
                    savedPhotos = emptyList(),
                    updates = emptyList(),
                    sessionPhotos = captureSession?.photos.orEmpty(),
                    projectLocations = projectLocations,
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onBack = vm::pop,
                    onSaveNew = { title, loc, trades, subs, prio, status, due, notes, asDraft ->
                        vm.saveNewItem(project.id, title, loc, trades, subs, prio, status, due, notes, asDraft)
                    },
                    onUpdateExisting = { _, _, _, _, _, _, _, _ -> },
                    onDeleteExisting = {},
                    onDiscardCreation = { vm.discardItemCreation(project.id) },
                    onAddPhotos = { vm.continueNewItemCapture(project.id) },
                    onAddRewalk = {},
                    onOpenPhoto = {},
                    onPreviewSessionPhoto = { spId -> vm.push(AppRoute.SessionPhotoPreview(project.id, spId)) },
                    onMarkupPhoto = {},
                    onMarkupSessionPhoto = { spId -> vm.push(AppRoute.MarkupSession(project.id, spId)) },
                    onUpdatePhotoMeta = { _, _, _ -> },
                    onDeletePhoto = {},
                    onUpdateSessionPhotoMeta = vm::updateSessionPhotoMeta,
                    onDeleteSessionPhoto = vm::removeSessionPhoto,
                    onToggleSubCompleted = { _, _ -> },
                    onAddUpdateNote = {},
                    onAddProjectTrade = { name, cb -> vm.addProjectTrade(project.id, name, cb) },
                    onAddProjectSub = { name, cb -> vm.addProjectSubcontractor(project.id, name, cb) },
                )
            }

            is AppRoute.ItemEdit -> {
                val project = state.projectById(route.projectId)
                val existingItem = state.itemById(route.itemId)
                if (project == null) {
                    vm.popToProjects()
                    return@AnimatedContent
                }
                if (existingItem == null) {
                    vm.popToProject(project.id)
                    return@AnimatedContent
                }
                val projectLocations = extractProjectLocations(
                    state.itemsForProject(project.id).filter { it.deletedAt == null }
                )
                val draft = editItemDrafts[existingItem.id] ?: PunchItemFormDraft.fromItem(existingItem)
                PunchItemEditScreen(
                    project = project,
                    existingItem = existingItem,
                    draft = draft,
                    onDraftChange = { vm.updateEditItemDraft(existingItem.id, it) },
                    savedPhotos = state.primaryPhotosForItem(existingItem.id),
                    updates = state.updatesWithPhotosForItem(existingItem.id),
                    sessionPhotos = emptyList(),
                    projectLocations = projectLocations,
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onBack = { vm.discardItemEdit(existingItem.id) },
                    onSaveNew = { _, _, _, _, _, _, _, _, _ -> },
                    onUpdateExisting = { title, loc, trades, subs, prio, status, due, notes ->
                        vm.updateExistingItem(project.id, existingItem.id, title, loc, trades, subs, prio, status, due, notes)
                    },
                    onUpdateExistingWithNote = { title, loc, trades, subs, prio, status, due, notes, pendingNote ->
                        vm.updateExistingItem(project.id, existingItem.id, title, loc, trades, subs, prio, status, due, notes, pendingNote)
                    },
                    onDeleteExisting = { vm.softDeleteItems(project.id, listOf(existingItem.id), exitToProject = true) },
                    onDiscardCreation = { vm.discardItemEdit(existingItem.id) },
                    onAddPhotos = { vm.startAttachCapture(project.id, existingItem.id) },
                    onAddRewalk = { vm.startRewalkCapture(project.id, existingItem.id) },
                    onOpenPhoto = { photoId -> vm.push(AppRoute.PhotoPreview(project.id, photoId)) },
                    onPreviewSessionPhoto = {},
                    onMarkupPhoto = { photoId -> vm.push(AppRoute.MarkupSaved(project.id, photoId)) },
                    onMarkupSessionPhoto = {},
                    onUpdatePhotoMeta = vm::updatePhotoMeta,
                    onDeletePhoto = vm::deletePhoto,
                    onUpdateSessionPhotoMeta = { _, _, _ -> },
                    onDeleteSessionPhoto = {},
                    onToggleSubCompleted = { sub, done -> vm.toggleSubcontractor(existingItem.id, sub, done) },
                    onAddUpdateNote = { body -> vm.addManualNote(existingItem.id, body) },
                    onAddProjectTrade = { name, cb -> vm.addProjectTrade(project.id, name, cb) },
                    onAddProjectSub = { name, cb -> vm.addProjectSubcontractor(project.id, name, cb) },
                )
            }

            is AppRoute.PhotoPreview -> {
                PhotoPreviewScreen(
                    photo = state.photoById(route.photoId),
                    onBack = vm::pop,
                    onMarkup = { photoId -> vm.push(AppRoute.MarkupSaved(route.projectId, photoId)) },
                    onDelete = vm::deletePhoto,
                )
            }

            is AppRoute.SessionPhotoPreview -> {
                val sp = captureSession?.photos?.firstOrNull { it.id == route.sessionPhotoId }
                SessionPhotoPreviewScreen(
                    sessionPhoto = sp,
                    onBack = vm::pop,
                    onMarkup = { spId -> vm.push(AppRoute.MarkupSession(route.projectId, spId)) },
                    onDelete = vm::removeSessionPhoto,
                )
            }

            is AppRoute.MarkupSaved -> {
                val photo = state.photoById(route.photoId)
                if (photo == null) {
                    vm.pop()
                    return@AnimatedContent
                }
                PhotoMarkupScreen(
                    originalPath = photo.originalPath.ifBlank { photo.displayPath },
                    initialMarkupJson = photo.markupJson,
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onBack = vm::pop,
                    onSave = { anns -> vm.savePhotoMarkup(photo.id, anns, onDone = vm::pop) },
                )
            }

            is AppRoute.MarkupSession -> {
                val sp = captureSession?.photos?.firstOrNull { it.id == route.sessionPhotoId }
                if (sp == null) {
                    vm.pop()
                    return@AnimatedContent
                }
                PhotoMarkupScreen(
                    originalPath = sp.originalPath,
                    initialMarkupJson = sp.markupJson,
                    isSaving = isSaving,
                    userMessage = userMessage,
                    onDismissUserMessage = vm::clearUserMessage,
                    onBack = vm::pop,
                    onSave = { anns -> vm.applySessionPhotoMarkup(sp.id, anns, onDone = vm::pop) },
                )
            }
        }
    }
}
