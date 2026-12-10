package com.syyily.app.ui.rules

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.syyily.app.domain.rules.NotificationRule

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RulesDashboardScreen(
    viewModel: RulesViewModel,
    onCreateRule: () -> Unit,
    onEditRule: (String) -> Unit,
    onBack: () -> Unit,
) {
    val rules by viewModel.rules.collectAsState()
    val errorMessage by viewModel.errorMessage.collectAsState()
    val displayRules = remember { mutableStateListOf<NotificationRule>() }
    val listState = rememberLazyListState()
    var draggingRuleId by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var ruleToDelete by remember { mutableStateOf<NotificationRule?>(null) }

    LaunchedEffect(rules) {
        if (draggingRuleId == null) {
            displayRules.clear()
            displayRules.addAll(rules)
        }
    }
    LaunchedEffect(errorMessage) {
        if (errorMessage != null && draggingRuleId == null) {
            displayRules.clear()
            displayRules.addAll(rules)
        }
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
                title = { Text("Notification rules") },
                navigationIcon = {
                    TextButton(onClick = onBack) { Text("Back") }
                },
                actions = {
                    TextButton(onClick = onCreateRule) { Text("New rule") }
                },
            )
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                ),
                shape = RoundedCornerShape(18.dp),
            ) {
                Text(
                    text = "First match wins. Enabled rules run from top to bottom; after a match, rules below it are not checked.",
                    modifier = Modifier.padding(16.dp),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            errorMessage?.let { message ->
                Text(
                    text = message,
                    modifier = Modifier.padding(vertical = 8.dp),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            if (displayRules.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("No rules saved yet", style = MaterialTheme.typography.titleLarge)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        "Create your first rule to choose which notifications it matches.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(20.dp))
                    Button(onClick = onCreateRule) { Text("Create rule") }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(displayRules, key = { _, rule -> rule.id }) { index, rule ->
                        RuleDashboardCard(
                            rule = rule,
                            position = index + 1,
                            isDragging = draggingRuleId == rule.id,
                            onEdit = { onEditRule(rule.id) },
                            onDuplicate = { viewModel.duplicate(rule.id) },
                            onDelete = { ruleToDelete = rule },
                            onEnabledChange = { viewModel.setEnabled(rule.id, it) },
                            modifier = Modifier.pointerInput(rule.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggingRuleId = rule.id
                                        dragOffset = 0f
                                    },
                                    onDragEnd = {
                                        viewModel.reorder(displayRules.map(NotificationRule::id))
                                        draggingRuleId = null
                                        dragOffset = 0f
                                    },
                                    onDragCancel = {
                                        draggingRuleId = null
                                        dragOffset = 0f
                                        displayRules.clear()
                                        displayRules.addAll(rules)
                                    },
                                ) { change, amount ->
                                    change.consume()
                                    if (draggingRuleId != rule.id) return@detectDragGesturesAfterLongPress
                                    dragOffset += amount.y
                                    val threshold = 58.dp.toPx()
                                    var currentIndex = displayRules.indexOfFirst { it.id == rule.id }
                                    if (currentIndex < 0) return@detectDragGesturesAfterLongPress
                                    while (dragOffset > threshold && currentIndex < displayRules.lastIndex) {
                                        val moved = displayRules.removeAt(currentIndex)
                                        displayRules.add(currentIndex + 1, moved)
                                        currentIndex++
                                        dragOffset -= threshold
                                    }
                                    while (dragOffset < -threshold && currentIndex > 0) {
                                        val moved = displayRules.removeAt(currentIndex)
                                        displayRules.add(currentIndex - 1, moved)
                                        currentIndex--
                                        dragOffset += threshold
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleDashboardCard(
    rule: NotificationRule,
    position: Int,
    isDragging: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onEnabledChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isDragging) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
        ),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "☰",
                    modifier = modifier,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$position. ${rule.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = if (rule.enabled) "Enabled · evaluated in this position" else "Disabled · skipped",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = rule.enabled, onCheckedChange = onEnabledChange)
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = onEdit) { Text("Edit") }
                TextButton(onClick = onDuplicate) { Text("Duplicate") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
