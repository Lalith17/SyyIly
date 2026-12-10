package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification

class OrderedNotificationRuleEngine : NotificationRuleMatcher {
    override fun findFirstMatch(
        notification: CapturedNotification,
        rules: List<NotificationRule>,
    ): RuleMatch? {
        val orderedRules = rules.sortedWith(
            compareBy<NotificationRule> { it.order }
                .thenBy { it.id },
        )

        for (rule in orderedRules) {
            if (!rule.enabled) continue
            if (rule.condition.matches(notification)) {
                return RuleMatch(ruleId = rule.id, action = rule.action)
            }
        }

        return null
    }
}
