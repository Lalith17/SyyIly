package com.syyily.app.ui.sound

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.syyily.app.R
import com.syyily.app.data.sound.SoundLibraryEntry
import com.syyily.app.ui.navigation.SyyIlyNavigationBar
import com.syyily.app.ui.navigation.TopLevelTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SoundLibraryScreen(
    onSelectTab: (TopLevelTab) -> Unit,
    viewModel: SoundLibraryViewModel,
) {
    val state by viewModel.uiState.collectAsState()
    val pickNewFile = rememberSoundFilePicker(onPicked = viewModel::pickFile)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.sound_library_title)) },
            )
        },
        bottomBar = {
            SyyIlyNavigationBar(selected = TopLevelTab.HOME, onSelect = onSelectTab)
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                ),
                shape = RoundedCornerShape(16.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        stringResource(R.string.sound_library_default_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = state.defaultEntry?.name ?: stringResource(R.string.sound_library_none),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (state.defaultEntry != null) {
                            TextButton(
                                onClick = viewModel::clearDefault,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) { Text(stringResource(R.string.action_clear)) }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.sound_library_picked),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                )
                Button(
                    onClick = pickNewFile,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text(stringResource(R.string.sound_library_pick_file)) }
            }
            if (state.entries.isEmpty()) {
                Text(
                    text = stringResource(R.string.sound_library_picked_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            state.entries.forEach { entry ->
                LibraryRow(
                    entry = entry,
                    isDefault = entry == state.defaultEntry,
                    isPlaying = state.previewingReference == entry.reference,
                    onPreview = { viewModel.preview(entry) },
                    onSetDefault = { viewModel.setDefault(entry) },
                )
            }

            Text(
                text = stringResource(R.string.sound_library_builtin),
                style = MaterialTheme.typography.titleMedium,
            )
            state.bundledEntries.forEach { entry ->
                LibraryRow(
                    entry = entry,
                    isDefault = entry == state.defaultEntry,
                    isPlaying = state.previewingReference == entry.reference,
                    onPreview = { viewModel.preview(entry) },
                    onSetDefault = { viewModel.setDefault(entry) },
                )
            }

            state.message?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun LibraryRow(
    entry: SoundLibraryEntry,
    isDefault: Boolean,
    isPlaying: Boolean,
    onPreview: () -> Unit,
    onSetDefault: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = entry.name,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
        )
        TextButton(
            onClick = onPreview,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text(stringResource(if (isPlaying) R.string.action_stop else R.string.action_preview))
        }
        if (isDefault) {
            Text(
                text = stringResource(R.string.sound_library_default_badge),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp),
            )
        } else {
            TextButton(
                onClick = onSetDefault,
                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
            ) { Text(stringResource(R.string.sound_library_set_default)) }
        }
    }
}
