package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.Locale

object GoogleAuthHelper {

    tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    fun getAppSigningSha1(context: Context): String? = runCatching {
        val pm = context.packageManager
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return null
            if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES).signatures
        } ?: return null

        val certBytes = signatures.firstOrNull()?.toByteArray() ?: return null
        val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
        digest.joinToString(":") { byte -> String.format(Locale.US, "%02X", byte) }
    }.getOrNull()

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ): Job {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
            return Job().apply { complete() }
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id).trim()
        } catch (_: Exception) {
            onUnauthenticated()
            return Job().apply { complete() }
        }
        if (clientId.isBlank()) {
            onUnauthenticated()
            return Job().apply { complete() }
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return scope.launch {
            try {
                val activityOrContext = context.findActivity() ?: context
                val cred = credentialManager.getCredential(activityOrContext, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    if (token.isNotBlank()) {
                        val result = Firebase.auth.signInWithCredential(
                            GoogleAuthProvider.getCredential(token, null)
                        ).await()
                        if ((result.user ?: Firebase.auth.currentUser) != null) {
                            onAuthSuccess()
                        } else {
                            onUnauthenticated()
                        }
                    } else {
                        onUnauthenticated()
                    }
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.d("Auth", "Silent auto sign-in unavailable: ${e.message}")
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
        onAuthCancelled: (String) -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id).trim()
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found in google-services.json.")
            return
        }
        if (clientId.isBlank() || !clientId.endsWith(".apps.googleusercontent.com")) {
            onAuthError("Invalid OAuth Web Client ID configuration. Check google-services.json.")
            return
        }

        val activity = context.findActivity()
        if (activity == null) {
            onAuthError("Unable to launch Google Sign-In because no active screen context was found.")
            return
        }

        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    if (token.isBlank()) {
                        onAuthError("Google Sign-In returned an empty ID token. Please try again.")
                        return@launch
                    }
                    val authResult = Firebase.auth.signInWithCredential(
                        GoogleAuthProvider.getCredential(token, null)
                    ).await()
                    if ((authResult.user ?: Firebase.auth.currentUser) != null) {
                        onAuthSuccess()
                    } else {
                        onAuthError("Firebase session was not created after Google authentication.")
                    }
                } else {
                    onAuthError("Unexpected credential type returned by Google Sign-In (${cred.type}).")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                val sha1 = getAppSigningSha1(activity)
                val msg = buildString {
                    append("Google Sign-In did not complete after account selection. ")
                    append("If you selected your Gmail account and returned here, this APK's signing SHA-1 is not registered on the Firebase Android app (${activity.packageName}).")
                    if (!sha1.isNullOrBlank()) {
                        append("\n\nActive APK SHA-1:\n$sha1")
                    }
                }
                onAuthCancelled(msg)
            } catch (e: NoCredentialException) {
                Log.w("Auth", "No Google credentials available: ${e.message}", e)
                onAuthError("No Google account found on this device. Add a Google account in device Settings and try again.")
            } catch (e: GetCredentialException) {
                Log.e("Auth", "CredentialManager Google Sign-In failed: ${e.type} - ${e.errorMessage}", e)
                val detail = e.errorMessage?.toString() ?: e.localizedMessage ?: "Google Play Services error"
                val sha1 = getAppSigningSha1(activity)
                val looksLikeConfigMismatch = detail.contains("10") ||
                    detail.contains("16") ||
                    detail.contains("28444") ||
                    detail.contains("developer", ignoreCase = true) ||
                    detail.contains("reauth", ignoreCase = true)
                val msg = if (looksLikeConfigMismatch && !sha1.isNullOrBlank()) {
                    "Google OAuth configuration error ($detail). Register this APK's SHA-1 in Firebase Console for ${activity.packageName}:\n$sha1"
                } else {
                    "Google Sign-In failed: $detail"
                }
                onAuthError(msg)
            } catch (e: FirebaseAuthException) {
                Log.e("Auth", "Firebase Auth exchange failed: ${e.errorCode}", e)
                val friendly = when (e.errorCode) {
                    "ERROR_OPERATION_NOT_ALLOWED" ->
                        "Google Sign-In is disabled in Firebase Console -> Authentication -> Sign-in method."
                    "ERROR_USER_DISABLED" ->
                        "This Google account has been disabled in Firebase Authentication."
                    "ERROR_INVALID_CREDENTIAL" ->
                        "Invalid Google ID token. Verify the Web Client ID in Firebase Console matches google-services.json."
                    else -> e.localizedMessage ?: "Firebase Authentication failed (${e.errorCode})."
                }
                onAuthError(friendly)
            } catch (e: FirebaseNetworkException) {
                Log.e("Auth", "Network error during Google Sign-In", e)
                onAuthError("Network error while signing in. Check your internet connection and try again.")
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    Firebase.auth.signOut()
                    withContext(Dispatchers.Main) {
                        onSignOutComplete()
                    }
                }
            }
        }
    }
}
