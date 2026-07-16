package com.github.abelnightroad.ui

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
import com.github.abelnightroad.QuickCookingApplication
import com.github.abelnightroad.data.settings.UserPreferences
import com.github.abelnightroad.domain.Recipe
import com.github.abelnightroad.ui.main.MainScreen
import com.github.abelnightroad.ui.main.MainViewModel
import com.github.abelnightroad.ui.recipe.RecipeEditViewModel
import com.github.abelnightroad.ui.recipe.RecipeScreen
import com.github.abelnightroad.ui.settings.SettingsScreen
import com.github.abelnightroad.ui.settings.SettingsViewModel
import com.github.abelnightroad.ui.theme.AppTheme

private sealed interface Screen {
    data object Main : Screen
    data object Settings : Screen
    data class Recipe(val recipeId: Long? = null) : Screen
}

private val ScreenSaver = Saver<Screen, String>(
    save = { screen ->
        when (screen) {
            Screen.Main -> "main"
            Screen.Settings -> "settings"
            is Screen.Recipe -> "recipe:${screen.recipeId ?: 0}"
        }
    },
    restore = { value ->
        when {
            value == "settings" -> Screen.Settings
            value.startsWith("recipe:") -> {
                val id = value.removePrefix("recipe:").toLongOrNull() ?: 0L
                Screen.Recipe(recipeId = id.takeIf { it != 0L })
            }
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
                    onEditRecipe = { screen = Screen.Recipe(it.id) },
                )
            }

            Screen.Settings -> {
                val viewModel = viewModel<SettingsViewModel>(factory = application.viewModelFactory)
                SettingsScreen(viewModel = viewModel, onBack = { screen = Screen.Main })
            }

            is Screen.Recipe -> {
                val viewModel = viewModel<RecipeEditViewModel>(factory = application.viewModelFactory)
                LaunchedEffect(current) {
                    viewModel.open(current.recipeId)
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
