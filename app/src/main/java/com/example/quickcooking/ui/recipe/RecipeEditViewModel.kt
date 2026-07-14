package com.example.quickcooking.ui.recipe

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.quickcooking.data.import.ImportException
import com.example.quickcooking.data.import.RecipeImporter
import com.example.quickcooking.data.repository.RecipeRepository
import com.example.quickcooking.domain.Cuisine
import com.example.quickcooking.domain.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RecipeEditState(
    val id: Long = 0,
    val title: String = "",
    val ingredientsText: String = "",
    val stepsText: String = "",
    val cuisine: Cuisine = Cuisine.OTHER,
    val sourceUrl: String = "",
    val isEditing: Boolean = false,
    val error: String? = null,
    val importing: Boolean = false,
)

class RecipeEditViewModel(
    private val repository: RecipeRepository,
    private val importer: RecipeImporter,
    private val fetchHtml: suspend (String) -> String = { url ->
        withContext(Dispatchers.IO) {
            java.net.URL(url).readText()
        }
    },
) : ViewModel() {

    private val _state = MutableStateFlow(RecipeEditState())
    val state: StateFlow<RecipeEditState> = _state.asStateFlow()

    fun load(recipe: Recipe) {
        _state.value = RecipeEditState(
            id = recipe.id,
            title = recipe.title,
            ingredientsText = recipe.ingredients.joinToString("\n"),
            stepsText = recipe.steps.joinToString("\n"),
            cuisine = recipe.cuisine,
            sourceUrl = recipe.sourceUrl ?: "",
            isEditing = true,
        )
    }

    fun onTitleChange(value: String) = _state.update { it.copy(title = value) }
    fun onIngredientsChange(value: String) = _state.update { it.copy(ingredientsText = value) }
    fun onStepsChange(value: String) = _state.update { it.copy(stepsText = value) }
    fun onCuisineChange(value: Cuisine) = _state.update { it.copy(cuisine = value) }
    fun onSourceUrlChange(value: String) = _state.update { it.copy(sourceUrl = value) }

    fun importFromUrl() {
        val url = _state.value.sourceUrl
        if (url.isBlank()) {
            _state.update { it.copy(error = "Enter a URL to import from.") }
            return
        }
        _state.update { it.copy(importing = true, error = null) }
        viewModelScope.launch {
            runCatching {
                val html = fetchHtml(url)
                importer.parse(html, url)
            }.onSuccess { recipe ->
                _state.update {
                    it.copy(
                        importing = false,
                        title = recipe.title,
                        ingredientsText = recipe.ingredients.joinToString("\n"),
                        stepsText = recipe.steps.joinToString("\n"),
                        cuisine = recipe.cuisine,
                    )
                }
            }.onFailure { e ->
                val message = if (e is ImportException) e.message else "Failed to fetch recipe."
                _state.update { it.copy(importing = false, error = message) }
            }
        }
    }

    suspend fun save(): Result<Long> {
        val s = _state.value
        val recipe = Recipe(
            id = s.id,
            title = s.title,
            ingredients = s.ingredientsText.lines().map { it.trim() }.filter { it.isNotBlank() },
            steps = s.stepsText.lines().map { it.trim() }.filter { it.isNotBlank() },
            cuisine = s.cuisine,
            sourceUrl = s.sourceUrl.takeIf { it.isNotBlank() },
        )
        val result = if (s.isEditing) {
            repository.update(recipe).map { recipe.id }
        } else {
            repository.insert(recipe)
        }
        result.onFailure { _state.update { it.copy(error = it.error ?: "Invalid recipe.") } }
        return result
    }

    fun saveAndThen(onSaved: () -> Unit) {
        viewModelScope.launch {
            if (save().isSuccess) onSaved()
        }
    }
}
