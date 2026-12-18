package com.example.core

import java.util.concurrent.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll

enum class AccountDeletionStep { SESSION, CLOUD_DATA, AUTH_ACCOUNT, LOCAL_DATA, SIGN_OUT }

/** Join cancelled writers before erasing their stores; cancelled finally blocks may still write. */
suspend fun stopAccountWorkBeforeLocalWipe(parentJob: Job, deletionJob: Job) {
    check(parentJob.children.any { it === deletionJob }) { "Deletion must run in its own account-work job." }
    while (true) {
        val others = parentJob.children.filter { it !== deletionJob }.toList()
        if (others.isEmpty()) return
        others.forEach { it.cancel() }
        others.joinAll()
    }
}

class AccountDeletionFailure(
    val step: AccountDeletionStep,
    val requiresReauthentication: Boolean = false,
    cause: Throwable
) : Exception("Account deletion stopped at $step", cause)

/** Never replace a session as part of deleting or reauthenticating a different account. */
fun requireDeletionAccount(expectedUserId: String?, currentUserId: String?, allowSignedOut: Boolean = false) {
    if (currentUserId != expectedUserId && !(allowSignedOut && currentUserId == null)) {
        throw AccountDeletionFailure(
            AccountDeletionStep.SESSION,
            cause = IllegalStateException("The signed-in account changed. Reopen deletion for the original account.")
        )
    }
}

/**
 * The Firebase identity must survive a failed/partial Firestore wipe so the same user can retry.
 * Result-returning adapters are deliberately unwrapped; cancellation must never become success.
 */
suspend fun deleteCloudAccountInOrder(
    userId: String,
    currentUserId: () -> String?,
    deleteCloudData: suspend () -> Unit,
    deleteAuthAccount: suspend () -> Unit
): Result<Unit> {
    var step = AccountDeletionStep.CLOUD_DATA
    return try {
        require(userId.isNotBlank()) { "An account ID is required." }
        requireDeletionAccount(userId, currentUserId())
        deleteCloudData()
        requireDeletionAccount(userId, currentUserId())
        step = AccountDeletionStep.AUTH_ACCOUNT
        deleteAuthAccount()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: AccountDeletionFailure) {
        Result.failure(e)
    } catch (e: Exception) {
        Result.failure(AccountDeletionFailure(step, cause = e))
    }
}

data class AccountDeletionOutcome(
    val userId: String?,
    val cloudAccountDeleted: Boolean,
    val completed: Boolean,
    val failure: AccountDeletionFailure? = null,
    val localDataCleared: Boolean = false
)

/**
 * Local credentials/session are cleared only after the entire cloud account deletion succeeds.
 * A local-cleanup retry does not recreate or try deleting an already-deleted Firebase account.
 */
suspend fun deleteAccountAndLocalDataInOrder(
    userId: String?,
    currentUserId: () -> String?,
    deleteCloudAccount: suspend (String) -> Result<Unit>,
    clearLocalData: suspend () -> Unit,
    signOut: suspend () -> Unit,
    cloudAccountAlreadyDeleted: Boolean = false,
    onCloudAccountDeleted: () -> Unit = {}
): AccountDeletionOutcome {
    var cloudDeleted = cloudAccountAlreadyDeleted
    var localCleared = false
    var step = AccountDeletionStep.CLOUD_DATA
    return try {
        requireDeletionAccount(userId, currentUserId(), allowSignedOut = cloudDeleted)
        if (userId != null && !cloudDeleted) {
            // getOrThrow is essential: a nested Result.failure is not a successful operation.
            deleteCloudAccount(userId).getOrThrow()
            cloudDeleted = true
            onCloudAccountDeleted()
        }
        requireDeletionAccount(userId, currentUserId(), allowSignedOut = cloudDeleted)
        step = AccountDeletionStep.LOCAL_DATA
        clearLocalData()
        localCleared = true
        step = AccountDeletionStep.SIGN_OUT
        requireDeletionAccount(userId, currentUserId(), allowSignedOut = cloudDeleted)
        signOut()
        AccountDeletionOutcome(userId, cloudDeleted, completed = true, localDataCleared = true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val failure = e as? AccountDeletionFailure ?: AccountDeletionFailure(step, cause = e)
        AccountDeletionOutcome(userId, cloudDeleted, completed = false, failure = failure, localDataCleared = localCleared)
    }
}

data class AccountDeletionUiState(
    val isRunning: Boolean = false,
    val message: String? = null,
    val userId: String? = null,
    val cloudAccountDeleted: Boolean = false,
    val localCleanupPending: Boolean = false,
    val requiresReauthentication: Boolean = false,
    val completed: Boolean = false
) {
    val retryLocalCleanup: Boolean get() = (cloudAccountDeleted || localCleanupPending) && !completed
}

fun AccountDeletionOutcome.toUiState(): AccountDeletionUiState {
    val message = when {
        completed && cloudAccountDeleted ->
            "Your cloud account and synced data were deleted. Local ledgers, settings and saved API credentials were cleared. You are signed out."
        completed -> "Local ledgers, settings and saved API credentials were cleared. No cloud account was deleted."
        failure?.step == AccountDeletionStep.SESSION && localDataCleared ->
            "Local cleanup finished, but a different account is now signed in. That account was not signed out. Reopen deletion to review the remaining step."
        failure?.step == AccountDeletionStep.SESSION && cloudAccountDeleted ->
            "A different account is now signed in. Sign out of it before finishing the previous local cleanup. Local data was kept."
        failure?.step == AccountDeletionStep.SESSION ->
            "The signed-in account changed. Local data was kept. Sign in to the original account before retrying."
        failure?.requiresReauthentication == true ->
            "Your synced cloud data was removed, but deleting your sign-in account needs recent verification. " +
                "Your sign-in and local data were kept. Verify the same account below, then retry deletion."
        cloudAccountDeleted ->
            "Your cloud account and synced data were deleted, but local cleanup or sign-out did not finish. " +
                "Retry local cleanup below."
        failure?.step == AccountDeletionStep.AUTH_ACCOUNT ->
            "Your synced cloud data was removed, but account deletion could not be confirmed. " +
                "Your local data and sign-in were kept. Check your connection and retry."
        userId == null ->
            "Local cleanup did not finish. Retry local cleanup. No cloud account was deleted."
        else ->
            "Cloud deletion did not finish. Some synced data may already be removed. " +
                "Your sign-in and local data were kept. Check your connection and retry."
    }
    return AccountDeletionUiState(
        message = message,
        userId = userId,
        cloudAccountDeleted = cloudAccountDeleted,
        localCleanupPending = !completed && (cloudAccountDeleted ||
            failure?.step == AccountDeletionStep.LOCAL_DATA || failure?.step == AccountDeletionStep.SIGN_OUT),
        requiresReauthentication = failure?.requiresReauthentication == true,
        completed = completed
    )
}
