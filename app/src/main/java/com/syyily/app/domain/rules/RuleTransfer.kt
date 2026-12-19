package com.syyily.app.domain.rules

import com.syyily.app.data.sound.SoundReference
import java.util.UUID

/** Rules that could be read from an export file, plus a message for each rule that was skipped. */
data class RuleImportResult(
    val rules: List<NotificationRule>,
    val skipped: List<String>,
)

/**
 * Converts rules to and from the local JSON export format. Imported rules get new IDs and are
 * validated with [RuleValidator]; invalid rules are skipped and reported instead of failing the file.
 */
object RuleTransfer {
    const val FORMAT = "syyily-rules"
    const val VERSION = 1L

    fun encode(rules: List<NotificationRule>): String {
        val document = mapOf(
            "format" to FORMAT,
            "version" to VERSION,
            "rules" to rules.map(::encodeRule),
        )
        return SimpleJson.write(document)
    }

    /** Throws [IllegalArgumentException] when the text is not a SyyIly rules export at all. */
    fun decode(text: String): RuleImportResult {
        val document = SimpleJson.parse(text) as? Map<*, *>
            ?: throw IllegalArgumentException("This file is not a SyyIly rules export.")
        require(document["format"] == FORMAT) { "This file is not a SyyIly rules export." }
        require(document["version"] == VERSION) { "This rules export version is not supported." }
        val items = document["rules"] as? List<*>
            ?: throw IllegalArgumentException("The export has no rule list.")

        val rules = mutableListOf<NotificationRule>()
        val skipped = mutableListOf<String>()
        items.forEachIndexed { index, item ->
            val label = "Rule ${index + 1}"
            try {
                val rule = decodeRule(item as? Map<*, *> ?: throw IllegalArgumentException("is not an object."))
                val errors = RuleValidator.validate(rule)
                if (errors.isEmpty()) {
                    rules += rule
                } else {
                    skipped += "$label: ${errors.joinToString(" ")}"
                }
            } catch (exception: IllegalArgumentException) {
                skipped += "$label: ${exception.message ?: "could not be read."}"
            }
        }
        return RuleImportResult(rules = rules, skipped = skipped)
    }

    private fun encodeRule(rule: NotificationRule): Map<String, Any?> {
        val action = rule.action as? RuleAction.PlaySound
            ?: throw IllegalArgumentException("Unsupported rule action.")
        return mapOf(
            "name" to rule.name,
            "enabled" to rule.enabled,
            "action" to mapOf(
                "type" to ACTION_PLAY_SOUND,
                "soundReference" to action.soundReference,
            ),
            "condition" to encodeCondition(rule.condition),
        )
    }

    private fun encodeCondition(condition: NotificationRuleCondition): Map<String, Any?> {
        return when (condition) {
            is AllOfCondition -> mapOf(
                "type" to "ALL",
                "conditions" to condition.conditions.map(::encodeCondition),
            )
            is AnyOfCondition -> mapOf(
                "type" to "ANY",
                "conditions" to condition.conditions.map(::encodeCondition),
            )
            is TextMatchCondition -> mapOf(
                "type" to "TEXT",
                "field" to condition.field.name,
                "operator" to condition.operator.name,
                "expected" to condition.expected,
                "ignoreCase" to condition.ignoreCase,
            )
            is CountMatchCondition -> mapOf(
                "type" to "COUNT",
                "field" to condition.field.name,
                "unit" to condition.unit.name,
                "comparison" to condition.comparison.name,
                "expected" to condition.expected,
            )
            is CategoryMatchCondition -> mapOf(
                "type" to "CATEGORY",
                "expected" to condition.expected,
            )
            is TimeWindowCondition -> mapOf(
                "type" to "TIME_WINDOW",
                "start" to condition.start,
                "end" to condition.end,
            )
            else -> throw IllegalArgumentException("Unsupported condition type: ${condition::class.simpleName}")
        }
    }

    private fun decodeRule(item: Map<*, *>): NotificationRule {
        val action = item.objectValue("action")
        require(action.string("type") == ACTION_PLAY_SOUND) { "has an unsupported action." }
        val soundReference = action.optionalString("soundReference")?.let(SoundReference::validate)
        return NotificationRule(
            id = UUID.randomUUID().toString(),
            name = item.string("name"),
            order = 0,
            enabled = item.boolean("enabled"),
            condition = decodeCondition(item.objectValue("condition"), 0),
            action = RuleAction.PlaySound(soundReference),
        )
    }

    private fun decodeCondition(item: Map<*, *>, depth: Int): NotificationRuleCondition {
        require(depth <= MAX_CONDITION_DEPTH) { "has condition groups nested too deeply." }
        return when (val type = item.string("type")) {
            "ALL" -> AllOfCondition(item.conditionList("conditions", depth))
            "ANY" -> AnyOfCondition(item.conditionList("conditions", depth))
            "TEXT" -> TextMatchCondition(
                field = item.enumValue("field"),
                operator = item.enumValue("operator"),
                expected = item.string("expected"),
                ignoreCase = item.boolean("ignoreCase"),
            )
            "COUNT" -> CountMatchCondition(
                field = item.enumValue("field"),
                unit = item.enumValue("unit"),
                comparison = item.enumValue("comparison"),
                expected = item.int("expected"),
            )
            "CATEGORY" -> CategoryMatchCondition(expected = item.string("expected"))
            "TIME_WINDOW" -> TimeWindowCondition(start = item.string("start"), end = item.string("end"))
            else -> throw IllegalArgumentException("has an unknown condition type: $type.")
        }
    }

    private fun Map<*, *>.conditionList(key: String, depth: Int): List<NotificationRuleCondition> {
        val items = this[key] as? List<*> ?: throw IllegalArgumentException("\"$key\" must be a list.")
        return items.map { child ->
            decodeCondition(child as? Map<*, *> ?: throw IllegalArgumentException("has an invalid condition."), depth + 1)
        }
    }

    private fun Map<*, *>.objectValue(key: String): Map<*, *> =
        this[key] as? Map<*, *> ?: throw IllegalArgumentException("\"$key\" must be an object.")

    private fun Map<*, *>.string(key: String): String =
        this[key] as? String ?: throw IllegalArgumentException("\"$key\" must be text.")

    private fun Map<*, *>.optionalString(key: String): String? {
        val value = this[key] ?: return null
        return value as? String ?: throw IllegalArgumentException("\"$key\" must be text.")
    }

    private fun Map<*, *>.boolean(key: String): Boolean =
        this[key] as? Boolean ?: throw IllegalArgumentException("\"$key\" must be true or false.")

    private fun Map<*, *>.int(key: String): Int {
        val value = this[key] as? Long
        return value?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE }?.toInt()
            ?: throw IllegalArgumentException("\"$key\" must be a whole number.")
    }

    private inline fun <reified T : Enum<T>> Map<*, *>.enumValue(key: String): T {
        val raw = string(key)
        return enumValues<T>().firstOrNull { it.name == raw }
            ?: throw IllegalArgumentException("has an unknown $key: $raw.")
    }

    private const val ACTION_PLAY_SOUND = "PLAY_SOUND"
    private const val MAX_CONDITION_DEPTH = 32
}
