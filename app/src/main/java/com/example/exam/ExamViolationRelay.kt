package com.example.exam

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Process-wide bridge for platform-level exam violations detected outside ExamViewModel
 * (API 34+ screenshot capture, split-screen / multi-window, Picture-in-Picture).
 * MainActivity reports; the active ExamViewModel consumes it as an anti-cheat strike.
 */
object ExamViolationRelay {

    private val _violations = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val violations: SharedFlow<String> = _violations.asSharedFlow()

    fun report(reason: String) {
        if (reason.isNotBlank()) {
            _violations.tryEmit(reason)
        }
    }
}
