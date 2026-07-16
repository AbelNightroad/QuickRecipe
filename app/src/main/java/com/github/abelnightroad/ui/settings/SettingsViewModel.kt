package com.github.abelnightroad.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.abelnightroad.data.repository.RecipeRepository
import com.github.abelnightroad.data.settings.UserPreferences
import com.github.abelnightroad.data.settings.UserPreferencesRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    private val prefs: UserPreferencesRepository,
    private val repository: RecipeRepository,
) : ViewModel() {

    val preferences: StateFlow<UserPreferences> =
        prefs.userPreferences
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    private val _backupText = MutableStateFlow<String?>(null)
    val backupText: StateFlow<String?> = _backupText.asStateFlow()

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
            _backupText.value = repository.exportBackup().getOrNull()
        }
    }

    fun importBackup(text: String) {
        viewModelScope.launch {
            _importResult.value = repository.importBackup(text).isSuccess
        }
    }

    fun clearImportResult() {
        _importResult.value = null
    }
}
