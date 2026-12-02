package com.github.abelnightroad.ui.main

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import com.github.abelnightroad.data.db.SortKey
import com.github.abelnightroad.data.import.normalizeInstagramUrl
import com.github.abelnightroad.domain.Recipe
import com.github.abelnightroad.ui.RecipeCoverCard
import com.github.abelnightroad.R
import compose.icons.Octicons
import compose.icons.octicons.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: MainViewModel,
    bottomBar: @Composable () -> Unit,
    onAddRecipe: () -> Unit,
    onEditRecipe: (Recipe) -> Unit,
) {
    val recipes by viewModel.recipes.collectAsState()
    val sortKey by viewModel.sortKey.collectAsState()
    val prefs by viewModel.preferences.collectAsState()
    val context = LocalContext.current
    var pendingDelete by remember { mutableStateOf<Recipe?>(null) }
    var menuRecipe by remember { mutableStateOf<Recipe?>(null) }
    var fabMenu by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importUrl by remember { mutableStateOf("") }
    val importState by viewModel.importState.collectAsState()
    val shareEvent by viewModel.shareEvent.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val noUrlMessage = stringResource(R.string.shared_no_url)

    LaunchedEffect(shareEvent) {
        when (val event = shareEvent) {
            null -> Unit
            ShareEvent.NoUrl -> {
                viewModel.consumeShareEvent()
                snackbarHostState.showSnackbar(noUrlMessage)
            }
            is ShareEvent.OpenImport -> {
                viewModel.consumeShareEvent()
                importUrl = event.url
                showImportDialog = true
                val alreadyImported = recipes.any { it.sourceUrl == normalizeInstagramUrl(event.url) }
                if (!alreadyImported && importState == ImportState.Idle) {
                    viewModel.importFromUrl(event.url)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    SortToggle(sortKey, viewModel::setSortKey)
                    IconButton(onClick = viewModel::toggleDarkMode) {
                        Icon(
                            painterResource(if (prefs.isDarkMode) R.drawable.ic_sun else R.drawable.ic_moon),
                            contentDescription = stringResource(
                                if (prefs.isDarkMode) R.string.dark_mode_on else R.string.dark_mode_off,
                            ),
                            modifier = Modifier.size(22.dp),
                        )
                    }
                },
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            Box {
                FloatingActionButton(onClick = { fabMenu = true }) {
                    Icon(Octicons.Plus16, contentDescription = stringResource(R.string.add_recipe))
                }
                DropdownMenu(expanded = fabMenu, onDismissRequest = { fabMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.fab_manual)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_pencil), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            fabMenu = false
                            onAddRecipe()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.fab_import)) },
                        leadingIcon = { Icon(painterResource(R.drawable.ic_import), contentDescription = null, modifier = Modifier.size(18.dp)) },
                        onClick = {
                            fabMenu = false
                            importUrl = ""
                            showImportDialog = true
                        },
                    )
                }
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
                    Box {
                        RecipeCoverCard(
                            title = recipe.title,
                            imageUrl = recipe.imageUrl,
                            localCoverPath = recipe.localCoverPath,
                            cuisine = recipe.cuisine,
                            onClick = { onEditRecipe(recipe) },
                            onLongClick = { menuRecipe = recipe },
                        )
                        DropdownMenu(
                            expanded = menuRecipe == recipe,
                            onDismissRequest = { menuRecipe = null },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share)) },
                                leadingIcon = { Icon(painterResource(R.drawable.ic_send), contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuRecipe = null
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, recipe.title)
                                        putExtra(Intent.EXTRA_TEXT, recipe.toShareText())
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Share recipe"))
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.delete)) },
                                leadingIcon = { Icon(Octicons.Trash16, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    menuRecipe = null
                                    pendingDelete = recipe
                                },
                            )
                        }
                    }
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

    LaunchedEffect(importState) {
        if (importState == ImportState.Done) {
            showImportDialog = false
            viewModel.consumeImport()
        }
    }

    if (showImportDialog) {
        val alreadyImported = recipes.any { it.sourceUrl == normalizeInstagramUrl(importUrl) }
        val importError = (importState as? ImportState.Failed)?.message
        AlertDialog(
            onDismissRequest = {
                if (importState != ImportState.Running) {
                    showImportDialog = false
                    viewModel.consumeImport()
                }
            },
            title = { Text(stringResource(R.string.import_from_url)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = importUrl,
                        onValueChange = {
                            importUrl = it
                            if (importState != ImportState.Running) viewModel.consumeImport()
                        },
                        label = { Text(stringResource(R.string.import_url_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                    )
                    val message = if (alreadyImported) {
                        stringResource(R.string.already_imported)
                    } else {
                        importError
                    }
                    message?.let {
                        Text(
                            it,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.error,
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.importFromUrl(importUrl) },
                    enabled = importUrl.isNotBlank() && !alreadyImported && importState != ImportState.Running,
                ) {
                    Text(
                        if (importState == ImportState.Running) {
                            stringResource(R.string.importing)
                        } else {
                            stringResource(R.string.fab_import)
                        },
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImportDialog = false
                    viewModel.consumeImport()
                }) { Text(stringResource(R.string.cancel)) }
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
