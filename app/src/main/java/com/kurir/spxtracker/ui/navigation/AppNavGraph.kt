package com.kurir.spxtracker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.kurir.spxtracker.data.AppContainer
import com.kurir.spxtracker.ui.screens.form.DropOffFormScreen
import com.kurir.spxtracker.ui.screens.form.DropOffFormViewModel
import com.kurir.spxtracker.ui.screens.home.HomeScreen
import com.kurir.spxtracker.ui.screens.home.HomeViewModel

private object Routes {
    const val HOME = "home"
    const val FORM_NEW = "dropoff/form"
    const val FORM_EDIT = "dropoff/form/{dropOffId}"

    fun editForm(id: Long): String = "dropoff/form/$id"
}

/**
 * Grafik navigasi utama antara layar Riwayat (`HomeScreen`) dan Form Catat/Edit (`DropOffFormScreen`).
 */
@Composable
fun AppNavGraph(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    var pendingHomeMessage by rememberSaveable { mutableStateOf<String?>(null) }

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        modifier = modifier
    ) {
        composable(Routes.HOME) {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.factory(appContainer.dropOffRepository)
            )
            HomeScreen(
                viewModel = homeViewModel,
                externalStatusMessage = pendingHomeMessage,
                onConsumeExternalMessage = { pendingHomeMessage = null },
                onAddClick = { navController.navigate(Routes.FORM_NEW) },
                onEditClick = { id -> navController.navigate(Routes.editForm(id)) }
            )
        }

        composable(Routes.FORM_NEW) {
            val formViewModel: DropOffFormViewModel = viewModel(
                factory = DropOffFormViewModel.factory(
                    repository = appContainer.dropOffRepository,
                    photoStorage = appContainer.photoStorage
                )
            )
            DropOffFormScreen(
                viewModel = formViewModel,
                onNavigateBack = { navController.popBackStack() },
                onSavedSuccess = { message ->
                    pendingHomeMessage = message
                    navController.popBackStack()
                }
            )
        }

        composable(
            route = Routes.FORM_EDIT,
            arguments = listOf(
                navArgument("dropOffId") { type = NavType.LongType }
            )
        ) { backStackEntry ->
            val dropOffId = backStackEntry.arguments?.getLong("dropOffId")
            val formViewModel: DropOffFormViewModel = viewModel(
                factory = DropOffFormViewModel.factory(
                    repository = appContainer.dropOffRepository,
                    photoStorage = appContainer.photoStorage,
                    dropOffId = dropOffId
                )
            )
            DropOffFormScreen(
                viewModel = formViewModel,
                onNavigateBack = { navController.popBackStack() },
                onSavedSuccess = { message ->
                    pendingHomeMessage = message
                    navController.popBackStack()
                }
            )
        }
    }
}
