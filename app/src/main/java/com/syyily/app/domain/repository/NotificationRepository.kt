package com.syyily.app.domain.repository

import com.syyily.app.domain.model.CapturedNotification
import kotlinx.coroutines.flow.StateFlow

interface NotificationRepository {
    val notifications: StateFlow<List<CapturedNotification>>

    fun upsert(notification: CapturedNotification)

    fun remove(key: String)

    fun clear()
}
