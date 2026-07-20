package com.github.abelnightroad.ui.main

import android.content.Intent
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import compose.icons.Octicons
import compose.icons.octicons.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.domain.Recipe
import com.github.abelnightroad.ui.cuisineColor
import com.github.abelnightroad.R

private val COVER_SIZE = 160.dp

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    onAddRecipe: () -> Unit,
    onEditRecipe: (Recipe) -> Unit,
) {
    val recipes by viewModel.recipes.collectAsState()
    val sortKey by viewModel.sortKey.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<Recipe?>(null) }
    var menuRecipe by remember { mutableStateOf<Recipe?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    SortToggle(sortKey, viewModel::setSortKey)
                    IconButton(onClick = viewModel::toggleDarkMode) {
                        Icon(
                            if (prefs.isDarkMode) Octicons.Moon16 else Octicons.Sun16,
                            contentDescription = stringResource(
                                if (prefs.isDarkMode) R.string.dark_mode_on else R.string.dark_mode_off,
                            ),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(Octicons.Gear16, contentDescription = stringResource(R.string.settings), modifier = Modifier.size(22.dp))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddRecipe) {
                Icon(Octicons.Plus16, contentDescription = stringResource(R.string.add_recipe))
            }
        },
    ) { padding ->
        if (recipes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.empty_recipes))
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 88.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                items(recipes, key = { it.id }) { recipe ->
                    RecipeCard(
                        recipe = recipe,
                        onClick = { onEditRecipe(recipe) },
                        showMenu = menuRecipe == recipe,
                        onDismissMenu = { menuRecipe = null },
                        onLongClick = { menuRecipe = recipe },
                        onShare = {
                            menuRecipe = null
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, recipe.title)
                                putExtra(Intent.EXTRA_TEXT, recipe.toShareText())
                            }
                            context.startActivity(Intent.createChooser(intent, "Share recipe"))
                        },
                        onDelete = {
                            menuRecipe = null
                            pendingDelete = recipe
                        },
                    )
                }
            }
        }
    }

    pendingDelete?.let { recipe ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.delete_title)) },
            text = { Text(stringResource(R.string.delete_confirm, recipe.title)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(recipe)
                    pendingDelete = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

@Composable
private fun SortToggle(current: SortKey, onSelect: (SortKey) -> Unit) {
    Row {
        FilterChip(
            selected = current == SortKey.NAME,
            onClick = { onSelect(SortKey.NAME) },
            label = { Text(stringResource(R.string.sort_name)) },
            modifier = Modifier.padding(end = 4.dp),
        )
        FilterChip(
            selected = current == SortKey.CUISINE,
            onClick = { onSelect(SortKey.CUISINE) },
            label = { Text(stringResource(R.string.sort_cuisine)) },
        )
    }
}

@Composable
private fun RecipeCard(
    recipe: Recipe,
    onClick: () -> Unit,
    showMenu: Boolean,
    onDismissMenu: () -> Unit,
    onLongClick: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit,
) {
    Box {
        Card(
            modifier = Modifier.fillMaxWidth()
                .pointerInput(recipe.id) {
                    detectTapGestures(
                        onTap = { onClick() },
                        onLongPress = { onLongClick() },
                    )
                },
        ) {
            Column {
                if (recipe.imageUrl != null) {
                    AsyncImage(
                        model = recipe.imageUrl,
                        contentDescription = recipe.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(COVER_SIZE),
                    )
                }
                Column(modifier = Modifier.padding(12.dp)) {
                    Text(recipe.title, style = MaterialTheme.typography.titleMedium)
                    if (recipe.cuisine.isNotEmpty()) {
                        recipe.cuisine.forEach { tag ->
                            SuggestionChip(
                                onClick = { },
                                label = { Text(tag) },
                                colors = SuggestionChipDefaults.suggestionChipColors(
                                    containerColor = cuisineColor(tag),
                                    labelColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                modifier = Modifier.padding(top = 4.dp, end = 4.dp),
                            )
                        }
                    }
                }
            }
        }
        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = onDismissMenu,
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.share)) },
                leadingIcon = { Icon(Octicons.Share16, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = onShare,
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.delete)) },
                leadingIcon = { Icon(Octicons.Trash16, contentDescription = null, modifier = Modifier.size(18.dp)) },
                onClick = onDelete,
            )
        }
    }
}
