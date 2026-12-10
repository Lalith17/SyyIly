package com.syyily.app.service

import android.app.Notification
import android.app.Notification.MessagingStyle
import android.content.pm.PackageManager
import android.os.Build
import android.os.BadParcelableException
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.syyily.app.SyyIlyApplication
import com.syyily.app.data.sound.AndroidAudioFocusController
import com.syyily.app.data.sound.AndroidMediaPlayerAdapter
import com.syyily.app.data.sound.SoundPlaybackEngine
import com.syyily.app.domain.model.CapturedNotification
import com.syyily.app.domain.rules.NotificationRuleEventProcessor
import com.syyily.app.domain.rules.NotificationRuleSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class NotificationCaptureService : NotificationListenerService() {
    private lateinit var playbackEngine: SoundPlaybackEngine
    private lateinit var serviceScope: CoroutineScope
    private lateinit var commands: Channel<ServiceCommand>

    override fun onCreate() {
        super.onCreate()
        playbackEngine = SoundPlaybackEngine(
            playerFactory = { AndroidMediaPlayerAdapter(this) },
            audioFocus = AndroidAudioFocusController(this),
            onPlayingChanged = {},
            onError = {},
        )
        serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        commands = Channel(Channel.UNLIMITED)

        serviceScope.launch {
            val app = application as SyyIlyApplication
            val processor = NotificationRuleEventProcessor()
            launch {
                app.notificationRuleSnapshot.collect { snapshot ->
                    commands.send(ServiceCommand.RulesChanged(snapshot))
                }
            }
            for (command in commands) {
                when (command) {
                    is ServiceCommand.RulesChanged -> {
                        playSounds(processor.updateRules(command.snapshot))
                    }
                    is ServiceCommand.NotificationPosted -> {
                        playSounds(processor.onNotificationPosted(command.notification))
                    }
                    is ServiceCommand.NotificationRemoved -> {
                        processor.onNotificationRemoved(command.key)
                    }
                }
            }
        }
    }

    override fun onNotificationPosted(statusBarNotification: StatusBarNotification) {
        val packageName = statusBarNotification.packageName
        val notification = statusBarNotification.notification
        val extras = try {
            notification.extras
        } catch (_: BadParcelableException) {
            null
        }

        val title = extras?.let(::extractTitle)
        val text = extras?.let(::extractText)
        val sender = extras?.let(::extractSender)

        val capturedNotification = CapturedNotification(
            key = statusBarNotification.key,
            packageName = packageName,
            applicationLabel = getApplicationLabel(packageName),
            title = title,
            text = text,
            postedAtMillis = statusBarNotification.postTime,
            sender = sender,
        )
        (application as SyyIlyApplication).notificationRepository.upsert(capturedNotification)
        commands.trySend(ServiceCommand.NotificationPosted(capturedNotification))
    }

    override fun onNotificationRemoved(statusBarNotification: StatusBarNotification) {
        (application as SyyIlyApplication).notificationRepository.remove(statusBarNotification.key)
        commands.trySend(ServiceCommand.NotificationRemoved(statusBarNotification.key))
    }

    override fun onDestroy() {
        commands.close()
        serviceScope.cancel()
        playbackEngine.release()
        super.onDestroy()
    }

    private suspend fun playSounds(references: List<String>) {
        references.forEach { reference ->
            withContext(Dispatchers.Main.immediate) {
                playbackEngine.play(reference)
            }
        }
    }

    private fun getApplicationLabel(packageName: String): String {
        return try {
            packageManager.getApplicationInfo(packageName, 0)
                .let(packageManager::getApplicationLabel)
                .toString()
        } catch (_: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    private fun extractTitle(extras: android.os.Bundle): String? {
        return safelyReadNotificationField {
            extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.takeIf { it.isNotBlank() }
        }
    }

    private fun extractText(extras: android.os.Bundle): String? {
        return safelyReadNotificationField {
            val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                ?: extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.lastOrNull()
            text?.toString()?.takeIf { it.isNotBlank() }
        }
    }

    private fun extractSender(extras: android.os.Bundle): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null
        }

        return safelyReadNotificationField {
            val messages = MessagingStyle.Message.getMessagesFromBundleArray(
                extras.getParcelableArray(Notification.EXTRA_MESSAGES),
            )
            val lastMessage = messages.lastOrNull() ?: return@safelyReadNotificationField null
            val senderName = lastMessage.senderPerson?.name?.toString()
            (senderName ?: lastMessage.sender?.toString())?.takeIf { it.isNotBlank() }
        }
    }

    private inline fun safelyReadNotificationField(read: () -> String?): String? {
        return try {
            read()
        } catch (_: BadParcelableException) {
            null
        } catch (_: ClassCastException) {
            null
        }
    }

    private sealed interface ServiceCommand {
        data class RulesChanged(val snapshot: NotificationRuleSnapshot) : ServiceCommand
        data class NotificationPosted(val notification: CapturedNotification) : ServiceCommand
        data class NotificationRemoved(val key: String) : ServiceCommand
    }
}
