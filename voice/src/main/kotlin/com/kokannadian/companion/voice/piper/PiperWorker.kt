package com.kokannadian.companion.voice.piper

import java.util.concurrent.ExecutorService
import java.util.concurrent.RejectedExecutionException

/**
 * The Piper voice's single worker thread, with a shutdown that can't race [submit]. Once [close] has started, every
 * [submit] is a no-op that returns false (never a RejectedExecutionException), and [close]'s final task, which
 * releases the native voice, is the last thing that ever runs on the thread: nothing can touch the released handle.
 */
class PiperWorker(
    private val executor: ExecutorService,
) {
    private val lock = Any()
    private var closed = false // guarded by lock

    /** True once [close] has been called. */
    val isClosed: Boolean get() = synchronized(lock) { closed }

    /** Queues [task]; false (and [task] never runs) once the worker is closed. */
    fun submit(task: Runnable): Boolean =
        synchronized(lock) {
            if (closed) return false
            try {
                executor.execute(task)
                true
            } catch (e: RejectedExecutionException) {
                false
            }
        }

    /** Stops taking work. [last] runs after every task already queued, then the thread ends. Later calls do nothing. */
    fun close(last: () -> Unit) {
        synchronized(lock) {
            if (closed) return
            closed = true
            try {
                executor.execute { last() }
            } catch (e: RejectedExecutionException) {
                // The executor already stopped: nothing ran after this point, so there is nothing to release safely.
            }
            executor.shutdown()
        }
    }
}
