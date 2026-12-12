package com.example.core

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_TAG = "Auth"

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        trySend(firebaseAuth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

// This OAuth resource is generated only when a Firebase web client is configured.
private fun resolveDefaultWebClientId(context: Context): String? {
    val resources = context.resources
    val resourcePackage = resources.getResourcePackageName(R.string.app_name)
    val id = resources.getIdentifier("default_web_client_id", "string", resourcePackage)
    return if (id == 0) null else context.getString(id).trim().takeIf { it.isNotEmpty() }
}

private fun isFirebaseAvailable(context: Context): Boolean =
    runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)

/**
 * Silent startup Google auto sign-in using a single GetGoogleIdOption per request.
 */
suspend fun attemptAutoSignIn(
    context: Context,
    onSignedIn: (FirebaseUser) -> Unit = {},
    onNoSavedAccount: () -> Unit = {}
) {
    if (!isFirebaseAvailable(context)) {
        onNoSavedAccount()
        return
    }
    if (Firebase.auth.currentUser != null) {
        Firebase.auth.currentUser?.let(onSignedIn)
        return
    }
    val webClientId = resolveDefaultWebClientId(context)
    if (webClientId.isNullOrBlank()) {
        onNoSavedAccount()
        return
    }
    val credentialManager = CredentialManager.create(context)
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(webClientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    try {
        val result = credentialManager.getCredential(context = context, request = request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
            authResult.user?.let(onSignedIn)
        } else {
            onNoSavedAccount()
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: NoCredentialException) {
        Log.d(AUTH_TAG, "No authorized Google account cached for silent sign-in.")
        onNoSavedAccount()
    } catch (e: GetCredentialCancellationException) {
        Log.w(AUTH_TAG, "Silent Google sign-in dismissed by user", e)
        onNoSavedAccount()
    } catch (e: Exception) {
        Log.w(AUTH_TAG, "Silent Google auto sign-in skipped: ${e.localizedMessage}")
        onNoSavedAccount()
    }
}

/**
 * Interactive "Sign in with Google" flow via Jetpack Credential Manager.
 * Uses strictly one GetSignInWithGoogleOption per GetCredentialRequest for API 36 safety.
 */
suspend fun signInWithGoogleInteractive(
    context: Context,
    onLoadingChange: (Boolean) -> Unit,
    onSuccess: (FirebaseUser) -> Unit,
    onError: (String) -> Unit
) {
    if (!isFirebaseAvailable(context)) {
        onError("Firebase config (google-services.json) is not bundled in this build.")
        return
    }
    val webClientId = resolveDefaultWebClientId(context)
    if (webClientId.isNullOrBlank()) {
        onError("Google Sign-In client ID is missing from this build's Firebase config.")
        return
    }
    onLoadingChange(true)
    val credentialManager = CredentialManager.create(context)
    val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    try {
        val result = credentialManager.getCredential(context = context, request = request)
        val credential = result.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
            val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
            val user = authResult.user
            if (user != null) {
                onSuccess(user)
            } else {
                onError("Google sign-in completed without a Firebase user session.")
            }
        } else {
            onError("Unexpected credential type returned by Google Sign-In.")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        Log.w(AUTH_TAG, "User cancelled Google Sign-In sheet", e)
        onError("Sign-in cancelled.")
    } catch (e: NoCredentialException) {
        Log.w(AUTH_TAG, "No Google account available on device", e)
        onError("No Google account found on this device. Add a Google account in Android Settings.")
    } catch (e: Exception) {
        Log.e(AUTH_TAG, "Google Sign-In failed", e)
        onError(e.localizedMessage ?: "Google Sign-In failed. Please try again.")
    } finally {
        onLoadingChange(false)
    }
}

/**
 * Cleanly signs out of Firebase Auth and clears Credential Manager state inside NonCancellable.
 */
suspend fun signOutGoogleAndFirebase(
    context: Context,
    onBeforeSignOut: suspend () -> Unit = {}
) {
    withContext(NonCancellable) {
        runCatching { onBeforeSignOut() }
        runCatching { Firebase.auth.signOut() }
        runCatching {
            CredentialManager.create(context)
                .clearCredentialState(ClearCredentialStateRequest())
        }
    }
}
