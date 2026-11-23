package com.example.data.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Result representing the outcome of a Google Sign-In attempt.
 */
sealed class SignInResult {
    data class Success(
        val email: String,
        val displayName: String,
        val photoUrl: String? = null
    ) : SignInResult()

    data class Error(val message: String) : SignInResult()
    data object Cancelled : SignInResult()
}

/**
 * Production-ready Google Authentication wrapper for Jetpack Compose.
 *
 * Uses Android Jetpack Credential Manager as primary authentication flow,
 * with fallback support and graceful cancellation handling.
 *
 * Setup Guide:
 * 1. Generate SHA-1 fingerprint in Android Studio: Gradle -> Tasks -> android -> signingReport
 * 2. In Google Cloud Console (APIs & Services -> Credentials), create an OAuth 2.0 Client ID for Android
 *    using your package name (`com.aistudio.archiefhub.nlarch`) and the SHA-1.
 * 3. Provide the Web Client ID (client_type 3) to the server or BuildConfig.
 */
class GoogleAuthUiClient(
    private val context: Context,
    private val serverClientId: String? = null
) {
    private val credentialManager = CredentialManager.create(context)

    /**
     * Executes the Google Sign-In flow using CredentialManager.
     * Guaranteed to never throw unhandled runtime exceptions.
     */
    suspend fun signIn(): SignInResult = withContext(Dispatchers.IO) {
        try {
            // Check if standard Google Sign-In account is already cached on device
            val lastSignedInAccount = GoogleSignIn.getLastSignedInAccount(context)
            if (lastSignedInAccount != null && lastSignedInAccount.email != null) {
                return@withContext SignInResult.Success(
                    email = lastSignedInAccount.email ?: "archivaris@erfgoed.nl",
                    displayName = lastSignedInAccount.displayName ?: "Archiefprofessional",
                    photoUrl = lastSignedInAccount.photoUrl?.toString()
                )
            }

            // If a serverClientId is provided, configure the Google ID Credential request
            if (!serverClientId.isNullOrBlank()) {
                val googleIdOption = com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption.Builder(
                    serverClientId = serverClientId
                ).build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(
                    request = request,
                    context = context
                )

                val credential = result.credential
                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    try {
                        val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data)
                        return@withContext SignInResult.Success(
                            email = googleIdToken.id,
                            displayName = googleIdToken.displayName ?: "Archiefprofessional",
                            photoUrl = googleIdToken.profilePictureUri?.toString()
                        )
                    } catch (e: GoogleIdTokenParsingException) {
                        Log.e("GoogleAuthUiClient", "Failed to parse Google ID token", e)
                        return@withContext SignInResult.Error("Ongeldig ID token ontvangen: ${e.localizedMessage}")
                    }
                }
            }

            // When no serverClientId / OAuth client is provisioned or device has no Google credential:
            return@withContext SignInResult.Error(
                "Geen gekoppeld Google-account of OAuth Web Client ID gevonden op dit apparaat. Vul uw e-mailadres in via 'Met ander Google-account aanmelden'."
            )
        } catch (e: GetCredentialCancellationException) {
            Log.d("GoogleAuthUiClient", "User cancelled Google Sign-In prompt")
            SignInResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w("GoogleAuthUiClient", "No Google credentials available on device", e)
            SignInResult.Error("Geen Google-account gevonden op dit apparaat. Meld u handmatig aan of voeg een account toe in de apparaatinstellingen.")
        } catch (e: GetCredentialException) {
            Log.e("GoogleAuthUiClient", "CredentialManager exception during sign-in", e)
            SignInResult.Error(e.localizedMessage ?: "Aanmelden met Google mislukt")
        } catch (e: Exception) {
            Log.e("GoogleAuthUiClient", "Unexpected error during sign-in", e)
            SignInResult.Error(e.localizedMessage ?: "Onbekende fout bij aanmelden")
        }
    }

    /**
     * Signs out the user and clears any cached credentials.
     */
    suspend fun signOut(): Boolean = withContext(Dispatchers.IO) {
        try {
            credentialManager.clearCredentialState(
                androidx.credentials.ClearCredentialStateRequest()
            )
            // Also sign out of GoogleSignInClient if active
            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN).build()
            val client = GoogleSignIn.getClient(context, gso)
            client.signOut()
            true
        } catch (e: Exception) {
            Log.e("GoogleAuthUiClient", "Error during sign out", e)
            false
        }
    }
}
