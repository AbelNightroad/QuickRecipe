package com.github.abelnightroad.ui.recipe

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import com.github.abelnightroad.ui.cuisineColor
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import compose.icons.Octicons
import compose.icons.octicons.*

private val COVER_SIZE = 160.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeScreen(
    viewModel: RecipeEditViewModel,
    onBack: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    var showImageUrlDialog by remember { mutableStateOf(false) }
    var imageUrlInput by remember { mutableStateOf(state.imageUrl ?: "") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (!state.isEditing) "New recipe" else if (state.readOnly) state.title else "Edit recipe") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.readOnly) {
                        IconButton(onClick = viewModel::startEditing) {
                            Icon(Octicons.Pencil16, contentDescription = "Edit", modifier = Modifier.size(22.dp))
                        }
                    } else {
                        IconButton(onClick = { viewModel.saveAndThen { onSaved() } }) {
                            Icon(Icons.Default.Check, contentDescription = "Save")
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.imageUrl != null) {
                if (state.readOnly) {
                    AsyncImage(
                        model = state.imageUrl,
                        contentDescription = state.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(COVER_SIZE),
                    )
                } else {
                    AsyncImage(
                        model = state.imageUrl,
                        contentDescription = state.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(COVER_SIZE)
                            .clickable { imageUrlInput = state.imageUrl ?: ""; showImageUrlDialog = true },
                    )
                }
            } else if (!state.readOnly) {
                Button(onClick = { imageUrlInput = ""; showImageUrlDialog = true }) {
                    Icon(Octicons.Image16, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Set cover image")
                }
            }

            if (state.readOnly) {
                if (state.cuisine.isNotBlank()) {
                    SuggestionChip(
                        onClick = { },
                        label = { Text(state.cuisine) },
                        colors = SuggestionChipDefaults.suggestionChipColors(
                            containerColor = cuisineColor(state.cuisine),
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                    )
                }
                if (state.sourceUrl.isNotBlank()) {
                    Text("Source: ${state.sourceUrl}", style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                }

                Section(title = "Ingredients") {
                    state.ingredientsText.lines().filter { it.isNotBlank() }.forEach {
                        Text("• $it")
                    }
                }

                Section(title = "Steps") {
                    state.stepsText.lines().filter { it.isNotBlank() }.forEachIndexed { i, step ->
                        Text("${i + 1}. $step")
                    }
                }

                if (state.notesText.isNotBlank()) {
                    Section(title = "Notes") {
                        Text(state.notesText)
                    }
                }
            } else {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text("Title") },
                    modifier = Modifier.fillMaxWidth(),
                    isError = state.error != null && state.title.isBlank(),
                )

                OutlinedTextField(
                    value = state.cuisine,
                    onValueChange = viewModel::onCuisineChange,
                    label = { Text("Cuisine") },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.sourceUrl,
                    onValueChange = viewModel::onSourceUrlChange,
                    label = { Text("Source URL (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                )

                Button(onClick = viewModel::importFromUrl, enabled = !state.importing) {
                    Text(if (state.importing) "Importing…" else "Import from URL")
                }

                OutlinedTextField(
                    value = state.ingredientsText,
                    onValueChange = viewModel::onIngredientsChange,
                    label = { Text("Ingredients (one per line)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                )

                OutlinedTextField(
                    value = state.stepsText,
                    onValueChange = viewModel::onStepsChange,
                    label = { Text("Steps (one per line)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                )

                OutlinedTextField(
                    value = state.notesText,
                    onValueChange = viewModel::onNotesChange,
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )

                state.error?.let {
                    Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error)
                }

                Button(onClick = { viewModel.saveAndThen { onSaved() } }) {
                    Text("Save")
                }
            }
        }
    }

    if (showImageUrlDialog) {
        AlertDialog(
            onDismissRequest = { showImageUrlDialog = false },
            title = { Text("Cover image URL") },
            text = {
                OutlinedTextField(
                    value = imageUrlInput,
                    onValueChange = { imageUrlInput = it },
                    label = { Text("Image URL") },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onImageUrlChange(imageUrlInput.trim())
                    showImageUrlDialog = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showImageUrlDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
        HorizontalDivider()
        Column(modifier = Modifier.padding(top = 8.dp)) {
            content()
        }
    }
}
