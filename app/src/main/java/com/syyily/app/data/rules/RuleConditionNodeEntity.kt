package com.syyily.app.data.rules

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Embedded
import androidx.room.Relation

@Entity(
    tableName = "rule_condition_nodes",
    foreignKeys = [
        ForeignKey(
            entity = RuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["ruleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("ruleId"),
        Index(value = ["ruleId", "parentNodeId", "childOrder"]),
    ],
)
data class RuleConditionNodeEntity(
    @PrimaryKey val nodeId: String,
    val ruleId: String,
    val parentNodeId: String?,
    val childOrder: Int,
    val nodeType: String,
    val field: String? = null,
    val textOperator: String? = null,
    val expectedText: String? = null,
    val ignoreCase: Boolean? = null,
    val countUnit: String? = null,
    val numericComparison: String? = null,
    val expectedCount: Int? = null,
)

data class RuleWithConditionNodes(
    @Embedded val rule: RuleEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "ruleId",
    )
    val conditionNodes: List<RuleConditionNodeEntity>,
)
