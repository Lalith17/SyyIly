package com.syyily.app.domain.repository

import com.syyily.app.domain.model.RuleMatchEvent
import kotlinx.coroutines.flow.StateFlow

interface RuleMatchHistory {
    val matches: StateFlow<List<RuleMatchEvent>>

    fun record(event: RuleMatchEvent)

    fun clear()
}

