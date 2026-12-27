package com.fieldpunch.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fieldpunch.app.ui.FieldPunchViewModelFactory
import com.fieldpunch.app.ui.LaunchDestination
import com.fieldpunch.app.ui.screens.PhotoCaptureScreen
import com.fieldpunch.app.ui.screens.PhotoCaptureViewModel
import com.fieldpunch.app.ui.screens.PhotoMarkupScreen
import com.fieldpunch.app.ui.screens.PhotoMarkupViewModel
import com.fieldpunch.app.ui.screens.PhotoPreviewScreen
import com.fieldpunch.app.ui.screens.PhotoPreviewViewModel
import com.fieldpunch.app.ui.screens.ProjectDetailScreen
import com.fieldpunch.app.ui.screens.ProjectDetailViewModel
import com.fieldpunch.app.ui.screens.ProjectCreateWizardScreen
import com.fieldpunch.app.ui.screens.ProjectEditScreen
import com.fieldpunch.app.ui.screens.ProjectEditViewModel
import com.fieldpunch.app.ui.screens.ProjectListScreen
import com.fieldpunch.app.ui.screens.ProjectListViewModel
import com.fieldpunch.app.ui.screens.PunchItemEditScreen
import com.fieldpunch.app.ui.screens.RecentlyDeletedScreen
import com.fieldpunch.app.ui.screens.RecentlyDeletedViewModel
import com.fieldpunch.app.ui.screens.PunchItemEditViewModel
import com.fieldpunch.app.ui.screens.SettingsScreen
import com.fieldpunch.app.ui.screens.SettingsViewModel
import com.fieldpunch.app.ui.theme.FieldPunchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#111317")),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.parseColor("#111317")),
        )
        val container = (application as FieldPunchApp).container
        if (
            LaunchDestination.shouldResetOnCreate(
                savedInstanceStatePresent = savedInstanceState != null,
                changingConfigurations = isChangingConfigurations,
                pendingExternalResult = LaunchDestination.hasPendingExternalResult(savedInstanceState),
            )
        ) {
            container.requestProjectsHomepage()
        }
        setContent {
            FieldPunchTheme {
                FieldPunchNav(container)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (LaunchDestination.shouldReturnToProjectsOnLauncherReopen(intent.action, intent.categories.orEmpty())) {
            (application as FieldPunchApp).container.requestProjectsHomepage()
        }
    }
}

@Composable
private fun FieldPunchNav(container: AppContainer) {
    val nav = rememberNavController()
    fun popToProject(projectId: Long) {
        nav.popBackStack("project/$projectId", inclusive = false)
    }

    LaunchedEffect(container) {
        container.launchHomeRequests.collect {
            if (!nav.popBackStack(LaunchDestination.PROJECTS, inclusive = false)) {
                nav.navigate(LaunchDestination.PROJECTS) {
                    popUpTo(nav.graph.startDestinationId) { inclusive = false }
                    launchSingleTop = true
                }
            }
        }
    }

    NavHost(navController = nav, startDestination = LaunchDestination.startDestination()) {
        composable("projects") {
            val vm: ProjectListViewModel = viewModel(factory = FieldPunchViewModelFactory(container))
            ProjectListScreen(
                viewModel = vm,
                onOpenProject = { nav.navigate("project/$it") },
                onCreateProject = { nav.navigate("project/new") },
                onOpenSettings = { nav.navigate("settings") },
            )
        }
        composable("settings") {
            val vm: SettingsViewModel = viewModel(factory = FieldPunchViewModelFactory(container))
            SettingsScreen(viewModel = vm, onBack = { nav.popBackStack() })
        }
        composable("project/new") {
            val vm: ProjectEditViewModel = viewModel(factory = FieldPunchViewModelFactory(container))
            ProjectCreateWizardScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onSaved = { nav.popBackStack() },
            )
        }
        composable(
            route = "project/{projectId}/edit",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val vm: ProjectEditViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId),
            )
            ProjectEditScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onSaved = { nav.popBackStack() },
                onDeleted = {
                    nav.popBackStack("projects", inclusive = false)
                },
                onOpenRecentlyDeleted = { nav.navigate("project/$projectId/recently-deleted") },
            )
        }
        composable(
            route = "project/{projectId}/recently-deleted",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val vm: RecentlyDeletedViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId),
            )
            RecentlyDeletedScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
            )
        }
        composable(
            route = "project/{projectId}",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val vm: ProjectDetailViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId),
            )
            ProjectDetailScreen(
                viewModel = vm,
                notices = container.recentlyDeletedNotices,
                onBack = { nav.popBackStack() },
                onOpenSettings = { nav.navigate("project/$projectId/edit") },
                onAddItem = {
                    container.captureSession.beginNewPunchSession(projectId)
                    nav.navigate("project/$projectId/capture?itemId=0&rewalk=0")
                },
                onOpenItem = { itemId -> nav.navigate("project/$projectId/item/$itemId") },
            )
        }
        composable(
            route = "project/{projectId}/capture?itemId={itemId}&rewalk={rewalk}",
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
                navArgument("itemId") { type = NavType.LongType; defaultValue = 0L },
                navArgument("rewalk") { type = NavType.LongType; defaultValue = 0L },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val itemId = entry.arguments?.getLong("itemId") ?: 0L
            val rewalk = entry.arguments?.getLong("rewalk") ?: 0L
            val vm: PhotoCaptureViewModel = viewModel(
                factory = FieldPunchViewModelFactory(
                    container,
                    projectId = projectId,
                    attachToItemId = itemId.takeIf { it != 0L },
                    rewalkItemId = rewalk.takeIf { it != 0L },
                ),
            )
            PhotoCaptureScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onContinue = {
                    val previous = nav.previousBackStackEntry?.destination?.route.orEmpty()
                    if (previous.contains("/item/new")) {
                        nav.popBackStack()
                    } else {
                        nav.navigate("project/$projectId/item/new")
                    }
                },
                onAttached = { attachedId ->
                    nav.popBackStack("project/$projectId/item/$attachedId", inclusive = false)
                },
                onMarkupSessionPhoto = { sessionPhotoId ->
                    nav.navigate("project/$projectId/markup?photoId=0&index=0&sessionPhotoId=$sessionPhotoId")
                },
                onExitToProject = { popToProject(projectId) },
            )
        }
        composable(
            route = "project/{projectId}/markup?photoId={photoId}&index={index}&sessionPhotoId={sessionPhotoId}",
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
                navArgument("photoId") { type = NavType.LongType; defaultValue = 0L },
                navArgument("index") { type = NavType.IntType; defaultValue = 0 },
                navArgument("sessionPhotoId") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val photoId = entry.arguments?.getLong("photoId") ?: 0L
            val index = entry.arguments?.getInt("index") ?: 0
            val sessionPhotoId = entry.arguments?.getString("sessionPhotoId").orEmpty()
            val vm: PhotoMarkupViewModel = viewModel(
                factory = FieldPunchViewModelFactory(
                    container,
                    projectId = projectId,
                    photoId = photoId,
                    markupIndex = index,
                    sessionPhotoId = sessionPhotoId,
                ),
            )
            PhotoMarkupScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onSessionFinished = { nav.popBackStack() },
                onSavedPhoto = { nav.popBackStack() },
            )
        }
        composable(
            route = "project/{projectId}/item/new",
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val vm: PunchItemEditViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId),
            )
            PunchItemEditScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onFinished = { popToProject(projectId) },
                onOpenPhoto = { photoId -> nav.navigate("photo/$photoId") },
                onMarkupPhoto = { photoId ->
                    nav.navigate("project/$projectId/markup?photoId=$photoId&index=0&sessionPhotoId=")
                },
                onMarkupSessionPhoto = { sessionPhotoId ->
                    nav.navigate("project/$projectId/markup?photoId=0&index=0&sessionPhotoId=$sessionPhotoId")
                },
                onAddPhotos = { nav.navigate("project/$projectId/capture?itemId=0&rewalk=0") },
                onAddRewalk = { },
                onDeleted = { popToProject(projectId) },
            )
        }
        composable(
            route = "project/{projectId}/item/{itemId}",
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
                navArgument("itemId") { type = NavType.LongType },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val itemId = entry.arguments?.getLong("itemId") ?: 0L
            val vm: PunchItemEditViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId, itemId = itemId),
            )
            PunchItemEditScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onFinished = { nav.popBackStack() },
                onOpenPhoto = { photoId -> nav.navigate("photo/$photoId") },
                onMarkupPhoto = { photoId ->
                    nav.navigate("project/$projectId/markup?photoId=$photoId&index=0&sessionPhotoId=")
                },
                onMarkupSessionPhoto = { },
                onAddPhotos = {
                    container.captureSession.reset(projectId, attachToItemId = itemId)
                    nav.navigate("project/$projectId/capture?itemId=$itemId&rewalk=0")
                },
                onAddRewalk = {
                    container.captureSession.reset(projectId, rewalkUpdateForItemId = itemId)
                    nav.navigate("project/$projectId/capture?itemId=0&rewalk=$itemId")
                },
                onDeleted = { nav.popBackStack() },
            )
        }
        composable(
            route = "photo/{photoId}",
            arguments = listOf(navArgument("photoId") { type = NavType.LongType }),
        ) { entry ->
            val photoId = entry.arguments?.getLong("photoId") ?: 0L
            val vm: PhotoPreviewViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, photoId = photoId),
            )
            PhotoPreviewScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onMarkup = { id ->
                    val projectId = vm.state.value.photo?.projectId ?: 0L
                    nav.navigate("project/$projectId/markup?photoId=$id&index=0&sessionPhotoId=")
                },
            )
        }
    }
}
