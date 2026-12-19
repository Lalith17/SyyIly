package com.syyily.app.data.rules

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface RuleDao {
    @Query("SELECT * FROM rules ORDER BY orderIndex ASC, id ASC")
    fun observeRules(): Flow<List<RuleEntity>>

    @Transaction
    @Query("SELECT * FROM rules ORDER BY orderIndex ASC, id ASC")
    fun observeRulesWithConditions(): Flow<List<RuleWithConditionNodes>>

    @Transaction
    @Query("SELECT * FROM rules ORDER BY orderIndex ASC, id ASC")
    suspend fun getRulesWithConditions(): List<RuleWithConditionNodes>

    @Query("SELECT * FROM rules WHERE id = :id")
    suspend fun getRule(id: String): RuleEntity?

    @Query("SELECT * FROM rules ORDER BY orderIndex ASC, id ASC")
    suspend fun getAllRules(): List<RuleEntity>

    @Query("SELECT * FROM rule_condition_nodes WHERE ruleId = :ruleId ORDER BY parentNodeId, childOrder")
    suspend fun getConditionNodes(ruleId: String): List<RuleConditionNodeEntity>

    @Upsert
    suspend fun upsertRule(rule: RuleEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertConditionNodes(nodes: List<RuleConditionNodeEntity>)

    @Query("DELETE FROM rule_condition_nodes WHERE ruleId = :ruleId")
    suspend fun deleteConditionNodes(ruleId: String)

    @Query("DELETE FROM rules WHERE id = :id")
    suspend fun deleteRule(id: String): Int

    @Query("UPDATE rules SET enabled = :enabled WHERE id = :id")
    suspend fun updateEnabled(id: String, enabled: Boolean): Int

    @Query("UPDATE rules SET orderIndex = :orderIndex WHERE id = :id")
    suspend fun updateOrder(id: String, orderIndex: Int): Int
}
