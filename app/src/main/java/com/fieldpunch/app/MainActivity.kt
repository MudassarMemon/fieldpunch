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
                onAddItem = { nav.navigate("project/$projectId/item/new") },
                onOpenItem = { itemId -> nav.navigate("project/$projectId/item/$itemId") },
            )
        }
        composable(
            route = "project/{projectId}/item/new",
            arguments = listOf(navArgument("projectId") { type = NavType.LongType }),
        ) { entry ->
            val projectId = entry.arguments?.getLong("projectId") ?: 0L
            val vm: PunchItemEditViewModel = viewModel(
                factory = FieldPunchViewModelFactory(container, projectId = projectId),
            )
            PunchItemEditScreen(
                viewModel = vm,
                onBack = { nav.popBackStack() },
                onOpenPhoto = { photoId -> nav.navigate("photo/$photoId") },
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
            PhotoPreviewScreen(viewModel = vm, onBack = { nav.popBackStack() })
        }
    }
}
