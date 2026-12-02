package com.example.di

import android.content.Context
import com.example.BuildConfig
import com.example.billing.BillingManager
import com.example.billing.EntitlementRepository
import com.example.data.catalog.LoveCatalogRepository
import com.example.data.catalog.LoveCatalogStoreHolder
import com.example.data.remotesync.LocalJsonRemoteSyncStore
import com.example.data.remotesync.RemoteSyncRepository
import com.example.data.remotesync.VercelRemoteSyncGateway
import com.example.data.sync.NetworkMonitor
import com.example.monetization.AdPolicyGate
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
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
        billingManager: BillingManager? = null,
    ): RemoteSyncRepository {
        val store = LocalJsonRemoteSyncStore(appContext)
        val gateway = VercelRemoteSyncGateway(
            baseUrlProvider = { BuildConfig.INLOVE_API_BASE_URL },
            idTokenProvider = {
                runCatching {
                    if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                        FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token
                    } else null
                }.getOrNull()
            },
            appCheckTokenProvider = {
                runCatching {
                    if (FirebaseApp.getApps(appContext).isNotEmpty()) {
                        FirebaseAppCheck.getInstance().getAppCheckToken(false).await().token
                    } else null
                }.getOrNull()
            },
        )
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        val repo = RemoteSyncRepository(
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
        )
        billingManager?.let { bm -> scope.launch { bm.ownedVipPurchases.collect(repo::updateOwnedPurchases) } }
        return repo
    }
}
