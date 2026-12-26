package com.example.data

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
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.core.SafeFirebase
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

object AuthManager {

    private const val TAG = "AuthManager"

    fun attemptAutoSignIn(
        context: Context,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        val auth = SafeFirebase.authOrNull(context) ?: run {
            onUnauthenticated()
            return
        }
        if (auth.currentUser != null) {
            onAuthSuccess()
            return
        }
        val activity = context.findActivity() ?: run {
            onUnauthenticated()
            return
        }
        val clientId = resolveWebClientId(context) ?: run {
            onUnauthenticated()
            return
        }
        val credentialManager = CredentialManager.create(context)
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
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).awaitResult()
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

    fun signInWithGoogle(
        context: Context,
        scope: CoroutineScope,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        onAuthCancelled: () -> Unit
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to open Google Sign-In without an Activity.")
            return
        }
        val auth = SafeFirebase.authOrNull(context) ?: run {
            onAuthError("Google Sign-In is unavailable in this build. Tap Continue offline / Guest mode below to use the app right away.")
            return
        }
        val clientId = resolveWebClientId(context) ?: run {
            onAuthError("Missing Firebase web client config (google-services.json). Tap Continue offline / Guest mode below to use the app right away.")
            return
        }

        val credentialManager = CredentialManager.create(context)
        scope.launch {
            try {
                val cred = requestGoogleCredential(credentialManager, activity, clientId)
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).awaitResult()
                    onAuthSuccess()
                } else {
                    onAuthError("Unexpected credential type returned. Please try Guest mode.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled: ${e.message}")
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: NoCredentialException) {
                Log.e(TAG, "No matching Google credential", e)
                onAuthError(formatSha1Hint(context, "No Google account matched this app signature."))
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Credential Manager error: ${e.type} - ${e.errorMessage}", e)
                val detail = e.errorMessage?.toString().orEmpty()
                val looksLikeSignatureIssue = detail.contains("10") ||
                    detail.contains("developer", ignoreCase = true) ||
                    detail.contains("reauth", ignoreCase = true) ||
                    detail.contains("28444") ||
                    e.type.contains("NO_CREDENTIAL", ignoreCase = true)
                if (looksLikeSignatureIssue) {
                    onAuthError(formatSha1Hint(context, "Google Sign-In rejected this build's signing key."))
                } else {
                    onAuthError(detail.ifBlank { "Google Sign-In failed (${e.type}). You can continue in Guest mode." })
                }
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Google Sign-In failed. Tap Continue offline / Guest mode.")
            }
        }
    }

    /**
     * Tries the explicit Google button flow first, then falls back to GetGoogleIdOption
     * (all accounts) because some OEM Android builds return NoCredentialException for one path.
     */
    private suspend fun requestGoogleCredential(
        credentialManager: CredentialManager,
        activity: Activity,
        clientId: String
    ): androidx.credentials.Credential {
        val primaryOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val primaryRequest = GetCredentialRequest.Builder()
            .addCredentialOption(primaryOption)
            .build()
        return try {
            credentialManager.getCredential(activity, primaryRequest).credential
        } catch (e: GetCredentialCancellationException) {
            throw e
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Primary Google sign-in option failed (${e.javaClass.simpleName}), trying fallback")
            val fallbackOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
            val fallbackRequest = GetCredentialRequest.Builder()
                .addCredentialOption(fallbackOption)
                .build()
            credentialManager.getCredential(activity, fallbackRequest).credential
        }
    }

    private fun resolveWebClientId(context: Context): String? {
        return try {
            val resId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
            if (resId == 0) null else context.getString(resId).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatSha1Hint(context: Context, headline: String): String {
        val sha1 = SafeFirebase.appSigningSha1(context)
        return if (sha1 != null) {
            "$headline If you built this in Android Studio from GitHub, add this SHA-1 in Firebase Console (Project Settings -> ${context.packageName}):\n$sha1\nOr tap Continue offline / Guest mode."
        } else {
            "$headline Add your local debug keystore SHA-1 in Firebase Console for ${context.packageName}, or tap Continue offline / Guest mode."
        }
    }

    fun signOut(
        context: Context,
        scope: CoroutineScope,
        onComplete: () -> Unit = {}
    ) {
        val credentialManager = CredentialManager.create(context)
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    SafeFirebase.authOrNull(context)?.signOut()
                    onComplete()
                }
            }
        }
    }
}
