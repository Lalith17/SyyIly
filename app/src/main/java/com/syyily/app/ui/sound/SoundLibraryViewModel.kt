package com.syyily.app.ui.sound

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syyily.app.SyyIlyApplication
import com.syyily.app.data.sound.AndroidAudioFocusController
import com.syyily.app.data.sound.AndroidMediaPlayerAdapter
import com.syyily.app.data.sound.SoundDocumentResolver
import com.syyily.app.data.sound.SoundLibrary
import com.syyily.app.data.sound.SoundLibraryEntry
import com.syyily.app.data.sound.SoundPlaybackEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SoundLibraryUiState(
    val defaultEntry: SoundLibraryEntry? = null,
    val bundledEntries: List<SoundLibraryEntry> = emptyList(),
    val entries: List<SoundLibraryEntry> = emptyList(),
    val previewingReference: String? = null,
    val message: String? = null,
)

class SoundLibraryViewModel(application: Application) : AndroidViewModel(application) {
    private val soundLibrary: SoundLibrary = (application as SyyIlyApplication).soundLibrary
    private val soundResolver = SoundDocumentResolver(application.contentResolver)
    private val mutableUiState = MutableStateFlow(SoundLibraryUiState())
    private var messageJob: Job? = null
    private var pendingPreviewReference: String? = null
    private val soundPlayback = SoundPlaybackEngine(
        playerFactory = { AndroidMediaPlayerAdapter(application) },
        audioFocus = AndroidAudioFocusController(application),
        onPlayingChanged = { isPlaying ->
            mutableUiState.update {
                it.copy(previewingReference = if (isPlaying) pendingPreviewReference else null)
            }
            if (!isPlaying) pendingPreviewReference = null
        },
        onError = { message ->
            pendingPreviewReference = null
            showMessage(message)
        },
    )

    val uiState = mutableUiState.asStateFlow()

    init {
        refresh()
    }

    fun preview(entry: SoundLibraryEntry) {
        if (mutableUiState.value.previewingReference == entry.reference) {
            stopPreview()
            return
        }
        pendingPreviewReference = entry.reference
        soundPlayback.play(entry.reference)
    }

    fun stopPreview() {
        pendingPreviewReference = null
        soundPlayback.stop()
    }

    override fun onCleared() {
        soundPlayback.release()
        super.onCleared()
    }

    /** Adds a picked file to the library without changing the default. The entry is saved only if Android grants lasting access. */
    fun pickFile(uri: Uri) {
        viewModelScope.launch {
            val reference = uri.toString()
            val (name, persisted) = try {
                withContext(Dispatchers.IO) {
                    val resolvedName = soundResolver.displayName(reference)
                    val granted = soundResolver.takePersistableAccess(reference)
                    if (granted) {
                        soundLibrary.remember(SoundLibraryEntry(resolvedName, reference))
                    }
                    resolvedName to granted
                }
            } catch (exception: Exception) {
                showMessage(exception.message ?: "The selected sound is unavailable.")
                return@launch
            }
            if (!persisted) {
                showMessage("Android did not allow lasting access to $name, so it was not added.")
                return@launch
            }
            refresh(message = "$name was added to your library.")
        }
    }

    fun setDefault(entry: SoundLibraryEntry) {
        viewModelScope.launch {
            val hasAccess = withContext(Dispatchers.IO) {
                val allowed = soundResolver.hasPersistedAccess(entry.reference)
                if (allowed) {
                    soundLibrary.remember(entry)
                    soundLibrary.setDefaultReference(entry.reference)
                }
                allowed
            }
            if (!hasAccess) {
                refresh(message = "SyyIly no longer has access to ${entry.name}. Pick the file again.")
                return@launch
            }
            refresh(message = "${entry.name} is now the default sound.")
        }
    }

    fun clearDefault() {
        soundLibrary.setDefaultReference(null)
        refresh(message = "Default sound removed. Rules without a sound will use the notification's own sound.")
    }

    private fun refresh(message: String? = null) {
        val entries = soundLibrary.entries()
        val defaultReference = soundLibrary.defaultReference()
        mutableUiState.update {
            it.copy(
                defaultEntry = defaultReference?.let { reference ->
                    soundLibrary.allEntries().firstOrNull { entry -> entry.reference == reference }
                        ?: SoundLibraryEntry(name = "Unknown sound", reference = reference)
                },
                bundledEntries = soundLibrary.bundledEntries(),
                entries = entries,
            )
        }
        if (message != null) showMessage(message)
    }

    /** Shows the message briefly, replacing any message already on screen. */
    private fun showMessage(message: String) {
        messageJob?.cancel()
        mutableUiState.update { it.copy(message = message) }
        messageJob = viewModelScope.launch {
            delay(MESSAGE_DURATION_MS)
            mutableUiState.update { it.copy(message = null) }
        }
    }

    private companion object {
        const val MESSAGE_DURATION_MS = 3_000L
    }
}

