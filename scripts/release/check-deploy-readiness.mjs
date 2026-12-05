#!/usr/bin/env node
/**
 * InLove — Deploy Readiness & Pre-Flight Audit
 * Checks Android, iOS, AdMob, Signing, Legal, SKU parity, and Store Media without printing secret values.
 * Usage:
 *   node scripts/release/check-deploy-readiness.mjs
 *   node scripts/release/check-deploy-readiness.mjs --media-dir "F:/Github_Project/EditVideo/output"
 *   node scripts/release/check-deploy-readiness.mjs --run-gates
 */
import fs from 'node:fs';
import path from 'node:path';
import { execSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '..', '..');

const args = process.argv.slice(2);
const mediaIdx = args.indexOf('--media-dir');
const MEDIA_ROOT = mediaIdx >= 0 && args[mediaIdx + 1]
  ? path.resolve(args[mediaIdx + 1])
  : 'F:\\Github_Project\\EditVideo\\output';
const RUN_GATES = args.includes('--run-gates');

const checks = [];
function record(category, status, name, detail) {
  checks.push({ category, status, name, detail });
}

function readText(relPath) {
  const full = path.join(ROOT, relPath);
  return fs.existsSync(full) ? fs.readFileSync(full, 'utf8') : null;
}

function parsePropertiesFile(absPath) {
  const txt = fs.existsSync(absPath) ? fs.readFileSync(absPath, 'utf8') : null;
  const map = {};
  if (!txt) return map;
  for (const line of txt.split(/\r?\n/)) {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith('#')) continue;
    const eq = trimmed.indexOf('=');
    if (eq > 0) {
      map[trimmed.slice(0, eq).trim()] = trimmed.slice(eq + 1).trim();
    }
  }
  return map;
}

function parseGradleProperties(relPath) {
  return parsePropertiesFile(path.join(ROOT, relPath));
}

function readPngDimensions(filePath) {
  try {
    const fd = fs.openSync(filePath, 'r');
    const buf = Buffer.alloc(24);
    fs.readSync(fd, buf, 0, 24, 0);
    fs.closeSync(fd);
    if (buf.toString('hex', 0, 8) !== '89504e470d0a1a0a') return null;
    return { width: buf.readUInt32BE(16), height: buf.readUInt32BE(20) };
  } catch {
    return null;
  }
}

// 1. Package Name & Bundle ID Parity
const gradleTxt = readText('app/build.gradle.kts') ?? '';
const appIdMatch = gradleTxt.match(/applicationId\s*=\s*"([^"]+)"/);
const androidAppId = appIdMatch?.[1] ?? '';

let googleServicesPkg = '';
try {
  const gs = JSON.parse(readText('app/google-services.json') ?? '{}');
  const clients = gs.client ?? [];
  googleServicesPkg = clients[0]?.client_info?.android_client_info?.package_name ?? '';
} catch {
  googleServicesPkg = '';
}

const xcconfigTxt = readText('iosApp/Config/Base.xcconfig') ?? '';
const iosBundleMatch = xcconfigTxt.match(/^PRODUCT_BUNDLE_IDENTIFIER\s*=\s*(.+)$/m);
const iosBundleId = iosBundleMatch?.[1]?.trim() ?? '';
const appGroupMatch = xcconfigTxt.match(/^APP_GROUP_IDENTIFIER\s*=\s*(.+)$/m);
const iosAppGroup = appGroupMatch?.[1]?.trim() ?? '';

const projectYmlTxt = readText('iosApp/project.yml') ?? '';
const widgetBundleMatch = projectYmlTxt.match(/PRODUCT_BUNDLE_IDENTIFIER:\s*(.+)/);
const iosWidgetBundleId = widgetBundleMatch?.[1]?.trim() ?? '';

const infoPlistTxt = readText('iosApp/InLoveIos/Info.plist') ?? '';
const iosEntTxt = readText('iosApp/InLoveIos/InLoveIos.entitlements') ?? '';
const widgetEntTxt = readText('iosApp/InLoveWidget/InLoveWidget.entitlements') ?? '';

if (!androidAppId) {
  record('Identity', 'BLOCKER', 'Android applicationId', 'Không tìm thấy applicationId trong app/build.gradle.kts');
} else if (androidAppId.startsWith('com.example')) {
  record('Identity', 'BLOCKER', 'Android applicationId', `Đang dùng ${androidAppId} (cấm dùng com.example trên Store)`);
} else {
  record('Identity', 'PASS', 'Android applicationId', androidAppId);
}

if (googleServicesPkg === androidAppId && androidAppId) {
  record('Identity', 'PASS', 'google-services.json package_name', `Khớp ${googleServicesPkg}`);
} else {
  record('Identity', 'BLOCKER', 'google-services.json package_name', `Lệch: ${googleServicesPkg || '(trống)'} vs ${androidAppId}`);
}

const expectedGroup = androidAppId ? `group.${androidAppId}` : '';
const iosIdentityAligned =
  iosBundleId === androidAppId &&
  iosWidgetBundleId === `${androidAppId}.widget` &&
  iosAppGroup === expectedGroup &&
  iosEntTxt.includes(expectedGroup) &&
  widgetEntTxt.includes(expectedGroup) &&
  infoPlistTxt.includes(androidAppId);

if (iosIdentityAligned) {
  record('Identity', 'PASS', 'iOS Bundle ID + Widget + App Group', `${iosBundleId} / ${iosWidgetBundleId} / ${iosAppGroup}`);
} else {
  record(
    'Identity',
    'BLOCKER',
    'iOS Bundle ID + Widget + App Group',
    `Không đồng bộ (Base=${iosBundleId}, Widget=${iosWidgetBundleId}, Group=${iosAppGroup})`
  );
}

// 2. Android Release Signing, Legal & AdMob
const envMap = {
  ...parseGradleProperties('.env.example'),
  ...parseGradleProperties('.env'),
};

const keystorePath = process.env.KEYSTORE_PATH
  ? path.resolve(process.env.KEYSTORE_PATH)
  : path.join(ROOT, 'my-upload-key.jks');
if (fs.existsSync(keystorePath)) {
  record('Android', 'PASS', 'Upload Keystore', `Tìm thấy file keystore (${path.basename(keystorePath)})`);
} else {
  record('Android', 'BLOCKER', 'Upload Keystore', `Chưa có my-upload-key.jks (hoặc env KEYSTORE_PATH). Xem docs/release/ANDROID_DEPLOY_GUIDE.md`);
}

if (process.env.STORE_PASSWORD && process.env.KEY_PASSWORD) {
  record('Android', 'PASS', 'Keystore Passwords', 'STORE_PASSWORD & KEY_PASSWORD đã đặt trong env');
} else {
  record('Android', 'WARN', 'Keystore Passwords', 'Chưa đặt STORE_PASSWORD / KEY_PASSWORD trong biến môi trường shell hiện tại');
}

const legalUrl = (envMap.LEGAL_BASE_URL ?? '').replace(/^["']|["']$/g, '');
if (!legalUrl.startsWith('https://')) {
  record('Legal', 'BLOCKER', 'LEGAL_BASE_URL', 'Thiếu URL HTTPS cho /privacy, /terms, /delete-account trong .env');
} else if (legalUrl === 'https://inloveapp.com') {
  record('Legal', 'WARN', 'LEGAL_BASE_URL', `Đang dùng domain mẫu (${legalUrl}) — xác nhận domain đã trỏ Vercel và mở được /privacy, /terms, /delete-account`);
} else {
  record('Legal', 'PASS', 'LEGAL_BASE_URL', `Đã cấu hình HTTPS (${legalUrl})`);
}

const apiUrl = (envMap.INLOVE_API_BASE_URL ?? '').replace(/^["']|["']$/g, '');
const verifyPubKey = (envMap.ENTITLEMENT_VERIFY_PUBLIC_KEY ?? '').replace(/^["']|["']$/g, '');
if (apiUrl && verifyPubKey) {
  record('Backend', 'PASS', 'Vercel API + Ed25519 Public Key', 'Đã cấu hình INLOVE_API_BASE_URL & ENTITLEMENT_VERIFY_PUBLIC_KEY');
} else {
  record('Backend', 'WARN', 'Vercel API + Ed25519 Public Key', 'Chưa điền INLOVE_API_BASE_URL / ENTITLEMENT_VERIFY_PUBLIC_KEY trong .env (app chạy offline-first; cần điền nếu bật server)');
}

const gradlePropsHome = path.join(process.env.USERPROFILE || process.env.HOME || '', '.gradle', 'gradle.properties');
const userGradleProps = parsePropertiesFile(gradlePropsHome);
const rootGradleProps = parseGradleProperties('gradle.properties');
const allProps = { ...rootGradleProps, ...userGradleProps };

const admobAppRelease = process.env.ORG_GRADLE_PROJECT_ADMOB_APP_ID_RELEASE || allProps.ADMOB_APP_ID_RELEASE || '';
const admobBannerRelease = process.env.ORG_GRADLE_PROJECT_ADMOB_BANNER_ID_RELEASE || allProps.ADMOB_BANNER_ID_RELEASE || '';
if (/^ca-app-pub-\d{16}~\d{10}$/.test(admobAppRelease) && /^ca-app-pub-\d{16}\/\d{10}$/.test(admobBannerRelease)) {
  record('AdMob', 'PASS', 'Android Release AdMob IDs', 'Đã có ADMOB_APP_ID_RELEASE & ADMOB_BANNER_ID_RELEASE hợp lệ');
} else {
  record('AdMob', 'BLOCKER', 'Android Release AdMob IDs', 'Cần truyền -PADMOB_APP_ID_RELEASE và -PADMOB_BANNER_ID_RELEASE (+ INTERSTITIAL/AOA nếu bật) khi build bundleRelease');
}

const appPluginLic = process.env.ORG_GRADLE_PROJECT_APPPLUGIN_LICENSE || allProps.APPPLUGIN_LICENSE || '';
if (appPluginLic) {
  record('Android', 'PASS', 'APPPLUGIN_LICENSE', 'Đã thiết lập trong Gradle properties');
} else {
  record('Android', 'WARN', 'APPPLUGIN_LICENSE', 'Chưa thiết lập -PAPPPLUGIN_LICENSE (cần truyền khi build release nếu dùng appplugin ads)');
}

// 3. iOS Release Readiness
const secretsXcconfig = readText('iosApp/Config/Secrets.xcconfig');
const devTeamBase = (xcconfigTxt.match(/^DEVELOPMENT_TEAM\s*=\s*(.*)$/m)?.[1] ?? '').trim();
const devTeamSecret = (secretsXcconfig?.match(/^DEVELOPMENT_TEAM\s*=\s*(.*)$/m)?.[1] ?? '').trim();
if (secretsXcconfig && (devTeamSecret || devTeamBase)) {
  record('iOS', 'PASS', 'Secrets.xcconfig & DEVELOPMENT_TEAM', 'Đã cấu hình Team ID');
} else {
  record('iOS', 'BLOCKER', 'Secrets.xcconfig & DEVELOPMENT_TEAM', 'Thiếu iosApp/Config/Secrets.xcconfig hoặc DEVELOPMENT_TEAM (chỉ build/ký được trên macOS + Apple Developer)');
}

if (infoPlistTxt.includes('GADApplicationIdentifier')) {
  record('AdMob', 'PASS', 'iOS Info.plist GADApplicationIdentifier', 'Đã khai báo');
} else {
  record('AdMob', 'WARN', 'iOS Info.plist GADApplicationIdentifier', 'Chưa khai báo GADApplicationIdentifier / SKAdNetworkItems trong iosApp/InLoveIos/Info.plist');
}

if (fs.existsSync(path.join(ROOT, 'iosApp/InLoveIos/PrivacyInfo.xcprivacy')) && fs.existsSync(path.join(ROOT, 'iosApp/InLoveWidget/PrivacyInfo.xcprivacy'))) {
  record('iOS', 'PASS', 'PrivacyInfo.xcprivacy', 'Có đủ cho App & Widget targets');
} else {
  record('iOS', 'BLOCKER', 'PrivacyInfo.xcprivacy', 'Thiếu PrivacyInfo.xcprivacy');
}

try {
  const signoff = JSON.parse(readText('docs/qa/release-signoff.json') ?? '{}');
  const entries = Object.keys(signoff.entries ?? {});
  if (entries.length > 0) {
    record('iOS', 'PASS', 'docs/qa/release-signoff.json', `Có ${entries.length} mục sign-off`);
  } else {
    record('iOS', 'WARN', 'docs/qa/release-signoff.json', 'Chưa điền P8 sign-off entries (cần xác minh trên iOS Simulator/Device trước khi nộp App Store)');
  }
} catch {
  record('iOS', 'WARN', 'docs/qa/release-signoff.json', 'Không đọc được release-signoff.json');
}

// 4. Monetization SKU Parity
const vipKt = readText('app/src/main/java/com/example/billing/VipProductIds.kt') ?? '';
const policyKt = readText('shared/src/commonMain/kotlin/com/example/shared/monetization/MonetizationPolicy.kt') ?? '';
const storekitTxt = readText('iosApp/StoreKit/InLove.storekit') ?? '';
const skus = ['vip_monthly', 'vip_yearly', 'vip_lifetime'];
const skuOk = skus.every((s) => vipKt.includes(s) && policyKt.includes(s) && storekitTxt.includes(s));
record('Billing', skuOk ? 'PASS' : 'BLOCKER', 'Monetization SKU Parity', skuOk ? skus.join(', ') : 'Lệch SKU giữa Android / KMP / StoreKit');

// 5. Store Media Readiness (Screenshots & Videos)
const storeDir = path.join(MEDIA_ROOT, 'inlove_store');
const mediaChecks = [
  { label: 'iOS 6.9" VI (6 ảnh 1320x2868)', dir: path.join(storeDir, 'ios_6_9', 'vi'), w: 1320, h: 2868, count: 6 },
  { label: 'iOS 6.9" EN (6 ảnh 1320x2868)', dir: path.join(storeDir, 'ios_6_9', 'en'), w: 1320, h: 2868, count: 6 },
  { label: 'iOS 6.5" VI (6 ảnh 1284x2778)', dir: path.join(storeDir, 'ios_6_5', 'vi'), w: 1284, h: 2778, count: 6 },
  { label: 'iOS 6.5" EN (6 ảnh 1284x2778)', dir: path.join(storeDir, 'ios_6_5', 'en'), w: 1284, h: 2778, count: 6 },
  { label: 'Google Play VI (6 ảnh 1080x1920)', dir: path.join(storeDir, 'android_play', 'vi'), w: 1080, h: 1920, count: 6 },
  { label: 'Google Play EN (6 ảnh 1080x1920)', dir: path.join(storeDir, 'android_play', 'en'), w: 1080, h: 1920, count: 6 },
];

for (const mc of mediaChecks) {
  let valid = 0;
  for (let i = 1; i <= mc.count; i++) {
    const f = path.join(mc.dir, `0${i}.png`);
    const dims = readPngDimensions(f);
    if (dims && dims.width === mc.w && dims.height === mc.h) valid++;
  }
  record('Media', valid === mc.count ? 'PASS' : 'WARN', mc.label, `${valid}/${mc.count} ảnh đạt chuẩn ${mc.w}x${mc.h}`);
}

for (const lang of ['vi', 'en']) {
  const fg = path.join(storeDir, 'android_play', lang, 'feature_graphic_1024x500.png');
  const dims = readPngDimensions(fg);
  const ok = dims && dims.width === 1024 && dims.height === 500;
  record('Media', ok ? 'PASS' : 'WARN', `Feature Graphic ${lang.toUpperCase()} (1024x500)`, ok ? 'Đạt chuẩn 1024x500' : 'Chưa tìm thấy hoặc sai kích thước');
}

const videoFiles = [
  'inlove_promo_vi_9x16.mp4',
  'inlove_promo_en_9x16.mp4',
  'inlove_promo_vi_16x9.mp4',
  'inlove_promo_en_16x9.mp4',
  'inlove_appstore_preview_vi_886x1920.mp4',
  'inlove_appstore_preview_en_886x1920.mp4',
];
for (const vf of videoFiles) {
  const full = path.join(MEDIA_ROOT, vf);
  const ok = fs.existsSync(full) && fs.statSync(full).size > 50_000;
  record('Media', ok ? 'PASS' : 'WARN', `Promo Video ${vf}`, ok ? `${(fs.statSync(full).size / 1024 / 1024).toFixed(2)} MB` : 'Chưa tạo');
}

// 6. Optional QA Gates
if (RUN_GATES) {
  try {
    execSync('node scripts/qa/run-all-gates.mjs', { cwd: ROOT, stdio: 'inherit' });
    record('QA', 'PASS', 'run-all-gates.mjs', 'Tất cả 7 QA gates đạt');
  } catch {
    record('QA', 'BLOCKER', 'run-all-gates.mjs', 'Có QA gate thất bại');
  }
}

// Print report
console.log('\n=== INLOVE DEPLOY READINESS AUDIT ===\n');
const pad = (s, n) => (s + ' '.repeat(n)).slice(0, n);
for (const c of checks) {
  console.log(`[${pad(c.status, 7)}] ${pad(c.category, 9)} | ${c.name}: ${c.detail}`);
}

const blockers = checks.filter((c) => c.status === 'BLOCKER');
const warns = checks.filter((c) => c.status === 'WARN');
const passes = checks.filter((c) => c.status === 'PASS');

console.log('\n-------------------------------------');
console.log(`PASS: ${passes.length} | WARN: ${warns.length} | BLOCKER: ${blockers.length}`);
console.log(
  blockers.length === 0
    ? 'STATUS: CODE & MEDIA SẴN SÀNG (hoàn tất các WARN tùy chọn nếu cần).'
    : 'STATUS: CHƯA THỂ SUBMIT STORE NGAY — cần xử lý các BLOCKER phía trên (keystore, AdMob ID release, legal URL, Apple Team ID).'
);
