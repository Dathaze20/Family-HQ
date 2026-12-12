package io.github.dathaze20.familyhq.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import io.github.dathaze20.familyhq.BuildConfig
import kotlinx.coroutines.tasks.await

/**
 * "Sign in with Google" through Android's Credential Manager, then into Firebase Auth.
 * Only the two parents ever sign in. Kids use profile circles on a signed-in phone.
 */
object GoogleSignIn {

    sealed interface Result {
        data object Success : Result
        data object Cancelled : Result
        data class Failed(val message: String) : Result
    }

    suspend fun signIn(activity: Activity): Result {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID
        if (webClientId.isBlank()) {
            return Result.Failed(
                "Google sign-in is not configured. Enable Google in Firebase Authentication, " +
                    "download google-services.json again and update the GitHub secret.",
            )
        }
        return try {
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
            val response = CredentialManager.create(activity).getCredential(activity, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                FirebaseAuth.getInstance()
                    .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                    .await()
                Result.Success
            } else {
                Result.Failed("That account type is not supported. Pick a Google account.")
            }
        } catch (e: GetCredentialCancellationException) {
            Result.Cancelled
        } catch (e: GetCredentialException) {
            Result.Failed(e.message ?: "Google sign-in failed.")
        } catch (e: Exception) {
            Result.Failed(e.message ?: "Sign-in failed.")
        }
    }

    suspend fun signOut(activity: Activity) {
        FirebaseAuth.getInstance().signOut()
        try {
            CredentialManager.create(activity).clearCredentialState(androidx.credentials.ClearCredentialStateRequest())
        } catch (_: Exception) {
            // Nothing to clear is fine.
        }
    }
}
