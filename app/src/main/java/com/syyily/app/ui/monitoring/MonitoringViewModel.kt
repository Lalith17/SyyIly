package com.syyily.app.ui.monitoring

import android.app.Application
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import com.syyily.app.SyyIlyApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MonitoringViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as SyyIlyApplication).notificationRepository
    private val matchHistory = (application as SyyIlyApplication).ruleMatchHistory
    private val mutableAccessEnabled = MutableStateFlow(checkNotificationAccess())

    val notifications = repository.notifications
    val matches = matchHistory.matches
    val accessEnabled = mutableAccessEnabled.asStateFlow()

    fun clearCaptured() {
        repository.clear()
        matchHistory.clear()
    }

    fun refreshAccessStatus() {
        mutableAccessEnabled.value = checkNotificationAccess()
    }

    private fun checkNotificationAccess(): Boolean {
        return NotificationManagerCompat
            .getEnabledListenerPackages(getApplication())
            .contains(getApplication<Application>().packageName)
    }
}
