package ru.nto.guestmanagement.mobile.ui.refresh

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class RefreshGate {
    private var running: Job? = null

    fun launch(scope: CoroutineScope, block: suspend () -> Unit): Job? {
        val next = synchronized(this) {
            if (running?.isCompleted == false) return null
            scope.launch(start = CoroutineStart.LAZY) { block() }.also { running = it }
        }
        next.start()
        return next
    }

    fun cancel() {
        val previous = synchronized(this) {
            running.also { running = null }
        }
        previous?.cancel()
    }
}
