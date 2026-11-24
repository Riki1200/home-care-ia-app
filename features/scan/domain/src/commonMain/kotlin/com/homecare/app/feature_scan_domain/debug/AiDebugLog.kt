package com.homecare.app.feature_scan_domain.debug

import com.homecare.app.feature_scan_domain.model.AiSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class AiDebugEntry(
    val feature: String,
    val source: AiSource?,
    val latencyMs: Long,
    val outcome: String,
)

/** In-memory log of AI calls (source + latency) for the debug panel / demo video. */
class AiDebugLog {
    private val _entries = MutableStateFlow<List<AiDebugEntry>>(emptyList())
    val entries: StateFlow<List<AiDebugEntry>> = _entries.asStateFlow()

    fun add(entry: AiDebugEntry) = _entries.update { (listOf(entry) + it).take(MAX) }

    private companion object {
        const val MAX = 30
    }
}
