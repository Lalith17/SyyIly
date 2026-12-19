package com.syyily.app.data.rules

import com.syyily.app.domain.rules.AllOfCondition
import com.syyily.app.domain.rules.AnyOfCondition
import com.syyily.app.domain.rules.CategoryMatchCondition
import com.syyily.app.domain.rules.CountMatchCondition
import com.syyily.app.domain.rules.CountUnit
import com.syyily.app.domain.rules.NotificationField
import com.syyily.app.domain.rules.NotificationRule
import com.syyily.app.domain.rules.NumericComparison
import com.syyily.app.domain.rules.RuleAction
import com.syyily.app.domain.rules.TextMatchCondition
import com.syyily.app.domain.rules.TextOperator
import com.syyily.app.domain.rules.TimeWindowCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RuleEntityMapperTest {
    private val mapper = RuleEntityMapper()

    @Test
    fun nestedConditionTreesAndNullableSoundRoundTripWithoutLoss() {
        val rule = NotificationRule(
            id = "stable-id",
            name = "Messages from Sonika",
            order = 3,
            enabled = false,
            condition = AllOfCondition(
                listOf(
                    TextMatchCondition(
                        field = NotificationField.SENDER,
                        operator = TextOperator.CONTAINS,
                        expected = "Sonika",
                        ignoreCase = false,
                    ),
                    AnyOfCondition(
                        listOf(
                            TextMatchCondition(
                                field = NotificationField.APP_PACKAGE,
                                operator = TextOperator.EQUALS,
                                expected = "com.example.chat",
                            ),
                            CountMatchCondition(
                                field = NotificationField.TEXT,
                                unit = CountUnit.WORDS,
                                comparison = NumericComparison.GREATER_THAN,
                                expected = 4,
                            ),
                        ),
                    ),
                ),
            ),
            action = RuleAction.PlaySound(soundReference = null),
        )

        val persisted = mapper.toEntities(rule)
        val restored = mapper.toDomain(persisted.rule, persisted.conditionNodes)

        assertEquals(rule, restored)
        assertNull((restored.action as RuleAction.PlaySound).soundReference)
        assertEquals(
            listOf(0, 0, 1, 0, 1),
            persisted.conditionNodes.map { it.childOrder },
        )
    }

    @Test
    fun invalidSoundReferenceIsPreservedForTheEditorToReport() {
        val rule = NotificationRule(
            id = "invalid-sound",
            name = "Unavailable sound",
            order = 0,
            enabled = true,
            condition = AllOfCondition(emptyList()),
            action = RuleAction.PlaySound("not-a-content-uri"),
        )

        val persisted = mapper.toEntities(rule)

        assertEquals(
            rule,
            mapper.toDomain(persisted.rule, persisted.conditionNodes),
        )
    }

    @Test
    fun categoryAndTimeWindowConditionsRoundTripThroughNodeColumns() {
        val rule = NotificationRule(
            id = "new-conditions",
            name = "Night messages",
            order = 0,
            enabled = true,
            condition = AllOfCondition(
                listOf(
                    CategoryMatchCondition("msg"),
                    TimeWindowCondition(start = "22:00", end = "07:00"),
                ),
            ),
            action = RuleAction.PlaySound(null),
        )

        val persisted = mapper.toEntities(rule)

        assertEquals(
            listOf("CATEGORY", "TIME_WINDOW"),
            persisted.conditionNodes.drop(1).map { it.nodeType },
        )
        assertEquals("22:00-07:00", persisted.conditionNodes[2].expectedText)
        assertEquals(rule, mapper.toDomain(persisted.rule, persisted.conditionNodes))
    }

    @Test
    fun storedTimeWindowWithInvalidFormatIsRejected() {
        val persisted = mapper.toEntities(
            NotificationRule(
                id = "bad-window",
                name = "Bad window",
                order = 0,
                enabled = true,
                condition = TimeWindowCondition(start = "22:00", end = "07:00"),
                action = RuleAction.PlaySound(null),
            ),
        )
        val corruptedNodes = persisted.conditionNodes.map { it.copy(expectedText = "25:00-07:00") }

        val error = runCatching { mapper.toDomain(persisted.rule, corruptedNodes) }.exceptionOrNull()

        assertEquals(IllegalArgumentException::class.java, error?.javaClass)
    }

    @Test
    fun unsupportedInterfaceConditionIsRejectedInsteadOfDiscarded() {
        val rule = NotificationRule(
            id = "rule",
            name = "Custom",
            order = 0,
            enabled = true,
            condition = com.syyily.app.domain.rules.NotificationRuleCondition { true },
            action = RuleAction.PlaySound(null),
        )

        val error = runCatching { mapper.toEntities(rule) }.exceptionOrNull()

        assertEquals(IllegalArgumentException::class.java, error?.javaClass)
    }
}
