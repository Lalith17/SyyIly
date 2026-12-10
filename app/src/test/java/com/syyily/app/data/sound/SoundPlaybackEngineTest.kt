package com.syyily.app.data.sound

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SoundPlaybackEngineTest {
    @Test
    fun repeatedPlayStopsAndReleasesPreviousPlayer() {
        val factory = FakePlayerFactory()
        val focus = FakeAudioFocus()
        val engine = engine(factory, focus)

        engine.play(SOUND_URI)
        val firstPlayer = factory.players.single()
        firstPlayer.prepared()
        engine.play(SOUND_URI)

        assertEquals(1, firstPlayer.stopCount)
        assertEquals(1, firstPlayer.releaseCount)
        assertEquals(2, factory.players.size)
        assertEquals(1, focus.abandonCount)
    }

    @Test
    fun stoppingBeforePrepareReleasesPlayerAndAbandonsFocus() {
        val factory = FakePlayerFactory()
        val focus = FakeAudioFocus()
        val engine = engine(factory, focus)
        engine.play(SOUND_URI)

        engine.stop()
        factory.players.single().prepared()

        assertEquals(1, factory.players.single().releaseCount)
        assertEquals(0, factory.players.single().startCount)
        assertFalse(focus.held)
    }

    @Test
    fun focusLossStopsPlaybackAndCompletionReleasesResources() {
        val factory = FakePlayerFactory()
        val focus = FakeAudioFocus()
        val playingStates = mutableListOf<Boolean>()
        val errors = mutableListOf<String>()
        val engine = SoundPlaybackEngine(
            playerFactory = factory,
            audioFocus = focus,
            onPlayingChanged = playingStates::add,
            onError = errors::add,
        )
        engine.play(SOUND_URI)
        factory.players.single().prepared()
        focus.loseFocus()

        assertEquals(1, factory.players.single().stopCount)
        assertFalse(focus.held)
        assertTrue(errors.isEmpty())
        assertEquals(false, playingStates.last())

        engine.play(SOUND_URI)
        val secondPlayer = factory.players.last()
        secondPlayer.prepared()
        secondPlayer.complete()
        assertEquals(1, secondPlayer.releaseCount)
        assertFalse(focus.held)
    }

    @Test
    fun playbackErrorsAreReportedAndPlayerIsReleased() {
        val factory = FakePlayerFactory()
        val focus = FakeAudioFocus()
        val errors = mutableListOf<String>()
        val engine = SoundPlaybackEngine(
            playerFactory = factory,
            audioFocus = focus,
            onPlayingChanged = {},
            onError = errors::add,
        )
        engine.play(SOUND_URI)
        factory.players.single().error("Unsupported audio")

        assertEquals(listOf("Unsupported audio"), errors)
        assertEquals(1, factory.players.single().releaseCount)
        assertFalse(focus.held)
    }

    @Test
    fun invalidReferenceNeverCreatesPlayer() {
        val factory = FakePlayerFactory()
        val errors = mutableListOf<String>()
        val engine = SoundPlaybackEngine(
            playerFactory = factory,
            audioFocus = FakeAudioFocus(),
            onPlayingChanged = {},
            onError = errors::add,
        )

        engine.play("file:///private/sound.mp3")

        assertTrue(factory.players.isEmpty())
        assertEquals(1, errors.size)
    }

    @Test
    fun releaseIsIdempotentAndPreventsFurtherPlayers() {
        val factory = FakePlayerFactory()
        val errors = mutableListOf<String>()
        val engine = SoundPlaybackEngine(
            playerFactory = factory,
            audioFocus = FakeAudioFocus(),
            onPlayingChanged = {},
            onError = errors::add,
        )
        engine.play(SOUND_URI)

        engine.release()
        engine.release()
        engine.play(SOUND_URI)

        assertEquals(1, factory.players.single().releaseCount)
        assertEquals(1, errors.size)
    }

    private fun engine(factory: FakePlayerFactory, focus: FakeAudioFocus) =
        SoundPlaybackEngine(factory, focus, {}, {})

    private class FakePlayerFactory : SoundPlayerFactory {
        val players = mutableListOf<FakePlayer>()
        override fun create(): SoundPlayer = FakePlayer().also(players::add)
    }

    private class FakePlayer : SoundPlayer {
        private var onPrepared: (() -> Unit)? = null
        private var onCompletion: (() -> Unit)? = null
        private var onError: ((String?) -> Unit)? = null
        var startCount = 0
        var stopCount = 0
        var releaseCount = 0

        override fun prepare(
            reference: String,
            onPrepared: () -> Unit,
            onCompletion: () -> Unit,
            onError: (String?) -> Unit,
        ) {
            this.onPrepared = onPrepared
            this.onCompletion = onCompletion
            this.onError = onError
        }

        override fun start() {
            startCount++
        }

        override fun stop() {
            stopCount++
        }

        override fun release() {
            releaseCount++
        }

        fun prepared() = onPrepared?.invoke()
        fun complete() = onCompletion?.invoke()
        fun error(message: String) = onError?.invoke(message)
    }

    private class FakeAudioFocus : SoundAudioFocus {
        private var onFocusLost: (() -> Unit)? = null
        var held = false
        var abandonCount = 0

        override fun request(onFocusLost: () -> Unit): Boolean {
            held = true
            this.onFocusLost = onFocusLost
            return true
        }

        override fun abandon() {
            held = false
            abandonCount++
        }

        fun loseFocus() = onFocusLost?.invoke()
    }

    private companion object {
        const val SOUND_URI = "content://com.example.documents/document/audio%3A42"
    }
}
