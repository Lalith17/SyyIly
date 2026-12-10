package com.syyily.app.domain.rules

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleValidatorTest {
    @Test
    fun validatesACompleteRule() {
        assertTrue(RuleValidator.validate(validRule()).isEmpty())
    }

    @Test
    fun rejectsBlankNameAndEmptyConditionGroups() {
        val rule = validRule().copy(
            name = " ",
            condition = AllOfCondition(emptyList()),
        )

        val errors = RuleValidator.validate(rule)

        assertTrue(errors.any { it.contains("name") })
        assertTrue(errors.any { it.contains("AND group") })
    }

    @Test
    fun rejectsInvalidRegularExpression() {
        val rule = validRule().copy(
            condition = TextMatchCondition(
                NotificationField.TEXT,
                TextOperator.REGEX,
                "[",
            ),
        )

        assertTrue(RuleValidator.validate(rule).any { it.contains("regular expression") })
    }

    @Test
    fun rejectsNegativeCountsAndEmptyTextValues() {
        val invalidConditions = AllOfCondition(
            listOf(
                TextMatchCondition(NotificationField.TEXT, TextOperator.CONTAINS, ""),
                CountMatchCondition(
                    NotificationField.TEXT,
                    CountUnit.WORDS,
                    NumericComparison.EQUALS,
                    -1,
                ),
            ),
        )

        assertFalse(
            RuleValidator.validate(validRule().copy(condition = invalidConditions)).isEmpty(),
        )
    }

    private fun validRule() = NotificationRule(
        id = "rule",
        name = "Messages",
        order = 0,
        enabled = true,
        condition = TextMatchCondition(NotificationField.TEXT, TextOperator.CONTAINS, "hello"),
        action = RuleAction.PlaySound(null),
    )
}
