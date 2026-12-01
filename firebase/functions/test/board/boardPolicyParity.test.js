'use strict';

// JS <-> Kotlin parity for the couple board. firebase/functions/src/board/boardPolicy.js must match
// shared/src/commonMain/kotlin/com/example/shared/board/BoardPolicy.kt (names, values, order).
// Kotlin is read as text, the same way test/client-contract.test.js reads it.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const policy = require('../../src/board/boardPolicy');

const ROOT = path.join(__dirname, '..', '..', '..', '..');

// Same approach as readKotlin in test/client-contract.test.js; `rel` uses `/`.
function readKotlin(rel) {
  const p = path.join(ROOT, 'shared', 'src', 'commonMain', 'kotlin', 'com', 'example', ...rel.split('/'));
  return fs.readFileSync(p, 'utf8');
}

const BOARD_KT = readKotlin('shared/board/BoardPolicy.kt');

// String or int literal, e.g. "#FFFFFF", 2, 86_400_000L.
const LITERAL = /"((?:[^"\\]|\\.)*)"|(-?\d[\d_]*L?)/g;

// Items of `val NAME = listOf(...)` as JS values; null when the list is absent.
// A token that is not a literal (a constant reference, a call) throws, so a partial parse cannot pass.
function kotlinList(src, name) {
  const m = new RegExp(`\\bval\\s+${name}\\s*=\\s*listOf\\(([^)]*)\\)`).exec(src);
  if (!m) return null;
  const rest = m[1].replace(LITERAL, '').replace(/[\s,]/g, '');
  if (rest !== '') throw new Error(`BoardPolicy.kt: list ${name} has a non-literal item: ${rest}`);
  return [...m[1].matchAll(LITERAL)].map(([, str, num]) => (str !== undefined ? str : Number(num.replace(/[_L]/g, ''))));
}

// Value of `const val NAME = 300` or `86_400_000L` with `_` and `L` stripped; null when absent.
function kotlinConst(src, name) {
  const m = new RegExp(`\\bconst\\s+val\\s+${name}\\s*=\\s*(-?\\d[\\d_]*L?)\\b`).exec(src);
  return m ? Number(m[1].replace(/[_L]/g, '')) : null;
}

// Fails with a message naming the list when the Kotlin source does not declare it.
function requireList(src, name) {
  const values = kotlinList(src, name);
  assert.notEqual(values, null, `BoardPolicy.kt: list ${name} not found`);
  return values;
}

const LISTS = [
  'FREE_COLORS', 'FREE_WIDTHS', 'FREE_BRUSHES', 'PRO_BRUSHES', 'FREE_EMOJI', 'PRO_EMOJI',
  'FREE_FRAMES', 'PRO_FRAMES', 'FREE_BACKGROUNDS', 'PRO_BACKGROUNDS', 'FONTS',
];

for (const name of LISTS) {
  test(`board list ${name} matches BoardPolicy.kt`, () => {
    const kt = requireList(BOARD_KT, name);
    assert.deepStrictEqual(policy[name], kt,
      `${name} differs: JS ${JSON.stringify(policy[name])} vs Kotlin ${JSON.stringify(kt)}`);
  });
}

for (const name of ['MAX_ELEMENTS', 'MAX_TEXT', 'MAX_STROKE_B64', 'TTL_MS']) {
  test(`board constant ${name} matches BoardPolicy.kt`, () => {
    const kt = kotlinConst(BOARD_KT, name);
    assert.notEqual(kt, null, `BoardPolicy.kt: constant ${name} not found`);
    assert.equal(policy[name], kt, `${name} differs: JS ${policy[name]} vs Kotlin ${kt}`);
  });
}

test('extractor reports a missing list and fails loudly', () => {
  const src = 'val OTHER = listOf("a")';
  assert.equal(kotlinList(src, 'FREE_COLORS'), null);
  assert.throws(() => requireList(src, 'FREE_COLORS'), /list FREE_COLORS not found/);
});
