package com.syyily.app

import android.app.Application
import androidx.room.Room
import com.syyily.app.data.notification.InMemoryNotificationRepository
import com.syyily.app.data.notification.InMemoryRuleMatchHistory
import com.syyily.app.data.sound.BundledSounds
import com.syyily.app.data.sound.SharedPreferencesKeyValueStore
import com.syyily.app.data.sound.SoundLibrary
import com.syyily.app.data.rules.RoomRuleRepository
import com.syyily.app.data.rules.RuleDatabase
import com.syyily.app.domain.repository.NotificationRepository
import com.syyily.app.domain.repository.RuleMatchHistory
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

    val soundLibrary: SoundLibrary by lazy {
        SoundLibrary(
            SharedPreferencesKeyValueStore(
                getSharedPreferences(SoundLibrary.PREFERENCES_NAME, MODE_PRIVATE),
            ),
            bundled = BundledSounds.entries(packageName),
        )
    }

    val ruleMatchHistory: RuleMatchHistory by lazy {
        InMemoryRuleMatchHistory()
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
