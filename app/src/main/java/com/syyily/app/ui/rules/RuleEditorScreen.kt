package com.syyily.app.ui.rules

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.syyily.app.domain.rules.AllOfCondition
import com.syyily.app.domain.rules.AnyOfCondition
import com.syyily.app.domain.rules.CountMatchCondition
import com.syyily.app.domain.rules.CountUnit
import com.syyily.app.domain.rules.NotificationField
import com.syyily.app.domain.rules.NotificationRuleCondition
import com.syyily.app.domain.rules.NumericComparison
import com.syyily.app.domain.rules.TextMatchCondition
import com.syyily.app.domain.rules.TextOperator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RuleEditorScreen(
    ruleId: String?,
    viewModel: RuleEditorViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    val soundPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val permissionPersisted = try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
                true
            } catch (_: SecurityException) {
                false
            } catch (_: UnsupportedOperationException) {
                false
            }
            viewModel.selectSound(uri.toString(), permissionPersisted)
        }
    }

    fun chooseSound() {
        soundPicker.launch(arrayOf("audio/*"))
    }

    LaunchedEffect(ruleId) {
        viewModel.load(ruleId)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (ruleId == null) "Create rule" else "Edit rule") },
                navigationIcon = {
                    TextButton(
                        onClick = {
                            viewModel.stopPreview()
                            onBack()
                        },
                    ) {
                        Text("Cancel")
                    }
                },
            )
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = state.name,
                onValueChange = viewModel::updateName,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Rule name") },
                singleLine = true,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column {
                    Text("Rule enabled", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Disabled rules are skipped during matching.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = state.enabled, onCheckedChange = viewModel::updateEnabled)
            }
            Text(
                text = "Conditions",
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "A rule matches only when its condition tree matches the notification.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    Text("Custom sound", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = state.soundName
                            ?: when {
                                state.soundReference == null -> "No custom sound selected."
                                state.soundNameLoading -> "Checking selected sound..."
                                else -> "Selected sound is unavailable."
                            },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = ::chooseSound) {
                            Text(if (state.soundReference == null) "Choose sound" else "Change")
                        }
                        if (state.soundReference != null) {
                            Button(
                                onClick = if (state.previewPlaying) {
                                    viewModel::stopPreview
                                } else {
                                    viewModel::previewSound
                                },
                            ) {
                                Text(if (state.previewPlaying) "Stop preview" else "Preview")
                            }
                            TextButton(onClick = viewModel::removeSound) { Text("Remove") }
                        }
                    }
                    state.soundNotice?.let { notice ->
                        Text(
                            text = notice,
                            color = MaterialTheme.colorScheme.tertiary,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Text(
                        text = "Android may still play the notification's original sound; this preview does not replace it.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            state.errorMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
            Button(
                onClick = {
                    viewModel.save {
                        viewModel.stopPreview()
                        onBack()
                    }
                },
                enabled = !state.saving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (state.saving) "Saving..." else "Save rule")
            }
            Spacer(modifier = Modifier.height(12.dp))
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
                TextButton(onClick = onToggle) { Text("Switch AND/OR") }
                if (onRemove != null) TextButton(onClick = onRemove) { Text("Remove") }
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
    onAddAnd: () -> Unit,
    onAddOr: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text("Add condition or group") }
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
                Text("Text condition", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (onRemove != null) TextButton(onClick = onRemove) { Text("Remove") }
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
                Text("Case-sensitive")
                Spacer(modifier = Modifier.weight(1f))
                Switch(
                    checked = !condition.ignoreCase,
                    onCheckedChange = { onUpdate(condition.copy(ignoreCase = !it)) },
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
                Text("Count condition", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                if (onRemove != null) TextButton(onClick = onRemove) { Text("Remove") }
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
        TextButton(onClick = { expanded = true }) {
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
