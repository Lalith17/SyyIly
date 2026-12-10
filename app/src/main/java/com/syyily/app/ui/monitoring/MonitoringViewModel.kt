package com.syyily.app.ui.monitoring

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.AndroidViewModel
import com.syyily.app.SyyIlyApplication
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MonitoringViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = (application as SyyIlyApplication).notificationRepository
    private val mutableAccessEnabled = MutableStateFlow(checkNotificationAccess())

    val notifications = repository.notifications
    val accessEnabled = mutableAccessEnabled.asStateFlow()

    private val nextNotificationId = AtomicInteger(1)

    fun refreshAccessStatus() {
        mutableAccessEnabled.value = checkNotificationAccess()
    }

    fun postMockNotification(sample: MockNotificationSample): Boolean {
        val application = getApplication<Application>()
        val notificationManager = application.getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(
            NotificationChannel(
                MOCK_NOTIFICATION_CHANNEL_ID,
                "Notification test samples",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val managerCompat = NotificationManagerCompat.from(application)
        if (
            !managerCompat.areNotificationsEnabled() ||
            notificationManager.getNotificationChannel(MOCK_NOTIFICATION_CHANNEL_ID).importance ==
            NotificationManager.IMPORTANCE_NONE
        ) {
            return false
        }

        val builder = NotificationCompat.Builder(application, MOCK_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(sample.title)
            .setContentText(sample.text)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText(sample.text),
            )
            .setCategory(sample.category)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)

        if (sample.sender != null) {
            val sender = Person.Builder().setName(sample.sender).build()
            builder.setStyle(
                NotificationCompat.MessagingStyle(Person.Builder().setName("You").build())
                    .addMessage(sample.text, System.currentTimeMillis(), sender)
                    .setConversationTitle(sample.title),
            )
        }

        managerCompat.notify(nextNotificationId.getAndIncrement(), builder.build())
        return true
    }

    private fun checkNotificationAccess(): Boolean {
        return NotificationManagerCompat
            .getEnabledListenerPackages(getApplication())
            .contains(getApplication<Application>().packageName)
    }

    private companion object {
        const val MOCK_NOTIFICATION_CHANNEL_ID = "mock_notification_samples"
    }
}

enum class MockNotificationSample(
    val title: String,
    val text: String,
    val category: String,
    val sender: String? = null,
) {
    CHAT(
        title = "Team chat",
        text = "Are we still meeting at 3?",
        category = NotificationCompat.CATEGORY_MESSAGE,
        sender = "Alex",
    ),
    EMAIL(
        title = "New email",
        text = "Your emulator test report is ready.",
        category = NotificationCompat.CATEGORY_EMAIL,
    ),
    REMINDER(
        title = "Take a break",
        text = "You've been testing for a while. Stretch your legs!",
        category = NotificationCompat.CATEGORY_REMINDER,
    ),
}
