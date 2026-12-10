package com.syyily.app.data.rules

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [RuleEntity::class, RuleConditionNodeEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class RuleDatabase : RoomDatabase() {
    abstract fun ruleDao(): RuleDao
}
