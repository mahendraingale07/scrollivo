package com.scrollivo.app.service

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory ring buffer for detector state messages. It contains platform names and state/reason strings,
 * never candidate labels or identities. Never persisted, never uploaded.
 */
object DetectionLab {
    private const val MAX = 150
    val lines = MutableStateFlow<List<String>>(emptyList())

    fun log(line: String) {
        val cur = lines.value
        lines.value = (listOf(line) + cur).take(MAX)
    }

    fun clear() { lines.value = emptyList() }
}

/** Lets UI-side actions (e.g. delete all data) reach the running service. */
object CounterControl {
    val resetTick = MutableStateFlow(0)
    fun requestReset() { resetTick.value = resetTick.value + 1 }
}
