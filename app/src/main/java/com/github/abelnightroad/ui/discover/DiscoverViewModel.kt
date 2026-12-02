package com.github.abelnightroad.ui.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.data.discover.DiscoverSource
import com.github.abelnightroad.data.discover.DiscoveredRecipe
import com.github.abelnightroad.data.image.CoverImageStore
import com.github.abelnightroad.data.import.RecipeImporter
import com.github.abelnightroad.data.net.fetchHtml as httpFetchHtml
import com.github.abelnightroad.data.repository.RecipeRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class DiscoverState(
    val loading: Boolean = false,
    val items: List<DiscoveredRecipe> = emptyList(),
    val error: String? = null,
    val saveError: String? = null,
    val savingUrls: Set<String> = emptySet(),
    val savedSourceUrls: Set<String> = emptySet(),
    val sourcesConfigured: Boolean = true,
)

class DiscoverViewModel(
    private val repository: RecipeRepository,
    private val importer: RecipeImporter,
    private val coverStore: CoverImageStore,
    private val sources: List<DiscoverSource>,
    private val fetchHtml: suspend (String) -> String = { url -> httpFetchHtml(url) },
    private val random: Random = Random.Default,
) : ViewModel() {

    private val _state = MutableStateFlow(DiscoverState(sourcesConfigured = sources.isNotEmpty()))

    val state: StateFlow<DiscoverState> =
        combine(_state, repository.recipes(SortKey.NAME)) { state, recipes ->
            state.copy(savedSourceUrls = recipes.mapNotNull { it.sourceUrl }.toSet())
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            DiscoverState(sourcesConfigured = sources.isNotEmpty()),
        )

    init {
        if (sources.isNotEmpty()) refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { fetchAll() }.fold(
                onSuccess = { items -> _state.update { it.copy(loading = false, items = items) } },
                onFailure = { e ->
                    _state.update { it.copy(loading = false, error = e.message ?: "Failed to load recipes.") }
                },
            )
        }
    }

    /** Sources load in parallel; a failing site is skipped unless every site fails. */
    private suspend fun fetchAll(): List<DiscoveredRecipe> = coroutineScope {
        if (sources.isEmpty()) return@coroutineScope emptyList()
        val results = sources.map { source ->
            async { runCatching { source.fetch() } }
        }.awaitAll()
        val successes = results.mapNotNull { it.getOrNull() }
        if (successes.isEmpty()) throw results.firstNotNullOf { it.exceptionOrNull() }
        successes.flatten().distinctBy { it.sourceUrl }.shuffled(random)
    }

    fun save(item: DiscoveredRecipe) {
        if (item.sourceUrl in state.value.savedSourceUrls || item.sourceUrl in _state.value.savingUrls) return
        viewModelScope.launch {
            _state.update { it.copy(savingUrls = it.savingUrls + item.sourceUrl) }
            runCatching {
                val recipe = importer.parse(fetchHtml(item.sourceUrl), item.sourceUrl)
                    .let { if (it.imageUrl.isNullOrBlank()) it.copy(imageUrl = item.imageUrl) else it }
                val localCoverPath = recipe.imageUrl?.let { coverStore.save(it) }
                repository.insert(recipe.copy(localCoverPath = localCoverPath)).getOrThrow()
            }.onFailure { e ->
                _state.update { it.copy(saveError = e.message ?: "Failed to save recipe.") }
            }
            _state.update { it.copy(savingUrls = it.savingUrls - item.sourceUrl) }
        }
    }

    fun clearSaveError() {
        _state.update { it.copy(saveError = null) }
    }
}
