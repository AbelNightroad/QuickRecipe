package com.github.abelnightroad.ui.settings

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.github.abelnightroad.R
import com.github.abelnightroad.theme.availableThemes
import com.github.abelnightroad.ui.update.UpdateState
import com.github.abelnightroad.ui.update.UpdateViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    updateViewModel: UpdateViewModel,
    bottomBar: @Composable () -> Unit,
) {
    val prefs by viewModel.preferences.collectAsState()
    val importResult by viewModel.importResult.collectAsState()
    val exportedFile by viewModel.exportedFile.collectAsState()
    val updateState by updateViewModel.state.collectAsState()
    val context = LocalContext.current
    var themeExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(updateState) {
        if (updateState == UpdateState.UpToDate) {
            Toast.makeText(context, context.getString(R.string.update_uptodate), Toast.LENGTH_SHORT).show()
            updateViewModel.clearUpToDate()
        }
    }

    LaunchedEffect(importResult) {
        val success = importResult ?: return@LaunchedEffect
        Toast.makeText(
            context,
            if (success) context.getString(R.string.import_success) else context.getString(R.string.import_failed),
            Toast.LENGTH_SHORT,
        ).show()
        viewModel.clearImportResult()
    }

    LaunchedEffect(exportedFile) {
        val file = exportedFile ?: return@LaunchedEffect
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export backup"))
        viewModel.clearExportedFile()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings)) },
            )
        },
        bottomBar = bottomBar,
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxWidth().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.appearance), style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    ThemeDropdown(
                        selected = prefs.themeName,
                        expanded = themeExpanded,
                        onExpandedChange = { themeExpanded = it },
                        onSelect = viewModel::setTheme,
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(stringResource(R.string.backup), style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    val filePicker = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.GetContent(),
                        onResult = { uri ->
                            uri ?: return@rememberLauncherForActivityResult
                            val text = context.contentResolver.openInputStream(uri)
                                ?.bufferedReader().use { it?.readText() } ?: return@rememberLauncherForActivityResult
                            viewModel.importBackup(text)
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Button(
                            onClick = { viewModel.exportBackup() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.export))
                        }
                        Button(
                            onClick = { filePicker.launch("application/json") },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.import_backup))
                        }
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.about), style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.about_description))
                    Text(stringResource(R.string.about_import_hint))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.version, stringResource(R.string.app_version)),
                            style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f),
                        )
                        if (updateState == UpdateState.Checking) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                Text(stringResource(R.string.update_checking), style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                            }
                        } else {
                            TextButton(onClick = { updateViewModel.checkForUpdates(force = true) }) {
                                Text(stringResource(R.string.check_updates))
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeDropdown(
    selected: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
) {
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = onExpandedChange,
    ) {
        OutlinedTextField(
            value = selected,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.theme_label)) },
            modifier = Modifier.fillMaxWidth().menuAnchor(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { onExpandedChange(false) }) {
            availableThemes.forEach { theme ->
                DropdownMenuItem(
                    text = { Text(theme.name) },
                    onClick = {
                        onSelect(theme.name)
                        onExpandedChange(false)
                    },
                )
            }
        }
    }
}
