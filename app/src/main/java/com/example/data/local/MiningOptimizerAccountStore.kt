package com.example.data.local

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import java.security.MessageDigest

/** Mining-only account data; no exchange credentials or trading settings are touched. */
object MiningOptimizerAccountStore {
    private var tracking = false
    @Volatile var sessionGeneration: Long = 0
        private set
    fun preferenceName(uid: String): String = "mining_" +
        MessageDigest.getInstance("SHA-256").digest(uid.toByteArray()).joinToString("") { "%02x".format(it) }

    @Synchronized
    fun startTracking(context: Context, auth: FirebaseAuth?) {
        if (tracking || auth == null) return
        tracking = true
        val app = context.applicationContext
        var previous = auth.currentUser?.uid
        auth.addAuthStateListener { updated ->
            val next = updated.currentUser?.uid
            if (previous != next) sessionGeneration++
            if (previous != null && previous != next) {
                app.getSharedPreferences(preferenceName(previous!!), Context.MODE_PRIVATE).edit().clear().apply()
            }
            previous = next
        }
    }
}
