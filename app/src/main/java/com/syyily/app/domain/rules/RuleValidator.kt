package com.syyily.app.domain.rules

import java.util.regex.PatternSyntaxException

object RuleValidator {
    private const val MAX_CONDITION_DEPTH = 32

    fun validate(rule: NotificationRule): List<String> {
        val errors = mutableListOf<String>()
        if (rule.name.isBlank()) errors += "Enter a rule name."
        if (rule.order < 0) errors += "Rule order cannot be negative."
        if (rule.action !is RuleAction.PlaySound) errors += "This action is not supported."
        validateCondition(rule.condition, 0, errors)
        return errors
    }

    private fun validateCondition(
        condition: NotificationRuleCondition,
        depth: Int,
        errors: MutableList<String>,
    ) {
        if (depth > MAX_CONDITION_DEPTH) {
            errors += "Condition groups cannot be nested more than $MAX_CONDITION_DEPTH levels."
            return
        }
        when (condition) {
            is AllOfCondition -> {
                if (condition.conditions.isEmpty()) errors += "An AND group must contain a condition."
                condition.conditions.forEach { validateCondition(it, depth + 1, errors) }
            }
            is AnyOfCondition -> {
                if (condition.conditions.isEmpty()) errors += "An OR group must contain a condition."
                condition.conditions.forEach { validateCondition(it, depth + 1, errors) }
            }
            is TextMatchCondition -> {
                if (condition.expected.isBlank()) errors += "Text conditions cannot be empty."
                if (condition.operator == TextOperator.REGEX && condition.expected.isNotBlank()) {
                    try {
                        Regex(condition.expected)
                    } catch (_: PatternSyntaxException) {
                        errors += "The regular expression is invalid."
                    }
                }
            }
            is CountMatchCondition -> {
                if (condition.expected < 0) errors += "A count cannot be negative."
            }
            else -> errors += "This condition type cannot be saved."
        }
    }
}
