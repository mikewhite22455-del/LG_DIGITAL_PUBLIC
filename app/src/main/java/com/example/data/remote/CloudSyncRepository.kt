package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.core.AccountCloudWrites
import com.example.core.AccountDeletionFailure
import com.example.core.AccountDeletionStep
import com.example.core.deleteCloudAccountInOrder
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val PORTFOLIO_DOC_ID = "paper_main"
    }

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Sign in with Google before syncing to cloud." }
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in account changed; refusing cross-user write." }
        }
        return uid
    }

    fun observePortfolioSnapshot(userId: String): Flow<CloudPortfolioSnapshot?> {
        require(userId.isNotBlank()) { "userId must not be blank" }
        return db.collection("users")
            .document(userId)
            .collection("portfolios")
            .document(PORTFOLIO_DOC_ID)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    CloudPortfolioSnapshot::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
    }

    fun observeAlerts(userId: String): Flow<List<CloudPriceAlert>> {
        require(userId.isNotBlank()) { "userId must not be blank" }
        return db.collection("users")
            .document(userId)
            .collection("alerts")
            .snapshots()
            .map { query ->
                query.toObjects(
                    CloudPriceAlert::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
    }

    fun observeStrategies(userId: String): Flow<List<CloudStrategyRule>> {
        require(userId.isNotBlank()) { "userId must not be blank" }
        return db.collection("users")
            .document(userId)
            .collection("strategies")
            .snapshots()
            .map { query ->
                query.toObjects(
                    CloudStrategyRule::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
    }

    suspend fun upsertUserProfile(
        displayName: String,
        email: String?
    ): Result<Unit> {
        val uid = runCatching { requireUserId() }.getOrElse { return Result.failure(it) }
        val docRef = db.collection("users").document(uid)
        return AccountCloudWrites.run {
            try {
                requireUserId(uid)
                val profile = CloudUserProfile(
                    userId = uid,
                    displayName = displayName.ifBlank { "LG Trader" },
                    email = email,
                    platform = "android"
                )
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(profile.toUpdateMap()).await()
                } else {
                    docRef.set(profile.toCreateMap()).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                Result.failure(e)
            }
        }
    }

    suspend fun pushPortfolioSnapshot(
        userId: String,
        snapshot: CloudPortfolioSnapshot
    ): Result<Unit> {
        val uid = runCatching { requireUserId(userId) }.getOrElse { return Result.failure(it) }
        val docRef = db.collection("users")
            .document(uid)
            .collection("portfolios")
            .document(PORTFOLIO_DOC_ID)
        return AccountCloudWrites.run {
            try {
                requireUserId(uid)
                val owned = snapshot.copy(userId = uid, sourceDevice = "android")
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(owned.toUpdateMap()).await()
                } else {
                    docRef.set(owned.toCreateMap()).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                Result.failure(e)
            }
        }
    }

    suspend fun savePriceAlert(
        userId: String,
        alertId: String,
        alert: CloudPriceAlert
    ): Result<Unit> {
        val uid = runCatching { requireUserId(userId) }.getOrElse { return Result.failure(it) }
        val safeId = alertId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
            .ifEmpty { "${alert.symbol.uppercase()}_${alert.direction.uppercase()}" }
        val docRef = db.collection("users")
            .document(uid)
            .collection("alerts")
            .document(safeId)
        return AccountCloudWrites.run {
            try {
                requireUserId(uid)
                val owned = alert.copy(userId = uid)
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(owned.toUpdateMap()).await()
                } else {
                    docRef.set(owned.toCreateMap()).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                Result.failure(e)
            }
        }
    }

    suspend fun deletePriceAlert(userId: String, alertId: String): Result<Unit> {
        val uid = runCatching { requireUserId(userId) }.getOrElse { return Result.failure(it) }
        if (alertId.isBlank()) return Result.failure(IllegalArgumentException("Alert ID is blank"))
        val docRef = db.collection("users")
            .document(uid)
            .collection("alerts")
            .document(alertId)
        return AccountCloudWrites.run {
            try {
                requireUserId(uid)
                docRef.delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                Result.failure(e)
            }
        }
    }

    suspend fun saveStrategyRule(
        userId: String,
        ruleId: String,
        rule: CloudStrategyRule
    ): Result<Unit> {
        val uid = runCatching { requireUserId(userId) }.getOrElse { return Result.failure(it) }
        val safeId = ruleId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
            .ifEmpty { "${rule.symbol.uppercase()}_dca_rule" }
        val docRef = db.collection("users")
            .document(uid)
            .collection("strategies")
            .document(safeId)
        return AccountCloudWrites.run {
            try {
                requireUserId(uid)
                val owned = rule.copy(userId = uid)
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(owned.toUpdateMap()).await()
                } else {
                    docRef.set(owned.toCreateMap()).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                Result.failure(e)
            }
        }
    }

    suspend fun deleteStrategyRule(userId: String, ruleId: String): Result<Unit> {
        val uid = runCatching { requireUserId(userId) }.getOrElse { return Result.failure(it) }
        if (ruleId.isBlank()) return Result.failure(IllegalArgumentException("Strategy ID is blank"))
        val docRef = db.collection("users")
            .document(uid)
            .collection("strategies")
            .document(ruleId)
        return AccountCloudWrites.run {
            try {
                requireUserId(uid)
                docRef.delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                Result.failure(e)
            }
        }
    }

    fun observeWatchlists(userId: String): Flow<List<CloudWatchlist>> {
        require(userId.isNotBlank()) { "userId must not be blank" }
        return db.collection("users")
            .document(userId)
            .collection("watchlists")
            .snapshots()
            .map { query ->
                query.toObjects(
                    CloudWatchlist::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
    }

    suspend fun saveWatchlist(
        userId: String,
        watchlistId: String,
        watchlist: CloudWatchlist
    ): Result<Unit> {
        val uid = runCatching { requireUserId(userId) }.getOrElse { return Result.failure(it) }
        val safeId = watchlistId.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
            .ifEmpty { "watchlist_${System.currentTimeMillis()}" }
        val docRef = db.collection("users")
            .document(uid)
            .collection("watchlists")
            .document(safeId)
        return AccountCloudWrites.run {
            try {
                requireUserId(uid)
                val owned = watchlist.copy(userId = uid)
                val existing = docRef.get().await()
                if (existing.exists()) {
                    docRef.update(owned.toUpdateMap()).await()
                } else {
                    docRef.set(owned.toCreateMap()).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                Result.failure(e)
            }
        }
    }

    suspend fun deleteWatchlist(userId: String, watchlistId: String): Result<Unit> {
        val uid = runCatching { requireUserId(userId) }.getOrElse { return Result.failure(it) }
        if (watchlistId.isBlank()) return Result.failure(IllegalArgumentException("Watchlist ID is blank"))
        val docRef = db.collection("users")
            .document(uid)
            .collection("watchlists")
            .document(watchlistId)
        return AccountCloudWrites.run {
            try {
                requireUserId(uid)
                docRef.delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                Result.failure(e)
            }
        }
    }

    /**
     * Permanently deletes all user-owned Firestore documents (portfolios, alerts, strategies,
     * watchlists, profile and complimentary grant) before deleting the Firebase Auth user.
     *
     * Failures are returned — callers must not report success when this Result is failure.
     * Auth deletion that requires recent login returns a clear re-authentication error.
     */
    suspend fun deleteAllUserCloudData(userId: String): Result<Unit> {
        val uid = userId
        return try {
            AccountCloudWrites.runDeletion {
                deleteCloudAccountInOrder(
                    userId = uid,
                    currentUserId = { auth.currentUser?.uid },
                    deleteCloudData = {
                        val finished = withTimeoutOrNull(60_000L) {
                            // Await writes whose coroutines were canceled: canceling await does not cancel a Firestore write.
                            db.waitForPendingWrites().await()
                            val userDoc = db.collection("users").document(uid)
                            for (name in listOf("portfolios", "alerts", "strategies", "watchlists")) {
                                // A cache-only/empty offline read must never authorize Auth deletion.
                                while (true) {
                                    requireUserId(uid)
                                    val docs = userDoc.collection(name).limit(200).get(Source.SERVER).await().documents
                                    if (docs.isEmpty()) break
                                    requireUserId(uid)
                                    val batch = db.batch()
                                    docs.forEach { batch.delete(it.reference) }
                                    batch.commit().await()
                                }
                            }
                            requireUserId(uid)
                            // The owner-delete rule is intentionally separate from admin-only grant writes.
                            // Deleting by path also removes an expired grant that cannot be read by the client.
                            db.collection("complimentaryMemberships").document(uid).delete().await()
                            requireUserId(uid)
                            userDoc.delete().await()
                            true
                        } == true
                        if (!finished) throw AccountDeletionFailure(
                            AccountDeletionStep.CLOUD_DATA,
                            cause = IllegalStateException("Cloud deletion timed out; completion was not confirmed.")
                        )
                    },
                    deleteAuthAccount = {
                        requireUserId(uid)
                        val current = checkNotNull(auth.currentUser)
                        try {
                            current.delete().await()
                        } catch (e: FirebaseAuthRecentLoginRequiredException) {
                            throw AccountDeletionFailure(
                                AccountDeletionStep.AUTH_ACCOUNT,
                                requiresReauthentication = true,
                                cause = e
                            )
                        }
                    }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
