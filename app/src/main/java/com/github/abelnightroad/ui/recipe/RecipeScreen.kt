package com.github.abelnightroad.ui.recipe

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import com.github.abelnightroad.ui.coverModel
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import compose.icons.Octicons
import compose.icons.octicons.*
import com.github.abelnightroad.R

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
                title = { Text(if (!state.isEditing) stringResource(R.string.new_recipe) else if (state.readOnly) state.title else stringResource(R.string.edit_recipe)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    if (state.readOnly) {
                        IconButton(onClick = viewModel::startEditing) {
                            Icon(painterResource(R.drawable.ic_pencil), contentDescription = "Edit", modifier = Modifier.size(22.dp))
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
            val model = coverModel(state.localCoverPath, state.imageUrl)
            if (model != null) {
                if (state.readOnly) {
                    AsyncImage(
                        model = model,
                        contentDescription = state.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(COVER_SIZE),
                    )
                } else {
                    AsyncImage(
                        model = model,
                        contentDescription = state.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(COVER_SIZE)
                            .clickable { imageUrlInput = state.imageUrl ?: ""; showImageUrlDialog = true },
                    )
                }
            } else if (!state.readOnly) {
                Button(onClick = { imageUrlInput = ""; showImageUrlDialog = true }) {
                    Icon(Octicons.Image16, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.set_cover_image))
                }
            }

            if (state.readOnly) {
                if (state.cuisine.isNotBlank()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        state.cuisine.split(",").map { it.trim() }.filter { it.isNotBlank() }.forEach { tag ->
                            SuggestionChip(
                                onClick = { },
                                label = { Text(tag) },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = cuisineColor(tag),
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                ),
                            )
                        }
                    }
                }
                if (state.sourceUrl.isNotBlank()) {
                    val sourceLabel = stringResource(R.string.source_label, state.sourceUrl)
                    Text(
                        buildAnnotatedString {
                            withLink(LinkAnnotation.Url(state.sourceUrl)) { append(sourceLabel) }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        textDecoration = TextDecoration.Underline,
                    )
                }

                val prepLabel = stringResource(R.string.prep_time_label)
                val cookLabel = stringResource(R.string.cook_time_label)
                val yieldsLabel = stringResource(R.string.yields_label)
                val meta = listOfNotNull(
                    state.prepTime.takeIf { it.isNotBlank() }?.let { "$prepLabel: $it" },
                    state.cookTime.takeIf { it.isNotBlank() }?.let { "$cookLabel: $it" },
                    state.yields.takeIf { it.isNotBlank() }?.let { "$yieldsLabel: $it" },
                )
                if (meta.isNotEmpty()) {
                    Text(
                        meta.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Section(title = stringResource(R.string.ingredients_title)) {
                    state.ingredientsText.lines().filter { it.isNotBlank() }.forEach {
                        Text("• $it")
                    }
                }

                Section(title = stringResource(R.string.steps_title), modifier = Modifier.padding(top = 12.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.stepsText.lines().filter { it.isNotBlank() }.forEachIndexed { i, step ->
                            Text(
                                "${i + 1}. $step",
                                modifier = Modifier.padding(bottom = 4.dp),
                            )
                        }
                    }
                }

                if (state.notesText.isNotBlank()) {
                    Section(title = stringResource(R.string.notes_title), modifier = Modifier.padding(top = 12.dp)) {
                        Text(state.notesText)
                    }
                }
            } else {
                OutlinedTextField(
                    value = state.title,
                    onValueChange = viewModel::onTitleChange,
                    label = { Text(stringResource(R.string.title_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    isError = state.error != null && state.title.isBlank(),
                )

                OutlinedTextField(
                    value = state.cuisine,
                    onValueChange = viewModel::onCuisineChange,
                    label = { Text(stringResource(R.string.cuisine_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.yields,
                    onValueChange = viewModel::onYieldsChange,
                    label = { Text(stringResource(R.string.yields_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.prepTime,
                    onValueChange = viewModel::onPrepTimeChange,
                    label = { Text(stringResource(R.string.prep_time_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.cookTime,
                    onValueChange = viewModel::onCookTimeChange,
                    label = { Text(stringResource(R.string.cook_time_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                OutlinedTextField(
                    value = state.ingredientsText,
                    onValueChange = viewModel::onIngredientsChange,
                    label = { Text(stringResource(R.string.ingredients_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                )

                OutlinedTextField(
                    value = state.stepsText,
                    onValueChange = viewModel::onStepsChange,
                    label = { Text(stringResource(R.string.steps_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 4,
                )

                OutlinedTextField(
                    value = state.notesText,
                    onValueChange = viewModel::onNotesChange,
                    label = { Text(stringResource(R.string.notes_label)) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                )

                state.error?.let {
                    Text(it, color = androidx.compose.material3.MaterialTheme.colorScheme.error)
                }

                Button(onClick = { viewModel.saveAndThen { onSaved() } }, enabled = !state.isSaving) {
                    Text(if (state.isSaving) stringResource(R.string.saving) else stringResource(R.string.save))
                }
            }
        }
    }

    if (showImageUrlDialog) {
        AlertDialog(
            onDismissRequest = { showImageUrlDialog = false },
            title = { Text(stringResource(R.string.cover_image_url)) },
            text = {
                OutlinedTextField(
                    value = imageUrlInput,
                    onValueChange = { imageUrlInput = it },
                    label = { Text(stringResource(R.string.image_url_label)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.onImageUrlChange(imageUrlInput.trim())
                    showImageUrlDialog = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showImageUrlDialog = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun Section(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(title, style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
        HorizontalDivider()
        Column(modifier = Modifier.padding(top = 8.dp)) {
            content()
        }
    }
}
