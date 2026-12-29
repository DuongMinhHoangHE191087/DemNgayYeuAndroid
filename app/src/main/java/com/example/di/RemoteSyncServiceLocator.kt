package com.example.di

import android.content.Context
import com.app.plugin.ads.AdsHelper
import com.example.BuildConfig
import com.example.billing.EntitlementRepository
import com.example.data.auth.BackendAuthClient
import com.example.data.auth.BackendAuthOutcome
import com.example.data.auth.BackendSessionStore
import com.example.data.catalog.LoveCatalogRepository
import com.example.data.catalog.LoveCatalogStoreHolder
import com.example.data.remotesync.DeviceLocaleTimezoneCollector
import com.example.data.remotesync.LocalJsonRemoteSyncStore
import com.example.data.remotesync.RemoteSyncRepository
import com.example.data.remotesync.VercelRemoteSyncGateway
import com.example.data.sync.NetworkMonitor
import com.example.monetization.AdPolicyGate
import com.example.shared.sync.RemoteAdUnitsBundle
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.tasks.await

/**
 * Isolated helper creating the offline-first [RemoteSyncRepository] singleton
 * without bloating [AppServiceLocator].
 */
internal object RemoteSyncServiceLocator {
    fun createRepository(
        appContext: Context,
        adPolicyGate: AdPolicyGate,
        catalogRepository: LoveCatalogRepository,
        networkMonitor: NetworkMonitor,
        entitlementRepository: EntitlementRepository? = null,
        backendSessionStore: BackendSessionStore? = null,
        backendAuthClient: BackendAuthClient? = null,
        onAdUnitsUpdated: ((RemoteAdUnitsBundle) -> Unit)? = null,
    ): RemoteSyncRepository {
        val store = LocalJsonRemoteSyncStore(appContext)
        val gateway = VercelRemoteSyncGateway(
            baseUrlProvider = { VercelRemoteSyncGateway.defaultRuntimeBaseUrl() },
            idTokenProvider = {
                val ssoToken = backendSessionStore?.getValidAccessToken { refreshToken ->
                    val client = backendAuthClient ?: return@getValidAccessToken null
                    when (val refreshed = client.refresh(refreshToken)) {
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
            },
            appCheckTokenProvider = {
                runCatching {
                    if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                        FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
                    } else null
                }.getOrNull()
            },
            deviceHashProvider = {
                DeviceLocaleTimezoneCollector.collect(appContext, "vi").deviceHash
            },
            allowDebugHttp = BuildConfig.DEBUG,
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return RemoteSyncRepository(
            store = store,
            gateway = gateway,
            adPolicyGate = adPolicyGate,
            catalogStore = LoveCatalogStoreHolder.storeOrNull,
            catalogRepository = catalogRepository,
            isOnlineFlow = networkMonitor.isOnline,
            scope = scope,
            onServerEntitlement = { isVip, productId, revokedByAdmin, isTestUser ->
                entitlementRepository?.applyServerEntitlementOverride(
                    isVip = isVip,
                    productId = productId,
                    revokedByAdmin = revokedByAdmin,
                    isTestUser = isTestUser,
                )
            },
            onAdUnitsUpdated = onAdUnitsUpdated,
            onAppPluginPlacementJson = { json ->
                runCatching { AdsHelper.instance.parserAdsConfig(json) }
            },
        )
    }
}
