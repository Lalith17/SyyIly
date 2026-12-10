package com.syyily.app.domain.repository

import com.syyily.app.domain.rules.NotificationRule
import kotlinx.coroutines.flow.Flow

interface RuleRepository {
    val rules: Flow<List<NotificationRule>>

    suspend fun getRule(id: String): NotificationRule?

    suspend fun save(rule: NotificationRule)

    suspend fun delete(id: String)

    suspend fun duplicate(id: String): String

    suspend fun setEnabled(id: String, enabled: Boolean)

    suspend fun reorder(ruleIdsInOrder: List<String>)
}
