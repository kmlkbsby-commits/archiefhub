package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

sealed interface GoogleSignInResult {
    data class Success(val user: FirebaseUser) : GoogleSignInResult
    data object Cancelled : GoogleSignInResult
    data class Error(val message: String) : GoogleSignInResult
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class GoogleAuthUiClient(private val context: Context) {

    private val credentialManager by lazy { CredentialManager.create(context.applicationContext) }
    private val auth by lazy { Firebase.auth }

    fun getCurrentFirebaseUser(): FirebaseUser? = auth.currentUser

    /**
     * Interactive Sign-In using GetSignInWithGoogleOption (1 option per GetCredentialRequest).
     */
    suspend fun signInInteractive(activityContext: Context): GoogleSignInResult {
        val activity = activityContext.findActivity()
            ?: return GoogleSignInResult.Error("Unable to resolve an active screen for Google Sign-In.")

        val webClientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (e: Exception) {
            Log.e(TAG, "default_web_client_id missing from resources", e)
            return GoogleSignInResult.Error("Google Sign-In configuration missing.")
        }

        if (webClientId.isBlank()) {
            return GoogleSignInResult.Error("Google Sign-In client ID is empty.")
        }

        return try {
            val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInOption)
                .build()

            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = response.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return GoogleSignInResult.Error("Firebase user missing after sign-in.")
                GoogleSignInResult.Success(user)
            } else {
                GoogleSignInResult.Error("Unexpected credential type received.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            GoogleSignInResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials found on device: ${e.message}", e)
            GoogleSignInResult.Error(e.localizedMessage ?: "No Google account available on this device.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            GoogleSignInResult.Error(e.localizedMessage ?: "Google Sign-In failed.")
        }
    }

    /**
     * Silent auto sign-in on app startup using GetGoogleIdOption (1 option per GetCredentialRequest).
     */
    suspend fun attemptAutoSignIn(activityContext: Context): GoogleSignInResult? {
        auth.currentUser?.let { return GoogleSignInResult.Success(it) }
        val activity = activityContext.findActivity() ?: return null

        val webClientId = try {
            activity.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return null
        }
        if (webClientId.isBlank()) return null

        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            val credential = response.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                authResult.user?.let { GoogleSignInResult.Success(it) }
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun signOut() {
        withContext(NonCancellable) {
            try {
                withTimeoutOrNull(3_000L) {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                auth.signOut()
            }
        }
    }

    companion object {
        private const val TAG = "Auth"
    }
}
