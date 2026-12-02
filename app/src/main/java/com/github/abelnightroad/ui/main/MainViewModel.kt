package com.github.abelnightroad.ui.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.data.image.CoverImageStore
import com.github.abelnightroad.data.import.ImportException
import com.github.abelnightroad.data.import.RecipeImporter
import com.github.abelnightroad.data.repository.RecipeRepository
import com.github.abelnightroad.data.settings.UserPreferences
import com.github.abelnightroad.data.settings.UserPreferencesRepository
import com.github.abelnightroad.domain.Recipe
import com.github.abelnightroad.data.import.extractEmbedCover
import com.github.abelnightroad.data.import.isInstagramUrl
import com.github.abelnightroad.data.net.fetchHtml as httpFetchHtml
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

sealed interface ImportState {
    data object Idle : ImportState
    data object Running : ImportState
    data class Failed(val message: String) : ImportState
    data object Done : ImportState
}

/** One-shot outcome of a received share: open the import dialog or tell the user there was no URL. */
sealed interface ShareEvent {
    data object NoUrl : ShareEvent
    data class OpenImport(val url: String) : ShareEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: RecipeRepository,
    private val prefs: UserPreferencesRepository,
    private val coverStore: CoverImageStore,
    private val importer: RecipeImporter,
    private val fetchHtml: suspend (String) -> String = { url -> httpFetchHtml(url) },
) : ViewModel() {

    private val _sortKey = MutableStateFlow(SortKey.NAME)
    val sortKey: StateFlow<SortKey> = _sortKey.asStateFlow()

    private val _importState = MutableStateFlow<ImportState>(ImportState.Idle)
    val importState: StateFlow<ImportState> = _importState.asStateFlow()

    private val _shareEvent = MutableStateFlow<ShareEvent?>(null)
    val shareEvent: StateFlow<ShareEvent?> = _shareEvent.asStateFlow()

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
        viewModelScope.launch {
            repository.delete(recipe).onSuccess { coverStore.delete(recipe.localCoverPath) }
        }
    }

    fun importFromUrl(url: String) {
        val trimmed = url.trim()
        if (trimmed.isBlank()) return
        _importState.value = ImportState.Running
        viewModelScope.launch {
            runCatching {
                val recipe = importer.parse(fetchHtml(trimmed), trimmed)
                val localCoverPath = runCatching {
                    val coverUrl = recipe.imageUrl ?: runCatching {
                        if (isInstagramUrl(trimmed)) {
                            val embedUrl = trimmed.substringBefore('?').trimEnd('/') + "/embed/"
                            extractEmbedCover(fetchHtml(embedUrl))
                        } else {
                            null
                        }
                    }.getOrNull()
                    coverUrl?.let { coverStore.save(it) }
                }.getOrNull()
                repository.insert(recipe.copy(localCoverPath = localCoverPath)).getOrThrow()
            }.fold(
                onSuccess = { _importState.value = ImportState.Done },
                onFailure = { e ->
                    _importState.value = ImportState.Failed(
                        if (e is ImportException) e.message ?: "Import failed." else "Failed to fetch recipe.",
                    )
                },
            )
        }
    }

    fun consumeImport() {
        _importState.value = ImportState.Idle
    }

    /** Routes a shared text payload into the existing import dialog flow. */
    fun onSharedText(text: String) {
        _shareEvent.value = extractUrlFromSharedText(text)
            ?.let { ShareEvent.OpenImport(it) }
            ?: ShareEvent.NoUrl
    }

    fun consumeShareEvent() {
        _shareEvent.value = null
    }
}
