package com.github.abelnightroad.ui.update

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.github.abelnightroad.R

/** Update prompt shown above whatever screen is open (plan G5). */
@Composable
fun UpdateDialog(viewModel: UpdateViewModel) {
    val state by viewModel.state.collectAsState()
    when (val current = state) {
        is UpdateState.Available -> AlertDialog(
            onDismissRequest = { viewModel.dismiss() },
            title = { Text(stringResource(R.string.update_title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.update_message, current.version))
                    if (current.notes.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(current.notes, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.downloadAndInstall() }) {
                    Text(stringResource(R.string.update_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismiss() }) {
                    Text(stringResource(R.string.update_dismiss))
                }
            },
        )

        UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(R.string.update_title)) },
            text = { Text(stringResource(R.string.update_downloading)) },
            confirmButton = {},
        )

        else -> Unit
    }
}
