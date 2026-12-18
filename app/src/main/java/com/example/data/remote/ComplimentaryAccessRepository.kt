package com.example.data.remote

import android.content.Context
import com.example.R
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await

internal data class ComplimentaryAccess(val uid: String, val tier: String, val expiresAtMs: Long)

internal class ComplimentaryAccessRepository(context: Context) {
    private val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))

    suspend fun load(uid: String): ComplimentaryAccess? {
        val doc = db.collection("complimentaryMemberships").document(uid).get(Source.SERVER).await()
        // Never accept cached state or a local pending write as proof of access.
        if (!doc.exists() || doc.metadata.isFromCache || doc.metadata.hasPendingWrites()) return null
        val expiresAt = doc.getTimestamp("expiresAt")?.toDate()?.time ?: return null
        val owner = doc.getString("uid") ?: return null
        val tier = ComplimentaryAccessPolicy.eligibleTier(owner, uid, doc.getString("tier"), expiresAt, System.currentTimeMillis())
            ?: return null
        return ComplimentaryAccess(uid, tier, expiresAt)
    }
}
