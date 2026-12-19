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

    @Test
    fun rejectsBlankCategoryAndInvalidTimeWindows() {
        val blankCategory = validRule().copy(condition = CategoryMatchCondition(" "))
        val badFormat = validRule().copy(condition = TimeWindowCondition("9:00", "17:00"))
        val sameTimes = validRule().copy(condition = TimeWindowCondition("08:00", "08:00"))

        assertTrue(RuleValidator.validate(blankCategory).any { it.contains("category") })
        assertTrue(RuleValidator.validate(badFormat).any { it.contains("HH:mm") })
        assertTrue(RuleValidator.validate(sameTimes).any { it.contains("different") })
    }

    @Test
    fun acceptsOvernightAndCategoryConditions() {
        val rule = validRule().copy(
            condition = AllOfCondition(
                listOf(
                    CategoryMatchCondition("msg"),
                    TimeWindowCondition("22:00", "07:00"),
                ),
            ),
        )

        assertTrue(RuleValidator.validate(rule).isEmpty())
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
