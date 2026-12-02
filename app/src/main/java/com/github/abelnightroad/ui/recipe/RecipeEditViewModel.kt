package com.github.abelnightroad.ui.recipe

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.github.abelnightroad.data.image.CoverImageStore
import com.github.abelnightroad.data.repository.RecipeRepository
import com.github.abelnightroad.domain.Recipe
import com.github.abelnightroad.domain.toCuisineList
import com.github.abelnightroad.domain.toTitleCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RecipeEditState(
    val id: Long = 0,
    val title: String = "",
    val ingredientsText: String = "",
    val stepsText: String = "",
    val cuisine: String = "",
    val notesText: String = "",
    val yields: String = "",
    val prepTime: String = "",
    val cookTime: String = "",
    val sourceUrl: String = "",
    val imageUrl: String? = null,
    val localCoverPath: String? = null,
    val originalImageUrl: String? = null,
    val isEditing: Boolean = false,
    val readOnly: Boolean = false,
    val error: String? = null,
    val isSaving: Boolean = false,
)

class RecipeEditViewModel(
    private val application: Application,
    private val repository: RecipeRepository,
    private val coverStore: CoverImageStore,
) : ViewModel() {

    private val _state = MutableStateFlow(RecipeEditState())
    val state: StateFlow<RecipeEditState> = _state.asStateFlow()

    fun open(recipe: Recipe?) {
        if (recipe == null) {
            _state.value = RecipeEditState()
        } else {
            applyRecipe(recipe)
        }
    }

    fun open(recipeId: Long?) {
        if (recipeId == null) {
            _state.value = RecipeEditState()
            return
        }
        viewModelScope.launch {
            repository.getById(recipeId).collect { full ->
                full?.let { applyRecipe(it) }
            }
        }
    }

    private fun applyRecipe(recipe: Recipe) {
        _state.value = RecipeEditState(
            id = recipe.id,
            title = recipe.title,
            ingredientsText = recipe.ingredients.joinToString("\n"),
            stepsText = recipe.steps.joinToString("\n"),
            cuisine = recipe.cuisine.joinToString(", "),
            notesText = recipe.notes,
            yields = recipe.yields,
            prepTime = recipe.prepTime,
            cookTime = recipe.cookTime,
            sourceUrl = recipe.sourceUrl ?: "",
            imageUrl = recipe.imageUrl,
            localCoverPath = recipe.localCoverPath,
            originalImageUrl = recipe.imageUrl,
            isEditing = true,
            readOnly = true,
        )
    }

    fun startEditing() {
        _state.update { it.copy(readOnly = false) }
    }

    fun onTitleChange(value: String) = _state.update { it.copy(title = value) }
    fun onIngredientsChange(value: String) = _state.update { it.copy(ingredientsText = value) }
    fun onStepsChange(value: String) = _state.update { it.copy(stepsText = value) }
    fun onCuisineChange(value: String) = _state.update { it.copy(cuisine = value.toTitleCase()) }
    fun onNotesChange(value: String) = _state.update { it.copy(notesText = value) }
    fun onYieldsChange(value: String) = _state.update { it.copy(yields = value) }
    fun onPrepTimeChange(value: String) = _state.update { it.copy(prepTime = value) }
    fun onCookTimeChange(value: String) = _state.update { it.copy(cookTime = value) }
    fun onImageUrlChange(value: String) = _state.update { it.copy(imageUrl = value.ifBlank { null }) }

    suspend fun save(): Result<Long> {
        val s = _state.value
        _state.update { it.copy(isSaving = true, error = null) }
        val imageUrl = s.imageUrl?.takeIf { it.isNotBlank() }
        val localCoverPath = when {
            imageUrl == null -> null
            imageUrl == s.originalImageUrl && s.localCoverPath != null -> s.localCoverPath
            else -> coverStore.save(imageUrl)
        }
        val stalePath = s.localCoverPath?.takeIf { it != localCoverPath }
        val recipe = Recipe(
            id = s.id,
            title = s.title,
            ingredients = s.ingredientsText.lines().map { it.trim() }.filter { it.isNotBlank() },
            steps = s.stepsText.lines().map { it.trim() }.filter { it.isNotBlank() },
            cuisine = s.cuisine.toCuisineList(),
            notes = s.notesText.trim(),
            yields = s.yields.trim(),
            prepTime = s.prepTime.trim(),
            cookTime = s.cookTime.trim(),
            sourceUrl = s.sourceUrl.takeIf { it.isNotBlank() },
            imageUrl = imageUrl,
            localCoverPath = localCoverPath,
        )
        val result = if (s.isEditing) {
            repository.update(recipe).map { recipe.id }
        } else {
            repository.insert(recipe)
        }
        when {
            result.isFailure && localCoverPath != null && localCoverPath != s.localCoverPath ->
                coverStore.delete(localCoverPath)
            result.isSuccess && stalePath != null -> coverStore.delete(stalePath)
        }
        _state.update {
            it.copy(
                isSaving = false,
                error = if (result.isFailure) it.error ?: "Invalid recipe." else null,
                cuisine = recipe.cuisine.joinToString(", "),
                yields = recipe.yields,
                prepTime = recipe.prepTime,
                cookTime = recipe.cookTime,
                localCoverPath = if (result.isSuccess) localCoverPath else it.localCoverPath,
                originalImageUrl = if (result.isSuccess) imageUrl else it.originalImageUrl,
            )
        }
        return result
    }

    fun saveAndThen(onSaved: () -> Unit) {
        viewModelScope.launch {
            if (save().isSuccess) onSaved()
        }
    }
}
