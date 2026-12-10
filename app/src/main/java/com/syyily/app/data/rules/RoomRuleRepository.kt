package com.syyily.app.data.rules

import androidx.room.withTransaction
import com.syyily.app.domain.repository.RuleRepository
import com.syyily.app.domain.rules.NotificationRule
import com.syyily.app.domain.rules.RuleValidator
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoomRuleRepository(
    private val database: RuleDatabase,
    private val mapper: RuleEntityMapper = RuleEntityMapper(),
) : RuleRepository {
    private val dao = database.ruleDao()

    override val rules: Flow<List<NotificationRule>> =
        dao.observeRulesWithConditions().map { storedRules ->
            storedRules.map { mapper.toDomain(it.rule, it.conditionNodes) }
        }

    override suspend fun getRule(id: String): NotificationRule? {
        return database.withTransaction {
            val rule = dao.getRule(id) ?: return@withTransaction null
            mapper.toDomain(rule, dao.getConditionNodes(id))
        }
    }

    override suspend fun save(rule: NotificationRule) {
        val errors = RuleValidator.validate(rule)
        require(errors.isEmpty()) { errors.joinToString(separator = " ") }
        val persisted = mapper.toEntities(rule)
        database.withTransaction {
            dao.upsertRule(persisted.rule)
            dao.deleteConditionNodes(rule.id)
            dao.insertConditionNodes(persisted.conditionNodes)
        }
    }

    override suspend fun delete(id: String) {
        database.withTransaction {
            dao.deleteRule(id)
        }
    }

    override suspend fun duplicate(id: String): String {
        return database.withTransaction {
            val storedRule = dao.getRule(id)
                ?: throw IllegalArgumentException("Rule no longer exists.")
            val existing = mapper.toDomain(storedRule, dao.getConditionNodes(id))
            val duplicate = existing.copy(
                id = UUID.randomUUID().toString(),
                name = "${existing.name} (copy)",
                order = dao.getAllRules().maxOfOrNull { it.orderIndex }?.plus(1) ?: 0,
            )
            val persisted = mapper.toEntities(duplicate)
            dao.upsertRule(persisted.rule)
            dao.insertConditionNodes(persisted.conditionNodes)
            duplicate.id
        }
    }

    override suspend fun setEnabled(id: String, enabled: Boolean) {
        check(dao.updateEnabled(id, enabled) == 1) { "Rule no longer exists." }
    }

    override suspend fun reorder(ruleIdsInOrder: List<String>) {
        database.withTransaction {
            val existingIds = dao.getAllRules().map { it.id }
            require(ruleIdsInOrder.size == existingIds.size) {
                "The reordered list does not contain every saved rule."
            }
            require(ruleIdsInOrder.toSet().size == ruleIdsInOrder.size) {
                "The reordered list contains duplicate rule IDs."
            }
            require(ruleIdsInOrder.toSet() == existingIds.toSet()) {
                "The reordered list does not match the saved rules."
            }
            ruleIdsInOrder.forEachIndexed { index, id ->
                check(dao.updateOrder(id, index) == 1) { "Rule no longer exists." }
            }
        }
    }
}
