package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

private const val TAG = "EclipseAuth"

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun getGoogleWebClientId(context: Context): String {
    val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (resId != 0) {
        val found = runCatching { context.getString(resId) }.getOrNull()
        if (!found.isNullOrBlank()) return found
    }
    return runCatching { context.getString(R.string.default_web_client_id) }
        .getOrDefault("999016075257-t3lm896r776l188pkcdspppm0l17u3eo.apps.googleusercontent.com")
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = getGoogleWebClientId(context)
    if (clientId.isBlank()) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val activityContext = context.findActivity() ?: context
            val result = withTimeoutOrNull(1_800L) {
                credentialManager.getCredential(activityContext, request)
            }
            val cred = result?.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = getGoogleWebClientId(context)
    if (clientId.isBlank()) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activityContext = context.findActivity() ?: context
            val credentialResponse = try {
                credentialManager.getCredential(activityContext, request)
            } catch (firstAttempt: Exception) {
                if (firstAttempt is CancellationException && firstAttempt !is GetCredentialCancellationException) {
                    throw firstAttempt
                }
                Log.w(TAG, "GetSignInWithGoogleOption failed or cancelled (${firstAttempt.message}), trying GetGoogleIdOption fallback...")
                val fallbackOption = GetGoogleIdOption.Builder()
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(false)
                    .setFilterByAuthorizedAccounts(false)
                    .build()
                val fallbackRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(fallbackOption)
                    .build()
                credentialManager.getCredential(activityContext, fallbackRequest)
            }
            val cred = credentialResponse.credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(
                    GoogleAuthProvider.getCredential(token, null)
                ).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type received.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
            val msg = e.message.orEmpty()
            if (
                msg.contains("16") ||
                msg.contains("10") ||
                msg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                msg.contains("reauth", ignoreCase = true)
            ) {
                onAuthError("Google Sign-In certificate/OAuth check failed ($msg). Ensure the installed APK is signed with the registered Firebase SHA-1.")
            } else {
                onAuthCancelled()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.e(TAG, "No Google credentials available", e)
            onAuthError("No Google account found on this device. Add a Google account in Android Settings or use Email & Password.")
        } catch (e: GetCredentialProviderConfigurationException) {
            Log.e(TAG, "Credential provider configuration error", e)
            onAuthError("Google Play Services credential provider unavailable. Update Google Play Services or use Email & Password.")
        } catch (e: GetCredentialUnsupportedException) {
            Log.e(TAG, "Credential Manager unsupported", e)
            onAuthError("Google Sign-In is unsupported on this device configuration. You can sign in with Email & Password.")
        } catch (e: FirebaseNetworkException) {
            Log.e(TAG, "Firebase network error during sign-in", e)
            onAuthError("Network error while signing in with Google. Check your internet connection and retry.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Google Credential error (${e.javaClass.simpleName}): ${e.message}", e)
            val msg = e.message.orEmpty()
            val formatted = if (
                msg.contains("16") ||
                msg.contains("10") ||
                msg.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                msg.contains("reauth", ignoreCase = true)
            ) {
                "Google Sign-In certificate/OAuth check failed ($msg). You can sign in with Email & Password below."
            } else {
                e.localizedMessage ?: "Google Sign-In failed ($msg)."
            }
            onAuthError(formatted)
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun onEmailSignIn(
    email: String,
    password: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
        onError("Please enter a valid email address.")
        return
    }
    if (password.length < 6) {
        onError("Password must be at least 6 characters.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
            onSuccess()
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Sign-in failed."
            val friendly = when {
                msg.contains("no user record", ignoreCase = true) || msg.contains("invalid-credential", ignoreCase = true) ->
                    "Invalid email or password. If you don't have an account yet, switch to 'Create Account'."
                msg.contains("password is invalid", ignoreCase = true) ->
                    "Incorrect password. Please try again."
                msg.contains("disabled", ignoreCase = true) ->
                    "Email/Password provider is not enabled in Firebase Console. Please enable it in Firebase Console under Authentication > Sign-in method."
                msg.contains("network", ignoreCase = true) ->
                    "Network error. Check your internet connection and try again."
                else -> msg
            }
            onError(friendly)
        }
    }
}

fun onEmailSignUp(
    email: String,
    password: String,
    onSuccess: () -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
        onError("Please enter a valid email address.")
        return
    }
    if (password.length < 6) {
        onError("Password must be at least 6 characters.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
            onSuccess()
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Registration failed."
            val friendly = when {
                msg.contains("already in use", ignoreCase = true) || msg.contains("email-already-in-use", ignoreCase = true) ->
                    "An account with this email already exists. Switch to 'Sign In' to enter your password."
                msg.contains("weak-password", ignoreCase = true) || msg.contains("weak", ignoreCase = true) ->
                    "Password is too weak. Please choose at least 6 characters."
                msg.contains("disabled", ignoreCase = true) ->
                    "Email/Password provider is not enabled in Firebase Console. Please enable it in Firebase Console under Authentication > Sign-in method."
                msg.contains("network", ignoreCase = true) ->
                    "Network error. Check your internet connection and try again."
                else -> msg
            }
            onError(friendly)
        }
    }
}

fun onSendPasswordReset(
    email: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !android.util.Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
        onError("Please enter your email address to receive a password reset link.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
            onSuccess("Password reset link sent to $cleanEmail! Check your email to set a password, then sign in.")
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Failed to send password reset email.")
        }
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
