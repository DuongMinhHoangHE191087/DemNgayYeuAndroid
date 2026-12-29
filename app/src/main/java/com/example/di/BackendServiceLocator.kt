package com.example.di

import android.content.Context
import com.example.BuildConfig
import com.example.data.ai.BackendAiGiftClient
import com.example.data.auth.AndroidGoogleAuthGateway
import com.example.data.auth.BackendAuthClient
import com.example.data.auth.BackendAuthCoordinator
import com.example.data.auth.BackendAuthOutcome
import com.example.data.auth.BackendSessionStore
import com.example.data.auth.GoogleAuthGateway
import com.example.data.db.AppDatabase
import com.example.data.feedback.FeedbackTicketClient
import com.example.data.remotesync.DeviceLocaleTimezoneCollector
import com.example.data.remotesync.RemoteSyncRepository
import com.example.data.remotesync.VercelRemoteSyncGateway
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.tasks.await

internal data class BackendServices(
    val sessionStore: BackendSessionStore,
    val authClient: BackendAuthClient,
    val googleGateway: GoogleAuthGateway,
    val aiGiftClient: BackendAiGiftClient,
    val feedbackClient: FeedbackTicketClient,
    val coordinator: BackendAuthCoordinator,
)

/**
 * Isolated helper assembling `app-backend` SSO, Google Credential Manager, and hardened
 * Server Gift AI clients so [AppServiceLocator] stays compact and single-responsibility.
 */
internal object BackendServiceLocator {
    fun create(
        appContext: Context,
        remoteSyncRepositoryProvider: () -> RemoteSyncRepository?,
    ): BackendServices {
        val deviceHash: () -> String = {
            DeviceLocaleTimezoneCollector.collect(appContext, "vi").deviceHash
        }
        val appCheckToken: suspend () -> String? = {
            runCatching {
                if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                    FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
                } else null
            }.getOrNull()
        }

        val sessionStore = BackendSessionStore(
            prefs = appContext.getSharedPreferences("inlove_backend_session", Context.MODE_PRIVATE),
        )
        val authClient = BackendAuthClient(
            baseUrlProvider = { VercelRemoteSyncGateway.defaultRuntimeBaseUrl() },
            deviceHashProvider = deviceHash,
            appCheckTokenProvider = appCheckToken,
            allowDebugHttp = BuildConfig.DEBUG,
        )
        val googleGateway = AndroidGoogleAuthGateway(
            webClientIdProvider = { BuildConfig.GOOGLE_WEB_CLIENT_ID },
        )
        val accessToken: suspend () -> String? = {
            val ssoToken = sessionStore.getValidAccessToken { refreshToken ->
                when (val refreshed = authClient.refresh(refreshToken)) {
                    is BackendAuthOutcome.Success -> refreshed.value
                    else -> null
                }
            }
            if (!ssoToken.isNullOrBlank()) {
                ssoToken
            } else {
                runCatching {
                    if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                        FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token
                    } else null
                }.getOrNull()
            }
        }
        val aiGiftClient = BackendAiGiftClient(
            baseUrlProvider = { VercelRemoteSyncGateway.defaultRuntimeBaseUrl() },
            accessTokenProvider = accessToken,
            deviceHashProvider = deviceHash,
            appCheckTokenProvider = appCheckToken,
            allowDebugHttp = BuildConfig.DEBUG,
        )
        val feedbackClient = FeedbackTicketClient(
            baseUrlProvider = { VercelRemoteSyncGateway.defaultRuntimeBaseUrl() },
            accessTokenProvider = accessToken,
            deviceHashProvider = deviceHash,
            appCheckTokenProvider = appCheckToken,
            allowDebugHttp = BuildConfig.DEBUG,
        )
        val dao = AppDatabase.getDatabase(appContext).inLoveDao()
        val coordinator = BackendAuthCoordinator(
            backendClient = authClient,
            sessionStore = sessionStore,
            googleAuthGateway = googleGateway,
            dao = dao,
            remoteSyncRepositoryProvider = remoteSyncRepositoryProvider,
        )
        return BackendServices(
            sessionStore = sessionStore,
            authClient = authClient,
            googleGateway = googleGateway,
            aiGiftClient = aiGiftClient,
            feedbackClient = feedbackClient,
            coordinator = coordinator,
        )
    }
}
