package com.fieldpunch.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fieldpunch.app.ui.FieldPunchViewModelFactory
import com.fieldpunch.app.ui.screens.CaptureCompleteScreen
import com.fieldpunch.app.ui.screens.CaptureCompleteViewModel
import com.fieldpunch.app.ui.screens.PhotoCaptureScreen
import com.fieldpunch.app.ui.screens.PhotoCaptureViewModel
import com.fieldpunch.app.ui.screens.PhotoMarkupScreen
import com.fieldpunch.app.ui.screens.PhotoMarkupViewModel
import com.fieldpunch.app.ui.screens.PhotoPreviewScreen
import com.fieldpunch.app.ui.screens.PhotoPreviewViewModel
import com.fieldpunch.app.ui.screens.ProjectDetailScreen
import com.fieldpunch.app.ui.screens.ProjectDetailViewModel
import com.fieldpunch.app.ui.screens.ProjectEditScreen
import com.fieldpunch.app.ui.screens.ProjectEditViewModel
import com.fieldpunch.app.ui.screens.ProjectListScreen
import com.fieldpunch.app.ui.screens.ProjectListViewModel
import com.fieldpunch.app.ui.screens.PunchItemEditScreen
import com.fieldpunch.app.ui.screens.PunchItemEditViewModel
import com.fieldpunch.app.ui.screens.SettingsScreen
import com.fieldpunch.app.ui.screens.SettingsViewModel
import com.fieldpunch.app.ui.screens.WalkPhotosScreen
import com.fieldpunch.app.ui.screens.WalkPhotosViewModel
import com.fieldpunch.app.ui.theme.FieldPunchTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FieldPunchApp).container
        setContent {
            FieldPunchTheme {
                FieldPunchNav(container)
            }
        }
    }
}

@Composable
private fun FieldPunchNav(container: AppContainer) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "projects") {
        composable("projects") {
            val vm: ProjectListViewModel = viewModel(factory = FieldPunchViewModelFactory(container))
            ProjectListScreen(
                viewModel = vm,
                onOpenProject = { nav.navigate("project/$it") },
                onCreateProject = { nav.navigate("project/new") },
                onEditProject = { nav.navigate("project/$it/edit") },
                onOpenSettings = { nav.navigate("settings") },
            )
        }
        composable("settings") {
            val vm: SettingsViewModel = viewModel(factory = FieldPunchViewModelFactory(container))
            SettingsScreen(viewModel = vm, onBack = { nav.popBackStack() })
        }
        composable("project/new") {
            val vm: ProjectEditViewModel = viewModel(factory = FieldPunchViewModelFactory(container))
            ProjectEditScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onSaved = { id ->
                    nav.popBackStack()
                    nav.navigate("project/$id")
                },
                onDeleted = { nav.popBackStack() },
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
                onBack = { nav.popBackStack() },
                onEditProject = { nav.navigate("project/$projectId/edit") },
                onAddItem = { nav.navigate("project/$projectId/capture?walk=false&itemId=0&rewalk=0&walkIds=") },
                onOpenItem = { itemId -> nav.navigate("project/$projectId/item/$itemId") },
                onOpenWalkPhotos = { nav.navigate("project/$projectId/walk") },
                onStartWalk = { nav.navigate("project/$projectId/capture?walk=true&itemId=0&rewalk=0&walkIds=") },
            )
        }
        composable(
            route = "project/{projectId}/walk",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val vm: WalkPhotosViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId),
            )
            WalkPhotosScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onStartWalk = { nav.navigate("project/$projectId/capture?walk=true&itemId=0&rewalk=0&walkIds=") },
                onConvert = { ids ->
                    val joined = ids.joinToString(",")
                    nav.navigate("project/$projectId/capture?walk=false&itemId=0&rewalk=0&walkIds=$joined")
                },
                onOpenPhoto = { photoId -> nav.navigate("photo/$photoId") },
            )
        }
        composable(
            route = "project/{projectId}/capture?walk={walk}&itemId={itemId}&rewalk={rewalk}&walkIds={walkIds}",
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
                navArgument("walk") { type = NavType.BoolType; defaultValue = false },
                navArgument("itemId") { type = NavType.LongType; defaultValue = 0L },
                navArgument("rewalk") { type = NavType.LongType; defaultValue = 0L },
                navArgument("walkIds") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val walk = entry.arguments?.getBoolean("walk") ?: false
            val itemId = entry.arguments?.getLong("itemId") ?: 0L
            val rewalk = entry.arguments?.getLong("rewalk") ?: 0L
            val walkIds = parseIds(entry.arguments?.getString("walkIds"))
            val vm: PhotoCaptureViewModel = viewModel(
                factory = FieldPunchViewModelFactory(
                    container,
                    projectId = projectId,
                    walkMode = walk,
                    attachToItemId = itemId.takeIf { it != 0L },
                    rewalkItemId = rewalk.takeIf { it != 0L },
                    walkPhotoIds = walkIds,
                ),
            )
            PhotoCaptureScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onSkipPhoto = { nav.navigate("project/$projectId/item/new?walkIds=") },
                onContinue = { nav.navigate("project/$projectId/markup?photoId=0&index=0&walkIds=${walkIds.joinToString(",")}") },
                onWalkSaved = {
                    nav.popBackStack()
                    nav.navigate("project/$projectId/walk")
                },
            )
        }
        composable(
            route = "project/{projectId}/markup?photoId={photoId}&index={index}&walkIds={walkIds}",
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
                navArgument("photoId") { type = NavType.LongType; defaultValue = 0L },
                navArgument("index") { type = NavType.IntType; defaultValue = 0 },
                navArgument("walkIds") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val photoId = entry.arguments?.getLong("photoId") ?: 0L
            val index = entry.arguments?.getInt("index") ?: 0
            val walkIds = entry.arguments?.getString("walkIds").orEmpty()
            val vm: PhotoMarkupViewModel = viewModel(
                factory = FieldPunchViewModelFactory(
                    container,
                    projectId = projectId,
                    photoId = photoId,
                    markupIndex = index,
                ),
            )
            PhotoMarkupScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onSessionFinished = { nav.navigate("project/$projectId/capture/complete?walkIds=$walkIds") },
                onSavedPhoto = { nav.popBackStack() },
            )
        }
        composable(
            route = "project/{projectId}/capture/complete?walkIds={walkIds}",
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
                navArgument("walkIds") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val walkIds = parseIds(entry.arguments?.getString("walkIds"))
            val vm: CaptureCompleteViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId, walkPhotoIds = walkIds),
            )
            CaptureCompleteScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onFillDetails = { nav.navigate("project/$projectId/item/new?walkIds=${walkIds.joinToString(",")}") },
                onSavedItem = { itemId ->
                    nav.popBackStack("project/$projectId", inclusive = false)
                    nav.navigate("project/$projectId/item/$itemId")
                },
            )
        }
        composable(
            route = "project/{projectId}/item/new?walkIds={walkIds}",
            arguments = listOf(
                navArgument("projectId") { type = NavType.LongType },
                navArgument("walkIds") { type = NavType.StringType; defaultValue = "" },
            ),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val walkIds = parseIds(entry.arguments?.getString("walkIds"))
            val vm: PunchItemEditViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId, walkPhotoIds = walkIds),
            )
            PunchItemEditScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onOpenPhoto = { photoId -> nav.navigate("photo/$photoId") },
                onMarkupPhoto = { photoId -> nav.navigate("project/$projectId/markup?photoId=$photoId&index=0&walkIds=") },
                onAddPhotos = { nav.navigate("project/$projectId/capture?walk=false&itemId=0&rewalk=0&walkIds=") },
                onAddRewalk = { },
                onDeleted = { nav.popBackStack() },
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
                onOpenPhoto = { photoId -> nav.navigate("photo/$photoId") },
                onMarkupPhoto = { photoId -> nav.navigate("project/$projectId/markup?photoId=$photoId&index=0&walkIds=") },
                onAddPhotos = {
                    nav.navigate("project/$projectId/capture?walk=false&itemId=$itemId&rewalk=0&walkIds=")
                },
                onAddRewalk = {
                    nav.navigate("project/$projectId/capture?walk=false&itemId=0&rewalk=$itemId&walkIds=")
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
                    nav.navigate("project/$projectId/markup?photoId=$id&index=0&walkIds=")
                },
            )
        }
        composable(
            route = "photo/{photoId}/markup",
            arguments = listOf(navArgument("photoId") { type = NavType.LongType }),
        ) { entry ->
            val photoId = entry.arguments?.getLong("photoId") ?: 0L
            val vm: PhotoMarkupViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, photoId = photoId),
            )
            PhotoMarkupScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onSessionFinished = { nav.popBackStack() },
                onSavedPhoto = { nav.popBackStack() },
            )
        }
    }
}

private fun parseIds(raw: String?): List<Long> =
    raw.orEmpty().split(",").mapNotNull { it.trim().toLongOrNull() }
