package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification

interface NotificationRuleMatcher {
    fun findFirstMatch(
        notification: CapturedNotification,
        rules: List<NotificationRule>,
    ): RuleMatch?
}

data class RuleMatch(
    val ruleId: String,
    val action: RuleAction,
)
