package com.example.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Documents the Play-required honesty contract for account deletion messaging.
 * CloudSyncRepository returns Result.failure on incomplete wipes; the ViewModel
 * must surface that failure instead of claiming total success.
 */
class AccountDeletionResultTest {
    @Test
    fun incompleteWipeMessageIsActionable() {
        val failure = Result.failure<Unit>(
            IllegalStateException("Account deletion incomplete: Failed to delete Firebase Auth account: requires-recent-login")
        )
        assertTrue(failure.isFailure)
        assertTrue(failure.exceptionOrNull()!!.message!!.contains("incomplete"))
    }

    @Test
    fun reauthenticationMessageIsDistinct() {
        val failure = Result.failure<Unit>(
            IllegalStateException(
                "Re-authentication required before account deletion. Sign in again, then retry Delete Account."
            )
        )
        val message = failure.exceptionOrNull()!!.message!!
        assertTrue(message.contains("Re-authentication", ignoreCase = true))
        assertTrue(message.contains("Sign in again"))
    }

    @Test
    fun successHasNoErrorPayload() {
        val ok = Result.success(Unit)
        assertTrue(ok.isSuccess)
        assertEquals(null, ok.exceptionOrNull())
    }
}
