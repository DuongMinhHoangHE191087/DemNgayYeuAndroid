package com.example.data.auth

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

sealed interface GoogleAuthResult {
    data class IdToken(
        val idToken: String,
        val rawNonce: String,
        val email: String?,
        val displayName: String?,
        val photoUrl: String?,
    ) : GoogleAuthResult

    data class FirebaseSignedIn(
        val profile: SocialProfile,
    ) : GoogleAuthResult
}

interface GoogleAuthGateway {
    suspend fun signIn(activity: Activity): GoogleAuthResult
}

/**
 * Google Sign-In gateway supporting:
 * 1. Native AndroidX Credential Manager + Google ID Token (when `BuildConfig.GOOGLE_WEB_CLIENT_ID` is configured)
 *    for direct SSO exchange with `app-backend` (`/api/v1/auth/google`) and Firebase Credential linking.
 * 2. Firebase OAuth web fallback (`google.com`) when no Web Client ID is bundled in BuildConfig.
 */
class AndroidGoogleAuthGateway(
    private val webClientIdProvider: () -> String = { BuildConfig.GOOGLE_WEB_CLIENT_ID },
    private val activityProvider: () -> Activity? = CurrentActivityProvider::current,
    private val firebaseAuth: () -> FirebaseAuth = { FirebaseAuth.getInstance() },
) : GoogleAuthGateway {

    override suspend fun signIn(activity: Activity): GoogleAuthResult {
        val targetActivity = activityProvider() ?: activity
        val webClientId = webClientIdProvider().trim()
        if (webClientId.isNotEmpty()) {
            return signInWithCredentialManager(targetActivity, webClientId)
        }
        return signInWithFirebaseWebOAuth(targetActivity)
    }

    private suspend fun signInWithCredentialManager(activity: Activity, webClientId: String): GoogleAuthResult {
        val rawNonce = generateNonce()
        val hashedNonce = sha256Hex(rawNonce)

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .setNonce(hashedNonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val credentialManager = CredentialManager.create(activity)
            val result = credentialManager.getCredential(context = activity, request = request)
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                GoogleAuthResult.IdToken(
                    idToken = googleCred.idToken,
                    rawNonce = rawNonce,
                    email = googleCred.id.takeIf { it.contains("@") },
                    displayName = googleCred.displayName,
                    photoUrl = googleCred.profilePictureUri?.toString(),
                )
            } else {
                throw SocialAuthException(SocialAuthException.Reason.OTHER)
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: GetCredentialCancellationException) {
            throw SocialAuthException(SocialAuthException.Reason.CANCELLED)
        } catch (_: NoCredentialException) {
            // Fallback to Firebase web OAuth if device has no Google Play credential cached
            runCatching { signInWithFirebaseWebOAuth(activity) }
                .getOrElse { throw SocialAuthException(SocialAuthException.Reason.NOT_CONFIGURED, it) }
        } catch (e: SocialAuthException) {
            throw e
        } catch (e: Exception) {
            throw SocialAuthException(SocialAuthException.Reason.OTHER, e)
        }
    }

    private suspend fun signInWithFirebaseWebOAuth(activity: Activity): GoogleAuthResult {
        val provider = OAuthProvider.newBuilder("google.com")
            .setScopes(listOf("email", "profile"))
            .build()
        return try {
            val user = firebaseAuth().startActivityForSignInWithProvider(activity, provider).await().user
                ?: throw SocialAuthException(SocialAuthException.Reason.OTHER)
            val p = user.providerData.firstOrNull { it.providerId == "google.com" }
            GoogleAuthResult.FirebaseSignedIn(
                SocialProfile(
                    uid = user.uid,
                    email = (user.email ?: p?.email)?.takeIf { it.isNotBlank() },
                    displayName = (user.displayName ?: p?.displayName)?.takeIf { it.isNotBlank() },
                    photoUrl = (user.photoUrl ?: p?.photoUrl)?.toString(),
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: com.google.firebase.FirebaseNetworkException) {
            throw SocialAuthException(SocialAuthException.Reason.NETWORK, e)
        } catch (e: com.google.firebase.auth.FirebaseAuthUserCollisionException) {
            throw SocialAuthException(SocialAuthException.Reason.ACCOUNT_EXISTS, e)
        } catch (e: com.google.firebase.auth.FirebaseAuthException) {
            val reason = when (e.errorCode) {
                "ERROR_WEB_CONTEXT_CANCELED" -> SocialAuthException.Reason.CANCELLED
                "ERROR_OPERATION_NOT_ALLOWED", "ERROR_INVALID_CREDENTIAL", "ERROR_APP_NOT_AUTHORIZED" ->
                    SocialAuthException.Reason.NOT_CONFIGURED
                else -> SocialAuthException.Reason.OTHER
            }
            throw SocialAuthException(reason, e)
        } catch (e: SocialAuthException) {
            throw e
        } catch (e: Exception) {
            throw SocialAuthException(SocialAuthException.Reason.OTHER, e)
        }
    }

    private fun generateNonce(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    private fun sha256Hex(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
