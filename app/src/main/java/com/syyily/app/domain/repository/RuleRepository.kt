package com.syyily.app.domain.repository

import com.syyily.app.domain.rules.NotificationRule
import kotlinx.coroutines.flow.Flow

interface RuleRepository {
    val rules: Flow<List<NotificationRule>>

    /** Saved rules that cannot be read back. They are left out of [rules] but can still be deleted or reordered past. */
    val unreadableRules: Flow<List<UnreadableRule>>

    suspend fun getRule(id: String): NotificationRule?

    suspend fun save(rule: NotificationRule)

    suspend fun delete(id: String)

    suspend fun duplicate(id: String): String

    suspend fun setEnabled(id: String, enabled: Boolean)

    /** Orders the readable rules as given. Unreadable rules keep their relative order after them. */
    suspend fun reorder(ruleIdsInOrder: List<String>)

    /** Appends the rules after the saved ones, in the given order. Their `order` values are ignored. */
    suspend fun importRules(rules: List<NotificationRule>)
}

data class UnreadableRule(val id: String, val name: String)
