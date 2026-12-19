package com.syyily.app.ui.rules

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.syyily.app.R
import com.syyily.app.domain.rules.NotificationRule
import com.syyily.app.domain.rules.RuleAction
import com.syyily.app.ui.navigation.SyyIlyNavigationBar
import com.syyily.app.ui.navigation.TopLevelTab
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesDashboardScreen(
    viewModel: RulesViewModel,
    onCreateRule: () -> Unit,
    onEditRule: (String) -> Unit,
    onSelectTab: (TopLevelTab) -> Unit,
) {
    val rules by viewModel.rules.collectAsState()
    val unreadableRules by viewModel.unreadableRules.collectAsState()
    val soundNames by viewModel.soundNames.collectAsState()
    val defaultSoundName by viewModel.defaultSoundName.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val transferMessage by viewModel.transferMessage.collectAsState()
    val displayRules = remember { mutableStateListOf<NotificationRule>() }
    var ruleToDelete by remember { mutableStateOf<DeleteTarget?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        if (uri != null) viewModel.exportRules(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) viewModel.importRules(uri)
    }

    LaunchedEffect(Unit) { viewModel.refreshSoundNames() }
    LaunchedEffect(rules) {
        displayRules.clear()
        displayRules.addAll(rules)
    }
    LaunchedEffect(errorMessage) {
        if (errorMessage != null) {
            displayRules.clear()
            displayRules.addAll(rules)
        }
    }

    fun moveRule(index: Int, delta: Int) {
        val target = index + delta
        if (target !in displayRules.indices) return
        val moved = displayRules.removeAt(index)
        displayRules.add(target, moved)
        viewModel.reorder(displayRules.map(NotificationRule::id))
    }

    if (ruleToDelete != null) {
        AlertDialog(
            onDismissRequest = { ruleToDelete = null },
            title = { Text("Delete rule?") },
            text = { Text("“${ruleToDelete?.name}” will be permanently deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        ruleToDelete?.let { viewModel.delete(it.id) }
                        ruleToDelete = null
                    },
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { ruleToDelete = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Rules") },
                actions = {
                    var showTransferMenu by remember { mutableStateOf(false) }
                    TextButton(
                        onClick = onCreateRule,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) { Text("New rule") }
                    Box {
                        IconButton(
                            onClick = { showTransferMenu = true },
                            modifier = Modifier.semantics { contentDescription = "More options" },
                        ) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                        DropdownMenu(
                            expanded = showTransferMenu,
                            onDismissRequest = { showTransferMenu = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text("Export rules") },
                                enabled = rules.isNotEmpty(),
                                onClick = {
                                    showTransferMenu = false
                                    exportLauncher.launch("syyily-rules.json")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Import rules") },
                                onClick = {
                                    showTransferMenu = false
                                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                                },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            SyyIlyNavigationBar(selected = TopLevelTab.RULES, onSelect = onSelectTab)
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
        ) {
            Text(
                text = "Checked top to bottom. The first match wins.",
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            errorMessage?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            transferMessage?.let { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = message,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    TextButton(
                        onClick = viewModel::clearTransferMessage,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(stringResource(R.string.action_dismiss))
                    }
                }
            }

            if (displayRules.isEmpty() && unreadableRules.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("No rules yet", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Add a rule to decide which notifications it matches.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(
                        onClick = onCreateRule,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) { Text("New rule") }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    itemsIndexed(displayRules, key = { _, rule -> rule.id }) { index, rule ->
                        RuleDashboardCard(
                            rule = rule,
                            soundLabel = soundLabel(rule, soundNames, defaultSoundName),
                            position = index + 1,
                            canMoveUp = index > 0,
                            canMoveDown = index < displayRules.lastIndex,
                            onMoveUp = { moveRule(index, -1) },
                            onMoveDown = { moveRule(index, 1) },
                            onEdit = { onEditRule(rule.id) },
                            onDuplicate = { viewModel.duplicate(rule.id) },
                            onDelete = { ruleToDelete = DeleteTarget(rule.id, rule.name) },
                            onEnabledChange = { viewModel.setEnabled(rule.id, it) },
                        )
                    }
                    items(unreadableRules, key = { "unreadable-${it.id}" }) { rule ->
                        UnreadableRuleCard(
                            name = rule.name,
                            onDelete = { ruleToDelete = DeleteTarget(rule.id, rule.name) },
                        )
                    }
                }
            }
        }
    }
}

private data class DeleteTarget(val id: String, val name: String)

@Composable
private fun UnreadableRuleCard(name: String, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = "This rule can't be read. It is hidden and can only be deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            TextButton(onClick = onDelete) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun soundLabel(
    rule: NotificationRule,
    soundNames: Map<String, String>,
    defaultSoundName: String?,
): String {
    val reference = (rule.action as? RuleAction.PlaySound)?.soundReference
        ?: return defaultSoundName ?: "Default sound"
    return soundNames[reference] ?: "Loading…"
}

@Composable
private fun RuleDashboardCard(
    rule: NotificationRule,
    soundLabel: String,
    position: Int,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
) {
    var showMenu by remember { mutableStateOf(false) }
    Card(
        onClick = onEdit,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = position.toString(),
                modifier = Modifier.width(24.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(
                    text = rule.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (rule.enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                Text(
                    text = "Sound: $soundLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!rule.enabled) {
                    Text(
                        text = "Off",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column {
                IconButton(
                    onClick = onMoveUp,
                    enabled = canMoveUp,
                    modifier = Modifier.semantics { contentDescription = "Move rule up" },
                ) {
                    Text(text = "↑", style = MaterialTheme.typography.titleMedium)
                }
                IconButton(
                    onClick = onMoveDown,
                    enabled = canMoveDown,
                    modifier = Modifier.semantics { contentDescription = "Move rule down" },
                ) {
                    Text(text = "↓", style = MaterialTheme.typography.titleMedium)
                }
            }
            val enableSwitchLabel = stringResource(R.string.rules_enable_switch, rule.name)
            Switch(
                checked = rule.enabled,
                onCheckedChange = onEnabledChange,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .semantics { contentDescription = enableSwitchLabel },
            )
            Box {
                IconButton(
                    onClick = { showMenu = true },
                    modifier = Modifier.semantics { contentDescription = "More actions for ${rule.name}" },
                ) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        onClick = {
                            showMenu = false
                            onDuplicate()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            showMenu = false
                            onDelete()
                        },
                    )
                }
            }
        }
    }
}
