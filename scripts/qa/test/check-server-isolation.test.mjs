import assert from 'node:assert/strict';
import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import test from 'node:test';
import { checkServerIsolation } from '../check-server-isolation.mjs';

test('passes on clean isolated project layout', () => {
  const problems = checkServerIsolation();
  assert.deepEqual(problems, []);
});

test('flags leaked service role key in Android client code', () => {
  const tmp = fs.mkdtempSync(path.join(os.tmpdir(), 'inlove-iso-'));
  fs.mkdirSync(path.join(tmp, 'app/src/main/java'), { recursive: true });
  fs.writeFileSync(
    path.join(tmp, 'app/src/main/java/Leak.kt'),
    'const val SECRET = "SUPABASE_SERVICE_ROLE_KEY"',
    'utf8',
  );
  const problems = checkServerIsolation(tmp);
  assert.ok(problems.some((p) => p.includes('Leak.kt')));
  fs.rmSync(tmp, { recursive: true, force: true });
});
