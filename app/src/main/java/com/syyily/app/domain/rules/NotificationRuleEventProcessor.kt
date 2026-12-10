package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification
import java.util.LinkedHashMap

class NotificationRuleEventProcessor(
    private val matcher: NotificationRuleMatcher = OrderedNotificationRuleEngine(),
) {
    private var ruleSnapshot: NotificationRuleSnapshot = NotificationRuleSnapshot.NotLoaded
    private val lastUpdates = LinkedHashMap<String, UpdateFingerprint>(MAX_TRACKED_NOTIFICATIONS, 0.75f, true)
    private val pendingNotifications = mutableListOf<CapturedNotification>()

    fun updateRules(snapshot: NotificationRuleSnapshot): List<String> {
        ruleSnapshot = snapshot
        if (snapshot !is NotificationRuleSnapshot.Loaded || pendingNotifications.isEmpty()) {
            return emptyList()
        }

        val pending = pendingNotifications.toList()
        pendingNotifications.clear()
        return pending.flatMap(::evaluate)
    }

    fun onNotificationPosted(notification: CapturedNotification): List<String> {
        val fingerprint = notification.fingerprint()
        if (lastUpdates[notification.key] == fingerprint) return emptyList()

        lastUpdates[notification.key] = fingerprint
        if (lastUpdates.size > MAX_TRACKED_NOTIFICATIONS) {
            val eldestKey = lastUpdates.entries.iterator().next().key
            lastUpdates.remove(eldestKey)
        }

        if (ruleSnapshot !is NotificationRuleSnapshot.Loaded) {
            pendingNotifications += notification
            return emptyList()
        }
        return evaluate(notification)
    }

    fun onNotificationRemoved(key: String) {
        lastUpdates.remove(key)
        pendingNotifications.removeAll { it.key == key }
    }

    private fun evaluate(notification: CapturedNotification): List<String> {
        val rules = (ruleSnapshot as? NotificationRuleSnapshot.Loaded)?.rules ?: return emptyList()
        val match = matcher.findFirstMatch(notification, rules) ?: return emptyList()
        val action = match.action as? RuleAction.PlaySound ?: return emptyList()
        return listOfNotNull(action.soundReference)
    }

    private fun CapturedNotification.fingerprint() = UpdateFingerprint(
        packageName = packageName,
        title = title,
        text = text,
        sender = sender,
        postedAtMillis = postedAtMillis,
    )

    private data class UpdateFingerprint(
        val packageName: String,
        val title: String?,
        val text: String?,
        val sender: String?,
        val postedAtMillis: Long,
    )

    private companion object {
        const val MAX_TRACKED_NOTIFICATIONS = 256
    }
}
