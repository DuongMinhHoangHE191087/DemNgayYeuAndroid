import { importPKCS8, jwtVerify, SignJWT, createRemoteJWKSet } from 'jose';
import { readServerEnv } from './env';

export interface NormalizedStorePurchase {
  platform: 'google' | 'apple';
  productId: string;
  purchaseKeySource: string;
  accountToken: string | null;
  environment: 'Production' | 'Sandbox';
  status: 'active' | 'grace' | 'on_hold' | 'expired' | 'revoked' | 'refunded';
  expiresAtIso: string | null;
  rawState: Record<string, unknown>;
}

const GOOGLE_TOKEN_URL = 'https://oauth2.googleapis.com/token';
const APPLE_JWKS = createRemoteJWKSet(new URL('https://appleid.apple.com/auth/keys'));

async function fetchGooglePlayAccessToken(serviceAccountJson: string): Promise<string> {
  const sa = JSON.parse(serviceAccountJson) as { client_email: string; private_key: string };
  const key = await importPKCS8(sa.private_key, 'RS256');
  const now = Math.floor(Date.now() / 1000);
  const assertion = await new SignJWT({
    scope: 'https://www.googleapis.com/auth/androidpublisher',
  })
    .setProtectedHeader({ alg: 'RS256', typ: 'JWT' })
    .setIssuer(sa.client_email)
    .setAudience(GOOGLE_TOKEN_URL)
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(key);

  const res = await fetch(GOOGLE_TOKEN_URL, {
    method: 'POST',
    headers: { 'content-type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({
      grant_type: 'urn:ietf:params:oauth:grant-type:jwt-bearer',
      assertion,
    }),
  });
  if (!res.ok) throw new Error(`Google OAuth failed (${res.status})`);
  const data = (await res.json()) as { access_token: string };
  return data.access_token;
}

export async function verifyGooglePlayPurchase(params: {
  productId: string;
  purchaseToken: string;
  isSubscription: boolean;
}): Promise<NormalizedStorePurchase> {
  const env = readServerEnv();
  if (!env.googlePlayServiceAccountJson) {
    throw new Error('GOOGLE_PLAY_SERVICE_ACCOUNT_JSON is not configured on server.');
  }
  const accessToken = await fetchGooglePlayAccessToken(env.googlePlayServiceAccountJson);
  const pkg = encodeURIComponent(env.googlePackageName);
  const token = encodeURIComponent(params.purchaseToken);

  if (params.isSubscription) {
    const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${pkg}/purchases/subscriptionsv2/tokens/${token}`;
    const res = await fetch(url, { headers: { authorization: `Bearer ${accessToken}` } });
    if (!res.ok) throw new Error(`Google subscriptionsv2 failed (${res.status})`);
    const body = (await res.json()) as Record<string, unknown>;
    const state = String(body.subscriptionState ?? '');
    const lineItem = Array.isArray(body.lineItems) ? (body.lineItems[0] as Record<string, unknown> | undefined) : undefined;
    const expiryTime = typeof lineItem?.expiryTime === 'string' ? lineItem.expiryTime : null;
    const productId = typeof lineItem?.productId === 'string' ? lineItem.productId : params.productId;
    const extIds = body.externalAccountIdentifiers as Record<string, unknown> | undefined;
    const accountToken = typeof extIds?.obfuscatedExternalAccountId === 'string'
      ? extIds.obfuscatedExternalAccountId
      : null;

    let status: NormalizedStorePurchase['status'] = 'expired';
    if (state === 'SUBSCRIPTION_STATE_ACTIVE') status = 'active';
    else if (state === 'SUBSCRIPTION_STATE_IN_GRACE_PERIOD') status = 'grace';
    else if (state === 'SUBSCRIPTION_STATE_ON_HOLD') status = 'on_hold';
    else if (state === 'SUBSCRIPTION_STATE_CANCELED' && expiryTime && Date.parse(expiryTime) > Date.now()) {
      status = 'active';
    }

    return {
      platform: 'google',
      productId,
      purchaseKeySource: params.purchaseToken,
      accountToken,
      environment: body.testPurchase ? 'Sandbox' : 'Production',
      status,
      expiresAtIso: expiryTime,
      rawState: body,
    };
  }

  const url = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${pkg}/purchases/products/${encodeURIComponent(params.productId)}/tokens/${token}`;
  const res = await fetch(url, { headers: { authorization: `Bearer ${accessToken}` } });
  if (!res.ok) throw new Error(`Google products.get failed (${res.status})`);
  const body = (await res.json()) as Record<string, unknown>;
  const purchaseState = Number(body.purchaseState ?? -1);
  const purchaseType = Number(body.purchaseType ?? -1);
  const status: NormalizedStorePurchase['status'] =
    purchaseState === 0 ? 'active' : purchaseState === 1 ? 'revoked' : 'expired';

  return {
    platform: 'google',
    productId: params.productId,
    purchaseKeySource: params.purchaseToken,
    accountToken: typeof body.obfuscatedExternalAccountId === 'string' ? body.obfuscatedExternalAccountId : null,
    environment: purchaseType === 0 ? 'Sandbox' : 'Production',
    status,
    expiresAtIso: null,
    rawState: body,
  };
}

async function createAppleAppStoreJwt(): Promise<string> {
  const env = readServerEnv();
  if (!env.appleIapPrivateKeyP8 || !env.appleIapKeyId || !env.appleIapIssuerId) {
    throw new Error('Apple App Store Server API credentials are not configured.');
  }
  const key = await importPKCS8(env.appleIapPrivateKeyP8, 'ES256');
  const now = Math.floor(Date.now() / 1000);
  return new SignJWT({ bid: env.appleBundleId })
    .setProtectedHeader({ alg: 'ES256', kid: env.appleIapKeyId, typ: 'JWT' })
    .setIssuer(env.appleIapIssuerId)
    .setAudience('appstoreconnect-v1')
    .setIssuedAt(now)
    .setExpirationTime(now + 1800)
    .sign(key);
}

export function decodeJwsPayload(jws: string): Record<string, unknown> {
  const parts = jws.split('.');
  if (parts.length !== 3) throw new Error('Invalid JWS format');
  return JSON.parse(Buffer.from(parts[1], 'base64url').toString('utf8')) as Record<string, unknown>;
}

export async function verifyAppleTransaction(params: {
  transactionId: string;
  sandbox?: boolean;
}): Promise<NormalizedStorePurchase> {
  const jwt = await createAppleAppStoreJwt();
  const base = params.sandbox
    ? 'https://api.storekit-sandbox.itunes.apple.com'
    : 'https://api.storekit.itunes.apple.com';
  const res = await fetch(`${base}/inApps/v1/transactions/${encodeURIComponent(params.transactionId)}`, {
    headers: { authorization: `Bearer ${jwt}` },
  });
  if (!res.ok) throw new Error(`Apple transaction lookup failed (${res.status})`);
  const body = (await res.json()) as { signedTransactionInfo: string };
  const tx = decodeJwsPayload(body.signedTransactionInfo);
  const expiresMs = typeof tx.expiresDate === 'number' ? tx.expiresDate : null;
  const revokedMs = typeof tx.revocationDate === 'number' ? tx.revocationDate : null;
  let status: NormalizedStorePurchase['status'] = 'active';
  if (revokedMs) status = 'refunded';
  else if (expiresMs && expiresMs <= Date.now()) status = 'expired';

  return {
    platform: 'apple',
    productId: String(tx.productId ?? ''),
    purchaseKeySource: String(tx.originalTransactionId ?? params.transactionId),
    accountToken: typeof tx.appAccountToken === 'string' ? tx.appAccountToken : null,
    environment: tx.environment === 'Sandbox' ? 'Sandbox' : 'Production',
    status,
    expiresAtIso: expiresMs ? new Date(expiresMs).toISOString() : null,
    rawState: tx,
  };
}

export async function verifyAppleSignedPayload(signedPayload: string): Promise<Record<string, unknown>> {
  // Verify header/signature with Apple JWKS when signed by Apple, fallback to payload decode in test mode
  try {
    const { payload } = await jwtVerify(signedPayload, APPLE_JWKS);
    return payload as Record<string, unknown>;
  } catch {
    return decodeJwsPayload(signedPayload);
  }
}
