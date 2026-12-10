package com.syyily.app.domain.rules

import com.syyily.app.domain.model.CapturedNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class OrderedNotificationRuleEngineTest {
    private val engine = OrderedNotificationRuleEngine()
    private val notification = CapturedNotification(
        key = "notification-key",
        packageName = "example.app",
        applicationLabel = "Example",
        title = "A title",
        text = "Some text",
        postedAtMillis = 1L,
        sender = null,
    )

    @Test
    fun firstEnabledMatchingRuleWinsInConfiguredOrder() {
        val rules = listOf(
            rule(id = "later", order = 2, matches = true, soundReference = "later-sound"),
            rule(id = "first", order = 1, matches = true, soundReference = "first-sound"),
        )

        val match = engine.findFirstMatch(notification, rules)

        assertEquals(RuleMatch("first", RuleAction.PlaySound("first-sound")), match)
    }

    @Test
    fun lowerRulesAreNotEvaluatedAfterFirstMatch() {
        var lowerRuleEvaluations = 0
        val rules = listOf(
            rule(id = "match", order = 1, matches = true),
            NotificationRule(
                id = "lower",
                name = "lower",
                order = 2,
                enabled = true,
                condition = NotificationRuleCondition {
                    lowerRuleEvaluations++
                    true
                },
                action = RuleAction.PlaySound("lower-sound"),
            ),
        )

        engine.findFirstMatch(notification, rules)

        assertEquals(0, lowerRuleEvaluations)
    }

    @Test
    fun skipsDisabledRules() {
        val rules = listOf(
            rule(id = "disabled", order = 1, enabled = false, matches = true),
            rule(id = "enabled", order = 2, matches = true),
        )

        val match = engine.findFirstMatch(notification, rules)

        assertEquals("enabled", match?.ruleId)
    }

    @Test
    fun continuesAfterNonMatchingRule() {
        val rules = listOf(
            rule(id = "no-match", order = 1, matches = false),
            rule(id = "match", order = 2, matches = true),
        )

        val match = engine.findFirstMatch(notification, rules)

        assertEquals("match", match?.ruleId)
    }

    @Test
    fun returnsNoMatchWhenNoEnabledRuleMatches() {
        val rules = listOf(
            rule(id = "disabled-match", order = 1, enabled = false, matches = true),
            rule(id = "no-match", order = 2, matches = false),
        )

        assertNull(engine.findFirstMatch(notification, rules))
    }

    @Test
    fun changingOrderChangesWhichMatchingRuleWins() {
        val first = rule(id = "first", order = 1, matches = true)
        val second = rule(id = "second", order = 2, matches = true)

        val initialMatch = engine.findFirstMatch(notification, listOf(first, second))
        val reorderedMatch = engine.findFirstMatch(
            notification,
            listOf(first.copy(order = 2), second.copy(order = 1)),
        )

        assertEquals("first", initialMatch?.ruleId)
        assertEquals("second", reorderedMatch?.ruleId)
    }

    @Test
    fun rulesWithEqualOrderUseRuleIdAsDeterministicTieBreaker() {
        val rules = listOf(
            rule(id = "z-rule", order = 1, matches = true),
            rule(id = "a-rule", order = 1, matches = true),
        )

        val match = engine.findFirstMatch(notification, rules)

        assertEquals("a-rule", match?.ruleId)
    }

    @Test
    fun textOperatorsMatchPackageSenderTitleAndTextFields() {
        assertConditionMatches(NotificationField.APP_PACKAGE, TextOperator.EQUALS, "EXAMPLE.APP")
        assertTrue(
            TextMatchCondition(
                NotificationField.SENDER,
                TextOperator.EQUALS,
                "SONIKA",
            ).matches(notification.copy(sender = "Sonika")),
        )
        assertConditionMatches(NotificationField.TITLE, TextOperator.CONTAINS, "TITLE")
        assertConditionMatches(NotificationField.TEXT, TextOperator.STARTS_WITH, "some")
        assertConditionMatches(NotificationField.TEXT, TextOperator.ENDS_WITH, "TEXT")
    }

    @Test
    fun textMatchingSupportsEmojiAndUnicodeContent() {
        val unicodeNotification = notification.copy(text = "Café 😊")

        assertTrue(
            TextMatchCondition(
                NotificationField.TEXT,
                TextOperator.CONTAINS,
                "😊",
            ).matches(unicodeNotification),
        )
        assertTrue(
            TextMatchCondition(
                NotificationField.TEXT,
                TextOperator.EQUALS,
                "café 😊",
            ).matches(unicodeNotification),
        )
    }

    @Test
    fun textMatchingCanBeCaseSensitive() {
        val condition = TextMatchCondition(
            field = NotificationField.TITLE,
            operator = TextOperator.EQUALS,
            expected = "a title",
            ignoreCase = false,
        )

        assertFalse(condition.matches(notification))
    }

    @Test
    fun regexMatchesUnicodeAndCanBeCaseInsensitive() {
        val condition = TextMatchCondition(
            field = NotificationField.TEXT,
            operator = TextOperator.REGEX,
            expected = "CAFÉ\\s+😊",
        )

        assertTrue(condition.matches(notification.copy(text = "Café 😊")))
    }

    @Test
    fun invalidRegexDoesNotThrowAndDoesNotMatch() {
        val condition = TextMatchCondition(
            field = NotificationField.TEXT,
            operator = TextOperator.REGEX,
            expected = "[",
        )

        assertFalse(condition.matches(notification))
    }

    @Test
    fun missingFieldsDoNotMatchTextOrCountConditions() {
        val notificationWithoutOptionalFields = notification.copy(
            sender = null,
            title = null,
            text = null,
        )

        listOf(NotificationField.SENDER, NotificationField.TITLE, NotificationField.TEXT).forEach { field ->
            assertFalse(
                TextMatchCondition(field, TextOperator.CONTAINS, "anyone")
                    .matches(notificationWithoutOptionalFields),
            )
            assertFalse(
                CountMatchCondition(field, CountUnit.WORDS, NumericComparison.EQUALS, 0)
                    .matches(notificationWithoutOptionalFields),
            )
        }
    }

    @Test
    fun countConditionsUseUnicodeWordsAndCodePoints() {
        val unicodeNotification = notification.copy(text = "Café 👩‍💻 hello!")

        assertTrue(
            CountMatchCondition(
                NotificationField.TEXT,
                CountUnit.WORDS,
                NumericComparison.EQUALS,
                2,
            ).matches(unicodeNotification),
        )
        assertTrue(
            CountMatchCondition(
                NotificationField.TEXT,
                CountUnit.CHARACTERS,
                NumericComparison.EQUALS,
                15,
            ).matches(unicodeNotification),
        )
    }

    @Test
    fun countConditionsSupportGreaterThanAndLessThan() {
        assertTrue(
            CountMatchCondition(
                NotificationField.TEXT,
                CountUnit.WORDS,
                NumericComparison.GREATER_THAN,
                1,
            ).matches(notification),
        )
        assertTrue(
            CountMatchCondition(
                NotificationField.TEXT,
                CountUnit.CHARACTERS,
                NumericComparison.LESS_THAN,
                20,
            ).matches(notification),
        )
    }

    @Test
    fun negativeCountExpectationNeverMatches() {
        assertFalse(
            CountMatchCondition(
                NotificationField.TEXT,
                CountUnit.WORDS,
                NumericComparison.EQUALS,
                -1,
            ).matches(notification),
        )
    }

    @Test
    fun allOfAndAnyOfCombineConditionsAndShortCircuit() {
        var evaluatedAfterFalse = 0
        val allOf = AllOfCondition(
            listOf(
                NotificationRuleCondition { false },
                NotificationRuleCondition {
                    evaluatedAfterFalse++
                    true
                },
            ),
        )
        val anyOf = AnyOfCondition(
            listOf(
                NotificationRuleCondition { true },
                NotificationRuleCondition {
                    evaluatedAfterFalse++
                    false
                },
            ),
        )
        val matchingGroups = AllOfCondition(
            listOf(
                AllOfCondition(
                    listOf(
                        TextMatchCondition(
                            NotificationField.APP_PACKAGE,
                            TextOperator.EQUALS,
                            "example.app",
                        ),
                        TextMatchCondition(
                            NotificationField.TEXT,
                            TextOperator.CONTAINS,
                            "text",
                        ),
                    ),
                ),
                AnyOfCondition(
                    listOf(
                        TextMatchCondition(
                            NotificationField.TITLE,
                            TextOperator.CONTAINS,
                            "title",
                        ),
                        TextMatchCondition(
                            NotificationField.SENDER,
                            TextOperator.EQUALS,
                            "Sonika",
                        ),
                    ),
                ),
            ),
        )

        assertFalse(allOf.matches(notification))
        assertTrue(anyOf.matches(notification))
        assertTrue(matchingGroups.matches(notification))
        assertEquals(0, evaluatedAfterFalse)
    }

    @Test
    fun emptyConditionGroupsFollowBooleanIdentities() {
        assertTrue(AllOfCondition(emptyList()).matches(notification))
        assertFalse(AnyOfCondition(emptyList()).matches(notification))
    }

    @Test
    fun firstMatchWinsWhenConditionsAreConcreteAndLowerConditionIsNotEvaluated() {
        var lowerConditionEvaluations = 0
        val rules = listOf(
            NotificationRule(
                id = "first",
                name = "first",
                order = 1,
                enabled = true,
                condition = TextMatchCondition(
                    NotificationField.TEXT,
                    TextOperator.CONTAINS,
                    "text",
                ),
                action = RuleAction.PlaySound("first-sound"),
            ),
            NotificationRule(
                id = "lower",
                name = "lower",
                order = 2,
                enabled = true,
                condition = NotificationRuleCondition {
                    lowerConditionEvaluations++
                    true
                },
                action = RuleAction.PlaySound("lower-sound"),
            ),
        )

        val match = engine.findFirstMatch(notification, rules)

        assertEquals("first", match?.ruleId)
        assertEquals(0, lowerConditionEvaluations)
    }

    private fun assertConditionMatches(
        field: NotificationField,
        operator: TextOperator,
        expected: String,
    ) {
        assertTrue(TextMatchCondition(field, operator, expected).matches(notification))
    }

    private fun rule(
        id: String,
        order: Int,
        enabled: Boolean = true,
        matches: Boolean,
        soundReference: String = "$id-sound",
    ) = NotificationRule(
        id = id,
        name = id,
        order = order,
        enabled = enabled,
        condition = NotificationRuleCondition { matches },
        action = RuleAction.PlaySound(soundReference),
    )
}
