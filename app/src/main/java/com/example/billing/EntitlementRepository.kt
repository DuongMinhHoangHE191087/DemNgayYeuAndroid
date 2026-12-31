package com.example.billing

import android.content.SharedPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Single source of truth for "is this user VIP" across the app. Wraps [BillingManager]'s own
 * StateFlows (still the only caller of com.app.plugin.iap.Entitlements.grant/revoke/sync - this
 * class does not duplicate that call) with one addition: a SharedPreferences-backed cache of the
 * last real answer, read synchronously at construction. Without this, a VIP user who opens the
 * app with no network sees [BillingManager.hasSyncedOnce] never become true this session, and
 * every direct reader of [BillingManager.isVipUser] sees `false` - not "unknown", `false` - for
 * the whole session. This class instead starts at the last known real answer and only overwrites
 * it once a fresh, real answer actually arrives.
 */
class EntitlementRepository(
  private val prefs: SharedPreferences,
  hasSyncedOnceFlow: StateFlow<Boolean>,
  isVipFlow: StateFlow<Boolean>,
  activeProductIdFlow: StateFlow<String?>,
  scope: CoroutineScope
) {
  @Volatile private var lastStoreVip: Boolean = prefs.getBoolean(KEY_LAST_KNOWN_VIP, false)
  @Volatile private var lastStoreProductId: String? = prefs.getString(KEY_LAST_KNOWN_PRODUCT_ID, null)
  @Volatile private var serverOverrideVip: Boolean = prefs.getBoolean(KEY_SERVER_VIP_OVERRIDE, false)
  @Volatile private var serverOverrideProductId: String? = prefs.getString(KEY_SERVER_PRODUCT_ID, null)
  @Volatile private var serverRevokedByAdmin: Boolean = prefs.getBoolean(KEY_SERVER_REVOKED, false)

  private val _isVipUser = MutableStateFlow(computeEffectiveVip())
  val isVipUser: StateFlow<Boolean> = _isVipUser.asStateFlow()

  private val _activeProductId = MutableStateFlow(computeEffectiveProductId())
  val activeProductId: StateFlow<String?> = _activeProductId.asStateFlow()

  private val _isTestUser = MutableStateFlow(prefs.getBoolean(KEY_LAST_KNOWN_TESTER, false))
  val isTestUser: StateFlow<Boolean> = _isTestUser.asStateFlow()

  init {
    scope.launch {
      combine(hasSyncedOnceFlow, isVipFlow, activeProductIdFlow) { synced, vip, productId ->
        Triple(synced, vip, productId)
      }.collect { (synced, vip, productId) ->
        if (!synced) return@collect // keep showing the cached answer until a real one arrives
        lastStoreVip = vip
        lastStoreProductId = productId
        prefs.edit()
          .putBoolean(KEY_LAST_KNOWN_VIP, vip)
          .putString(KEY_LAST_KNOWN_PRODUCT_ID, productId)
          .apply()
        recompute()
      }
    }
  }

  /**
   * Applies server-issued QA Tester / Admin Plan Override / Admin Revoke status and persists it
   * so offline restarts preserve full-feature tester or admin-granted Pro access.
   */
  fun applyServerEntitlementOverride(
    isVip: Boolean,
    productId: String?,
    revokedByAdmin: Boolean,
    isTestUser: Boolean = false,
  ) {
    serverOverrideVip = isVip
    serverOverrideProductId = productId
    serverRevokedByAdmin = revokedByAdmin
    _isTestUser.value = isTestUser
    prefs.edit()
      .putBoolean(KEY_SERVER_VIP_OVERRIDE, isVip)
      .putString(KEY_SERVER_PRODUCT_ID, productId)
      .putBoolean(KEY_SERVER_REVOKED, revokedByAdmin)
      .putBoolean(KEY_LAST_KNOWN_TESTER, isTestUser)
      .apply()
    recompute()
  }

  private fun computeEffectiveVip(): Boolean =
    if (serverRevokedByAdmin) false else (serverOverrideVip || lastStoreVip)

  private fun computeEffectiveProductId(): String? =
    if (serverRevokedByAdmin) null else (if (serverOverrideVip) serverOverrideProductId else null) ?: lastStoreProductId

  private fun recompute() {
    _isVipUser.value = computeEffectiveVip()
    _activeProductId.value = computeEffectiveProductId()
  }

  companion object {
    const val PREFS_NAME = "inlove_entitlement_prefs"

    /** The last known answer without building the repository (alarm receivers run before the UI starts). */
    fun cachedIsVip(context: android.content.Context): Boolean {
      val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
      if (prefs.getBoolean(KEY_SERVER_REVOKED, false)) return false
      return prefs.getBoolean(KEY_SERVER_VIP_OVERRIDE, false) || prefs.getBoolean(KEY_LAST_KNOWN_VIP, false)
    }

    private const val KEY_LAST_KNOWN_VIP = "key_last_known_vip"
    private const val KEY_LAST_KNOWN_PRODUCT_ID = "key_last_known_product_id"
    private const val KEY_SERVER_VIP_OVERRIDE = "key_server_vip_override"
    private const val KEY_SERVER_PRODUCT_ID = "key_server_product_id"
    private const val KEY_SERVER_REVOKED = "key_server_revoked"
    private const val KEY_LAST_KNOWN_TESTER = "key_last_known_tester"
  }
}
