package com.example.core

import android.content.Context

/**
 * Recovery metadata is kept outside the account-settings sweep. The UID is removed on completion;
 * only the opt-out from automatic Google sign-in remains until an explicit new sign-in.
 */
object AccountDeletionRecovery {
    private val activeAttempts = java.util.concurrent.atomic.AtomicInteger(0)
    private const val PREFS = "account_deletion_recovery"
    private const val AUTO_SIGN_IN_DISABLED = "auto_sign_in_disabled"
    private const val LOCAL_CLEANUP_PENDING = "local_cleanup_pending"
    private const val DELETED_USER_ID = "deleted_user_id"

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun beginAttempt() { activeAttempts.incrementAndGet() }
    fun endAttempt() { activeAttempts.decrementAndGet() }
    fun isAttemptActive(): Boolean = activeAttempts.get() > 0

    fun disableAutomaticSignIn(context: Context) {
        check(prefs(context).edit().putBoolean(AUTO_SIGN_IN_DISABLED, true).commit()) {
            "Could not prepare account-deletion recovery."
        }
    }

    fun automaticSignInDisabled(context: Context): Boolean = prefs(context).getBoolean(AUTO_SIGN_IN_DISABLED, false)

    fun markLocalCleanupPending(context: Context, deletedUserId: String?) {
        check(prefs(context).edit()
            .putBoolean(AUTO_SIGN_IN_DISABLED, true)
            .putBoolean(LOCAL_CLEANUP_PENDING, true)
            .putString(DELETED_USER_ID, deletedUserId)
            .commit()) { "Could not save the local-cleanup checkpoint." }
    }

    fun load(context: Context): AccountDeletionUiState {
        val saved = prefs(context)
        if (!saved.getBoolean(LOCAL_CLEANUP_PENDING, false)) return AccountDeletionUiState()
        val uid = saved.getString(DELETED_USER_ID, null)
        return AccountDeletionUiState(
            userId = uid,
            cloudAccountDeleted = uid != null,
            localCleanupPending = true,
            message = if (uid != null) {
                "Your cloud account was deleted. Finish the interrupted local cleanup; no new sign-in is needed."
            } else {
                "Local cleanup was interrupted. Retry the local wipe; no cloud account will be deleted."
            }
        )
    }

    fun markComplete(context: Context) {
        check(prefs(context).edit().remove(LOCAL_CLEANUP_PENDING).remove(DELETED_USER_ID).commit()) {
            "Could not finish the local-cleanup checkpoint."
        }
    }

    fun allowExplicitNewSignIn(context: Context) {
        check(!prefs(context).getBoolean(LOCAL_CLEANUP_PENDING, false)) { "Finish local cleanup before signing in again." }
        check(prefs(context).edit().remove(AUTO_SIGN_IN_DISABLED).commit()) { "Could not save sign-in preference." }
    }
}
