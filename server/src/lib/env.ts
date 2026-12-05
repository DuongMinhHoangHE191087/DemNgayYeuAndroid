export interface ServerEnv {
  supabaseUrl: string;
  supabaseServiceRoleKey: string;
  firebaseProjectId: string;
  firebaseClientEmail: string;
  firebasePrivateKey: string;
  adminAllowlistEmails: string[];
  appCheckEnforce: boolean;
  cronSecret: string;
  entitlementSigningKeyId: string;
  entitlementSigningPrivateKeyPem: string;
  entitlementVerifyPublicKeyPem: string;
  googlePackageName: string;
  googlePlayServiceAccountJson: string;
  googleRtdnVerificationToken: string;
  appleBundleId: string;
  appleAppAppleId: string;
  appleIapKeyId: string;
  appleIapIssuerId: string;
  appleIapPrivateKeyP8: string;
}

function normalizePem(raw: string | undefined): string {
  return (raw ?? '').trim().replace(/\\n/g, '\n');
}

export function readServerEnv(): ServerEnv {
  return {
    supabaseUrl: (process.env.SUPABASE_URL ?? '').trim(),
    supabaseServiceRoleKey: (process.env.SUPABASE_SERVICE_ROLE_KEY ?? '').trim(),
    firebaseProjectId: (process.env.FIREBASE_PROJECT_ID ?? '').trim(),
    firebaseClientEmail: (process.env.FIREBASE_CLIENT_EMAIL ?? '').trim(),
    firebasePrivateKey: normalizePem(process.env.FIREBASE_PRIVATE_KEY),
    adminAllowlistEmails: (process.env.ADMIN_ALLOWLIST_EMAILS ?? '')
      .split(',')
      .map((s) => s.trim().toLowerCase())
      .filter(Boolean),
    appCheckEnforce: String(process.env.APP_CHECK_ENFORCE ?? 'false').toLowerCase() === 'true',
    cronSecret: (process.env.CRON_SECRET ?? '').trim(),
    entitlementSigningKeyId: (process.env.ENTITLEMENT_SIGNING_KEY_ID ?? 'inlove-ed25519-v1').trim(),
    entitlementSigningPrivateKeyPem: normalizePem(process.env.ENTITLEMENT_SIGNING_PRIVATE_KEY_PEM),
    entitlementVerifyPublicKeyPem: normalizePem(process.env.ENTITLEMENT_VERIFY_PUBLIC_KEY_PEM),
    googlePackageName: (process.env.GOOGLE_PACKAGE_NAME ?? 'com.inlove.lovedays.couple').trim(),
    googlePlayServiceAccountJson: (process.env.GOOGLE_PLAY_SERVICE_ACCOUNT_JSON ?? '').trim(),
    googleRtdnVerificationToken: (process.env.GOOGLE_RTDN_VERIFICATION_TOKEN ?? '').trim(),
    appleBundleId: (process.env.APPLE_BUNDLE_ID ?? 'com.inlove.lovedays.couple').trim(),
    appleAppAppleId: (process.env.APPLE_APP_APPLE_ID ?? '').trim(),
    appleIapKeyId: (process.env.APPLE_IAP_KEY_ID ?? '').trim(),
    appleIapIssuerId: (process.env.APPLE_IAP_ISSUER_ID ?? '').trim(),
    appleIapPrivateKeyP8: normalizePem(process.env.APPLE_IAP_PRIVATE_KEY_P8),
  };
}
