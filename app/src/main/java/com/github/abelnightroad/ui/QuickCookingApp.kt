package com.github.abelnightroad.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.github.abelnightroad.QuickCookingApplication
import com.github.abelnightroad.data.settings.UserPreferences
import com.github.abelnightroad.ui.discover.DiscoverScreen
import com.github.abelnightroad.ui.discover.DiscoverViewModel
import com.github.abelnightroad.ui.main.MainScreen
import com.github.abelnightroad.ui.main.MainViewModel
import com.github.abelnightroad.ui.main.SharedText
import com.github.abelnightroad.ui.recipe.RecipeEditViewModel
import com.github.abelnightroad.ui.recipe.RecipeScreen
import com.github.abelnightroad.ui.settings.SettingsScreen
import com.github.abelnightroad.ui.settings.SettingsViewModel
import com.github.abelnightroad.ui.theme.AppTheme
import com.github.abelnightroad.ui.update.UpdateDialog
import com.github.abelnightroad.ui.update.UpdateViewModel

@Composable
fun QuickCookingApp(
    application: QuickCookingApplication,
    sharedText: SharedText? = null,
    onSharedTextConsumed: () -> Unit = {},
) {
    val prefs by application.userPreferencesRepository.userPreferences
        .collectAsState(UserPreferences())
    var screen by rememberSaveable(stateSaver = ScreenSaver) { mutableStateOf<Screen>(Screen.Main) }
    val mainViewModel = viewModel<MainViewModel>(factory = application.viewModelFactory)
    LaunchedEffect(sharedText) {
        if (sharedText != null) {
            screen = Screen.Main
            mainViewModel.onSharedText(sharedText.text)
            onSharedTextConsumed()
        }
    }
    val updateViewModel = viewModel<UpdateViewModel>(factory = application.viewModelFactory)
    LaunchedEffect(Unit) { updateViewModel.checkForUpdates(force = false) }

    AppTheme(prefs) {
        BackHandler(enabled = screen != Screen.Main) {
            screen = Screen.Main
        }

        Box(Modifier.fillMaxSize()) {
            val bottomBar: @Composable () -> Unit = {
                QuickCookingBottomBar(current = screen, onSelect = { screen = it })
            }

            when (val current = screen) {
                Screen.Main -> {
                    MainScreen(
                        viewModel = mainViewModel,
                        bottomBar = bottomBar,
                        onAddRecipe = { screen = Screen.Recipe() },
                        onEditRecipe = { screen = Screen.Recipe(it.id) },
                    )
                }

                Screen.Discover -> {
                    val viewModel = viewModel<DiscoverViewModel>(factory = application.viewModelFactory)
                    DiscoverScreen(viewModel = viewModel, bottomBar = bottomBar)
                }

                Screen.Settings -> {
                    val viewModel = viewModel<SettingsViewModel>(factory = application.viewModelFactory)
                    SettingsScreen(viewModel = viewModel, updateViewModel = updateViewModel, bottomBar = bottomBar)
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

            UpdateDialog(updateViewModel)
        }
    }
}
