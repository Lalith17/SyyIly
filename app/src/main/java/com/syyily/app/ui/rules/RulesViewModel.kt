package com.syyily.app.ui.rules

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syyily.app.SyyIlyApplication
import com.syyily.app.data.sound.SoundDocumentResolver
import com.syyily.app.domain.repository.RuleRepository
import com.syyily.app.domain.rules.RuleAction
import com.syyily.app.domain.rules.RuleTransfer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class RulesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: RuleRepository = (application as SyyIlyApplication).ruleRepository

    val rules = repository.rules.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val unreadableRules = repository.unreadableRules.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val soundLibrary = (application as SyyIlyApplication).soundLibrary
    private val soundResolver = SoundDocumentResolver(application.contentResolver)
    private val mutableSoundNames = MutableStateFlow<Map<String, String>>(emptyMap())
    val soundNames = mutableSoundNames.asStateFlow()
    private val mutableDefaultSoundName = MutableStateFlow<String?>(null)
    /** Name of the library default sound, which rules without a custom sound play. Null when none is set. */
    val defaultSoundName = mutableDefaultSoundName.asStateFlow()
    private var refreshSoundNamesJob: Job? = null

    init {
        viewModelScope.launch {
            repository.rules.collect { refreshSoundNames() }
        }
    }

    fun refreshSoundNames() {
        refreshSoundNamesJob?.cancel()
        refreshSoundNamesJob = viewModelScope.launch {
            val references = repository.rules.first().mapNotNull { (it.action as? RuleAction.PlaySound)?.soundReference }.distinct()
            val (resolved, defaultName) = withContext(Dispatchers.IO) {
                val defaultReference = soundLibrary.defaultReference()
                val map = references.associateWith { reference -> resolveSoundName(reference) }
                map to defaultReference?.let { resolveSoundName(it) }
            }
            mutableSoundNames.value = resolved
            mutableDefaultSoundName.value = defaultName
        }
    }

    private fun resolveSoundName(reference: String): String =
        try {
            soundResolver.displayName(reference)
        } catch (_: Exception) {
            soundLibrary.entries().firstOrNull { it.reference == reference }?.name
                ?: Uri.parse(reference).lastPathSegment?.substringAfterLast('/')?.takeIf(String::isNotBlank)
                ?: "Unavailable"
        }

    private val mutableErrorMessage = MutableStateFlow<String?>(null)
    val errorMessage = mutableErrorMessage.asStateFlow()

    private val mutableTransferMessage = MutableStateFlow<String?>(null)
    val transferMessage = mutableTransferMessage.asStateFlow()

    fun clearTransferMessage() {
        mutableTransferMessage.value = null
    }

    fun setEnabled(id: String, enabled: Boolean) = perform {
        repository.setEnabled(id, enabled)
    }

    fun delete(id: String) = perform {
        repository.delete(id)
    }

    fun duplicate(id: String) = perform {
        repository.duplicate(id)
    }

    fun reorder(ids: List<String>) = perform {
        repository.reorder(ids)
    }

    fun exportRules(uri: Uri) {
        viewModelScope.launch {
            try {
                val rules = repository.rules.first()
                val text = RuleTransfer.encode(rules)
                withContext(Dispatchers.IO) {
                    val output = getApplication<Application>().contentResolver.openOutputStream(uri)
                        ?: error("Could not open the file for writing.")
                    output.bufferedWriter(Charsets.UTF_8).use { it.write(text) }
                }
                mutableTransferMessage.value = "Exported ${rules.size} ${pluralRules(rules.size)}."
            } catch (exception: Exception) {
                mutableTransferMessage.value = exception.message ?: "Could not export rules."
            }
        }
    }

    fun importRules(uri: Uri) {
        viewModelScope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    val input = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: error("Could not open the file.")
                    input.use { stream ->
                        val buffer = ByteArray(8 * 1024)
                        val out = ByteArrayOutputStream()
                        var total = 0
                        while (true) {
                            val read = stream.read(buffer)
                            if (read < 0) break
                            total += read
                            require(total <= MAX_IMPORT_BYTES) {
                                "This file is too large to import."
                            }
                            out.write(buffer, 0, read)
                        }
                        out.toString(Charsets.UTF_8.name())
                    }
                }
                val result = RuleTransfer.decode(text)
                if (result.rules.isNotEmpty()) repository.importRules(result.rules)
                mutableTransferMessage.value = buildString {
                    append("Imported ${result.rules.size} ${pluralRules(result.rules.size)}.")
                    if (result.skipped.isNotEmpty()) {
                        append(" Skipped ${result.skipped.size}:")
                        result.skipped.forEach { append("\n• ").append(it) }
                    }
                }
            } catch (exception: Exception) {
                mutableTransferMessage.value = exception.message ?: "Could not import rules."
            }
        }
    }

    private companion object {
        const val MAX_IMPORT_BYTES = 5 * 1024 * 1024
    }

    private fun pluralRules(count: Int): String = if (count == 1) "rule" else "rules"

    private fun perform(action: suspend () -> Any?) {
        viewModelScope.launch {
            mutableErrorMessage.value = null
            try {
                action()
            } catch (exception: Exception) {
                mutableErrorMessage.value = exception.message ?: "Could not update rules."
            }
        }
    }
}
