package com.example.core

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay

/** Serialize cloud mutations across repository instances, including the complete deletion flow. */
object AccountCloudWrites {
    private val mutex = Mutex()

    suspend fun <T> run(block: suspend () -> T): T = mutex.withLock { block() }

    /** Bound waiting for an older offline write, without imposing a timeout on Auth deletion. */
    suspend fun <T> runDeletion(waitTimeoutMs: Long = 60_000L, block: suspend () -> T): T {
        val owner = Any()
        val started = System.nanoTime()
        while (!mutex.tryLock(owner)) {
            if ((System.nanoTime() - started) / 1_000_000L >= waitTimeoutMs) {
                throw AccountDeletionFailure(
                    AccountDeletionStep.CLOUD_DATA,
                    cause = IllegalStateException("Cloud sync is still pending. Restore your connection and retry deletion.")
                )
            }
            delay(25L)
        }
        try { return block() }
        finally { mutex.unlock(owner) }
    }
}
