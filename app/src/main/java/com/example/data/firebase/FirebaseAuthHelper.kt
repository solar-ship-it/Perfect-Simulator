package com.example.data.firebase

import android.content.Context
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
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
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
import kotlinx.coroutines.withContext

sealed interface GoogleSignInOutcome {
    data class Success(val user: FirebaseUser) : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    trySend(currentUser)
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

object FirebaseAuthHelper {

    private const val TAG = "FirebaseAuthHelper"

    private fun ensureInitialized(context: Context): Boolean {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context.applicationContext ?: context)
        }
        return FirebaseApp.getApps(context).isNotEmpty()
    }

    suspend fun attemptAutoSignIn(context: Context): GoogleSignInOutcome? {
        if (!ensureInitialized(context)) return null
        val current = Firebase.auth.currentUser
        if (current != null) return GoogleSignInOutcome.Success(current)

        val webClientId = runCatching { context.getString(R.string.default_web_client_id) }.getOrNull().orEmpty()
        if (webClientId.isBlank()) {
            return GoogleSignInOutcome.Error("Google Sign-In client ID is missing from configuration.")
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

        return try {
            val result = credentialManager.getCredential(context = context, request = request)
            handleCredential(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            // Normal for users who haven't authorized this app yet; let them tap Sign in with Google.
            null
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (e: GetCredentialException) {
            Log.w(TAG, "Auto sign-in skipped: ${e.message}")
            null
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in failed", e)
            null
        }
    }

    suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
        val webClientId = context.getString(R.string.default_web_client_id)
        if (webClientId.isBlank()) {
            return GoogleSignInOutcome.Error("Missing Google Sign-In configuration.")
        }

        val credentialManager = CredentialManager.create(context)
        val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInWithGoogleOption)
            .build()

        return try {
            val result = credentialManager.getCredential(context = context, request = request)
            handleCredential(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "User cancelled Google Sign-In", e)
            GoogleSignInOutcome.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google accounts available on device", e)
            GoogleSignInOutcome.Error("No Google account found on this device. Add a Google account in device settings and try again.")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "Credential Manager sign-in error", e)
            GoogleSignInOutcome.Error(e.errorMessage?.toString() ?: "Google Sign-In failed. Please try again.")
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected sign-in error", e)
            GoogleSignInOutcome.Error(e.message ?: "Unable to sign in with Google.")
        }
    }

    private suspend fun handleCredential(credential: androidx.credentials.Credential): GoogleSignInOutcome {
        return when {
            credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL -> {
                try {
                    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                    val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                    val authResult = Firebase.auth.signInWithCredential(firebaseCred).awaitResult()
                    val user = authResult.user
                    if (user != null) {
                        GoogleSignInOutcome.Success(user)
                    } else {
                        GoogleSignInOutcome.Error("Firebase sign-in returned no active user.")
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: GoogleIdTokenParsingException) {
                    Log.e(TAG, "Invalid Google ID token", e)
                    GoogleSignInOutcome.Error("Invalid Google ID token received.")
                } catch (e: Exception) {
                    Log.e(TAG, "Firebase signInWithCredential failed", e)
                    GoogleSignInOutcome.Error(e.message ?: "Authentication failed.")
                }
            }
            else -> GoogleSignInOutcome.Error("Unsupported credential type returned.")
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            runCatching {
                CredentialManager.create(context)
                    .clearCredentialState(ClearCredentialStateRequest())
            }.onFailure { err ->
                Log.w(TAG, "clearCredentialState warning: ${err.message}")
            }
            Firebase.auth.signOut()
        }
    }
}
