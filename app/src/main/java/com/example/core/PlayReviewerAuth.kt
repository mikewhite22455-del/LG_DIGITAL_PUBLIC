package com.example.core

import com.example.data.remote.ReviewTrading
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

internal fun isPasswordSession(user: FirebaseUser?): Boolean =
    user?.providerData?.any { it.providerId == "password" } == true

internal suspend fun isVerifiedPlayReviewer(user: FirebaseUser): Boolean {
    if (!isPasswordSession(user) || ReviewTrading.enabled) return false
    val token = user.getIdToken(true).await()
    return PlayReviewerPolicy.canEnter(
        ReviewTrading.enabled, user.isEmailVerified, token.signInProvider, token.claims["lgPlayReviewer"]
    )
}

internal suspend fun signInDedicatedPlayReviewer(email: String, password: String): FirebaseUser =
    authSignInMutex.withLock {
        check(!ReviewTrading.enabled)
        val auth = FirebaseAuth.getInstance()
        check(auth.currentUser == null) { "Sign out before using a separate review account." }
        var accepted = false
        try {
            val user = auth.signInWithEmailAndPassword(email.trim(), password).await().user
                ?: error("No reviewer account was returned.")
            check(isVerifiedPlayReviewer(user)) { "This account is not an active reviewer." }
            accepted = true
            user
        } finally {
            if (!accepted) auth.signOut()
        }
    }
