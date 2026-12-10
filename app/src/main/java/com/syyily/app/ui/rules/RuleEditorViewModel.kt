package com.syyily.app.ui.rules

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syyily.app.SyyIlyApplication
import com.syyily.app.data.sound.AndroidAudioFocusController
import com.syyily.app.data.sound.AndroidMediaPlayerAdapter
import com.syyily.app.data.sound.SoundDocumentResolver
import com.syyily.app.data.sound.SoundPlaybackEngine
import com.syyily.app.domain.repository.RuleRepository
import com.syyily.app.domain.rules.AllOfCondition
import com.syyily.app.domain.rules.AnyOfCondition
import com.syyily.app.domain.rules.CountMatchCondition
import com.syyily.app.domain.rules.NotificationField
import com.syyily.app.domain.rules.NotificationRule
import com.syyily.app.domain.rules.NotificationRuleCondition
import com.syyily.app.domain.rules.NumericComparison
import com.syyily.app.domain.rules.RuleAction
import com.syyily.app.domain.rules.RuleValidator
import com.syyily.app.domain.rules.TextMatchCondition
import com.syyily.app.domain.rules.TextOperator
import com.syyily.app.domain.rules.CountUnit
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Dispatchers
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
    val previewPlaying: Boolean = false,
    val saving: Boolean = false,
    val errorMessage: String? = null,
)

class RuleEditorViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: RuleRepository = (application as SyyIlyApplication).ruleRepository
    private val soundResolver = SoundDocumentResolver(application.contentResolver)
    private val mutableUiState = MutableStateFlow(RuleEditorUiState())
    private var soundResolutionRequest = 0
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
        val request = ++soundResolutionRequest
        viewModelScope.launch {
            mutableUiState.value = RuleEditorUiState(ruleId = ruleId)
            if (ruleId == null) return@launch
            try {
                val rule = repository.getRule(ruleId)
                    ?: throw IllegalArgumentException("This rule no longer exists.")
                mutableUiState.value = RuleEditorUiState(
                    ruleId = rule.id,
                    name = rule.name,
                    enabled = rule.enabled,
                    condition = rule.condition,
                    soundReference = (rule.action as? RuleAction.PlaySound)?.soundReference,
                    soundNameLoading = (rule.action as? RuleAction.PlaySound)?.soundReference != null,
                )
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
        mutableUiState.update { it.copy(name = name, errorMessage = null) }
    }

    fun updateEnabled(enabled: Boolean) {
        mutableUiState.update { it.copy(enabled = enabled) }
    }

    fun selectSound(reference: String, permissionPersisted: Boolean) {
        soundPlayback.stop()
        val request = ++soundResolutionRequest
        mutableUiState.update {
            it.copy(
                soundReference = reference,
                soundName = null,
                soundNameLoading = true,
                soundNotice = if (permissionPersisted) {
                    null
                } else {
                    "Android did not allow lasting access to this file. It may need to be selected again later."
                },
                errorMessage = null,
            )
        }
        viewModelScope.launch {
            try {
                val soundName = withContext(Dispatchers.IO) {
                    soundResolver.displayName(reference)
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
            )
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

    fun addGroup(path: List<Int>, useAnd: Boolean) {
        addCondition(path, if (useAnd) AllOfCondition(emptyList()) else AnyOfCondition(emptyList()))
    }

    fun removeCondition(path: List<Int>) {
        if (path.isEmpty()) return
        mutableUiState.update {
            it.copy(condition = removeAtPath(it.condition, path), errorMessage = null)
        }
    }

    fun toggleGroup(path: List<Int>) {
        val current = conditionAtPath(mutableUiState.value.condition, path)
        val replacement = when (current) {
            is AllOfCondition -> AnyOfCondition(current.conditions)
            is AnyOfCondition -> AllOfCondition(current.conditions)
            else -> return
        }
        updateCondition(path, replacement)
    }

    fun save(onSaved: () -> Unit) {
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
                mutableUiState.update { it.copy(saving = false) }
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
            val target = conditionAtPath(state.condition, path)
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
            )
        }
    }

    private fun conditionAtPath(
        root: NotificationRuleCondition,
        path: List<Int>,
    ): NotificationRuleCondition {
        return path.fold(root) { current, childIndex ->
            val children = when (current) {
                is AllOfCondition -> current.conditions
                is AnyOfCondition -> current.conditions
                else -> emptyList()
            }
            children[childIndex]
        }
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
        val parent = conditionAtPath(root, parentPath)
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
}
