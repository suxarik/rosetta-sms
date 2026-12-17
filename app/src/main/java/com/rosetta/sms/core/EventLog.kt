package com.rosetta.sms.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/**
 * In-memory trail of what the listener did with each notification, shown on the Home tab so a user
 * can see *why* nothing happened. Metadata only — never message text or sender names. Not persisted.
 */
data class Event(
    val time: Long,
    val pkg: String,
    val kind: String,
    val detail: String = "",
    /** A message-like app we are NOT watching; the UI offers a "Watch" button. */
    val candidate: Boolean = false,
)

object EventLog {
    private const val MAX = 40

    private val _events = MutableStateFlow<List<Event>>(emptyList())
    val events: StateFlow<List<Event>> = _events

    /** Epoch millis when the system bound our listener in this process, or null if it isn't connected. */
    private val _connectedAt = MutableStateFlow<Long?>(null)
    val connectedAt: StateFlow<Long?> = _connectedAt

    fun setConnected(connected: Boolean) { _connectedAt.value = if (connected) System.currentTimeMillis() else null }

    fun add(pkg: String, kind: String, detail: String = "") {
        _events.update { (listOf(Event(System.currentTimeMillis(), pkg, kind, detail)) + it).take(MAX) }
    }

    /** One line per unwatched message-like app, so a chatty app can't flood the log. */
    fun addCandidate(pkg: String) {
        _events.update { list ->
            if (list.any { it.candidate && it.pkg == pkg }) list
            else (listOf(Event(System.currentTimeMillis(), pkg, "Not watched", "posts message notifications", candidate = true)) + list).take(MAX)
        }
    }

    fun clear() { _events.value = emptyList() }
}
