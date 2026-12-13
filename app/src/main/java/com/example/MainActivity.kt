package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.FixLogDatabase
import com.example.data.ObservationRepository
import com.example.ui.HomeScreen
import com.example.ui.ObservationDetailScreen
import com.example.ui.ObservationEditorScreen
import com.example.ui.ObservationViewModel
import com.example.ui.theme.FixLogTheme

private const val ROUTE_HOME = "home"
private const val ROUTE_EDITOR_BASE = "editor"
private const val ROUTE_EDITOR = "editor?observationId={observationId}"
private const val ROUTE_DETAIL = "detail/{observationId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FixLogTheme {
                FixLogApp()
            }
        }
    }
}

@Composable
fun FixLogApp() {
    val navController = rememberNavController()
    val observationViewModel: ObservationViewModel = viewModel(
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dao = FixLogDatabase.getInstance(app).observationDao()
                ObservationViewModel(ObservationRepository(dao))
            }
        }
    )

    val homeState by observationViewModel.homeUiState.collectAsStateWithLifecycle()

    NavHost(
        navController = navController,
        startDestination = ROUTE_HOME
    ) {
        composable(ROUTE_HOME) {
            HomeScreen(
                uiState = homeState,
                onFilterSelected = observationViewModel::setFilter,
                onSearchQueryChanged = observationViewModel::setSearchQuery,
                onCreateClick = {
                    navController.navigate(ROUTE_EDITOR_BASE)
                },
                onObservationClick = { id ->
                    navController.navigate("detail/$id")
                }
            )
        }

        composable(
            route = ROUTE_EDITOR,
            arguments = listOf(
                navArgument("observationId") {
                    type = NavType.LongType
                    defaultValue = -1L
                }
            )
        ) { backStackEntry ->
            val rawId = backStackEntry.arguments?.getLong("observationId") ?: -1L
            val observationId = rawId.takeIf { it > 0L }
            ObservationEditorScreen(
                observationId = observationId,
                viewModel = observationViewModel,
                onBack = { navController.popBackStack() },
                onSaved = { savedId ->
                    if (observationId == null) {
                        navController.navigate("detail/$savedId") {
                            popUpTo(ROUTE_HOME)
                        }
                    } else {
                        navController.popBackStack()
                    }
                }
            )
        }

        composable(
            route = ROUTE_DETAIL,
            arguments = listOf(
                navArgument("observationId") {
                    type = NavType.LongType
                }
            )
        ) { backStackEntry ->
            val observationId = backStackEntry.arguments?.getLong("observationId") ?: -1L
            ObservationDetailScreen(
                observationId = observationId,
                viewModel = observationViewModel,
                onBack = { navController.popBackStack() },
                onEdit = { id ->
                    navController.navigate("$ROUTE_EDITOR_BASE?observationId=$id")
                }
            )
        }
    }
}
