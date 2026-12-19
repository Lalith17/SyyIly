package com.syyily.app.data.rules

import com.syyily.app.domain.rules.AllOfCondition
import com.syyily.app.domain.rules.AnyOfCondition
import com.syyily.app.domain.rules.CategoryMatchCondition
import com.syyily.app.domain.rules.CountMatchCondition
import com.syyily.app.domain.rules.NotificationField
import com.syyily.app.domain.rules.NotificationRule
import com.syyily.app.domain.rules.NotificationRuleCondition
import com.syyily.app.domain.rules.NumericComparison
import com.syyily.app.domain.rules.RuleAction
import com.syyily.app.domain.rules.TextMatchCondition
import com.syyily.app.domain.rules.TextOperator
import com.syyily.app.domain.rules.TimeWindowCondition
import com.syyily.app.domain.rules.CountUnit
import java.util.UUID

data class PersistedRule(
    val rule: RuleEntity,
    val conditionNodes: List<RuleConditionNodeEntity>,
)

class RuleEntityMapper {
    fun toEntities(rule: NotificationRule): PersistedRule {
        require(rule.action is RuleAction.PlaySound) { "Unsupported rule action." }
        val conditionNodes = mutableListOf<RuleConditionNodeEntity>()
        writeCondition(rule.condition, rule.id, null, 0, conditionNodes)
        val action = rule.action as RuleAction.PlaySound
        return PersistedRule(
            rule = RuleEntity(
                id = rule.id,
                name = rule.name,
                orderIndex = rule.order,
                enabled = rule.enabled,
                actionType = ACTION_PLAY_SOUND,
                soundReference = action.soundReference,
            ),
            conditionNodes = conditionNodes,
        )
    }

    fun toDomain(
        rule: RuleEntity,
        conditionNodes: List<RuleConditionNodeEntity>,
    ): NotificationRule {
        require(rule.actionType == ACTION_PLAY_SOUND) {
            "Unsupported stored rule action: ${rule.actionType}"
        }
        require(conditionNodes.all { it.ruleId == rule.id }) {
            "A condition node belongs to a different rule."
        }
        val roots = conditionNodes.filter { it.parentNodeId == null }
        require(roots.size == 1) { "A stored rule must have exactly one root condition." }
        val children = conditionNodes.filter { it.parentNodeId != null }
            .groupBy { it.parentNodeId }
        val visited = mutableSetOf<String>()
        val condition = readCondition(roots.single(), children, visited, 0)
        require(visited.size == conditionNodes.size) {
            "Stored condition tree contains disconnected nodes or a cycle."
        }

        return NotificationRule(
            id = rule.id,
            name = rule.name,
            order = rule.orderIndex,
            enabled = rule.enabled,
            condition = condition,
            action = RuleAction.PlaySound(rule.soundReference),
        )
    }

    private fun writeCondition(
        condition: NotificationRuleCondition,
        ruleId: String,
        parentNodeId: String?,
        childOrder: Int,
        output: MutableList<RuleConditionNodeEntity>,
    ) {
        val nodeId = UUID.randomUUID().toString()
        val node = when (condition) {
            is AllOfCondition -> RuleConditionNodeEntity(
                nodeId = nodeId,
                ruleId = ruleId,
                parentNodeId = parentNodeId,
                childOrder = childOrder,
                nodeType = NODE_ALL,
            )
            is AnyOfCondition -> RuleConditionNodeEntity(
                nodeId = nodeId,
                ruleId = ruleId,
                parentNodeId = parentNodeId,
                childOrder = childOrder,
                nodeType = NODE_ANY,
            )
            is TextMatchCondition -> RuleConditionNodeEntity(
                nodeId = nodeId,
                ruleId = ruleId,
                parentNodeId = parentNodeId,
                childOrder = childOrder,
                nodeType = NODE_TEXT,
                field = condition.field.name,
                textOperator = condition.operator.name,
                expectedText = condition.expected,
                ignoreCase = condition.ignoreCase,
            )
            is CountMatchCondition -> RuleConditionNodeEntity(
                nodeId = nodeId,
                ruleId = ruleId,
                parentNodeId = parentNodeId,
                childOrder = childOrder,
                nodeType = NODE_COUNT,
                field = condition.field.name,
                countUnit = condition.unit.name,
                numericComparison = condition.comparison.name,
                expectedCount = condition.expected,
            )
            is CategoryMatchCondition -> RuleConditionNodeEntity(
                nodeId = nodeId,
                ruleId = ruleId,
                parentNodeId = parentNodeId,
                childOrder = childOrder,
                nodeType = NODE_CATEGORY,
                expectedText = condition.expected,
            )
            is TimeWindowCondition -> RuleConditionNodeEntity(
                nodeId = nodeId,
                ruleId = ruleId,
                parentNodeId = parentNodeId,
                childOrder = childOrder,
                nodeType = NODE_TIME_WINDOW,
                expectedText = "${condition.start}-${condition.end}",
            )
            else -> throw IllegalArgumentException(
                "Unsupported condition type: ${condition::class.qualifiedName}",
            )
        }
        output += node

        val nestedConditions = when (condition) {
            is AllOfCondition -> condition.conditions
            is AnyOfCondition -> condition.conditions
            else -> emptyList()
        }
        nestedConditions.forEachIndexed { index, child ->
            writeCondition(child, ruleId, nodeId, index, output)
        }
    }

    private fun readCondition(
        node: RuleConditionNodeEntity,
        childrenByParent: Map<String?, List<RuleConditionNodeEntity>>,
        visited: MutableSet<String>,
        depth: Int,
    ): NotificationRuleCondition {
        require(depth <= MAX_TREE_DEPTH) { "Stored condition tree is too deeply nested." }
        require(visited.add(node.nodeId)) { "Stored condition tree contains a cycle." }
        val children = childrenByParent[node.nodeId].orEmpty().sortedBy { it.childOrder }
        return when (node.nodeType) {
            NODE_ALL -> AllOfCondition(
                children.map { readCondition(it, childrenByParent, visited, depth + 1) },
            )
            NODE_ANY -> AnyOfCondition(
                children.map { readCondition(it, childrenByParent, visited, depth + 1) },
            )
            NODE_TEXT -> {
                require(children.isEmpty()) { "A text condition cannot have child nodes." }
                TextMatchCondition(
                    field = enumValue(node.field, "field"),
                    operator = enumValue(node.textOperator, "text operator"),
                    expected = requireNotNull(node.expectedText) { "Text condition has no value." },
                    ignoreCase = requireNotNull(node.ignoreCase) { "Text condition has no case setting." },
                )
            }
            NODE_COUNT -> {
                require(children.isEmpty()) { "A count condition cannot have child nodes." }
                CountMatchCondition(
                    field = enumValue(node.field, "field"),
                    unit = enumValue(node.countUnit, "count unit"),
                    comparison = enumValue(node.numericComparison, "numeric comparison"),
                    expected = requireNotNull(node.expectedCount) { "Count condition has no count." },
                )
            }
            NODE_CATEGORY -> {
                require(children.isEmpty()) { "A category condition cannot have child nodes." }
                CategoryMatchCondition(
                    expected = requireNotNull(node.expectedText) { "Category condition has no value." },
                )
            }
            NODE_TIME_WINDOW -> {
                require(children.isEmpty()) { "A time window condition cannot have child nodes." }
                val parts = requireNotNull(node.expectedText) { "Time window has no value." }
                    .split("-")
                require(parts.size == 2 && parts.all(TimeWindowCondition::isValidTime)) {
                    "Stored time window is not in HH:mm-HH:mm format."
                }
                TimeWindowCondition(start = parts[0], end = parts[1])
            }
            else -> throw IllegalArgumentException("Unknown condition node type: ${node.nodeType}")
        }
    }

    private inline fun <reified T : Enum<T>> enumValue(value: String?, label: String): T {
        val requiredValue = requireNotNull(value) { "Stored condition has no $label." }
        return try {
            enumValueOf<T>(requiredValue)
        } catch (_: IllegalArgumentException) {
            throw IllegalArgumentException("Unknown stored $label: $requiredValue")
        }
    }

    private companion object {
        const val ACTION_PLAY_SOUND = "PLAY_SOUND"
        const val NODE_ALL = "ALL"
        const val NODE_ANY = "ANY"
        const val NODE_TEXT = "TEXT"
        const val NODE_COUNT = "COUNT"
        const val NODE_CATEGORY = "CATEGORY"
        const val NODE_TIME_WINDOW = "TIME_WINDOW"
        const val MAX_TREE_DEPTH = 32
    }
}
