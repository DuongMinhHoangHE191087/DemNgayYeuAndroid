import crypto from 'node:crypto';
import { importPKCS8, importSPKI, jwtVerify, SignJWT } from 'jose';

export const CANONICAL_SKUS = ['vip_monthly', 'vip_yearly', 'vip_lifetime'] as const;
export type CanonicalSku = (typeof CANONICAL_SKUS)[number];

export const ANTI_ABUSE_POLICY = Object.freeze({
  maxActiveUnfinishedPerUid: 3,
  maxNewBindings24h: 2,
  maxSandboxBindings: 5,
  maxRestoreAttempts24h: 5,
  maxDistinctDevicesPerPurchase7d: 4,
});

export interface PurchaseBindingRecord {
  purchase_key: string;
  platform: 'google' | 'apple';
  product_id: string;
  owner_uid: string;
  account_token: string | null;
  environment: 'Production' | 'Sandbox';
  status: 'active' | 'grace' | 'on_hold' | 'expired' | 'revoked' | 'refunded';
  expires_at: string | null;
  revoked_at: string | null;
  bound_at: string;
  restore_count: number;
}

export interface AbuseSignal {
  alertType:
    | 'MULTI_ACCOUNT_RESTORE'
    | 'EXCESSIVE_RESTORES_24H'
    | 'TOO_MANY_DEVICES'
    | 'SANDBOX_ABUSE'
    | 'REFUND_LOOP';
  severity: 'low' | 'medium' | 'high' | 'critical';
  details: Record<string, unknown>;
}

export interface BindingEvaluationInput {
  requestUid: string;
  requestAccountToken?: string | null;
  productId: string;
  environment: 'Production' | 'Sandbox';
  storeStatus: 'active' | 'grace' | 'on_hold' | 'expired' | 'revoked' | 'refunded';
  isRestore: boolean;
  existingBinding: PurchaseBindingRecord | null;
  uidOtherBindings: PurchaseBindingRecord[];
  restoreAttemptsLast24h: number;
  distinctDevicesLast7d: number;
  nowMs: number;
}

export interface BindingEvaluationResult {
  allowed: boolean;
  code:
    | 'OK'
    | 'INVALID_SKU'
    | 'ERR_OWNED_BY_ANOTHER_ACCOUNT'
    | 'ERR_ACCOUNT_TOKEN_MISMATCH'
    | 'ERR_REVOKED_OR_REFUNDED'
    | 'ERR_RESTORE_RATE_EXCEEDED'
    | 'ERR_TOO_MANY_BINDINGS'
    | 'ERR_TOO_MANY_DEVICES';
  reason: string;
  abuseSignal: AbuseSignal | null;
}

export function buildPurchaseKey(platform: 'google' | 'apple', rawTokenOrTxId: string): string {
  const normalized = `${platform}:${rawTokenOrTxId.trim()}`;
  return crypto.createHash('sha256').update(normalized).digest('hex');
}

export function isCanonicalSku(sku: string): sku is CanonicalSku {
  return (CANONICAL_SKUS as readonly string[]).includes(sku);
}

export function evaluatePurchaseBinding(input: BindingEvaluationInput): BindingEvaluationResult {
  if (!isCanonicalSku(input.productId)) {
    return {
      allowed: false,
      code: 'INVALID_SKU',
      reason: `Unsupported product SKU: ${input.productId}`,
      abuseSignal: null,
    };
  }

  if (input.storeStatus === 'revoked' || input.storeStatus === 'refunded') {
    return {
      allowed: false,
      code: 'ERR_REVOKED_OR_REFUNDED',
      reason: 'Purchase was refunded or revoked by the store.',
      abuseSignal:
        input.isRestore
          ? {
              alertType: 'REFUND_LOOP',
              severity: 'high',
              details: { productId: input.productId, storeStatus: input.storeStatus },
            }
          : null,
    };
  }

  // 1. Strict Single-Owner Binding: reject any attempt to restore/claim a receipt owned by another UID.
  if (input.existingBinding && input.existingBinding.owner_uid !== input.requestUid) {
    return {
      allowed: false,
      code: 'ERR_OWNED_BY_ANOTHER_ACCOUNT',
      reason: 'This subscription belongs to a different InLove account.',
      abuseSignal: {
        alertType: 'MULTI_ACCOUNT_RESTORE',
        severity: 'critical',
        details: {
          originalOwnerUid: input.existingBinding.owner_uid,
          attemptedUid: input.requestUid,
          productId: input.productId,
        },
      },
    };
  }

  // 2. Account-token mismatch check when store receipt carries appAccountToken / obfuscatedExternalAccountId.
  if (
    input.existingBinding?.account_token &&
    input.requestAccountToken &&
    input.existingBinding.account_token !== input.requestAccountToken
  ) {
    return {
      allowed: false,
      code: 'ERR_ACCOUNT_TOKEN_MISMATCH',
      reason: 'Store account token does not match this user account.',
      abuseSignal: {
        alertType: 'MULTI_ACCOUNT_RESTORE',
        severity: 'high',
        details: { attemptedUid: input.requestUid },
      },
    };
  }

  // 3. Restore velocity & device-sharing limits (anti-account-sharing & anti-restore abuse).
  if (input.isRestore && input.restoreAttemptsLast24h >= ANTI_ABUSE_POLICY.maxRestoreAttempts24h) {
    return {
      allowed: false,
      code: 'ERR_RESTORE_RATE_EXCEEDED',
      reason: 'Too many restore attempts in the last 24 hours. Please try again tomorrow.',
      abuseSignal: {
        alertType: 'EXCESSIVE_RESTORES_24H',
        severity: 'medium',
        details: { attempts24h: input.restoreAttemptsLast24h },
      },
    };
  }

  if (input.distinctDevicesLast7d > ANTI_ABUSE_POLICY.maxDistinctDevicesPerPurchase7d) {
    return {
      allowed: false,
      code: 'ERR_TOO_MANY_DEVICES',
      reason: 'Subscription used on too many devices within 7 days.',
      abuseSignal: {
        alertType: 'TOO_MANY_DEVICES',
        severity: 'high',
        details: { distinctDevicesLast7d: input.distinctDevicesLast7d },
      },
    };
  }

  // 4. New-binding quota per UID (prevents mass account farming / sandbox abuse).
  if (!input.existingBinding) {
    const dayMs = 24 * 3600 * 1000;
    const unfinishedCount = input.uidOtherBindings.filter(
      (b) => b.status !== 'expired' && b.status !== 'revoked' && b.status !== 'refunded',
    ).length;
    if (unfinishedCount >= ANTI_ABUSE_POLICY.maxActiveUnfinishedPerUid) {
      return {
        allowed: false,
        code: 'ERR_TOO_MANY_BINDINGS',
        reason: 'Maximum active purchase bindings reached for this account.',
        abuseSignal: null,
      };
    }

    const recentBindings = input.uidOtherBindings.filter((b) => {
      const boundMs = Date.parse(b.bound_at);
      return !Number.isFinite(boundMs) || input.nowMs - boundMs < dayMs;
    }).length;
    if (recentBindings >= ANTI_ABUSE_POLICY.maxNewBindings24h) {
      return {
        allowed: false,
        code: 'ERR_TOO_MANY_BINDINGS',
        reason: 'Too many new purchases bound to this account within 24 hours.',
        abuseSignal: null,
      };
    }

    if (input.environment === 'Sandbox') {
      const sandboxCount = input.uidOtherBindings.filter((b) => b.environment === 'Sandbox').length;
      if (sandboxCount >= ANTI_ABUSE_POLICY.maxSandboxBindings) {
        return {
          allowed: false,
          code: 'ERR_TOO_MANY_BINDINGS',
          reason: 'Sandbox binding cap reached.',
          abuseSignal: {
            alertType: 'SANDBOX_ABUSE',
            severity: 'low',
            details: { sandboxCount },
          },
        };
      }
    }
  }

  return { allowed: true, code: 'OK', reason: 'Verified', abuseSignal: null };
}

export interface EntitlementJwtClaims {
  uid: string;
  isVip: boolean;
  productId: string | null;
  expiresAtMs: number | null;
}

export async function signEntitlementJwt(
  claims: EntitlementJwtClaims,
  privateKeyPem: string,
  keyId: string,
  ttlSeconds = 86400,
): Promise<string> {
  const key = await importPKCS8(privateKeyPem, 'EdDSA');
  const nowSec = Math.floor(Date.now() / 1000);
  return new SignJWT({
    vip: claims.isVip,
    sku: claims.productId,
    expMs: claims.expiresAtMs,
  })
    .setProtectedHeader({ alg: 'EdDSA', kid: keyId, typ: 'JWT' })
    .setSubject(claims.uid)
    .setIssuer('inlove-server')
    .setAudience('inlove-mobile')
    .setIssuedAt(nowSec)
    .setExpirationTime(nowSec + ttlSeconds)
    .sign(key);
}

export async function verifyEntitlementJwt(
  token: string,
  publicKeyPem: string,
): Promise<EntitlementJwtClaims> {
  const key = await importSPKI(publicKeyPem, 'EdDSA');
  const { payload } = await jwtVerify(token, key, {
    issuer: 'inlove-server',
    audience: 'inlove-mobile',
  });
  return {
    uid: String(payload.sub ?? ''),
    isVip: Boolean(payload.vip),
    productId: typeof payload.sku === 'string' ? payload.sku : null,
    expiresAtMs: typeof payload.expMs === 'number' ? payload.expMs : null,
  };
}
