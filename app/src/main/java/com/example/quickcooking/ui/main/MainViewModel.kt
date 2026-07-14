package com.example.quickcooking.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.quickcooking.data.db.SortKey
import com.example.quickcooking.data.repository.RecipeRepository
import com.example.quickcooking.data.settings.UserPreferences
import com.example.quickcooking.data.settings.UserPreferencesRepository
import com.example.quickcooking.domain.Recipe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: RecipeRepository,
    private val prefs: UserPreferencesRepository,
) : ViewModel() {

    private val _sortKey = MutableStateFlow(SortKey.NAME)
    val sortKey: StateFlow<SortKey> = _sortKey.asStateFlow()

    val recipes: StateFlow<List<Recipe>> =
        _sortKey.flatMapLatest { repository.recipes(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val preferences: StateFlow<UserPreferences> =
        prefs.userPreferences
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserPreferences())

    fun setSortKey(key: SortKey) {
        _sortKey.value = key
    }

    fun toggleDarkMode() {
        val current = preferences.value.isDarkMode
        viewModelScope.launch { prefs.setDarkMode(!current) }
    }

    fun delete(recipe: Recipe) {
        viewModelScope.launch { repository.delete(recipe) }
    }
}
