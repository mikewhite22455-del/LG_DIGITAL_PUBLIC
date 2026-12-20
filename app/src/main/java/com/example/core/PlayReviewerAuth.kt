package com.example.core

import com.example.data.remote.ReviewTrading
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.tasks.await

internal fun isPasswordSession(user: FirebaseUser?): Boolean =
    user?.providerData?.any { it.providerId == "password" } == true

internal suspend fun isVerifiedPlayReviewer(user: FirebaseUser): Boolean {
    if (!isPasswordSession(user)) return false
    val token = user.getIdToken(true).await()
    val allowed = PlayReviewerPolicy.canEnter(
        ReviewTrading.buildEnabled, user.isEmailVerified, token.signInProvider, token.claims["lgPlayReviewer"]
    )
    if (allowed) {
        ReviewTrading.setReviewerNonTradingSession(true)
    }
    return allowed
}

internal suspend fun signInDedicatedPlayReviewer(email: String, password: String): FirebaseUser {
    val auth = FirebaseAuth.getInstance()
    check(auth.currentUser == null) { "Sign out before using a separate review account." }
    ReviewTrading.setReviewerNonTradingSession(true)
    var accepted = false
    try {
        val user = auth.signInWithEmailAndPassword(email.trim(), password).await().user
            ?: error("No reviewer account was returned.")
        check(isVerifiedPlayReviewer(user)) { "This account is not an active reviewer." }
        accepted = true
        return user
    } finally {
        if (!accepted) {
            auth.signOut()
            ReviewTrading.setReviewerNonTradingSession(false)
        }
    }
}
