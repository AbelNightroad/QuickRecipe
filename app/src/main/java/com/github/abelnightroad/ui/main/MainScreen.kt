package com.github.abelnightroad.ui.main

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import compose.icons.FontAwesomeIcons
import compose.icons.fontawesomeicons.Solid
import compose.icons.fontawesomeicons.solid.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.domain.Recipe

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
    var pendingDelete by remember { mutableStateOf<Recipe?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("QuickCooking") },
                actions = {
                    SortToggle(sortKey, viewModel::setSortKey)
                    IconButton(onClick = viewModel::toggleDarkMode) {
                        Text(if (prefs.isDarkMode) "☀" else "☾")
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(FontAwesomeIcons.Solid.Cog, contentDescription = "Settings", modifier = Modifier.size(22.dp))
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddRecipe) {
                Icon(FontAwesomeIcons.Solid.Plus, contentDescription = "Add recipe")
            }
        },
    ) { padding ->
        if (recipes.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Text("No recipes yet. Tap + to add one.")
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                items(recipes, key = { it.id }) { recipe ->
                    RecipeCard(
                        recipe = recipe,
                        onClick = { onEditRecipe(recipe) },
                        onDelete = { pendingDelete = recipe },
                    )
                }
            }
        }
    }

    pendingDelete?.let { recipe ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete recipe?") },
            text = { Text("\"${recipe.title}\" will be removed.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(recipe)
                    pendingDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel") }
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
            label = { Text("Name") },
            modifier = Modifier.padding(end = 4.dp),
        )
        FilterChip(
            selected = current == SortKey.CUISINE,
            onClick = { onSelect(SortKey.CUISINE) },
            label = { Text("Cuisine") },
        )
    }
}

@Composable
private fun RecipeCard(
    recipe: Recipe,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        if (recipe.imageUrl != null) {
            AsyncImage(
                model = recipe.imageUrl,
                contentDescription = recipe.title,
                modifier = Modifier.fillMaxWidth().height(120.dp),
            )
        }
        Column(modifier = Modifier.padding(12.dp)) {
            Text(recipe.title, style = MaterialTheme.typography.titleMedium)
            Text(recipe.cuisine.displayName, style = MaterialTheme.typography.bodySmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                IconButton(onClick = onDelete) {
                    Icon(FontAwesomeIcons.Solid.TrashAlt, contentDescription = "Delete", modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}
