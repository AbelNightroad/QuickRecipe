package com.example.quickcooking.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.quickcooking.QuickCookingApplication
import com.example.quickcooking.data.settings.UserPreferences
import com.example.quickcooking.domain.Recipe
import com.example.quickcooking.ui.main.MainScreen
import com.example.quickcooking.ui.main.MainViewModel
import com.example.quickcooking.ui.recipe.RecipeEditViewModel
import com.example.quickcooking.ui.recipe.RecipeScreen
import com.example.quickcooking.ui.settings.SettingsScreen
import com.example.quickcooking.ui.settings.SettingsViewModel
import com.example.quickcooking.ui.theme.AppTheme

private sealed interface Screen {
    data object Main : Screen
    data object Settings : Screen
    data class Recipe(val recipe: com.example.quickcooking.domain.Recipe? = null) : Screen
}

private val ScreenSaver = Saver<Screen, String>(
    save = { screen ->
        when (screen) {
            Screen.Main -> "main"
            Screen.Settings -> "settings"
            is Screen.Recipe -> "recipe"
        }
    },
    restore = { value ->
        when (value) {
            "settings" -> Screen.Settings
            "recipe" -> Screen.Recipe()
            else -> Screen.Main
        }
    },
)

@Composable
fun QuickCookingApp(application: QuickCookingApplication) {
    val prefs by application.userPreferencesRepository.userPreferences
        .collectAsState(UserPreferences())
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Main) }

    AppTheme(prefs) {
        BackHandler(enabled = screen != Screen.Main) {
            screen = Screen.Main
        }

        when (val current = screen) {
            Screen.Main -> {
                val viewModel = viewModel<MainViewModel>(factory = application.viewModelFactory)
                MainScreen(
                    viewModel = viewModel,
                    onOpenSettings = { screen = Screen.Settings },
                    onAddRecipe = { screen = Screen.Recipe() },
                    onEditRecipe = { screen = Screen.Recipe(it) },
                )
            }

            Screen.Settings -> {
                val viewModel = viewModel<SettingsViewModel>(factory = application.viewModelFactory)
                SettingsScreen(viewModel = viewModel, onBack = { screen = Screen.Main })
            }

            is Screen.Recipe -> {
                val viewModel = viewModel<RecipeEditViewModel>(factory = application.viewModelFactory)
                LaunchedEffect(current.recipe) {
                    current.recipe?.let { viewModel.load(it) }
                }
                RecipeScreen(
                    viewModel = viewModel,
                    onBack = { screen = Screen.Main },
                    onSaved = { screen = Screen.Main },
                )
            }
        }
    }
}
