package com.syyily.app.domain.rules

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class RuleTransferTest {
    @Test
    fun roundTripsEveryConditionType() {
        val rules = listOf(
            NotificationRule(
                id = "rule-1",
                name = "Work chat \"urgent\"\nline two é",
                order = 0,
                enabled = true,
                condition = AllOfCondition(
                    listOf(
                        TextMatchCondition(NotificationField.SENDER, TextOperator.REGEX, "^Boss\\d+$", ignoreCase = false),
                        CountMatchCondition(NotificationField.TEXT, CountUnit.WORDS, NumericComparison.GREATER_THAN, 3),
                        CategoryMatchCondition("msg"),
                        TimeWindowCondition("22:00", "07:00"),
                        AnyOfCondition(
                            listOf(
                                TextMatchCondition(NotificationField.APP_PACKAGE, TextOperator.EQUALS, "com.example"),
                                CountMatchCondition(NotificationField.TITLE, CountUnit.CHARACTERS, NumericComparison.LESS_THAN, 10),
                            ),
                        ),
                    ),
                ),
                action = RuleAction.PlaySound("content://media/external/audio/42"),
            ),
            NotificationRule(
                id = "rule-2",
                name = "Default sound",
                order = 1,
                enabled = false,
                condition = CategoryMatchCondition("email"),
                action = RuleAction.PlaySound(null),
            ),
        )

        val result = RuleTransfer.decode(RuleTransfer.encode(rules))

        assertEquals(emptyList<String>(), result.skipped)
        assertEquals(rules.size, result.rules.size)
        rules.zip(result.rules).forEach { (original, decoded) ->
            assertEquals(original.copy(id = "", order = 0), decoded.copy(id = "", order = 0))
            assertTrue(decoded.id.isNotBlank())
        }
    }

    @Test
    fun roundTripsRuleWithMaximumNestedGroups() {
        var condition: NotificationRuleCondition = CategoryMatchCondition("msg")
        repeat(32) { condition = AllOfCondition(listOf(condition)) }
        val rule = NotificationRule(
            id = "deep",
            name = "Deeply nested",
            order = 0,
            enabled = true,
            condition = condition,
            action = RuleAction.PlaySound(null),
        )

        val result = RuleTransfer.decode(RuleTransfer.encode(listOf(rule)))

        assertEquals(emptyList<String>(), result.skipped)
        assertEquals(condition, result.rules.single().condition)
    }

    @Test
    fun skipsInvalidRulesAndKeepsValidOnes() {
        val text = """
            {"format":"syyily-rules","version":1,"rules":[
              {"name":"Good","enabled":true,"action":{"type":"PLAY_SOUND","soundReference":null},
               "condition":{"type":"CATEGORY","expected":"msg"}},
              {"name":"Bad window","enabled":true,"action":{"type":"PLAY_SOUND","soundReference":null},
               "condition":{"type":"TIME_WINDOW","start":"25:00","end":"07:00"}},
              {"name":"Unknown field","enabled":true,"action":{"type":"PLAY_SOUND","soundReference":null},
               "condition":{"type":"TEXT","field":"BODY","operator":"CONTAINS","expected":"x","ignoreCase":true}},
              {"name":"Unknown action","enabled":true,"action":{"type":"VIBRATE"},
               "condition":{"type":"CATEGORY","expected":"msg"}},
              "not an object"
            ]}
        """.trimIndent()

        val result = RuleTransfer.decode(text)

        assertEquals(listOf("Good"), result.rules.map { it.name })
        assertEquals(4, result.skipped.size)
        assertTrue(result.skipped[0].startsWith("Rule 2:"))
        assertTrue(result.skipped[1].contains("BODY"))
        assertTrue(result.skipped[2].contains("action"))
        assertTrue(result.skipped[3].startsWith("Rule 5:"))
    }

    @Test
    fun rejectsFilesThatAreNotRuleExports() {
        assertRejected("not json at all")
        assertRejected("""{"format":"something-else","version":1,"rules":[]}""")
        assertRejected("""{"format":"syyily-rules","version":2,"rules":[]}""")
        assertRejected("""{"format":"syyily-rules","version":1}""")
        assertRejected("[]")
    }

    @Test
    fun emptyExportDecodesToNoRules() {
        val result = RuleTransfer.decode(RuleTransfer.encode(emptyList()))

        assertTrue(result.rules.isEmpty())
        assertTrue(result.skipped.isEmpty())
    }

    @Test
    fun parsesJsonValuesAndEscapes() {
        val parsed = SimpleJson.parse(""" {"a": [1, -2, 3.5, true, false, null], "b": "x\"\\\/\n\u0041"} """)

        assertEquals(
            mapOf(
                "a" to listOf(1L, -2L, 3.5, true, false, null),
                "b" to "x\"\\/\nA",
            ),
            parsed,
        )
    }

    @Test
    fun rejectsMalformedJson() {
        listOf("{", "[1,]", "{\"a\" 1}", "\"open", "tru", "{} extra", "+1", "1e999").forEach { text ->
            try {
                SimpleJson.parse(text)
                fail("Expected failure for: $text")
            } catch (_: IllegalArgumentException) {
                // Expected.
            }
        }
    }

    @Test
    fun skipsRulesWithInvalidSoundReference() {
        val text = """
            {"format":"syyily-rules","version":1,"rules":[
              {"name":"Bad scheme","enabled":true,"action":{"type":"PLAY_SOUND","soundReference":"file:///etc/passwd"},
               "condition":{"type":"CATEGORY","expected":"msg"}}
            ]}
        """.trimIndent()

        val result = RuleTransfer.decode(text)

        assertTrue(result.rules.isEmpty())
        assertEquals(1, result.skipped.size)
    }

    @Test
    fun rejectsNonStringMapKeysWhenWritingJson() {
        try {
            SimpleJson.write(mapOf(1 to "value"))
            fail("Expected failure for non-string key")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }

    private fun assertRejected(text: String) {
        try {
            RuleTransfer.decode(text)
            fail("Expected rejection for: $text")
        } catch (_: IllegalArgumentException) {
            // Expected.
        }
    }
}
