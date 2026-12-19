package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification
import com.syyily.app.domain.model.MatchedCondition
import java.time.DateTimeException
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.regex.Pattern
import java.util.regex.PatternSyntaxException

data class NotificationRule(
    val id: String,
    val name: String,
    val order: Int,
    val enabled: Boolean,
    val condition: NotificationRuleCondition,
    val action: RuleAction,
)

fun interface NotificationRuleCondition {
    fun matches(notification: CapturedNotification): Boolean

    /** Clauses that matched [notification]; empty when it does not match. */
    fun explainMatch(notification: CapturedNotification): List<MatchedCondition> = emptyList()
}

enum class NotificationField {
    APP_PACKAGE,
    SENDER,
    TITLE,
    TEXT,
}

enum class TextOperator {
    EQUALS,
    CONTAINS,
    STARTS_WITH,
    ENDS_WITH,
    REGEX,
}

data class TextMatchCondition(
    val field: NotificationField,
    val operator: TextOperator,
    val expected: String,
    val ignoreCase: Boolean = true,
) : NotificationRuleCondition {
    override fun matches(notification: CapturedNotification): Boolean {
        val actual = notification.valueFor(field) ?: return false
        return when (operator) {
            TextOperator.EQUALS -> actual.equals(expected, ignoreCase = ignoreCase)
            TextOperator.CONTAINS -> actual.contains(expected, ignoreCase = ignoreCase)
            TextOperator.STARTS_WITH -> actual.startsWith(expected, ignoreCase = ignoreCase)
            TextOperator.ENDS_WITH -> actual.endsWith(expected, ignoreCase = ignoreCase)
            TextOperator.REGEX -> regexMatches(actual)
        }
    }

    override fun explainMatch(notification: CapturedNotification): List<MatchedCondition> {
        if (!matches(notification)) return emptyList()
        return listOf(
            MatchedCondition(
                description = "${field.label} ${operator.phrase} \"$expected\"",
                evidence = notification.valueFor(field),
            ),
        )
    }

    private fun regexMatches(actual: String): Boolean {
        val flags = if (ignoreCase) {
            Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE
        } else {
            0
        }
        return try {
            Pattern.compile(expected, flags).matcher(actual).find()
        } catch (_: PatternSyntaxException) {
            false
        }
    }
}

enum class CountUnit {
    WORDS,
    CHARACTERS,
}

enum class NumericComparison {
    EQUALS,
    GREATER_THAN,
    LESS_THAN,
}

data class CountMatchCondition(
    val field: NotificationField,
    val unit: CountUnit,
    val comparison: NumericComparison,
    val expected: Int,
) : NotificationRuleCondition {
    override fun matches(notification: CapturedNotification): Boolean {
        if (expected < 0) return false
        val value = notification.valueFor(field) ?: return false
        val actual = when (unit) {
            CountUnit.WORDS -> WORD_PATTERN.findAll(value).count()
            CountUnit.CHARACTERS -> value.codePointCount(0, value.length)
        }
        return when (comparison) {
            NumericComparison.EQUALS -> actual == expected
            NumericComparison.GREATER_THAN -> actual > expected
            NumericComparison.LESS_THAN -> actual < expected
        }
    }

    override fun explainMatch(notification: CapturedNotification): List<MatchedCondition> {
        if (!matches(notification)) return emptyList()
        val unitLabel = when (unit) {
            CountUnit.WORDS -> "words"
            CountUnit.CHARACTERS -> "characters"
        }
        val comparisonLabel = when (comparison) {
            NumericComparison.EQUALS -> "exactly"
            NumericComparison.GREATER_THAN -> "more than"
            NumericComparison.LESS_THAN -> "fewer than"
        }
        return listOf(
            MatchedCondition(
                description = "${field.label} has $comparisonLabel $expected $unitLabel",
                evidence = notification.valueFor(field),
            ),
        )
    }

    private companion object {
        val WORD_PATTERN = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*")
    }
}

/**
 * Matches the notification's Android category (for example "msg", "email", "reminder").
 * Comparison is case-insensitive. A notification without a category never matches.
 */
data class CategoryMatchCondition(
    val expected: String,
) : NotificationRuleCondition {
    override fun matches(notification: CapturedNotification): Boolean {
        val category = notification.category ?: return false
        return category.equals(expected, ignoreCase = true)
    }

    override fun explainMatch(notification: CapturedNotification): List<MatchedCondition> {
        if (!matches(notification)) return emptyList()
        return listOf(
            MatchedCondition(
                description = "Category is \"$expected\"",
                evidence = notification.category,
            ),
        )
    }
}

/**
 * Matches when the notification was posted inside a local time window.
 * [start] and [end] use the `HH:mm` format. The window includes [start] and excludes [end].
 * When [start] is later than [end] the window wraps past midnight (for example 22:00-07:00).
 * Invalid times never match; the editor and [RuleValidator] reject them before saving.
 */
data class TimeWindowCondition(
    val start: String,
    val end: String,
) : NotificationRuleCondition {
    override fun matches(notification: CapturedNotification): Boolean {
        val startTime = parseTime(start) ?: return false
        val endTime = parseTime(end) ?: return false
        return containsTime(postedTime(notification), startTime, endTime)
    }

    override fun explainMatch(notification: CapturedNotification): List<MatchedCondition> {
        if (!matches(notification)) return emptyList()
        return listOf(
            MatchedCondition(
                description = "Posted between $start and $end",
                evidence = postedTime(notification).truncatedTo(ChronoUnit.MINUTES).toString(),
            ),
        )
    }

    private fun postedTime(notification: CapturedNotification): LocalTime {
        return Instant.ofEpochMilli(notification.postedAtMillis)
            .atZone(ZoneId.systemDefault())
            .toLocalTime()
    }

    companion object {
        private val TIME_PATTERN = Regex("\\d{2}:\\d{2}")

        fun isValidTime(value: String): Boolean = parseTime(value) != null

        private fun parseTime(value: String): LocalTime? {
            if (!TIME_PATTERN.matches(value)) return null
            return try {
                LocalTime.parse(value)
            } catch (_: DateTimeException) {
                null
            }
        }

        internal fun containsTime(time: LocalTime, start: LocalTime, end: LocalTime): Boolean {
            return when {
                start < end -> time >= start && time < end
                start > end -> time >= start || time < end
                else -> false
            }
        }
    }
}

data class AllOfCondition(
    val conditions: List<NotificationRuleCondition>,
) : NotificationRuleCondition {
    override fun matches(notification: CapturedNotification): Boolean {
        return conditions.all { it.matches(notification) }
    }

    override fun explainMatch(notification: CapturedNotification): List<MatchedCondition> {
        if (!matches(notification)) return emptyList()
        return conditions.flatMap { it.explainMatch(notification) }
    }
}

data class AnyOfCondition(
    val conditions: List<NotificationRuleCondition>,
) : NotificationRuleCondition {
    override fun matches(notification: CapturedNotification): Boolean {
        return conditions.any { it.matches(notification) }
    }

    override fun explainMatch(notification: CapturedNotification): List<MatchedCondition> {
        return conditions.firstOrNull { it.matches(notification) }?.explainMatch(notification).orEmpty()
    }
}

private val NotificationField.label: String
    get() = when (this) {
        NotificationField.APP_PACKAGE -> "App package"
        NotificationField.SENDER -> "Sender"
        NotificationField.TITLE -> "Title"
        NotificationField.TEXT -> "Text"
    }

private val TextOperator.phrase: String
    get() = when (this) {
        TextOperator.EQUALS -> "equals"
        TextOperator.CONTAINS -> "contains"
        TextOperator.STARTS_WITH -> "starts with"
        TextOperator.ENDS_WITH -> "ends with"
        TextOperator.REGEX -> "matches regex"
    }

private fun CapturedNotification.valueFor(field: NotificationField): String? {
    return when (field) {
        NotificationField.APP_PACKAGE -> packageName
        NotificationField.SENDER -> sender
        NotificationField.TITLE -> title
        NotificationField.TEXT -> text
    }
}

sealed interface RuleAction {
    data class PlaySound(val soundReference: String?) : RuleAction
}
