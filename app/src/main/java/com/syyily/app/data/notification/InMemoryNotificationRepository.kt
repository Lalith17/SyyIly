package com.syyily.app.data.notification

import com.syyily.app.domain.model.CapturedNotification
import com.syyily.app.domain.repository.NotificationRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class InMemoryNotificationRepository : NotificationRepository {
    private val lock = Any()
    private val mutableNotifications = MutableStateFlow<List<CapturedNotification>>(emptyList())

    override val notifications = mutableNotifications.asStateFlow()

    override fun upsert(notification: CapturedNotification) {
        synchronized(lock) {
            val withoutExisting = mutableNotifications.value.filterNot { it.key == notification.key }
            mutableNotifications.value = (listOf(notification) + withoutExisting).take(MAX_ITEMS)
        }
    }

    override fun remove(key: String) {
        synchronized(lock) {
            mutableNotifications.value = mutableNotifications.value.filterNot { it.key == key }
        }
    }

    override fun clear() {
        synchronized(lock) {
            mutableNotifications.value = emptyList()
        }
    }

    private companion object {
        const val MAX_ITEMS = 50
    }
}
