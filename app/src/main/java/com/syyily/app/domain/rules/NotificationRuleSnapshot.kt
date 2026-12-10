package com.syyily.app.domain.rules

sealed interface NotificationRuleSnapshot {
    data object NotLoaded : NotificationRuleSnapshot

    data class Loaded(val rules: List<NotificationRule>) : NotificationRuleSnapshot
}
