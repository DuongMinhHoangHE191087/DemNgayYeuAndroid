'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const cfg = require('../../src/config');
const { createFakeFirestore } = require('../helpers/fakeFirestore');

const NOW = Date.UTC(2026, 10, 30, 12, 0, 0);
const W = 3600000;
const args = (db, key, nowMs = NOW) => ({ db, key, max: 1, windowMs: W, nowMs });

test('config: saveBoardKeepsake and board', () => {
  assert.deepEqual({ ...cfg.rateLimits.saveBoardKeepsake }, { max: 20, windowMs: 3600000 });
  assert.deepEqual({ ...cfg.board }, { maxElements: 300, maxDocBytes: 300000, ttlMs: 86400000, futureSkewMs: 300000, pushCoalesceMs: 15000 });
  assert.ok(Object.isFrozen(cfg.board) && Object.isFrozen(cfg.rateLimits.saveBoardKeepsake));
});

test('tryConsume: first true, second false in the same window', async () => {
  const { tryConsume } = require('../../src/rateLimit');
  const db = createFakeFirestore();
  assert.equal(await tryConsume(args(db, 'k1')), true);
  assert.equal(await tryConsume(args(db, 'k1')), false);
  assert.ok(db.snapshot()[`mediaQuota/rl_k1_${Math.floor(NOW / W)}`]);
});

test('tryConsume: true again in the next window', async () => {
  const { tryConsume } = require('../../src/rateLimit');
  const db = createFakeFirestore();
  assert.equal(await tryConsume(args(db, 'k1')), true);
  assert.equal(await tryConsume(args(db, 'k1', NOW + W)), true);
});

test('tryConsume: keys are independent and max is honoured', async () => {
  const { tryConsume } = require('../../src/rateLimit');
  const db = createFakeFirestore();
  assert.equal(await tryConsume(args(db, 'a')), true);
  assert.equal(await tryConsume(args(db, 'b')), true);
  const a3 = { ...args(db, 'c'), max: 3 };
  assert.deepEqual([await tryConsume(a3), await tryConsume(a3), await tryConsume(a3), await tryConsume(a3)], [true, true, true, false]);
});
