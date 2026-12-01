'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const ROOT = path.join(__dirname, '..', '..', '..', '..');
const RULES = fs.readFileSync(path.join(ROOT, 'firestore.rules'), 'utf8');

// Cắt một khối `match ... {` đến dấu `}` đóng cùng cấp.
function block(startMarker) {
  const start = RULES.indexOf(startMarker);
  assert.notEqual(start, -1, `${startMarker} missing in firestore.rules`);
  let depth = 0;
  for (let i = RULES.indexOf('{', start + startMarker.length); i < RULES.length; i++) {
    if (RULES[i] === '{') depth++;
    if (RULES[i] === '}' && --depth === 0) return RULES.slice(start, i + 1);
  }
  assert.fail(`${startMarker} block not closed`);
}

test('no blanket allow-all rule anywhere', () => {
  assert.doesNotMatch(RULES, /allow\s+read\s*,\s*write\s*:\s*if\s+true/);
});

test('board element id check (A37) and caps are present', () => {
  assert.ok(RULES.includes('[A-Za-z0-9_-]{1,24}(,[A-Za-z0-9_-]{1,24})*'));
  assert.ok(RULES.includes("elements', {}).size() <= 300"));
});

test('board block: current doc only, own reactions only, no delete', () => {
  const b = block('match /relationships/{relId}/board/{docId}');
  assert.match(b, /docId == 'current'/);
  assert.ok(b.includes('affectedKeys().hasOnly([request.auth.uid])'));
  assert.match(b, /allow list: if false;/);
  assert.match(b, /allow delete: if false;/);
});

test('boardKeepsakes block is read-only for members', () => {
  const b = block('match /relationships/{relId}/boardKeepsakes/{keepsakeId}');
  assert.match(b, /allow write: if false;/);
});

test('pushTokens block is owner-only with platform allow-list', () => {
  const b = block('match /users/{userId}/pushTokens/{tokenId}');
  assert.ok(b.includes("platform in ['android','ios']"));
  assert.doesNotMatch(b, /isRelationshipMember|isActiveRelMember/);
});
