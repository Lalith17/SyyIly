package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification
import com.syyily.app.domain.model.NotificationVersion
import com.syyily.app.domain.model.RuleMatchEvent
import java.util.LinkedHashMap

class NotificationRuleEventProcessor(
    private val matcher: NotificationRuleMatcher = OrderedNotificationRuleEngine(),
    private val nowMillis: () -> Long = System::currentTimeMillis,
    private val defaultSoundReference: () -> String? = { null },
) {
    private var ruleSnapshot: NotificationRuleSnapshot = NotificationRuleSnapshot.NotLoaded
    private val lastUpdates = LinkedHashMap<String, NotificationVersion>(MAX_TRACKED_NOTIFICATIONS, 0.75f, true)
    private val pendingNotifications = mutableListOf<CapturedNotification>()

    fun updateRules(snapshot: NotificationRuleSnapshot): List<RuleMatchEvent> {
        ruleSnapshot = snapshot
        if (snapshot !is NotificationRuleSnapshot.Loaded || pendingNotifications.isEmpty()) {
            return emptyList()
        }

        val pending = pendingNotifications.toList()
        pendingNotifications.clear()
        return pending.flatMap(::evaluate)
    }

    fun onNotificationPosted(notification: CapturedNotification): List<RuleMatchEvent> {
        val version = notification.version()
        if (lastUpdates[notification.key] == version) return emptyList()

        lastUpdates[notification.key] = version
        if (lastUpdates.size > MAX_TRACKED_NOTIFICATIONS) {
            val eldestKey = lastUpdates.entries.iterator().next().key
            lastUpdates.remove(eldestKey)
        }

        if (ruleSnapshot !is NotificationRuleSnapshot.Loaded) {
            if (pendingNotifications.size >= MAX_TRACKED_NOTIFICATIONS) {
                pendingNotifications.removeAt(0)
            }
            pendingNotifications += notification
            return emptyList()
        }
        return evaluate(notification)
    }

    fun onNotificationRemoved(key: String) {
        lastUpdates.remove(key)
        pendingNotifications.removeAll { it.key == key }
    }

    private fun evaluate(notification: CapturedNotification): List<RuleMatchEvent> {
        val rules = (ruleSnapshot as? NotificationRuleSnapshot.Loaded)?.rules ?: return emptyList()
        val match = matcher.findFirstMatch(notification, rules) ?: return emptyList()
        val action = match.action as? RuleAction.PlaySound ?: return emptyList()
        val rule = rules.firstOrNull { it.id == match.ruleId }
        return listOf(
            RuleMatchEvent(
                ruleName = rule?.name ?: match.ruleId,
                // A rule without its own sound plays the default sound, if one is set.
                soundReference = action.soundReference ?: defaultSoundReference(),
                notificationTitle = notification.title,
                matchedAtMillis = nowMillis(),
                notificationKey = notification.key,
                notificationVersion = notification.version(),
                matchedConditions = rule?.condition?.explainMatch(notification).orEmpty(),
            ),
        )
    }

    private companion object {
        const val MAX_TRACKED_NOTIFICATIONS = 256
    }
}
