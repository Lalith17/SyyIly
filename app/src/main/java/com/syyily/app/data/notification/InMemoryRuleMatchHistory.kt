package com.syyily.app.data.notification

import com.syyily.app.domain.model.RuleMatchEvent
import com.syyily.app.domain.repository.RuleMatchHistory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class InMemoryRuleMatchHistory : RuleMatchHistory {
    private val lock = Any()
    private val mutableMatches = MutableStateFlow<List<RuleMatchEvent>>(emptyList())

    override val matches = mutableMatches.asStateFlow()

    override fun record(event: RuleMatchEvent) {
        synchronized(lock) {
            mutableMatches.value = (listOf(event) + mutableMatches.value).take(MAX_ITEMS)
        }
    }

    override fun clear() {
        synchronized(lock) {
            mutableMatches.value = emptyList()
        }
    }

    private companion object {
        const val MAX_ITEMS = 50
    }
}

