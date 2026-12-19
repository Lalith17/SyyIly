package com.syyily.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.syyily.app.SyyIlyApplication
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as SyyIlyApplication

    val uiState = combine(app.ruleRepository.rules, app.ruleMatchHistory.matches) { rules, matches ->
        HomeUiState(
            hasRules = rules.isNotEmpty(),
            totalRuleCount = rules.size,
            activeRuleCount = rules.count { it.enabled },
            latestMatch = matches.firstOrNull(),
        )
    }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(),
        )
}
