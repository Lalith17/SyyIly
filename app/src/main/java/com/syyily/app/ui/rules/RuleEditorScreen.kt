package com.syyily.app.ui.rules

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.syyily.app.R
import com.syyily.app.domain.rules.AllOfCondition
import com.syyily.app.domain.rules.AnyOfCondition
import com.syyily.app.domain.rules.CategoryMatchCondition
import com.syyily.app.domain.rules.CountMatchCondition
import com.syyily.app.domain.rules.CountUnit
import com.syyily.app.domain.rules.NotificationField
import com.syyily.app.domain.rules.NotificationRuleCondition
import com.syyily.app.domain.rules.NumericComparison
import com.syyily.app.domain.rules.TextMatchCondition
import com.syyily.app.domain.rules.TextOperator
import com.syyily.app.domain.rules.TimeWindowCondition
import com.syyily.app.ui.navigation.SyyIlyNavigationBar
import com.syyily.app.ui.navigation.TopLevelTab
import com.syyily.app.ui.sound.rememberSoundFilePicker

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditorScreen(
    ruleId: String?,
    viewModel: RuleEditorViewModel,
    onBack: () -> Unit,
    onSelectTab: (TopLevelTab) -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val chooseNewSound = rememberSoundFilePicker(onPicked = viewModel::pickNewSound)
    var showDiscardDialog by remember { mutableStateOf(false) }
    var pendingTab by remember { mutableStateOf<TopLevelTab?>(null) }

    fun requestLeave(tab: TopLevelTab? = null) {
        if (state.hasUnsavedChanges) {
            pendingTab = tab
            showDiscardDialog = true
        } else {
            viewModel.stopPreview()
            if (tab != null) onSelectTab(tab) else onBack()
        }
    }

    BackHandler(enabled = state.hasUnsavedChanges) {
        requestLeave()
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = {
                showDiscardDialog = false
                pendingTab = null
            },
            title = { Text(stringResource(R.string.editor_discard_title)) },
            text = { Text(stringResource(R.string.editor_discard_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val tab = pendingTab
                        showDiscardDialog = false
                        pendingTab = null
                        viewModel.stopPreview()
                        if (tab != null) onSelectTab(tab) else onBack()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text(stringResource(R.string.editor_discard_confirm)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDiscardDialog = false
                        pendingTab = null
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text(stringResource(R.string.editor_keep_editing)) }
            },
        )
    }

    fun chooseSound() {
        if (state.soundLibraryEntries.isEmpty()) {
            chooseNewSound()
        } else {
            viewModel.openSoundLibrary()
        }
    }

    if (state.showSoundLibrary) {
        AlertDialog(
            onDismissRequest = viewModel::closeSoundLibrary,
            title = { Text(stringResource(R.string.editor_choose_sound_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    state.soundLibraryEntries.forEach { entry ->
                        TextButton(
                            onClick = { viewModel.chooseLibrarySound(entry) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(entry.name, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.closeSoundLibrary()
                        chooseNewSound()
                    },
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text(stringResource(R.string.editor_pick_new_file)) }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::closeSoundLibrary,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    LaunchedEffect(ruleId) {
        viewModel.load(ruleId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (ruleId == null) R.string.editor_new_rule else R.string.editor_edit_rule))
                },
                actions = {
                    TextButton(
                        onClick = {
                            viewModel.save {
                                viewModel.stopPreview()
                                onBack()
                            }
                        },
                        enabled = !state.saving,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text(stringResource(if (state.saving) R.string.action_saving else R.string.action_save))
                    }
                },
            )
        },
        bottomBar = {
            SyyIlyNavigationBar(selected = TopLevelTab.RULES, onSelect = { requestLeave(it) })
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::updateName,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Rule name") },
                singleLine = true,
            )
            Text(
                text = "Conditions",
                style = MaterialTheme.typography.titleLarge,
            )
            ConditionNodeEditor(
                condition = state.condition,
                path = emptyList(),
                onUpdate = { viewModel.updateCondition(emptyList(), it) },
                onRemove = null,
                viewModel = viewModel,
            )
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
                    Text("Sound", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = state.soundName
                            ?: when {
                                state.soundReference == null && state.defaultSoundReference != null ->
                                    "Uses the default sound."
                                state.soundReference == null -> "No custom sound selected."
                                state.soundNameLoading -> "Checking selected sound..."
                                else -> "Selected sound is unavailable."
                            },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = ::chooseSound,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text(if (state.soundReference == null) "Choose sound" else "Change")
                        }
                        if (state.soundReference != null) {
                            OutlinedButton(
                                onClick = if (state.previewPlaying) {
                                    viewModel::stopPreview
                                } else {
                                    viewModel::previewSound
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text(if (state.previewPlaying) "Stop" else "Preview")
                            }
                            TextButton(
                                onClick = viewModel::removeSound,
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) { Text("Remove") }
                        }
                    }
                    state.soundNotice?.let { notice ->
                        Text(
                            text = notice,
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
            state.errorMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ConditionNodeEditor(
    condition: NotificationRuleCondition,
    path: List<Int>,
    onUpdate: (NotificationRuleCondition) -> Unit,
    onRemove: (() -> Unit)?,
    viewModel: RuleEditorViewModel,
) {
    when (condition) {
        is AllOfCondition -> ConditionGroupEditor(
            title = "Match all (AND)",
            conditions = condition.conditions,
            path = path,
            onUpdate = { onUpdate(condition.copy(conditions = it)) },
            onToggle = { onUpdate(AnyOfCondition(condition.conditions)) },
            onRemove = onRemove,
            viewModel = viewModel,
        )
        is AnyOfCondition -> ConditionGroupEditor(
            title = "Match any (OR)",
            conditions = condition.conditions,
            path = path,
            onUpdate = { onUpdate(condition.copy(conditions = it)) },
            onToggle = { onUpdate(AllOfCondition(condition.conditions)) },
            onRemove = onRemove,
            viewModel = viewModel,
        )
        is TextMatchCondition -> TextConditionEditor(
            condition = condition,
            onUpdate = onUpdate,
            onRemove = onRemove,
        )
        is CountMatchCondition -> CountConditionEditor(
            condition = condition,
            onUpdate = onUpdate,
            onRemove = onRemove,
        )
        is CategoryMatchCondition -> CategoryConditionEditor(
            condition = condition,
            onUpdate = onUpdate,
            onRemove = onRemove,
        )
        is TimeWindowCondition -> TimeWindowConditionEditor(
            condition = condition,
            onUpdate = onUpdate,
            onRemove = onRemove,
        )
    }
}

@Composable
private fun ConditionGroupEditor(
    title: String,
    conditions: List<NotificationRuleCondition>,
    path: List<Int>,
    onUpdate: (List<NotificationRuleCondition>) -> Unit,
    onToggle: () -> Unit,
    onRemove: (() -> Unit)?,
    viewModel: RuleEditorViewModel,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                TextButton(
                    onClick = onToggle,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                ) { Text(stringResource(R.string.editor_switch_and_or)) }
                if (onRemove != null) {
                    TextButton(
                        onClick = onRemove,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) { Text(stringResource(R.string.action_remove)) }
                }
            }
            conditions.forEachIndexed { index, child ->
                ConditionNodeEditor(
                    condition = child,
                    path = path + index,
                    onUpdate = { updated ->
                        onUpdate(conditions.mapIndexed { childIndex, current ->
                            if (childIndex == index) updated else current
                        })
                    },
                    onRemove = {
                        onUpdate(conditions.filterIndexed { childIndex, _ -> childIndex != index })
                    },
                    viewModel = viewModel,
                )
            }
            if (conditions.isEmpty()) {
                Text(
                    "Add at least one condition to this group.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            AddConditionMenu(
                onAddText = { viewModel.addTextCondition(path) },
                onAddCount = { viewModel.addCountCondition(path) },
                onAddCategory = { viewModel.addCategoryCondition(path) },
                onAddTimeWindow = { viewModel.addTimeWindowCondition(path) },
                onAddAnd = { viewModel.addGroup(path, useAnd = true) },
                onAddOr = { viewModel.addGroup(path, useAnd = false) },
            )
        }
    }
}

@Composable
private fun AddConditionMenu(
    onAddText: () -> Unit,
    onAddCount: () -> Unit,
    onAddCategory: () -> Unit,
    onAddTimeWindow: () -> Unit,
    onAddAnd: () -> Unit,
    onAddOr: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) { Text(stringResource(R.string.editor_add_condition_or_group)) }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Text condition") },
                onClick = { expanded = false; onAddText() },
            )
            DropdownMenuItem(
                text = { Text("Word/character count") },
                onClick = { expanded = false; onAddCount() },
            )
            DropdownMenuItem(
                text = { Text("Notification category") },
                onClick = { expanded = false; onAddCategory() },
            )
            DropdownMenuItem(
                text = { Text("Time window") },
                onClick = { expanded = false; onAddTimeWindow() },
            )
            DropdownMenuItem(
                text = { Text("AND group") },
                onClick = { expanded = false; onAddAnd() },
            )
            DropdownMenuItem(
                text = { Text("OR group") },
                onClick = { expanded = false; onAddOr() },
            )
        }
    }
}

@Composable
private fun TextConditionEditor(
    condition: TextMatchCondition,
    onUpdate: (NotificationRuleCondition) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.editor_text_condition),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (onRemove != null) {
                    TextButton(
                        onClick = onRemove,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) { Text(stringResource(R.string.action_remove)) }
                }
            }
            EnumChoice(
                label = "Field",
                selected = condition.field,
                options = NotificationField.entries,
                labelOf = ::fieldLabel,
                onSelected = { onUpdate(condition.copy(field = it)) },
            )
            EnumChoice(
                label = "Operator",
                selected = condition.operator,
                options = TextOperator.entries,
                labelOf = ::operatorLabel,
                onSelected = { onUpdate(condition.copy(operator = it)) },
            )
            OutlinedTextField(
                value = condition.expected,
                onValueChange = { onUpdate(condition.copy(expected = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(if (condition.operator == TextOperator.REGEX) "Regular expression" else "Text to match") },
                singleLine = true,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.editor_case_sensitive))
                Spacer(modifier = Modifier.weight(1f))
                val caseSensitiveLabel = stringResource(R.string.editor_case_sensitive_switch)
                Switch(
                    checked = !condition.ignoreCase,
                    onCheckedChange = { onUpdate(condition.copy(ignoreCase = !it)) },
                    modifier = Modifier.semantics { contentDescription = caseSensitiveLabel },
                )
            }
        }
    }
}

@Composable
private fun CountConditionEditor(
    condition: CountMatchCondition,
    onUpdate: (NotificationRuleCondition) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.editor_count_condition),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (onRemove != null) {
                    TextButton(
                        onClick = onRemove,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) { Text(stringResource(R.string.action_remove)) }
                }
            }
            EnumChoice("Field", condition.field, NotificationField.entries, ::fieldLabel) {
                onUpdate(condition.copy(field = it))
            }
            EnumChoice("Count", condition.unit, CountUnit.entries, ::countUnitLabel) {
                onUpdate(condition.copy(unit = it))
            }
            EnumChoice(
                "Comparison",
                condition.comparison,
                NumericComparison.entries,
                ::comparisonLabel,
            ) {
                onUpdate(condition.copy(comparison = it))
            }
            OutlinedTextField(
                value = if (condition.expected < 0) "" else condition.expected.toString(),
                onValueChange = { value ->
                    onUpdate(condition.copy(expected = value.toIntOrNull() ?: -1))
                },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Count") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
        }
    }
}

@Composable
private fun CategoryConditionEditor(
    condition: CategoryMatchCondition,
    onUpdate: (NotificationRuleCondition) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.editor_category_condition),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (onRemove != null) {
                    TextButton(
                        onClick = onRemove,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) { Text(stringResource(R.string.action_remove)) }
                }
            }
            OutlinedTextField(
                value = condition.expected,
                onValueChange = { onUpdate(condition.copy(expected = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Category") },
                supportingText = {
                    Text("Examples: msg, email, reminder, call, social, promo")
                },
                isError = condition.expected.isBlank(),
                singleLine = true,
            )
        }
    }
}

@Composable
private fun TimeWindowConditionEditor(
    condition: TimeWindowCondition,
    onUpdate: (NotificationRuleCondition) -> Unit,
    onRemove: (() -> Unit)?,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.editor_time_window),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                )
                if (onRemove != null) {
                    TextButton(
                        onClick = onRemove,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) { Text(stringResource(R.string.action_remove)) }
                }
            }
            OutlinedTextField(
                value = condition.start,
                onValueChange = { onUpdate(condition.copy(start = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Start (HH:mm)") },
                isError = !TimeWindowCondition.isValidTime(condition.start),
                singleLine = true,
            )
            OutlinedTextField(
                value = condition.end,
                onValueChange = { onUpdate(condition.copy(end = it)) },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("End (HH:mm)") },
                supportingText = {
                    Text("The end time is not included. A start later than the end wraps past midnight.")
                },
                isError = !TimeWindowCondition.isValidTime(condition.end),
                singleLine = true,
            )
        }
    }
}

@Composable
private fun <T> EnumChoice(
    label: String,
    selected: T,
    options: List<T>,
    labelOf: (T) -> String,
    onSelected: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(
            onClick = { expanded = true },
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) {
            Text("$label: ${labelOf(selected)}")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(labelOf(option)) },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

private fun fieldLabel(field: NotificationField): String = when (field) {
    NotificationField.APP_PACKAGE -> "App package"
    NotificationField.SENDER -> "Sender"
    NotificationField.TITLE -> "Notification title"
    NotificationField.TEXT -> "Notification text"
}

private fun operatorLabel(operator: TextOperator): String = when (operator) {
    TextOperator.EQUALS -> "Equals"
    TextOperator.CONTAINS -> "Contains"
    TextOperator.STARTS_WITH -> "Starts with"
    TextOperator.ENDS_WITH -> "Ends with"
    TextOperator.REGEX -> "Regular expression"
}

private fun countUnitLabel(unit: CountUnit): String = when (unit) {
    CountUnit.WORDS -> "Word count"
    CountUnit.CHARACTERS -> "Character count"
}

private fun comparisonLabel(comparison: NumericComparison): String = when (comparison) {
    NumericComparison.EQUALS -> "Equals"
    NumericComparison.GREATER_THAN -> "Greater than"
    NumericComparison.LESS_THAN -> "Less than"
}
