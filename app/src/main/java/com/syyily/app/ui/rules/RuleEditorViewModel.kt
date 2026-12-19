package com.syyily.app.ui.rules

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syyily.app.SyyIlyApplication
import com.syyily.app.data.sound.AndroidAudioFocusController
import com.syyily.app.data.sound.AndroidMediaPlayerAdapter
import com.syyily.app.data.sound.SoundDocumentResolver
import com.syyily.app.data.sound.SoundLibraryEntry
import com.syyily.app.data.sound.SoundPlaybackEngine
import com.syyily.app.domain.repository.RuleRepository
import com.syyily.app.domain.rules.AllOfCondition
import com.syyily.app.domain.rules.AnyOfCondition
import com.syyily.app.domain.rules.CategoryMatchCondition
import com.syyily.app.domain.rules.CountMatchCondition
import com.syyily.app.domain.rules.NotificationField
import com.syyily.app.domain.rules.NotificationRule
import com.syyily.app.domain.rules.NotificationRuleCondition
import com.syyily.app.domain.rules.NumericComparison
import com.syyily.app.domain.rules.RuleAction
import com.syyily.app.domain.rules.RuleValidator
import com.syyily.app.domain.rules.TextMatchCondition
import com.syyily.app.domain.rules.TextOperator
import com.syyily.app.domain.rules.TimeWindowCondition
import com.syyily.app.domain.rules.CountUnit
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class RuleEditorUiState(
    val ruleId: String? = null,
    val name: String = "",
    val enabled: Boolean = true,
    val condition: NotificationRuleCondition = AllOfCondition(emptyList()),
    val soundReference: String? = null,
    val soundName: String? = null,
    val soundNameLoading: Boolean = false,
    val soundNotice: String? = null,
    val soundLibraryEntries: List<SoundLibraryEntry> = emptyList(),
    val defaultSoundReference: String? = null,
    val showSoundLibrary: Boolean = false,
    val previewPlaying: Boolean = false,
    val saving: Boolean = false,
    val hasUnsavedChanges: Boolean = false,
    val errorMessage: String? = null,
)

class RuleEditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: RuleRepository = (application as SyyIlyApplication).ruleRepository
    private val soundResolver = SoundDocumentResolver(application.contentResolver)
    private val soundLibrary = (application as SyyIlyApplication).soundLibrary
    private val mutableUiState = MutableStateFlow(RuleEditorUiState())
    private var soundResolutionRequest = 0
    private var loadJob: Job? = null
    private var initialDraft = DraftSnapshot()

    private data class DraftSnapshot(
        val name: String = "",
        val enabled: Boolean = true,
        val condition: NotificationRuleCondition = AllOfCondition(emptyList()),
        val soundReference: String? = null,
    )

    private fun RuleEditorUiState.toDraft() = DraftSnapshot(
        name = name,
        enabled = enabled,
        condition = condition,
        soundReference = soundReference,
    )

    private fun RuleEditorUiState.withDirtyState(): RuleEditorUiState =
        copy(hasUnsavedChanges = toDraft() != initialDraft)
    private val soundPlayback = SoundPlaybackEngine(
        playerFactory = { AndroidMediaPlayerAdapter(application) },
        audioFocus = AndroidAudioFocusController(application),
        onPlayingChanged = { isPlaying ->
            mutableUiState.update { it.copy(previewPlaying = isPlaying) }
        },
        onError = { message ->
            mutableUiState.update { it.copy(errorMessage = message) }
        },
    )

    val uiState = mutableUiState.asStateFlow()

    fun load(ruleId: String?) {
        soundPlayback.stop()
        loadJob?.cancel()
        val request = ++soundResolutionRequest
        loadJob = viewModelScope.launch {
            val emptyState = RuleEditorUiState(ruleId = ruleId).withSoundLibrary()
            initialDraft = emptyState.toDraft()
            mutableUiState.value = emptyState
            if (ruleId == null) return@launch
            try {
                val rule = repository.getRule(ruleId)
                    ?: throw IllegalArgumentException("This rule no longer exists.")
                val loadedState = RuleEditorUiState(
                    ruleId = rule.id,
                    name = rule.name,
                    enabled = rule.enabled,
                    condition = rule.condition,
                    soundReference = (rule.action as? RuleAction.PlaySound)?.soundReference,
                    soundNameLoading = (rule.action as? RuleAction.PlaySound)?.soundReference != null,
                ).withSoundLibrary()
                initialDraft = loadedState.toDraft()
                mutableUiState.value = loadedState
                val soundReference = (rule.action as? RuleAction.PlaySound)?.soundReference
                if (soundReference != null) {
                    try {
                        val soundName = withContext(Dispatchers.IO) {
                            soundResolver.displayName(soundReference)
                        }
                        if (soundResolutionRequest == request) {
                            mutableUiState.update {
                                it.copy(soundName = soundName, soundNameLoading = false)
                            }
                        }
                    } catch (exception: Exception) {
                        if (soundResolutionRequest == request) {
                            mutableUiState.update {
                                it.copy(
                                    soundNameLoading = false,
                                    errorMessage = exception.message ?: "The selected sound is unavailable.",
                                )
                            }
                        }
                    }
                }
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(errorMessage = exception.message ?: "Could not load this rule.")
                }
            }
        }
    }

    fun updateName(name: String) {
        mutableUiState.update { it.copy(name = name, errorMessage = null).withDirtyState() }
    }

    fun pickNewSound(uri: Uri) {
        soundPlayback.stop()
        val request = ++soundResolutionRequest
        // Resolve the name first: read access from the picker is still valid at this point.
        viewModelScope.launch {
            val reference = uri.toString()
            try {
                val (soundName, permissionPersisted) = withContext(Dispatchers.IO) {
                    val name = soundResolver.displayName(reference)
                    val persisted = soundResolver.takePersistableAccess(reference)
                    if (persisted) {
                        soundLibrary.remember(SoundLibraryEntry(name, reference))
                    }
                    name to persisted
                }
                applySound(reference, soundName, permissionPersisted, request)
            } catch (exception: Exception) {
                if (soundResolutionRequest == request) {
                    mutableUiState.update {
                        it.copy(errorMessage = exception.message ?: "The selected sound is unavailable.")
                    }
                }
            }
        }
    }

    fun chooseLibrarySound(entry: SoundLibraryEntry) {
        soundPlayback.stop()
        val request = ++soundResolutionRequest
        viewModelScope.launch {
            val hasAccess = withContext(Dispatchers.IO) {
                soundResolver.hasPersistedAccess(entry.reference)
            }
            if (!hasAccess) {
                mutableUiState.update {
                    it.copy(
                        showSoundLibrary = false,
                        errorMessage = "SyyIly no longer has access to ${entry.name}. Pick the file again.",
                    )
                }
                return@launch
            }
            withContext(Dispatchers.IO) { soundLibrary.remember(entry) }
            applySound(entry.reference, entry.name, permissionPersisted = true, request = request)
        }
    }

    fun openSoundLibrary() {
        mutableUiState.update { it.copy(showSoundLibrary = true) }
    }

    fun closeSoundLibrary() {
        mutableUiState.update { it.copy(showSoundLibrary = false) }
    }

    private fun applySound(reference: String, soundName: String, permissionPersisted: Boolean, request: Int) {
        if (soundResolutionRequest != request) return
        mutableUiState.update {
            it.copy(
                soundReference = reference,
                soundName = soundName,
                soundNameLoading = false,
                soundNotice = if (permissionPersisted) {
                    null
                } else {
                    "Android did not allow lasting access to this file, so it was not saved to the library. It may need to be selected again later."
                },
                showSoundLibrary = false,
                errorMessage = null,
            ).withSoundLibrary().withDirtyState()
        }
    }

    fun removeSound() {
        soundPlayback.stop()
        soundResolutionRequest++
        mutableUiState.update {
            it.copy(
                soundReference = null,
                soundName = null,
                soundNameLoading = false,
                soundNotice = null,
                errorMessage = null,
            ).withDirtyState()
        }
    }

    fun previewSound() {
        mutableUiState.value.soundReference?.let(soundPlayback::play)
    }

    fun stopPreview() {
        soundPlayback.stop()
    }

    fun updateCondition(path: List<Int>, condition: NotificationRuleCondition) {
        mutableUiState.update {
            it.copy(condition = replaceCondition(it.condition, path, condition), errorMessage = null)
                .withDirtyState()
        }
    }

    fun addTextCondition(path: List<Int>) {
        addCondition(path, TextMatchCondition(NotificationField.TEXT, TextOperator.CONTAINS, ""))
    }

    fun addCountCondition(path: List<Int>) {
        addCondition(
            path,
            CountMatchCondition(
                NotificationField.TEXT,
                CountUnit.WORDS,
                NumericComparison.EQUALS,
                1,
            ),
        )
    }

    fun addCategoryCondition(path: List<Int>) {
        addCondition(path, CategoryMatchCondition(""))
    }

    fun addTimeWindowCondition(path: List<Int>) {
        addCondition(path, TimeWindowCondition(start = "22:00", end = "07:00"))
    }

    fun addGroup(path: List<Int>, useAnd: Boolean) {
        addCondition(path, if (useAnd) AllOfCondition(emptyList()) else AnyOfCondition(emptyList()))
    }

    fun removeCondition(path: List<Int>) {
        if (path.isEmpty()) return
        mutableUiState.update {
            it.copy(condition = removeAtPath(it.condition, path), errorMessage = null)
                .withDirtyState()
        }
    }

    fun toggleGroup(path: List<Int>) {
        val current = conditionAtPath(mutableUiState.value.condition, path) ?: return
        val replacement = when (current) {
            is AllOfCondition -> AnyOfCondition(current.conditions)
            is AnyOfCondition -> AllOfCondition(current.conditions)
            else -> return
        }
        updateCondition(path, replacement)
    }

    fun save(onSaved: () -> Unit) {
        if (mutableUiState.value.saving) return
        viewModelScope.launch {
            val current = mutableUiState.value
            mutableUiState.update { it.copy(saving = true, errorMessage = null) }
            try {
                val existing = current.ruleId?.let { repository.getRule(it) }
                val currentRules = repository.rules.first()
                val rule = NotificationRule(
                    id = current.ruleId ?: UUID.randomUUID().toString(),
                    name = current.name.trim(),
                    order = existing?.order ?: (currentRules.maxOfOrNull { it.order }?.plus(1) ?: 0),
                    enabled = current.enabled,
                    condition = current.condition,
                    action = RuleAction.PlaySound(current.soundReference),
                )
                val errors = RuleValidator.validate(rule)
                if (errors.isNotEmpty()) {
                    mutableUiState.update {
                        it.copy(saving = false, errorMessage = errors.first())
                    }
                    return@launch
                }
                repository.save(rule)
                initialDraft = mutableUiState.value.toDraft()
                mutableUiState.update { it.copy(saving = false, hasUnsavedChanges = false) }
                onSaved()
            } catch (exception: Exception) {
                mutableUiState.update {
                    it.copy(
                        saving = false,
                        errorMessage = exception.message ?: "Could not save this rule.",
                    )
                }
            }
        }
    }

    private fun addCondition(path: List<Int>, addition: NotificationRuleCondition) {
        mutableUiState.update { state ->
            val target = conditionAtPath(state.condition, path) ?: return@update state
            val updatedTarget = when (target) {
                is AllOfCondition -> target.copy(conditions = target.conditions + addition)
                is AnyOfCondition -> target.copy(conditions = target.conditions + addition)
                else -> AllOfCondition(listOf(target, addition))
            }
            val updatedPath = if (
                target !is AllOfCondition &&
                target !is AnyOfCondition &&
                path.isEmpty()
            ) {
                emptyList()
            } else {
                path
            }
            state.copy(
                condition = replaceCondition(state.condition, updatedPath, updatedTarget),
                errorMessage = null,
            ).withDirtyState()
        }
    }

    private fun conditionAtPath(
        root: NotificationRuleCondition,
        path: List<Int>,
    ): NotificationRuleCondition? {
        var current: NotificationRuleCondition = root
        for (childIndex in path) {
            val children = when (current) {
                is AllOfCondition -> current.conditions
                is AnyOfCondition -> current.conditions
                else -> emptyList()
            }
            current = children.getOrNull(childIndex) ?: return null
        }
        return current
    }

    private fun replaceCondition(
        root: NotificationRuleCondition,
        path: List<Int>,
        replacement: NotificationRuleCondition,
    ): NotificationRuleCondition {
        if (path.isEmpty()) return replacement
        val childIndex = path.first()
        val remainingPath = path.drop(1)
        return when (root) {
            is AllOfCondition -> root.copy(
                conditions = root.conditions.mapIndexed { index, child ->
                    if (index == childIndex) replaceCondition(child, remainingPath, replacement) else child
                },
            )
            is AnyOfCondition -> root.copy(
                conditions = root.conditions.mapIndexed { index, child ->
                    if (index == childIndex) replaceCondition(child, remainingPath, replacement) else child
                },
            )
            else -> root
        }
    }

    private fun removeAtPath(
        root: NotificationRuleCondition,
        path: List<Int>,
    ): NotificationRuleCondition {
        val parentPath = path.dropLast(1)
        val childIndex = path.last()
        val parent = conditionAtPath(root, parentPath) ?: return root
        val updatedParent = when (parent) {
            is AllOfCondition -> parent.copy(
                conditions = parent.conditions.filterIndexed { index, _ -> index != childIndex },
            )
            is AnyOfCondition -> parent.copy(
                conditions = parent.conditions.filterIndexed { index, _ -> index != childIndex },
            )
            else -> parent
        }
        return replaceCondition(root, parentPath, updatedParent)
    }

    override fun onCleared() {
        soundPlayback.release()
        super.onCleared()
    }

    private fun RuleEditorUiState.withSoundLibrary(): RuleEditorUiState = copy(
        soundLibraryEntries = soundLibrary.allEntries(),
        defaultSoundReference = soundLibrary.defaultReference(),
    )
}