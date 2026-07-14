package com.example.quickcooking.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.example.quickcooking.QuickCookingApplication
import com.example.quickcooking.data.import.RecipeImporter
import com.example.quickcooking.data.repository.RecipeRepository
import com.example.quickcooking.data.settings.UserPreferencesRepository
import com.example.quickcooking.ui.main.MainViewModel
import com.example.quickcooking.ui.recipe.RecipeEditViewModel
import com.example.quickcooking.ui.settings.SettingsViewModel

class QuickCookingViewModelFactory(
    private val application: QuickCookingApplication,
) : ViewModelProvider.Factory {

    private val repository: RecipeRepository get() = application.recipeRepository
    private val prefs: UserPreferencesRepository get() = application.userPreferencesRepository
    private val importer: RecipeImporter get() = application.recipeImporter

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        MainViewModel::class.java -> MainViewModel(repository, prefs)
        SettingsViewModel::class.java -> SettingsViewModel(prefs, repository)
        RecipeEditViewModel::class.java -> RecipeEditViewModel(repository, importer)
        else -> throw IllegalArgumentException("Unknown ViewModel: $modelClass")
    } as T
}

val QuickCookingApplication.viewModelFactory: QuickCookingViewModelFactory
    get() = QuickCookingViewModelFactory(this)
