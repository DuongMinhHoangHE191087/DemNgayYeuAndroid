'use strict';

// boardMaintenance: member/sweep/removal/keepsake helpers (plan couple-board T13).
const test = require('node:test');
const assert = require('node:assert/strict');
const { DELETE } = require('../../src/board/processBoardWrite');
const { memberUids, isActiveMember, sweepPatch, buildKeepsake } = require('../../src/board/boardMaintenance');

const NOW = 1_700_000_000_000;
const TTL = 86400000;
const el = (o = {}) => ({ t: 'icon', by: 'A', at: NOW - 1000, z: 1, k: '❤️', x: 1, y: 1, size: 3, r: 0, ...o });
const keys = (patch) => patch.map((p) => p.path.join('/')).sort();

test('memberUids dedupes legacy fields and drops empties', () => {
  const r = memberUids({ partnerAId: 'a', partnerBId: 'b', user1: 'a', user2: 'b', user1Uid: 'c', user2Uid: '', extra: 'z' });
  assert.deepEqual([...r].sort(), ['a', 'b', 'c']);
  assert.deepEqual(memberUids(null), []);
  assert.deepEqual(memberUids({ user1: 5, user2: null }), []);
});

test('isActiveMember needs ACTIVE and membership', () => {
  const rel = { status: 'ACTIVE', user1: 'a', partnerBId: 'b' };
  assert.equal(isActiveMember(rel, 'a'), true);
  assert.equal(isActiveMember(rel, 'b'), true);
  assert.equal(isActiveMember(rel, 'x'), false);
  assert.equal(isActiveMember({ ...rel, status: 'ENDED' }, 'a'), false);
  assert.equal(isActiveMember(null, 'a'), false);
  assert.equal(isActiveMember(rel, ''), false);
});

test('sweepPatch deletes expired at the exact boundary, keeps one ms newer', () => {
  const board = {
    elements: { old: el({ at: NOW - TTL }), fresh: el({ at: NOW - TTL + 1 }) },
    reactions: { u1: { e: '❤️', at: NOW - TTL }, u2: { e: '❤️', at: NOW - TTL + 1 } },
  };
  const patch = sweepPatch(board, NOW, TTL);
  assert.deepEqual(keys(patch), ['elements/old', 'reactions/u1']);
  assert.ok(patch.every((p) => p.value === DELETE));
  assert.deepEqual(patch.find((p) => p.path[1] === 'old').path, ['elements', 'old']);
});

test('sweepPatch deletes bad element ids even when fresh, not reaction uids', () => {
  const longUid = 'x'.repeat(40);
  const board = { elements: { 'a.b': el(), ok: el() }, reactions: { [longUid]: { e: '❤️', at: NOW } } };
  assert.deepEqual(keys(sweepPatch(board, NOW, TTL)), ['elements/a.b']);
});

test('sweepPatch tolerates null / empty boards', () => {
  assert.deepEqual(sweepPatch(null, NOW, TTL), []);
  assert.deepEqual(sweepPatch({}, NOW, TTL), []);
});

const pv = (by = 'A') => ({ by, at: NOW, pro: '[]' });
const opts = { uid: 'A', nowMs: NOW, ttlMs: TTL };

test('buildKeepsake keeps only elements with a valid prov, valid fresh reactions, and meta-validated frame/background', () => {
  const board = {
    frameId: 'hearts', background: 'navy',
    elements: { keep: el(), old: el({ at: NOW - TTL }), 'a.b': el(), forged: el(), badprov: el() },
    reactions: { u1: { e: '❤️', at: NOW - 5 }, u2: { e: '❤️', at: NOW - TTL }, u3: { e: 'not-an-emoji', at: NOW } },
  };
  const meta = { prov: { keep: pv(), old: pv(), 'a.b': pv(), badprov: { by: 1 } }, frameId: 'hearts', background: 'navy' };
  assert.deepEqual(buildKeepsake(board, meta, opts), {
    schema: 1, frameId: 'hearts', background: 'navy',
    elements: { keep: el() }, reactions: { u1: { e: '❤️', at: NOW - 5 } }, savedBy: 'A',
  });
});

test('buildKeepsake ignores raw frame/background that meta has not validated', () => {
  const k = buildKeepsake({ frameId: 'hearts', background: 'navy', elements: { e1: el() } }, { prov: { e1: pv() } }, opts);
  assert.equal(k.frameId, 'chalk_classic');
  assert.equal(k.background, 'black');
  assert.deepEqual(k.reactions, {});
});

test('buildKeepsake is null with nothing validated; tolerates null board/meta; never throws', () => {
  assert.equal(buildKeepsake({ elements: { e1: el() } }, { prov: {} }, opts), null);
  assert.equal(buildKeepsake({ elements: { e1: el() } }, null, opts), null);
  assert.equal(buildKeepsake({ elements: { old: el({ at: NOW - TTL }) } }, { prov: { old: pv() } }, opts), null);
  assert.equal(buildKeepsake(null, { prov: {} }, opts), null);
});
