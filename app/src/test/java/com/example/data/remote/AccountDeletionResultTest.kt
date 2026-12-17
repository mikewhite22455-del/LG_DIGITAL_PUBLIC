package com.example.data.remote

import com.example.core.AccountDeletionFailure
import com.example.core.AccountDeletionStep
import com.example.core.AccountCloudWrites
import com.example.core.AccountServiceWork
import com.example.core.deleteAccountAndLocalDataInOrder
import com.example.core.deleteCloudAccountInOrder
import com.example.core.requireDeletionAccount
import com.example.core.stopAccountWorkBeforeLocalWipe
import com.example.core.toUiState
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

/** Exercise production sequencing with fake stores; no Firebase, credentials or network. */
class AccountDeletionResultTest {
    private class Records {
        var authUid: String? = "owner"
        val cloud = mutableSetOf("profile", "portfolio", "alert", "complimentaryGrant")
        val local = mutableSetOf("ledger", "wallet", "watchlist", "miningSettings")
        var savedKeys = true
        var memberSession = true
        val calls = mutableListOf<String>()
        var cloudFailure: Exception? = null
        var authFailure: Exception? = null
        var localFailure: Exception? = null
        var signOutFailure: Exception? = null
        var afterData: () -> Unit = {}
        var afterAuth: () -> Unit = {}
        var afterLocal: () -> Unit = {}

        suspend fun deleteCloud(uid: String) = deleteCloudAccountInOrder(
            userId = uid,
            currentUserId = { authUid },
            deleteCloudData = {
                calls += "cloud-data"
                cloud.remove("portfolio") // A document may be gone before a later request fails.
                cloudFailure?.let { throw it }
                cloud.clear()
                afterData()
            },
            deleteAuthAccount = {
                calls += "auth"
                authFailure?.let { throw it }
                authUid = null
                afterAuth()
            }
        )

        suspend fun delete(uid: String? = "owner", resumeLocal: Boolean = false) =
            deleteAccountAndLocalDataInOrder(
                userId = uid,
                currentUserId = { authUid },
                deleteCloudAccount = ::deleteCloud,
                clearLocalData = {
                    calls += "local"
                    localFailure?.let { throw it }
                    local.clear()
                    savedKeys = false
                    memberSession = false
                    afterLocal()
                },
                signOut = {
                    calls += "sign-out"
                    signOutFailure?.let { throw it }
                    authUid = null
                },
                cloudAccountAlreadyDeleted = resumeLocal,
                onCloudAccountDeleted = { calls += "cloud-confirmed" }
            )
    }

    @Test
    fun partialCloudWipeKeepsAuthKeysLocalRecordsAndMemberSessionForRetry() = runBlocking {
        val records = Records().apply { cloudFailure = IllegalStateException("network failure") }
        val result = records.delete()
        assertFalse(result.completed)
        assertFalse(result.cloudAccountDeleted)
        assertEquals(AccountDeletionStep.CLOUD_DATA, result.failure?.step)
        assertEquals(listOf("cloud-data"), records.calls)
        assertEquals("owner", records.authUid)
        assertTrue(records.savedKeys)
        assertTrue(records.memberSession)
        assertEquals(4, records.local.size)
        assertTrue("profile" in records.cloud)
        assertFalse("portfolio" in records.cloud)
        assertFalse(result.toUiState().completed)
        records.cloudFailure = null
        assertTrue(records.delete().completed)
        assertTrue(records.cloud.isEmpty())
        assertTrue(records.local.isEmpty())
    }

    @Test
    fun aReturnedResultFailureIsNotMistakenForSuccessfulCloudDeletion() = runBlocking {
        var localDeleted = false
        var signedOut = false
        val result = deleteAccountAndLocalDataInOrder(
            userId = "owner", currentUserId = { "owner" },
            deleteCloudAccount = { Result.failure(IllegalStateException("denied")) },
            clearLocalData = { localDeleted = true }, signOut = { signedOut = true }
        )
        assertFalse(result.completed)
        assertFalse(localDeleted)
        assertFalse(signedOut)
    }

    @Test
    fun recentLoginFailureExposesVerificationWithoutDiscardingRecoveryData() = runBlocking {
        val records = Records().apply {
            authFailure = AccountDeletionFailure(
                AccountDeletionStep.AUTH_ACCOUNT, requiresReauthentication = true,
                cause = IllegalStateException("requires recent login")
            )
        }
        val result = records.delete()
        assertFalse(result.completed)
        assertFalse(result.cloudAccountDeleted)
        assertEquals(listOf("cloud-data", "auth"), records.calls)
        assertTrue(records.cloud.isEmpty())
        assertEquals("owner", records.authUid)
        assertTrue(records.savedKeys)
        assertTrue(records.memberSession)
        assertTrue(result.toUiState().requiresReauthentication)
        assertFalse(result.toUiState().retryLocalCleanup)
        assertFalse(result.toUiState().completed)
    }

    @Test
    fun otherAuthFailureAlsoKeepsLocalDataAndSession() = runBlocking {
        val records = Records().apply { authFailure = IllegalStateException("offline") }
        val result = records.delete()
        assertEquals(AccountDeletionStep.AUTH_ACCOUNT, result.failure?.step)
        assertFalse(result.completed)
        assertFalse(result.toUiState().requiresReauthentication)
        assertTrue(records.savedKeys)
        assertTrue(records.memberSession)
        assertEquals("owner", records.authUid)
        assertEquals(listOf("cloud-data", "auth"), records.calls)
    }

    @Test
    fun changingAccountBeforeDeletionDoesNotTouchEitherAccount() = runBlocking {
        val records = Records().apply { authUid = "someone-else" }
        val result = records.delete()
        assertEquals(AccountDeletionStep.SESSION, result.failure?.step)
        assertTrue(records.calls.isEmpty())
        assertEquals(4, records.cloud.size)
        assertTrue(records.savedKeys)
        assertTrue(records.memberSession)
    }

    @Test
    fun changingAccountDuringCloudWipeNeverDeletesTheNewAuthUser() = runBlocking {
        val records = Records()
        records.afterData = { records.authUid = "someone-else" }
        val result = records.delete()
        assertEquals(AccountDeletionStep.SESSION, result.failure?.step)
        assertEquals(listOf("cloud-data"), records.calls)
        assertEquals("someone-else", records.authUid)
        assertTrue(records.savedKeys)
        assertTrue(records.memberSession)
    }

    @Test
    fun changingAccountAfterAuthDeletionDoesNotWipeNewLocalSession() = runBlocking {
        val records = Records()
        records.afterAuth = { records.authUid = "someone-else" }
        val result = records.delete()
        assertTrue(result.cloudAccountDeleted)
        assertFalse(result.completed)
        assertEquals(AccountDeletionStep.SESSION, result.failure?.step)
        assertTrue(records.savedKeys)
        assertTrue(records.memberSession)
        assertFalse("local" in records.calls)
    }

    @Test
    fun successClearsEverythingInCloudAuthLocalSignOutOrder() = runBlocking {
        val records = Records()
        val result = records.delete()
        assertEquals(listOf("cloud-data", "auth", "cloud-confirmed", "local", "sign-out"), records.calls)
        assertTrue(result.completed)
        assertTrue(result.cloudAccountDeleted)
        assertNull(result.failure)
        assertNull(records.authUid)
        assertTrue(records.cloud.isEmpty())
        assertTrue(records.local.isEmpty())
        assertFalse(records.savedKeys)
        assertFalse(records.memberSession)
        assertTrue(result.toUiState().completed)
    }

    @Test
    fun guestWipeDoesNotInventOrDeleteACloudAccount() = runBlocking {
        val records = Records().apply { authUid = null }
        val result = records.delete(uid = null)
        assertEquals(listOf("local", "sign-out"), records.calls)
        assertEquals(4, records.cloud.size)
        assertTrue(result.completed)
        assertFalse(result.cloudAccountDeleted)
        assertTrue(records.local.isEmpty())
        assertFalse(records.savedKeys)
    }

    @Test
    fun localFailureCanRetryAfterAuthIsGoneWithoutRecreatingOrRedeletingAccount() = runBlocking {
        val records = Records().apply { localFailure = IllegalStateException("disk full") }
        val failed = records.delete()
        assertFalse(failed.completed)
        assertTrue(failed.cloudAccountDeleted)
        assertNull(records.authUid)
        assertEquals(AccountDeletionStep.LOCAL_DATA, failed.failure?.step)
        assertTrue(failed.toUiState().retryLocalCleanup)
        assertTrue(records.savedKeys)
        records.localFailure = null
        records.calls.clear()
        assertTrue(records.delete(resumeLocal = failed.cloudAccountDeleted).completed)
        assertEquals(listOf("local", "sign-out"), records.calls)
        assertFalse(records.savedKeys)
        assertFalse(records.memberSession)
    }

    @Test
    fun signOutFailureDoesNotReportCompleteAndCanRetryLocalCleanup() = runBlocking {
        val records = Records().apply { signOutFailure = IllegalStateException("provider unavailable") }
        val failed = records.delete()
        assertFalse(failed.completed)
        assertTrue(failed.cloudAccountDeleted)
        assertEquals(AccountDeletionStep.SIGN_OUT, failed.failure?.step)
        records.signOutFailure = null
        records.calls.clear()
        assertTrue(records.delete(resumeLocal = true).completed)
        assertEquals(listOf("local", "sign-out"), records.calls)
    }

    @Test
    fun cancellationReturnedByCloudAdapterPropagatesWithoutWipingLocalData() = runBlocking {
        var localDeleted = false
        var signedOut = false
        try {
            deleteAccountAndLocalDataInOrder(
                userId = "owner", currentUserId = { "owner" },
                deleteCloudAccount = { Result.failure(CancellationException("interrupted")) },
                clearLocalData = { localDeleted = true }, signOut = { signedOut = true }
            )
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertFalse(localDeleted)
            assertFalse(signedOut)
        }
    }

    @Test
    fun cancellationAfterCloudSuccessRecordsCheckpointAndKeepsLocalDataRecoverable() = runBlocking {
        val records = Records().apply { localFailure = CancellationException("interrupted") }
        try {
            records.delete()
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertTrue("cloud-confirmed" in records.calls)
            assertNull(records.authUid)
            assertTrue(records.savedKeys)
            assertTrue(records.memberSession)
            assertFalse("sign-out" in records.calls)
        }
    }

    @Test
    fun verificationGuardRejectsDifferentOrMissingAccount() {
        for (uid in listOf("someone-else", null)) {
            try {
                requireDeletionAccount("owner", uid)
                fail("Mismatched account must be rejected")
            } catch (e: AccountDeletionFailure) {
                assertEquals(AccountDeletionStep.SESSION, e.step)
            }
        }
        requireDeletionAccount("owner", "owner")
    }

    @Test
    fun accountChangeDuringLocalCleanupIsNotSignedOut() = runBlocking {
        val records = Records()
        records.afterLocal = { records.authUid = "someone-else" }
        val result = records.delete()
        assertFalse(result.completed)
        assertTrue(result.localDataCleared)
        assertEquals(AccountDeletionStep.SESSION, result.failure?.step)
        assertEquals("someone-else", records.authUid)
        assertFalse("sign-out" in records.calls)
    }

    @Test
    fun queuedCloudWritesCannotRecreateDataAfterTheDeletionLock() = runBlocking {
        var uid: String? = "owner"
        val events = mutableListOf<String>()
        val release = CompletableDeferred<Unit>()
        val deleting = CompletableDeferred<Unit>()
        val finishDeletion = CompletableDeferred<Unit>()
        val firstWriter = async(start = CoroutineStart.UNDISPATCHED) {
            AccountCloudWrites.run {
                events += "write started"
                release.await()
                events += "write acknowledged"
            }
        }
        val deletion = async(start = CoroutineStart.UNDISPATCHED) {
            AccountCloudWrites.runDeletion {
                deleting.complete(Unit)
                finishDeletion.await()
                events += "cloud and Auth deleted"
                uid = null
            }
        }
        assertEquals(listOf("write started"), events)
        release.complete(Unit)
        firstWriter.await()
        deleting.await()
        val waitingWriter = async(start = CoroutineStart.UNDISPATCHED) {
            runCatching {
                AccountCloudWrites.run {
                    requireDeletionAccount("owner", uid)
                    events += "incorrect late write"
                }
            }
        }
        finishDeletion.complete(Unit)
        deletion.await()
        assertTrue(waitingWriter.await().exceptionOrNull() is AccountDeletionFailure)
        assertEquals(listOf("write started", "write acknowledged", "cloud and Auth deleted"), events)
    }

    @Test
    fun queuedCloudWritesAreRejectedAfterPartialDeletionEvenWhenAccountStaysSignedIn() = runBlocking {
        val events = mutableListOf<String>()
        val release = CompletableDeferred<Unit>()
        val firstWriter = async(start = CoroutineStart.UNDISPATCHED) {
            AccountCloudWrites.run {
                events += "first write"
                release.await()
            }
        }
        val queuedWriter = async(start = CoroutineStart.UNDISPATCHED) {
            runCatching {
                AccountCloudWrites.run {
                    events += "stale queued write"
                }
            }
        }
        val deletion = async(start = CoroutineStart.UNDISPATCHED) {
            runCatching {
                AccountCloudWrites.runDeletion {
                    events += "cloud deleted, auth failed"
                    throw AccountDeletionFailure(
                        AccountDeletionStep.AUTH_ACCOUNT,
                        requiresReauthentication = true,
                        cause = IllegalStateException("requires recent login")
                    )
                }
            }
        }
        release.complete(Unit)
        firstWriter.await()
        assertTrue(deletion.await().exceptionOrNull() is AccountDeletionFailure)
        assertTrue(queuedWriter.await().exceptionOrNull() is AccountDeletionFailure)
        assertFalse("stale queued write" in events)
    }

    @Test
    fun waitingForOfflineWriterTimesOutBeforeAnyDestructiveStepAndDoesNotLeakLock() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val writer = async(start = CoroutineStart.UNDISPATCHED) { AccountCloudWrites.run { release.await() } }
        var destructiveStep = false
        try {
            AccountCloudWrites.runDeletion(waitTimeoutMs = 1) { destructiveStep = true }
            fail("Waiting for an offline write must be bounded")
        } catch (e: AccountDeletionFailure) {
            assertEquals(AccountDeletionStep.CLOUD_DATA, e.step)
            assertFalse(destructiveStep)
        } finally { release.complete(Unit) }
        writer.await()
        AccountCloudWrites.runDeletion { destructiveStep = true }
        assertTrue(destructiveStep)
    }

    @Test
    fun guestCleanupRetryStillDoesNotClaimACloudAccountWasDeleted() = runBlocking {
        val records = Records().apply {
            authUid = null
            localFailure = IllegalStateException("disk failure")
        }
        val failed = records.delete(uid = null)
        assertTrue(failed.toUiState().retryLocalCleanup)
        assertFalse(failed.cloudAccountDeleted)
        records.localFailure = null
        records.calls.clear()
        val retried = records.delete(uid = null, resumeLocal = failed.cloudAccountDeleted)
        assertTrue(retried.completed)
        assertFalse(retried.cloudAccountDeleted)
        assertEquals(listOf("local", "sign-out"), records.calls)
    }

    @Test
    fun canceledViewModelWritersFinishBeforeTheirLocalRowsAreErased() = runBlocking {
        val parent = SupervisorJob()
        val scope = CoroutineScope(parent + Dispatchers.Unconfined)
        val rows = mutableListOf("old record")
        val events = mutableListOf<String>()
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() }
            finally {
                withContext(NonCancellable) {
                    delay(10)
                    rows += "last write from cancelled worker"
                    events += "writer finished"
                }
            }
        }
        try {
            scope.async {
                stopAccountWorkBeforeLocalWipe(parent, checkNotNull(coroutineContext[Job]))
                rows.clear()
                events += "wiped"
            }.await()
            assertTrue(rows.isEmpty())
            assertEquals(listOf("writer finished", "wiped"), events)
        } finally { parent.cancelAndJoin() }
    }

    @Test
    fun serviceDestroyCancellationRemainsTrackedUntilItsFinalWriteFinishes() = runBlocking {
        val serviceJob = SupervisorJob()
        val scope = CoroutineScope(serviceJob + Dispatchers.Unconfined)
        val events = mutableListOf<String>()
        AccountServiceWork.register(serviceJob)
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            try { awaitCancellation() }
            finally {
                withContext(NonCancellable) {
                    delay(10)
                    events += "service writer finished"
                }
            }
        }
        // Android onDestroy only cancels; the registered parent must survive until children join.
        serviceJob.cancel()
        AccountServiceWork.cancelAndJoin()
        events += "wiped"
        assertEquals(listOf("service writer finished", "wiped"), events)
        assertTrue(serviceJob.isCompleted)
    }
}
