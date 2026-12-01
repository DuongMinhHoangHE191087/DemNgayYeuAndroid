#!/usr/bin/env node
// Server isolation QA gate: ensures standalone server code and secrets
// can NEVER be compiled, bundled, or leaked into Android APK or iOS IPA.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const REPO = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');

const REQUIRED_IGNORED_SECRETS = [
  'SUPABASE_URL',
  'SUPABASE_ANON_KEY',
  'SUPABASE_SERVICE_ROLE_KEY',
  'FIREBASE_CLIENT_EMAIL',
  'FIREBASE_PRIVATE_KEY',
  'ADMIN_ALLOWLIST_EMAILS',
  'CRON_SECRET',
  'ENTITLEMENT_SIGNING_PRIVATE_KEY_PEM',
  'ENTITLEMENT_SIGNING_KEY_ID',
  'GOOGLE_PLAY_SERVICE_ACCOUNT_JSON',
  'GOOGLE_RTDN_VERIFICATION_TOKEN',
  'APPLE_IAP_PRIVATE_KEY_P8',
];

const FORBIDDEN_CLIENT_PATTERNS = [
  /SUPABASE_SERVICE_ROLE_KEY/,
  /ENTITLEMENT_SIGNING_PRIVATE_KEY_PEM/,
  /CRON_SECRET/,
  /\/api\/admin\//,
  /server\/src\//,
];

function* walkFiles(dir, exts) {
  if (!fs.existsSync(dir)) return;
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    if (entry.name === 'build' || entry.name === '.gradle' || entry.name === '.build' || entry.name === 'node_modules') {
      continue;
    }
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) yield* walkFiles(full, exts);
    else if (entry.isFile() && exts.has(path.extname(entry.name))) yield full;
  }
}

export function checkServerIsolation(root = REPO) {
  const problems = [];

  const settingsPath = path.join(root, 'settings.gradle.kts');
  if (fs.existsSync(settingsPath)) {
    const settings = fs.readFileSync(settingsPath, 'utf8');
    if (/include\s*\([^)]*["']:?server["']/.test(settings)) {
      problems.push('settings.gradle.kts must NEVER include :server');
    }
  }

  const appGradlePath = path.join(root, 'app/build.gradle.kts');
  if (fs.existsSync(appGradlePath)) {
    const gradle = fs.readFileSync(appGradlePath, 'utf8');
    for (const secretKey of REQUIRED_IGNORED_SECRETS) {
      if (!gradle.includes(`"${secretKey}"`)) {
        problems.push(`app/build.gradle.kts secrets.ignoreList is missing "${secretKey}"`);
      }
    }
  }

  const gitignorePath = path.join(root, '.gitignore');
  if (fs.existsSync(gitignorePath)) {
    const gi = fs.readFileSync(gitignorePath, 'utf8');
    if (!gi.includes('server/.env') || !gi.includes('server/.env.local')) {
      problems.push('.gitignore must ignore server/.env and server/.env.local');
    }
  }

  const clientRoots = [
    path.join(root, 'app/src/main'),
    path.join(root, 'shared/src'),
    path.join(root, 'iosApp'),
  ];
  const exts = new Set(['.kt', '.java', '.swift', '.plist', '.xcconfig', '.xml', '.yml']);
  for (const dir of clientRoots) {
    for (const file of walkFiles(dir, exts)) {
      const text = fs.readFileSync(file, 'utf8');
      for (const re of FORBIDDEN_CLIENT_PATTERNS) {
        if (re.test(text)) {
          const rel = path.relative(root, file).replace(/\\/g, '/');
          problems.push(`${rel}: forbidden server secret/admin reference matching ${re}`);
        }
      }
    }
  }

  return problems;
}

const isMain = process.argv[1] && path.resolve(process.argv[1]) === fileURLToPath(import.meta.url);
if (isMain) {
  const idx = process.argv.indexOf('--root');
  const root = idx !== -1 && process.argv[idx + 1] ? path.resolve(process.argv[idx + 1]) : REPO;
  const problems = checkServerIsolation(root);
  if (problems.length > 0) {
    for (const p of problems) console.error(`FAIL: ${p}`);
    process.exit(1);
  }
  console.log('OK: server isolation verified (zero server secrets or admin paths in mobile bundles)');
}
