import crypto from 'node:crypto';
import { resolveEffectiveEntitlement, SKU_PRICE_USD } from './adminAnalytics';
import {
  buildPurchaseKey,
  evaluatePurchaseBinding,
  signEntitlementJwt,
  type PurchaseBindingRecord,
} from './entitlementAntiAbuse';
import { readServerEnv } from './env';
import { getSupabaseAdmin } from './supabaseAdmin';
import type { NormalizedStorePurchase } from './storeVerifiers';

export async function issueEntitlementSnapshotAndJwt(uid: string) {
  const supabase = getSupabaseAdmin();
  const env = readServerEnv();

  const [{ data: userRow }, { data: snapshot }, { data: bindings }] = await Promise.all([
    supabase
      .from('users')
      .select('uid, is_test_user, ads_override, plan_override_sku, plan_override_expires_at')
      .eq('uid', uid)
      .maybeSingle(),
    supabase
      .from('entitlement_snapshots')
      .select('*')
      .eq('uid', uid)
      .maybeSingle(),
    supabase
      .from('purchase_bindings')
      .select('*')
      .eq('owner_uid', uid)
      .in('status', ['active', 'grace']),
  ]);

  const nowMs = Date.now();
  const activeBinding = (bindings ?? []).find((b) => {
    if (!b.expires_at) return true;
    return Date.parse(String(b.expires_at)) > nowMs;
  });

  const resolved = resolveEffectiveEntitlement({
    revokedByAdmin: Boolean(snapshot?.revoked_by_admin),
    isTestUser: Boolean(userRow?.is_test_user),
    planOverrideSku: typeof userRow?.plan_override_sku === 'string' ? userRow.plan_override_sku : null,
    planOverrideExpiresAt:
      typeof userRow?.plan_override_expires_at === 'string' ? userRow.plan_override_expires_at : null,
    activeStoreBinding: activeBinding
      ? {
          product_id: String(activeBinding.product_id),
          expires_at: activeBinding.expires_at ? String(activeBinding.expires_at) : null,
        }
      : null,
    nowMs,
  });

  await supabase.from('entitlement_snapshots').upsert({
    uid,
    is_vip: resolved.isVip,
    active_product_id: resolved.activeProductId,
    expires_at: resolved.expiresAtIso,
    revoked_by_admin: snapshot?.revoked_by_admin ?? false,
    updated_at: new Date().toISOString(),
  });

  let entitlementJwt: string | null = null;
  if (env.entitlementSigningPrivateKeyPem) {
    entitlementJwt = await signEntitlementJwt(
      {
        uid,
        isVip: resolved.isVip,
        productId: resolved.activeProductId,
        expiresAtMs: resolved.expiresAtIso ? Date.parse(resolved.expiresAtIso) : null,
      },
      env.entitlementSigningPrivateKeyPem,
      env.entitlementSigningKeyId,
    );
  }

  return {
    isVip: resolved.isVip,
    activeProductId: resolved.activeProductId,
    expiresAt: resolved.expiresAtIso,
    revokedByAdmin: Boolean(snapshot?.revoked_by_admin),
    isTestUser: Boolean(userRow?.is_test_user),
    adsOverride: String(userRow?.ads_override ?? 'default'),
    entitlementSource: resolved.entitlementSource,
    entitlementJwt,
  };
}

export async function processVerifiedPurchaseClaim(params: {
  uid: string;
  deviceHash: string;
  ipHash: string;
  isRestore: boolean;
  verified: NormalizedStorePurchase;
}) {
  const supabase = getSupabaseAdmin();
  const purchaseKey = buildPurchaseKey(params.verified.platform, params.verified.purchaseKeySource);
  const nowMs = Date.now();
  const dayAgoIso = new Date(nowMs - 24 * 3600 * 1000).toISOString();
  const weekAgoIso = new Date(nowMs - 7 * 24 * 3600 * 1000).toISOString();

  await supabase.from('users').upsert({ uid: params.uid }, { onConflict: 'uid' });

  const [{ data: existing }, { data: uidBindings }, { count: restore24h }, { data: recentDevices }] =
    await Promise.all([
      supabase.from('purchase_bindings').select('*').eq('purchase_key', purchaseKey).maybeSingle(),
      supabase.from('purchase_bindings').select('*').eq('owner_uid', params.uid),
      supabase
        .from('restore_attempts')
        .select('id', { count: 'exact', head: true })
        .eq('uid', params.uid)
        .gte('created_at', dayAgoIso),
      supabase
        .from('restore_attempts')
        .select('device_hash')
        .eq('purchase_key', purchaseKey)
        .gte('created_at', weekAgoIso),
    ]);

  const distinctDevices = new Set(
    [...(recentDevices ?? []).map((r) => String(r.device_hash)), params.deviceHash].filter(Boolean),
  ).size;

  const evaluation = evaluatePurchaseBinding({
    requestUid: params.uid,
    requestAccountToken: params.verified.accountToken,
    productId: params.verified.productId,
    environment: params.verified.environment,
    storeStatus: params.verified.status,
    isRestore: params.isRestore,
    existingBinding: (existing as PurchaseBindingRecord | null) ?? null,
    uidOtherBindings: ((uidBindings ?? []) as PurchaseBindingRecord[]).filter(
      (b) => b.purchase_key !== purchaseKey,
    ),
    restoreAttemptsLast24h: restore24h ?? 0,
    distinctDevicesLast7d: distinctDevices,
    nowMs,
  });

  await supabase.from('restore_attempts').insert({
    uid: params.uid,
    purchase_key: purchaseKey,
    device_hash: params.deviceHash || crypto.randomBytes(8).toString('hex'),
    ip_hash: params.ipHash,
    outcome: evaluation.code,
  });

  if (evaluation.abuseSignal) {
    await supabase.from('entitlement_abuse_alerts').insert({
      uid: params.uid,
      purchase_key: purchaseKey,
      alert_type: evaluation.abuseSignal.alertType,
      severity: evaluation.abuseSignal.severity,
      details: evaluation.abuseSignal.details,
    });
  }

  if (!evaluation.allowed) {
    return { ok: false as const, code: evaluation.code, message: evaluation.reason };
  }

  await supabase.from('purchase_bindings').upsert({
    purchase_key: purchaseKey,
    platform: params.verified.platform,
    product_id: params.verified.productId,
    owner_uid: params.uid,
    account_token: params.verified.accountToken,
    environment: params.verified.environment,
    status: params.verified.status,
    expires_at: params.verified.expiresAtIso,
    revoked_at:
      params.verified.status === 'revoked' || params.verified.status === 'refunded'
        ? new Date().toISOString()
        : null,
    bound_at: existing?.bound_at ?? new Date().toISOString(),
    restore_count: (existing?.restore_count ?? 0) + (params.isRestore ? 1 : 0),
    last_verified_at: new Date().toISOString(),
    raw_state_json: params.verified.rawState,
  });

  if (
    params.verified.environment === 'Production' &&
    (params.verified.status === 'active' || params.verified.status === 'grace') &&
    !existing
  ) {
    const sku = params.verified.productId as keyof typeof SKU_PRICE_USD;
    const gross = SKU_PRICE_USD[sku] ?? 0;
    const net = Number((gross * 0.85).toFixed(2));
    const { data: u } = await supabase.from('users').select('country_code').eq('uid', params.uid).maybeSingle();
    await supabase
      .from('revenue_events')
      .upsert(
        {
          uid: params.uid,
          platform: params.verified.platform,
          product_id: params.verified.productId,
          event_type: 'purchase',
          environment: params.verified.environment,
          country_code: String(u?.country_code ?? 'GLOBAL').toUpperCase(),
          gross_amount_usd: gross,
          net_amount_usd: net,
          source_purchase_key: purchaseKey,
        },
        { onConflict: 'source_purchase_key,event_type', ignoreDuplicates: true },
      );
  }

  const entitlement = await issueEntitlementSnapshotAndJwt(params.uid);
  return { ok: true as const, code: 'OK', entitlement };
}
