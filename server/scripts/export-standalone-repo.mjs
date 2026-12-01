#!/usr/bin/env node
// Exports `server/` into a clean standalone directory (excluding .env, node_modules, .next)
// and initializes a Git repo ready to push to a private repository for Vercel deployment.
// Usage: node scripts/export-standalone-repo.mjs <target-dir>
import fs from 'node:fs';
import path from 'node:path';
import { execSync } from 'node:child_process';
import { fileURLToPath } from 'node:url';

const SERVER_DIR = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const targetArg = process.argv[2];
if (!targetArg) {
  console.error('Usage: node scripts/export-standalone-repo.mjs <target-directory>');
  process.exit(1);
}

const targetDir = path.resolve(targetArg);
const EXCLUDE = new Set(['.env', '.env.local', 'node_modules', '.next', '.vercel', 'out']);

function copyRecursive(src, dst) {
  fs.mkdirSync(dst, { recursive: true });
  for (const entry of fs.readdirSync(src, { withFileTypes: true })) {
    if (EXCLUDE.has(entry.name) || entry.name.startsWith('.env.')) {
      if (entry.name !== '.env.example') continue;
    }
    const s = path.join(src, entry.name);
    const d = path.join(dst, entry.name);
    if (entry.isDirectory()) copyRecursive(s, d);
    else fs.copyFileSync(s, d);
  }
}

copyRecursive(SERVER_DIR, targetDir);

if (!fs.existsSync(path.join(targetDir, '.gitignore'))) {
  fs.writeFileSync(
    path.join(targetDir, '.gitignore'),
    '.env\n.env.local\n.env.*.local\nnode_modules/\n.next/\n.vercel/\nout/\n',
    'utf8',
  );
}

if (!fs.existsSync(path.join(targetDir, '.git'))) {
  execSync('git init', { cwd: targetDir, stdio: 'inherit' });
}
console.log(`\nStandalone server exported to: ${targetDir}`);
console.log('Next steps:');
console.log(`  cd "${targetDir}"`);
console.log('  git add . && git commit -m "Initial InLove standalone server"');
console.log('  git remote add origin <YOUR_PRIVATE_SERVER_REPO_URL> && git push -u origin main');
