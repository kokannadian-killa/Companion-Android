package com.kokannadian.companion.app.overlay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether one of the app's chat screens is started (onStart..onStop). The overlay pauses while it is. Main thread. */
object ChatForeground {
    private var started = 0
    private val _visible = MutableStateFlow(false)
    val visible: StateFlow<Boolean> = _visible.asStateFlow()

    fun onStart() {
        started++
        _visible.value = true
    }

    fun onStop() {
        started = (started - 1).coerceAtLeast(0)
        _visible.value = started > 0
    }
}
