package com.syyily.app.data.sound

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri

class AndroidMediaPlayerAdapter(context: Context) : SoundPlayer {
    private val appContext = context.applicationContext
    private val mediaPlayer = MediaPlayer().apply {
        setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build(),
        )
    }

    override fun prepare(
        reference: String,
        onPrepared: () -> Unit,
        onCompletion: () -> Unit,
        onError: (String?) -> Unit,
    ) {
        mediaPlayer.setOnPreparedListener { onPrepared() }
        mediaPlayer.setOnCompletionListener { onCompletion() }
        mediaPlayer.setOnErrorListener { _, what, extra ->
            onError("Could not play this sound (audio error $what/$extra). It may be unsupported.")
            true
        }
        mediaPlayer.setDataSource(appContext, Uri.parse(reference))
        mediaPlayer.prepareAsync()
    }

    override fun start() = mediaPlayer.start()

    override fun stop() = mediaPlayer.stop()

    override fun release() = mediaPlayer.release()
}

class AndroidAudioFocusController(context: Context) : SoundAudioFocus {
    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var focusRequest: AudioFocusRequest? = null

    override fun request(onFocusLost: () -> Unit): Boolean {
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            .setOnAudioFocusChangeListener { change ->
                if (change != AudioManager.AUDIOFOCUS_GAIN) onFocusLost()
            }
            .build()
        focusRequest = request
        return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    override fun abandon() {
        focusRequest?.let(audioManager::abandonAudioFocusRequest)
        focusRequest = null
    }
}
