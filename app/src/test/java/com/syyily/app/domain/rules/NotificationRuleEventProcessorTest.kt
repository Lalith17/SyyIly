package com.syyily.app.domain.rules

import com.syyily.app.data.sound.SoundAudioFocus
import com.syyily.app.data.sound.SoundPlaybackEngine
import com.syyily.app.data.sound.SoundPlayer
import com.syyily.app.data.sound.SoundPlayerFactory
import com.syyily.app.domain.model.CapturedNotification
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationRuleEventProcessorTest {
    @Test
    fun firstEnabledMatchingRuleIsPlayedAndLowerRulesAreNotEvaluated() {
        var lowerRuleEvaluations = 0
        val processor = loadedProcessor(
            rule("first", order = 0, sound = SOUND_ONE),
            rule("lower", order = 1, sound = SOUND_TWO) {
                lowerRuleEvaluations++
                true
            },
        )

        assertEquals(listOf(SOUND_ONE), processor.onNotificationPosted(notification()))
        assertEquals(0, lowerRuleEvaluations)
    }

    @Test
    fun noMatchDoesNothing() {
        val processor = loadedProcessor(rule("no-match", order = 0, sound = null, matches = false))

        assertTrue(processor.onNotificationPosted(notification()).isEmpty())
    }

    @Test
    fun disabledRuleIsSkipped() {
        val processor = loadedProcessor(
            rule("disabled", order = 0, sound = SOUND_ONE, enabled = false),
            rule("enabled", order = 1, sound = SOUND_TWO),
        )

        assertEquals(listOf(SOUND_TWO), processor.onNotificationPosted(notification()))
    }

    @Test
    fun reorderingLoadedRulesChangesTheWinner() {
        val first = rule("first", order = 0, sound = SOUND_ONE)
        val second = rule("second", order = 1, sound = SOUND_TWO)
        val processor = NotificationRuleEventProcessor()
        processor.updateRules(NotificationRuleSnapshot.Loaded(listOf(first, second)))

        assertEquals(listOf(SOUND_ONE), processor.onNotificationPosted(notification(key = "one")))

        processor.updateRules(NotificationRuleSnapshot.Loaded(listOf(first.copy(order = 1), second.copy(order = 0))))

        assertEquals(listOf(SOUND_TWO), processor.onNotificationPosted(notification(key = "two")))
    }

    @Test
    fun nullSoundDoesNotPlayOrFallThroughToLowerMatchingRule() {
        var lowerRuleEvaluations = 0
        val processor = loadedProcessor(
            rule("winner", order = 0, sound = null),
            rule("lower", order = 1, sound = SOUND_TWO) {
                lowerRuleEvaluations++
                true
            },
        )

        assertTrue(processor.onNotificationPosted(notification()).isEmpty())
        assertEquals(0, lowerRuleEvaluations)
    }

    @Test
    fun inaccessibleWinningSoundIsReportedWithoutTryingLowerRules() {
        val playerFactory = FakePlayerFactory()
        val errors = mutableListOf<String>()
        val processor = loadedProcessor(
            rule("winner", order = 0, sound = SOUND_ONE),
            rule("lower", order = 1, sound = SOUND_TWO),
        )
        val winningSounds = processor.onNotificationPosted(notification())
        val playback = SoundPlaybackEngine(
            playerFactory = playerFactory,
            audioFocus = FakeAudioFocus(),
            onPlayingChanged = {},
            onError = errors::add,
        )

        winningSounds.forEach(playback::play)
        playerFactory.players.single().fail("Sound is unavailable")

        assertEquals(listOf("Sound is unavailable"), errors)
        assertEquals(listOf(SOUND_ONE), playerFactory.references)
        assertEquals(1, playerFactory.players.size)
    }

    @Test
    fun duplicateCallbackIsSuppressedButChangedNotificationUpdateIsEvaluated() {
        val processor = loadedProcessor(rule("always", order = 0, sound = SOUND_ONE))
        val initial = notification()

        assertEquals(listOf(SOUND_ONE), processor.onNotificationPosted(initial))
        assertTrue(processor.onNotificationPosted(initial).isEmpty())
        assertEquals(
            listOf(SOUND_ONE),
            processor.onNotificationPosted(initial.copy(text = "A distinct message", postedAtMillis = 2L)),
        )
    }

    @Test
    fun removalClearsDeduplicationState() {
        val processor = loadedProcessor(rule("always", order = 0, sound = SOUND_ONE))
        val notification = notification()

        assertEquals(listOf(SOUND_ONE), processor.onNotificationPosted(notification))
        processor.onNotificationRemoved(notification.key)
        assertEquals(listOf(SOUND_ONE), processor.onNotificationPosted(notification))
    }

    @Test
    fun eventsWaitUntilRoomRulesAreLoaded() {
        val processor = NotificationRuleEventProcessor()
        val queued = notification()

        assertTrue(processor.onNotificationPosted(queued).isEmpty())
        assertEquals(
            listOf(SOUND_ONE),
            processor.updateRules(NotificationRuleSnapshot.Loaded(listOf(rule("loaded", 0, SOUND_ONE)))),
        )
    }

    private fun loadedProcessor(vararg rules: NotificationRule) =
        NotificationRuleEventProcessor().apply {
            updateRules(NotificationRuleSnapshot.Loaded(rules.toList()))
        }

    private fun rule(
        id: String,
        order: Int,
        sound: String?,
        enabled: Boolean = true,
        matches: Boolean = true,
        condition: (() -> Boolean)? = null,
    ) = NotificationRule(
        id = id,
        name = id,
        order = order,
        enabled = enabled,
        condition = NotificationRuleCondition { condition?.invoke() ?: matches },
        action = RuleAction.PlaySound(sound),
    )

    private fun notification(
        key: String = "notification-key",
    ) = CapturedNotification(
        key = key,
        packageName = "example.app",
        applicationLabel = "Example",
        title = "A title",
        text = "Some text",
        postedAtMillis = 1L,
        sender = "A sender",
    )

    private class FakePlayerFactory : SoundPlayerFactory {
        val players = mutableListOf<FakePlayer>()
        val references = mutableListOf<String>()

        override fun create(): SoundPlayer = FakePlayer(references).also(players::add)
    }

    private class FakePlayer(private val references: MutableList<String>) : SoundPlayer {
        private var error: ((String?) -> Unit)? = null

        override fun prepare(
            reference: String,
            onPrepared: () -> Unit,
            onCompletion: () -> Unit,
            onError: (String?) -> Unit,
        ) {
            references += reference
            this.error = onError
        }

        override fun start() = Unit
        override fun stop() = Unit
        override fun release() = Unit

        fun fail(message: String) {
            error?.invoke(message)
        }
    }

    private class FakeAudioFocus : SoundAudioFocus {
        override fun request(onFocusLost: () -> Unit) = true
        override fun abandon() = Unit
    }

    private companion object {
        const val SOUND_ONE = "content://example.documents/document/audio%3A1"
        const val SOUND_TWO = "content://example.documents/document/audio%3A2"
    }
}
