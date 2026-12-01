import assert from 'node:assert/strict';
import crypto from 'node:crypto';
import test from 'node:test';
import {
  buildPurchaseKey,
  evaluatePurchaseBinding,
  signEntitlementJwt,
  verifyEntitlementJwt,
} from '../src/lib/entitlementAntiAbuse.ts';

test('rejects restoring a subscription owned by another user and emits critical abuse alert', () => {
  const res = evaluatePurchaseBinding({
    requestUid: 'uid_attacker',
    requestAccountToken: 'acct_attacker',
    productId: 'vip_yearly',
    environment: 'Production',
    storeStatus: 'active',
    isRestore: true,
    existingBinding: {
      purchase_key: buildPurchaseKey('google', 'tok_123'),
      platform: 'google',
      product_id: 'vip_yearly',
      owner_uid: 'uid_legit_owner',
      account_token: 'acct_legit',
      environment: 'Production',
      status: 'active',
      expires_at: null,
      revoked_at: null,
      bound_at: new Date().toISOString(),
      restore_count: 0,
    },
    uidOtherBindings: [],
    restoreAttemptsLast24h: 0,
    distinctDevicesLast7d: 1,
    nowMs: Date.now(),
  });

  assert.equal(res.allowed, false);
  assert.equal(res.code, 'ERR_OWNED_BY_ANOTHER_ACCOUNT');
  assert.equal(res.abuseSignal?.alertType, 'MULTI_ACCOUNT_RESTORE');
  assert.equal(res.abuseSignal?.severity, 'critical');
});

test('enforces 24h restore velocity limit and device cap', () => {
  const rateBlocked = evaluatePurchaseBinding({
    requestUid: 'uid_1',
    productId: 'vip_monthly',
    environment: 'Production',
    storeStatus: 'active',
    isRestore: true,
    existingBinding: null,
    uidOtherBindings: [],
    restoreAttemptsLast24h: 5,
    distinctDevicesLast7d: 1,
    nowMs: Date.now(),
  });
  assert.equal(rateBlocked.allowed, false);
  assert.equal(rateBlocked.code, 'ERR_RESTORE_RATE_EXCEEDED');

  const deviceBlocked = evaluatePurchaseBinding({
    requestUid: 'uid_1',
    productId: 'vip_lifetime',
    environment: 'Production',
    storeStatus: 'active',
    isRestore: true,
    existingBinding: null,
    uidOtherBindings: [],
    restoreAttemptsLast24h: 1,
    distinctDevicesLast7d: 5,
    nowMs: Date.now(),
  });
  assert.equal(deviceBlocked.allowed, false);
  assert.equal(deviceBlocked.code, 'ERR_TOO_MANY_DEVICES');
});

test('signs and verifies Ed25519 entitlement JWT for offline verification', async () => {
  const { privateKey, publicKey } = crypto.generateKeyPairSync('ed25519', {
    publicKeyEncoding: { type: 'spki', format: 'pem' },
    privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
  });

  const jwt = await signEntitlementJwt(
    { uid: 'uid_vip', isVip: true, productId: 'vip_lifetime', expiresAtMs: null },
    privateKey,
    'test-kid',
  );
  const claims = await verifyEntitlementJwt(jwt, publicKey);
  assert.equal(claims.uid, 'uid_vip');
  assert.equal(claims.isVip, true);
  assert.equal(claims.productId, 'vip_lifetime');
});
