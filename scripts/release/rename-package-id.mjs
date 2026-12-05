#!/usr/bin/env node
/**
 * InLove — Cross-Platform Package Name / Bundle ID Renamer (Android + iOS + Server + Scripts)
 * Usage:
 *   node scripts/release/rename-package-id.mjs --to com.inlove.lovedays.couple --dry-run
 *   node scripts/release/rename-package-id.mjs --to com.inlove.lovedays.couple --apply
 */
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT = path.resolve(__dirname, '..', '..');

const args = process.argv.slice(2);
const toIdx = args.indexOf('--to');
const newId = toIdx >= 0 ? (args[toIdx + 1] ?? '').trim() : '';
const apply = args.includes('--apply');
const dryRun = !apply;

const JAVA_RESERVED = new Set([
  'abstract', 'assert', 'boolean', 'break', 'byte', 'case', 'catch', 'char', 'class',
  'const', 'continue', 'default', 'do', 'double', 'else', 'enum', 'extends', 'final',
  'finally', 'float', 'for', 'goto', 'if', 'implements', 'import', 'instanceof', 'int',
  'interface', 'long', 'native', 'new', 'package', 'private', 'protected', 'public',
  'return', 'short', 'static', 'strictfp', 'super', 'switch', 'synchronized', 'this',
  'throw', 'throws', 'transient', 'try', 'void', 'volatile', 'while',
]);

function validatePackageId(id) {
  if (!id) return 'Thiếu tham số --to <package.id>';
  if (!/^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*){2,}$/.test(id)) {
    return 'Package ID phải theo chuẩn reverse-DNS gồm ít nhất 3 đoạn (vd: com.inlove.lovedays.couple), chỉ gồm a-z, 0-9, _';
  }
  if (id.startsWith('com.example.')) return 'Không được dùng com.example.* cho bản phát hành Store.';
  for (const seg of id.split('.')) {
    if (JAVA_RESERVED.has(seg)) return `Đoạn "${seg}" là từ khóa Java/Kotlin không hợp lệ.`;
  }
  return null;
}

const err = validatePackageId(newId);
if (err) {
  console.error(`[ERROR] ${err}`);
  process.exit(1);
}

const gradlePath = path.join(ROOT, 'app/build.gradle.kts');
const gradleTxt = fs.readFileSync(gradlePath, 'utf8');
const curMatch = gradleTxt.match(/applicationId\s*=\s*"([^"]+)"/);
if (!curMatch) {
  console.error('[ERROR] Không tìm thấy applicationId trong app/build.gradle.kts');
  process.exit(1);
}
const oldId = curMatch[1];
const newPrefix = newId.split('.').slice(0, -1).join('.');

if (oldId === newId) {
  console.log(`[INFO] Package ID hiện tại đã là ${newId}. Không có thay đổi.`);
  process.exit(0);
}

const targets = [
  {
    rel: 'app/build.gradle.kts',
    replace: (s) => s.replaceAll(`applicationId = "${oldId}"`, `applicationId = "${newId}"`),
  },
  {
    rel: 'app/src/main/java/com/example/config/LegalLinks.kt',
    replace: (s) => s.replaceAll(`package=${oldId}`, `package=${newId}`),
  },
  {
    rel: 'app/google-services.json',
    replace: (s) => s.replaceAll(`"package_name": "${oldId}"`, `"package_name": "${newId}"`),
  },
  {
    rel: 'iosApp/Config/Base.xcconfig',
    replace: (s) =>
      s
        .replaceAll(`PRODUCT_BUNDLE_IDENTIFIER = ${oldId}`, `PRODUCT_BUNDLE_IDENTIFIER = ${newId}`)
        .replaceAll(`APP_GROUP_IDENTIFIER = group.${oldId}`, `APP_GROUP_IDENTIFIER = group.${newId}`),
  },
  {
    rel: 'iosApp/project.yml',
    replace: (s) =>
      s
        .replace(/^(\s*bundleIdPrefix:\s*).+$/m, `$1${newPrefix}`)
        .replaceAll(`PRODUCT_BUNDLE_IDENTIFIER: ${oldId}.widget`, `PRODUCT_BUNDLE_IDENTIFIER: ${newId}.widget`),
  },
  {
    rel: 'iosApp/InLoveIos/Info.plist',
    replace: (s) =>
      s
        .replaceAll(`<string>${oldId}</string>`, `<string>${newId}</string>`)
        .replaceAll(`<string>${oldId}.refresh</string>`, `<string>${newId}.refresh</string>`),
  },
  {
    rel: 'iosApp/InLoveIos/InLoveIos.entitlements',
    replace: (s) => s.replaceAll(`<string>group.${oldId}</string>`, `<string>group.${newId}</string>`),
  },
  {
    rel: 'iosApp/InLoveWidget/InLoveWidget.entitlements',
    replace: (s) => s.replaceAll(`<string>group.${oldId}</string>`, `<string>group.${newId}</string>`),
  },
  {
    rel: 'iosApp/InLoveWidget/InLoveWidget.swift',
    replace: (s) => s.replaceAll(`"group.${oldId}"`, `"group.${newId}"`),
  },
  {
    rel: 'iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Models/CoupleWidgetSnapshot.swift',
    replace: (s) => s.replaceAll(`"group.${oldId}"`, `"group.${newId}"`),
  },
  {
    rel: 'scripts/ios/apple-app-site-association.template.json',
    replace: (s) => s.replaceAll(oldId, newId),
  },
  {
    rel: 'scripts/ios/check-aasa.test.mjs',
    replace: (s) => s.replaceAll(oldId, newId),
  },
  {
    rel: 'scripts/ios/check-platform-config.mjs',
    replace: (s) => s.replaceAll(oldId, newId),
  },
  {
    rel: 'scripts/ios/check-platform-config.test.mjs',
    replace: (s) => s.replaceAll(oldId, newId),
  },
  {
    rel: 'server/.env.example',
    replace: (s) => s.replaceAll(oldId, newId),
  },
  {
    rel: 'server/src/lib/env.ts',
    replace: (s) => s.replaceAll(oldId, newId),
  },
  {
    rel: 'install_debug.bat',
    replace: (s) => s.replaceAll(oldId, newId),
  },
  {
    rel: 'run_emulator.bat',
    replace: (s) => s.replaceAll(oldId, newId),
  },
];

console.log(`\n${dryRun ? '[DRY-RUN]' : '[APPLY]'} Đổi Package Name / Bundle ID: ${oldId} -> ${newId}\n`);

let changedCount = 0;
for (const t of targets) {
  const full = path.join(ROOT, t.rel);
  if (!fs.existsSync(full)) {
    console.log(`  [SKIP] ${t.rel} (không tồn tại)`);
    continue;
  }
  const before = fs.readFileSync(full, 'utf8');
  const after = t.replace(before);
  if (before === after) {
    console.log(`  [NOOP] ${t.rel}`);
  } else {
    changedCount++;
    console.log(`  [${dryRun ? 'WOULD UPDATE' : 'UPDATED'}] ${t.rel}`);
    if (!dryRun) {
      fs.writeFileSync(full, after, 'utf8');
    }
  }
}

console.log(`\nTổng số file ${dryRun ? 'sẽ cập nhật' : 'đã cập nhật'}: ${changedCount}`);
console.log(`
Các bước bắt buộc trên Console sau khi đổi sang "${newId}":
  1. Firebase Console -> Add Android app với package "${newId}" -> tải google-services.json CHÍNH THỨC mới ghi đè vào app/google-services.json (bản sửa text hiện tại chỉ giúp build debug tạm thời, chưa có SHA/App ID mới trên Firebase!).
  2. Firebase Console -> Add iOS app với bundle ID "${newId}" -> tải GoogleService-Info.plist mới (nếu dùng Firebase iOS).
  3. Google Cloud Console -> API Keys -> cập nhật Android application restriction sang "${newId}" + SHA-1 mới.
  4. Apple Developer -> Certificates, Identifiers & Profiles -> tạo App ID "${newId}", "${newId}.widget" và App Group "group.${newId}".
  5. Google AdMob Console -> tạo App mới khớp package/bundle ID "${newId}" để lấy App ID & Ad Unit IDs.
  6. Nếu dùng :appplugin bản thương mại: yêu cầu cấp lại APPPLUGIN_LICENSE tương ứng với "${newId}".
`);
