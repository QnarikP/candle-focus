package com.candlefocus.app.auth

import android.app.Activity
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.candlefocus.app.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

data class GoogleAccount(val name: String, val email: String)

/**
 * "Sign in with Google" through Android's Credential Manager.
 *
 * For now the account is only shown in the profile (local data stays on the phone).
 * When cloud backup is added, send [GoogleIdTokenCredential.idToken] to the backend
 * (for example Firebase Auth) and verify it there; never trust it only on the phone.
 */
class GoogleAuth(private val activity: Activity) {
    private val manager = CredentialManager.create(activity)

    /** Web client id from Google Cloud Console (see docs/SETUP.md). */
    private val clientId: String get() = activity.getString(R.string.google_web_client_id)

    val isConfigured: Boolean get() = !clientId.startsWith("REPLACE")

    suspend fun signIn(): Result<GoogleAccount> {
        if (!isConfigured) return Result.failure(IllegalStateException("Google sign-in is not set up yet (docs/SETUP.md)."))
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
        return try {
            val credential = manager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val google = GoogleIdTokenCredential.createFrom(credential.data)
                Result.success(GoogleAccount(name = google.displayName ?: google.id, email = google.id))
            } else {
                Result.failure(IllegalStateException("Unexpected sign-in result."))
            }
        } catch (e: GetCredentialCancellationException) {
            Result.failure(e)
        } catch (e: GetCredentialException) {
            Result.failure(e)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            // e.g. GoogleIdTokenParsingException: never crash the app over sign-in.
            Result.failure(e)
        }
    }

    /** True when the user simply closed the account picker (no error to show). */
    fun isCancel(e: Throwable): Boolean = e is GetCredentialCancellationException

    suspend fun signOut() {
        runCatching { manager.clearCredentialState(ClearCredentialStateRequest()) }
    }
}
