package com.syyily.app.ui.monitoring

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.syyily.app.domain.model.CapturedNotification
import com.syyily.app.domain.model.MatchedCondition
import com.syyily.app.domain.model.RuleMatchEvent
import com.syyily.app.domain.model.isFor
import com.syyily.app.ui.navigation.SyyIlyNavigationBar
import com.syyily.app.ui.navigation.TopLevelTab
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MonitoringScreen(
    viewModel: MonitoringViewModel,
    onSelectTab: (TopLevelTab) -> Unit,
) {
    val context = LocalContext.current
    var selectedNotification by remember { mutableStateOf<CapturedNotification?>(null) }
    val accessEnabled by viewModel.accessEnabled.collectAsState()
    val notifications by viewModel.notifications.collectAsState()
    val matches by viewModel.matches.collectAsState()
    selectedNotification?.let { notification ->
        NotificationDetailDialog(
            notification = notification,
            match = matches.firstOrNull { it.isFor(notification) },
            onDismiss = { selectedNotification = null },
        )
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("History") },
            )
        },
        bottomBar = {
            SyyIlyNavigationBar(selected = TopLevelTab.HISTORY, onSelect = onSelectTab)
        },
    ) { contentPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        ),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Notification access",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = if (accessEnabled) "On" else "Off",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (accessEnabled) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            TextButton(
                                onClick = {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            ) {
                                Text("Settings")
                            }
                        }
                    }
                }
                item {
                    SectionHeader(
                        title = "Captured",
                        count = notifications.size,
                        onClear = viewModel::clearCaptured,
                    )
                }
                if (notifications.isEmpty()) {
                    item { EmptyText("No notifications captured yet.") }
                } else {
                    items(notifications, key = CapturedNotification::key) { notification ->
                        NotificationCard(
                            notification = notification,
                            matchedRuleName = matches.firstOrNull { it.isFor(notification) }?.ruleName,
                            onClick = { selectedNotification = notification },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, count: Int, onClear: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$title ($count)",
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = onClear,
            enabled = count > 0,
            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
        ) { Text("Clear") }
    }
}


@Composable
private fun EmptyText(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun NotificationDetailDialog(
    notification: CapturedNotification,
    match: RuleMatchEvent?,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
        title = { Text("Notification details") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LabeledField("App", notification.applicationLabel)
                LabeledField(
                    "Time",
                    DateFormat.getDateTimeInstance().format(Date(notification.postedAtMillis)),
                )
                LabeledField("Title", notification.title)
                LabeledField("Text", notification.text)
                LabeledField("Sender", notification.sender)
                LabeledField("Category", notification.category)
                LabeledField("App package", notification.packageName)
                if (match != null) {
                    Text(
                        text = "Matched",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.tertiary,
                    )
                    Text(
                        text = "Rule: ${match.ruleName}",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (match.matchedConditions.isEmpty()) {
                        Text(
                            text = "No condition details recorded.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        match.matchedConditions.forEach { condition ->
                            MatchedConditionLine(condition)
                        }
                    }
                }
            }
        },
    )
}

@Composable
private fun MatchedConditionLine(condition: MatchedCondition) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "• ${condition.description}",
            style = MaterialTheme.typography.bodyMedium,
        )
        condition.evidence?.let { evidence ->
            Text(
                text = "Value: \"$evidence\"",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LabeledField(label: String, value: String?) {
    Text(
        text = "$label: ${value ?: "(none)"}",
        style = MaterialTheme.typography.bodyMedium,
    )
}

@Composable
private fun NotificationCard(
    notification: CapturedNotification,
    matchedRuleName: String?,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
        shape = RoundedCornerShape(16.dp),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = "${notification.applicationLabel} · ${DateFormat.getTimeInstance().format(Date(notification.postedAtMillis))}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = notification.title ?: "No title available",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                notification.text?.let { text ->
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            matchedRuleName?.let { ruleName ->
                Row(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .widthIn(max = 160.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .background(MaterialTheme.colorScheme.tertiary, CircleShape)
                            .clearAndSetSemantics {},
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "✓",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiary,
                        )
                    }
                    Text(
                        text = " Matched: $ruleName",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
