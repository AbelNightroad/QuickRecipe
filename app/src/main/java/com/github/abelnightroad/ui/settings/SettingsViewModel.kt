package com.github.abelnightroad.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.abelnightroad.data.image.CoverImageStore
import com.github.abelnightroad.data.repository.RecipeRepository
import com.github.abelnightroad.data.settings.UserPreferences
import com.github.abelnightroad.data.settings.UserPreferencesRepository
import com.github.abelnightroad.data.db.SortKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class SettingsViewModel(
    private val prefs: UserPreferencesRepository,
    private val repository: RecipeRepository,
    private val backupDir: File,
    private val coverStore: CoverImageStore,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> =
        prefs.userPreferences
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _exportedFile = MutableStateFlow<File?>(null)
    val exportedFile: StateFlow<File?> = _exportedFile.asStateFlow()

    private val _importResult = MutableStateFlow<Boolean?>(null)
    val importResult: StateFlow<Boolean?> = _importResult.asStateFlow()

    fun setTheme(name: String) {
        viewModelScope.launch { prefs.setTheme(name) }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { prefs.setDarkMode(enabled) }
    }

    fun exportBackup() {
        viewModelScope.launch {
            val json = repository.exportBackup().getOrNull() ?: return@launch
            backupDir.listFiles()
                ?.filter { it.name.startsWith("quickcooking-backup-") }
                ?.sortedByDescending { it.lastModified() }
                ?.drop(4)
                ?.forEach { runCatching { it.delete() } }
            val file = File(backupDir, "quickcooking-backup-${System.currentTimeMillis()}.json")
            backupDir.mkdirs()
            file.writeText(json)
            _exportedFile.value = file
        }
    }

    fun importBackup(text: String) {
        viewModelScope.launch {
            val ok = repository.importBackup(text).isSuccess
            _importResult.value = ok
            if (ok) restoreCovers()
        }
    }

    /** The import replaced the whole collection, so old cover files are orphans: clear and re-fetch. */
    private suspend fun restoreCovers() {
        coverStore.clear()
        repository.recipes(SortKey.NAME).first().forEach { recipe ->
            val url = recipe.imageUrl ?: return@forEach
            val path = coverStore.save(url) ?: return@forEach
            repository.update(recipe.copy(localCoverPath = path))
        }
    }

    fun clearImportResult() {
        _importResult.value = null
    }

    fun clearExportedFile() {
        _exportedFile.value = null
    }
}
