package com.example.core

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Serialize cloud mutations across repository instances, including the complete deletion flow. */
object AccountCloudWrites {
    private val mutex = Mutex()
    private val deletionEpoch = AtomicLong(0L)
    private val activeDeletions = AtomicInteger(0)

    suspend fun <T> run(block: suspend () -> T): T {
        val epoch = deletionEpoch.get()
        if (activeDeletions.get() > 0 || AccountDeletionRecovery.isAttemptActive()) {
            throw AccountDeletionFailure(
                AccountDeletionStep.CLOUD_DATA,
                cause = IllegalStateException("Cloud sync is paused during account deletion.")
            )
        }
        return mutex.withLock {
            if (deletionEpoch.get() != epoch || activeDeletions.get() > 0 || AccountDeletionRecovery.isAttemptActive()) {
                throw AccountDeletionFailure(
                    AccountDeletionStep.CLOUD_DATA,
                    cause = IllegalStateException("Cloud write cancelled by account deletion.")
                )
            }
            block()
        }
    }

    /** Bound waiting for an older offline write, without imposing a timeout on Auth deletion. */
    suspend fun <T> runDeletion(waitTimeoutMs: Long = 60_000L, block: suspend () -> T): T {
        activeDeletions.incrementAndGet()
        val owner = Any()
        val started = System.nanoTime()
        try {
            while (!mutex.tryLock(owner)) {
                if ((System.nanoTime() - started) / 1_000_000L >= waitTimeoutMs) {
                    throw AccountDeletionFailure(
                        AccountDeletionStep.CLOUD_DATA,
                        cause = IllegalStateException("Cloud sync is still pending. Restore your connection and retry deletion.")
                    )
                }
                delay(25L)
            }
            try {
                return block()
            } finally {
                deletionEpoch.incrementAndGet()
                mutex.unlock(owner)
            }
        } finally {
            activeDeletions.decrementAndGet()
        }
    }
}
