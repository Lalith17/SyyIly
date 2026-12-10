package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification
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

    private companion object {
        val WORD_PATTERN = Regex("[\\p{L}\\p{N}][\\p{L}\\p{N}\\p{M}]*")
    }
}

data class AllOfCondition(
    val conditions: List<NotificationRuleCondition>,
) : NotificationRuleCondition {
    override fun matches(notification: CapturedNotification): Boolean {
        return conditions.all { it.matches(notification) }
    }
}

data class AnyOfCondition(
    val conditions: List<NotificationRuleCondition>,
) : NotificationRuleCondition {
    override fun matches(notification: CapturedNotification): Boolean {
        return conditions.any { it.matches(notification) }
    }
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
