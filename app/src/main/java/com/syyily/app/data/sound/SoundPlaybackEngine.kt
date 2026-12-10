package com.syyily.app.data.sound

interface SoundPlayer {
    fun prepare(
        reference: String,
        onPrepared: () -> Unit,
        onCompletion: () -> Unit,
        onError: (String?) -> Unit,
    )

    fun start()
    fun stop()
    fun release()
}

fun interface SoundPlayerFactory {
    fun create(): SoundPlayer
}

interface SoundAudioFocus {
    fun request(onFocusLost: () -> Unit): Boolean
    fun abandon()
}

class SoundPlaybackEngine(
    private val playerFactory: SoundPlayerFactory,
    private val audioFocus: SoundAudioFocus,
    private val onPlayingChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var player: SoundPlayer? = null
    private var released = false

    fun play(reference: String) {
        if (released) {
            onError("Sound preview is no longer available.")
            return
        }
        stop()
        try {
            SoundReference.validate(reference)
            if (!audioFocus.request { stop() }) {
                throw IllegalStateException("Audio focus is unavailable. Try previewing again.")
            }
            val newPlayer = playerFactory.create()
            player = newPlayer
            newPlayer.prepare(
                reference = reference,
                onPrepared = {
                    if (player === newPlayer) {
                        try {
                            newPlayer.start()
                            onPlayingChanged(true)
                        } catch (exception: Exception) {
                            fail(newPlayer, exception.message)
                        }
                    }
                },
                onCompletion = { finish(newPlayer) },
                onError = { message ->
                    fail(newPlayer, message)
                },
            )
        } catch (exception: Exception) {
            player?.let(::dispose)
            player = null
            audioFocus.abandon()
            onPlayingChanged(false)
            onError(exception.message ?: "Could not preview this sound.")
        }
    }

    fun stop() {
        val activePlayer = player
        player = null
        if (activePlayer != null) {
            try {
                activePlayer.stop()
            } catch (_: IllegalStateException) {
                // A player can be stopped before asynchronous preparation finishes.
            } finally {
                activePlayer.release()
            }
        }
        if (activePlayer != null) audioFocus.abandon()
        onPlayingChanged(false)
    }

    fun release() {
        if (released) return
        stop()
        released = true
    }

    private fun finish(finishedPlayer: SoundPlayer) {
        if (player !== finishedPlayer) return
        player = null
        finishedPlayer.release()
        audioFocus.abandon()
        onPlayingChanged(false)
    }

    private fun fail(failedPlayer: SoundPlayer, message: String?) {
        if (player !== failedPlayer) return
        player = null
        dispose(failedPlayer)
        audioFocus.abandon()
        onPlayingChanged(false)
        onError(message?.takeIf(String::isNotBlank) ?: "Could not play this sound. It may be missing or unsupported.")
    }

    private fun dispose(activePlayer: SoundPlayer) {
        try {
            activePlayer.stop()
        } catch (_: IllegalStateException) {
            // The player may not have reached the prepared state.
        } finally {
            activePlayer.release()
        }
    }
}
