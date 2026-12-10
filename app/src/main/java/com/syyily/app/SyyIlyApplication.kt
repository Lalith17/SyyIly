package com.syyily.app

import android.app.Application
import androidx.room.Room
import com.syyily.app.data.notification.InMemoryNotificationRepository
import com.syyily.app.data.rules.RoomRuleRepository
import com.syyily.app.data.rules.RuleDatabase
import com.syyily.app.domain.repository.NotificationRepository
import com.syyily.app.domain.repository.RuleRepository
import com.syyily.app.domain.rules.NotificationRuleSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class SyyIlyApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val ruleDatabase: RuleDatabase by lazy {
        Room.databaseBuilder(
            this,
            RuleDatabase::class.java,
            "syyily_rules.db",
        ).build()
    }

    val notificationRepository: NotificationRepository by lazy {
        InMemoryNotificationRepository()
    }

    val ruleRepository: RuleRepository by lazy {
        RoomRuleRepository(ruleDatabase)
    }

    val notificationRuleSnapshot: StateFlow<NotificationRuleSnapshot> by lazy {
        ruleRepository.rules
            .map<List<com.syyily.app.domain.rules.NotificationRule>, NotificationRuleSnapshot> {
                NotificationRuleSnapshot.Loaded(it)
            }
            .stateIn(
                scope = applicationScope,
                started = SharingStarted.Eagerly,
                initialValue = NotificationRuleSnapshot.NotLoaded,
            )
    }
}
