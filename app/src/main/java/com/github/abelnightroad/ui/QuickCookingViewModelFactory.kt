package com.github.abelnightroad.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.github.abelnightroad.QuickCookingApplication
import com.github.abelnightroad.data.import.RecipeImporter
import com.github.abelnightroad.data.repository.RecipeRepository
import com.github.abelnightroad.data.settings.UserPreferencesRepository
import com.github.abelnightroad.ui.discover.DiscoverViewModel
import com.github.abelnightroad.ui.main.MainViewModel
import com.github.abelnightroad.ui.recipe.RecipeEditViewModel
import com.github.abelnightroad.ui.settings.SettingsViewModel

class QuickCookingViewModelFactory(
    private val application: QuickCookingApplication,
) : ViewModelProvider.Factory {

    private val repository: RecipeRepository get() = application.recipeRepository
    private val prefs: UserPreferencesRepository get() = application.userPreferencesRepository
    private val importer: RecipeImporter get() = application.recipeImporter

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when (modelClass) {
        MainViewModel::class.java ->
            MainViewModel(repository, prefs, application.coverImageStore, importer)
        SettingsViewModel::class.java ->
            SettingsViewModel(prefs, repository, application.cacheDir, application.coverImageStore)
        RecipeEditViewModel::class.java ->
            RecipeEditViewModel(application, repository, importer, application.coverImageStore)
        DiscoverViewModel::class.java ->
            DiscoverViewModel(repository, importer, application.coverImageStore, application.discoverSources)
        else -> throw IllegalArgumentException("Unknown ViewModel: $modelClass")
    } as T
}

val QuickCookingApplication.viewModelFactory: QuickCookingViewModelFactory
    get() = QuickCookingViewModelFactory(this)
