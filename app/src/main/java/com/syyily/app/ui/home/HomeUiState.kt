package com.syyily.app.ui.home

import com.syyily.app.domain.model.RuleMatchEvent

data class HomeUiState(
    val hasRules: Boolean = false,
    val totalRuleCount: Int = 0,
    val activeRuleCount: Int = 0,
    val latestMatch: RuleMatchEvent? = null,
)
