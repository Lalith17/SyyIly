package com.syyily.app.data.rules

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "rules")
data class RuleEntity(
    @PrimaryKey val id: String,
    val name: String,
    val orderIndex: Int,
    val enabled: Boolean,
    val actionType: String,
    val soundReference: String?,
)
