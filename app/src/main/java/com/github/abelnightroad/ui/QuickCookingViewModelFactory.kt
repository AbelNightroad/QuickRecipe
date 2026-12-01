package com.github.abelnightroad.ui

import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.github.abelnightroad.QuickCookingApplication
import com.github.abelnightroad.R
import com.github.abelnightroad.data.import.RecipeImporter
import com.github.abelnightroad.data.repository.RecipeRepository
import com.github.abelnightroad.data.settings.UserPreferencesRepository
import com.github.abelnightroad.ui.discover.DiscoverViewModel
import com.github.abelnightroad.ui.main.MainViewModel
import com.github.abelnightroad.ui.recipe.RecipeEditViewModel
import com.github.abelnightroad.ui.settings.SettingsViewModel
import com.github.abelnightroad.ui.update.UpdateViewModel
import java.io.File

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
            SettingsViewModel(prefs, repository, File(application.cacheDir, "backups"), application.coverImageStore)
        RecipeEditViewModel::class.java ->
            RecipeEditViewModel(application, repository, application.coverImageStore)
        DiscoverViewModel::class.java ->
            DiscoverViewModel(repository, importer, application.coverImageStore, application.discoverSources)
        UpdateViewModel::class.java ->
            UpdateViewModel(
                prefs = prefs,
                currentVersion = application.getString(R.string.app_version),
                cacheDir = application.cacheDir,
                install = { file ->
                    val uri = FileProvider.getUriForFile(
                        application,
                        "${application.packageName}.fileprovider",
                        file,
                    )
                    application.startActivity(
                        Intent(Intent.ACTION_VIEW, uri).apply {
                            setDataAndType(uri, "application/vnd.android.package-archive")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        },
                    )
                },
            )
        else -> throw IllegalArgumentException("Unknown ViewModel: $modelClass")
    } as T
}

val QuickCookingApplication.viewModelFactory: QuickCookingViewModelFactory
    get() = QuickCookingViewModelFactory(this)
