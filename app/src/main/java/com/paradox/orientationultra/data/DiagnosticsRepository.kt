package com.paradox.orientationultra.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class DiagEvent(val time: Long, val message: String)

/**
 * In-memory only. Cleared when the app process ends. Event messages never contain package names;
 * the last foreground package is kept separately and only shown if the user opts in.
 */
class DiagnosticsRepository {
    private val _events = MutableStateFlow<List<DiagEvent>>(emptyList())
    val events: StateFlow<List<DiagEvent>> = _events.asStateFlow()

    val serviceRunning = MutableStateFlow(false)
    val lastForeground = MutableStateFlow<String?>(null)

    fun log(message: String) {
        _events.update { (listOf(DiagEvent(System.currentTimeMillis(), message)) + it).take(MAX_EVENTS) }
    }

    fun clear() {
        _events.value = emptyList()
        lastForeground.value = null
    }

    private companion object {
        const val MAX_EVENTS = 40
    }
}
