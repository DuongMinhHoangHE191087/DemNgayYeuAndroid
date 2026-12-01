import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { fileURLToPath } from 'node:url';

const root = (rel) => fileURLToPath(new URL(`../../../${rel}`, import.meta.url));
const read = (rel) => fs.readFileSync(root(rel), 'utf8');

const KT = read('shared/src/commonMain/kotlin/com/example/shared/board/BoardPolicy.kt');
const KT_CODEC_TEST = read('shared/src/commonTest/kotlin/com/example/shared/board/StrokeCodecTest.kt');
const SW_DIR = 'iosApp/Packages/InLoveIosCore';
const SW = read(`${SW_DIR}/Sources/InLoveIosCore/Board/BoardPolicy.swift`);
const SW_MODELS = read(`${SW_DIR}/Sources/InLoveIosCore/Board/BoardModels.swift`);
const SW_TESTS = read(`${SW_DIR}/Tests/InLoveIosCoreTests/CoupleBoardTests.swift`);

const camel = (name) =>
  name
    .toLowerCase()
    .split('_')
    .map((p, i) => (i === 0 ? p : p[0].toUpperCase() + p.slice(1)))
    .join('');

// strings, ints, booleans and null/nil, in order
const tokens = (text) =>
  [...text.matchAll(/"((?:[^"\\])*)"|(-?\d+)|\b(true|false)\b|\b(null|nil)\b/g)].map((m) =>
    m[1] !== undefined ? m[1] : m[2] !== undefined ? Number(m[2]) : m[3] !== undefined ? m[3] === 'true' : null,
  );

test('Kotlin and Swift list constants match', () => {
  const lists = [...KT.matchAll(/^\s*val ([A-Z_]+) = listOf\((.*)\)\s*$/gm)];
  assert.ok(lists.length >= 15, `found only ${lists.length} Kotlin lists`);
  for (const [, name, body] of lists) {
    const sw = SW.match(new RegExp(`static let ${camel(name)}(?::[^=]+)? = \\[(.*)\\]\\s*$`, 'm'));
    assert.ok(sw, `Swift list ${camel(name)} (Kotlin ${name}) is missing or not on one line`);
    assert.deepEqual(tokens(sw[1]), tokens(body), `list ${name} differs between Kotlin and Swift`);
  }
});

test('Kotlin and Swift scalar constants match', () => {
  const names = ['DEFAULT_FRAME', 'DEFAULT_BACKGROUND', 'MAX_ELEMENTS', 'MAX_TEXT', 'MAX_STROKE_B64', 'TTL_MS', 'MAX_UNDO', 'COORD_MAX'];
  for (const name of names) {
    const kt = KT.match(new RegExp(`const val ${name} = (.+)$`, 'm'));
    assert.ok(kt, `Kotlin const ${name} missing`);
    const sw = SW.match(new RegExp(`static let ${camel(name)}(?::\\s*\\w+)? = (.+)$`, 'm'));
    assert.ok(sw, `Swift constant ${camel(name)} (Kotlin ${name}) missing`);
    const norm = (v) => v.trim().replace(/_/g, '').replace(/(\d)L$/, '$1');
    assert.equal(norm(sw[1]), norm(kt[1]), `constant ${name} differs`);
  }
});

test('frame styles and background colors match', () => {
  const rows = (text) =>
    [...text.matchAll(/^\s*BoardFrameStyle\((?:id: )?(".*)\),?\s*$/gm)].map((m) => tokens(m[1]));
  const kt = rows(KT);
  const sw = rows(SW);
  assert.equal(kt.length, 12, 'Kotlin frame style rows');
  assert.deepEqual(sw, kt, 'frame style table differs between Kotlin and Swift');

  const bg = (text, sep) =>
    [...text.matchAll(new RegExp(`"(\\w+)"${sep}"(#[0-9A-Fa-f]{6})"`, 'g'))].map((m) => [m[1], m[2]]);
  const ktBg = bg(KT.slice(KT.indexOf('BACKGROUND_COLORS')), ' to ');
  const swBg = bg(SW.slice(SW.indexOf('backgroundColors')), ': ');
  assert.equal(ktBg.length, 5);
  assert.deepEqual(swBg, ktBg, 'background colors differ');
});

test('every Kotlin golden base64 literal appears in the Swift tests', () => {
  const golden = new Set();
  for (const m of KT_CODEC_TEST.matchAll(/fun goldenVectors\w*\(\) \{([\s\S]*?)\n    \}/g)) {
    for (const lit of m[1].matchAll(/"([A-Za-z0-9+/]+={0,2})"/g)) golden.add(lit[1]);
  }
  assert.ok(golden.size >= 3, `expected >= 3 golden literals, found ${golden.size}`);
  for (const lit of golden) assert.ok(SW_TESTS.includes(`"${lit}"`), `golden vector ${lit} missing in CoupleBoardTests.swift`);
});

test('Pro pen palette matches BoardToolbar.kt PRO_PALETTE', () => {
  const toolbar = read('app/src/main/java/com/example/ui/screens/board/BoardToolbar.kt');
  const kt = toolbar.match(/val PRO_PALETTE = listOf\(([\s\S]*?)\n\)/);
  assert.ok(kt, 'PRO_PALETTE missing in BoardToolbar.kt');
  const sw = SW.match(/static let proColors(?::[^=]+)? = \[(.*)\]\s*$/m);
  assert.ok(sw, 'Swift proColors missing or not on one line');
  assert.equal(tokens(kt[1]).length, 18, 'Kotlin PRO_PALETTE size');
  assert.deepEqual(tokens(sw[1]), tokens(kt[1]), 'Pro palette differs between Kotlin and Swift');
});

test('widget contract kind is InLoveBoardWidget', () => {
  assert.match(SW_MODELS, /enum BoardWidgetContract \{[\s\S]*?static let kind = "InLoveBoardWidget"/);
});
