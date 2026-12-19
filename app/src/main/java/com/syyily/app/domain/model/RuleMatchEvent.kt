package com.syyily.app.domain.model

data class RuleMatchEvent(
    val ruleName: String,
    val soundReference: String?,
    val notificationTitle: String?,
    val matchedAtMillis: Long,
    val notificationKey: String,
    val notificationVersion: NotificationVersion,
    val matchedConditions: List<MatchedCondition> = emptyList(),
) {
    // Redact notification title and matched evidence from default string representation.
    override fun toString(): String =
        "RuleMatchEvent(ruleName=$ruleName, matchedAtMillis=$matchedAtMillis, notificationKey=$notificationKey, matchedConditionsCount=${matchedConditions.size})"
}

/** True only when this match evaluated the same update of [notification], not an older or reused-key one. */
fun RuleMatchEvent.isFor(notification: CapturedNotification): Boolean =
    notificationKey == notification.key && notificationVersion == notification.version()

/**
 * One condition clause that matched a notification.
 * [evidence] is the notification value the clause was checked against, when there is one.
 */
data class MatchedCondition(
    val description: String,
    val evidence: String? = null,
) {
    override fun toString(): String = "MatchedCondition(description=$description)"
}

