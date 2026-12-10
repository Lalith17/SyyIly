package com.syyily.app.ui.rules

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syyily.app.SyyIlyApplication
import com.syyily.app.domain.repository.RuleRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RulesViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: RuleRepository = (application as SyyIlyApplication).ruleRepository

    val rules = repository.rules.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    private val mutableErrorMessage = MutableStateFlow<String?>(null)
    val errorMessage = mutableErrorMessage.asStateFlow()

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
