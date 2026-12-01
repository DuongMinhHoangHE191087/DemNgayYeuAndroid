'use strict';

// T15: boardRuntime (transaction ghi/dọn/xoá theo người dùng, push) + cổng vip saveBoardKeepsake + nối dây tĩnh trong index.js.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const { FieldPath, FieldValue } = require('firebase-admin/firestore');
const { HttpsError } = require('firebase-functions/v2/https');
const rt = require('../../src/board/boardRuntime');
const { DELETE } = require('../../src/board/processBoardWrite');
const P = require('../../src/board/boardPolicy');
const { createFakeFirestore } = require('../helpers/fakeFirestore');
const { gateFor } = require('../../src/entitlement/runtime');
const { makeDeps } = require('../entitlement/depsBuilder');
const { BASE_NOW_MS: T, DAY } = require('../entitlement/builders');

const NOW = 1700000000000;
const BOARD = 'relationships/r1/board/current';
const META = 'relationships/r1/board/meta';
const ctx = (db) => ({ db, FieldPath, FieldValue });
const stroke = (over = {}) => ({ t: 'stroke', c: '#FF5C8A', w: 99, p: 'abc', at: NOW, ...over }); // client gửi thô: w sai, thiếu b/z
const clean = (over = {}) => ({ t: 'stroke', z: 0, c: '#FFFFFF', w: 2, b: 'pen', p: 'abc', by: 'uA', at: NOW, ...over });

async function seed(doc) {
  const db = createFakeFirestore();
  await db.doc(BOARD).set(doc);
  return db;
}
const run = (db, { before, after, senderIsPro = false }) => rt.handleBoardWrite({
  ...ctx(db), relId: 'r1', before, after, senderIsPro, nowMs: NOW, limits: {},
});

// ---- toAdminUpdateArgs ----
test('toAdminUpdateArgs_usesFieldPathNeverDottedString', () => {
  const args = rt.toAdminUpdateArgs([
    { path: ['elements', 'a.b'], value: { t: 'x' } },
    { path: ['reactions', 'u1'], value: DELETE },
  ], FieldPath, FieldValue);
  assert.ok(args[0] instanceof FieldPath);
  assert.deepEqual(args[0].segments, ['elements', 'a.b']);
  assert.deepEqual(args[1], { t: 'x' });
  assert.deepEqual(args[2].segments, ['reactions', 'u1']);
  assert.ok(args[3].isEqual(FieldValue.delete()));
  assert.equal(args[4], 'updatedBy');
  assert.equal(args[5], 'server');
  assert.equal(args[6], 'updatedAt');
  assert.ok(args[7].isEqual(FieldValue.serverTimestamp()));
  assert.equal(args.length, 8);
  assert.ok(!args.some((a) => typeof a === 'string' && a.includes('.')));
});

// ---- handleBoardWrite ----
test('handleBoardWrite_sanitizesElementAndMarksServer', async () => {
  const doc = { updatedBy: 'uA', elements: { e1: stroke() }, reactions: {} };
  const db = await seed(doc);
  const { pushKind } = await run(db, { before: { elements: {} }, after: doc });
  const got = db.read(BOARD);
  assert.equal(pushKind, 'board');
  assert.equal(got.updatedBy, 'server');
  assert.equal(got.elements.e1.w, 4); // người dùng free: độ dày gần nhất trong FREE_WIDTHS
  assert.equal(got.elements.e1.b, 'pen');
  assert.equal(got.elements.e1.by, 'uA');
});

test('handleBoardWrite_badIdIsDeletedWithoutTouchingDottedParent', async () => {
  const doc = { updatedBy: 'uA', elements: { a: clean(), 'a.b': stroke() }, reactions: {} };
  const db = await seed(doc);
  await run(db, { before: { elements: { a: clean() } }, after: doc });
  const els = db.read(BOARD).elements;
  assert.deepEqual(Object.keys(els), ['a']);
  assert.deepEqual(els.a, clean());
});

test('handleBoardWrite_noPatchMeansNoWrite', async () => {
  const doc = { updatedBy: 'uA', elements: { e1: clean() }, reactions: {} };
  const db = await seed(doc);
  const writes = db.writes;
  const { pushKind } = await run(db, { before: { elements: {} }, after: doc });
  assert.equal(pushKind, 'board');
  assert.equal(db.writes, writes + 1); // chỉ ghi board/meta (nguồn gốc), không ghi doc current
  assert.equal(db.read(BOARD).updatedBy, 'uA');
  assert.deepEqual(Object.keys(db.read(META).prov), ['e1']);
});

test('handleBoardWrite_newerEditLandedBeforeTransactionSurvivesUntouched', async () => {
  const newer = stroke({ p: 'newer', w: 4 });
  const db = await seed({ updatedBy: 'uB', elements: { e1: newer }, reactions: {} });
  const snapshot = db.read(BOARD);
  const { pushKind } = await run(db, { before: { elements: {} }, after: { updatedBy: 'uA', elements: { e1: stroke({ p: 'older' }) } } });
  assert.equal(pushKind, 'board'); // push theo sự kiện
  assert.deepEqual(db.read(BOARD), snapshot); // doc không bị vá (chỉ board/meta nhận nguồn gốc của sự kiện tạo)
});

test('handleBoardWrite_partnerRefreshesReactionMidTransaction_retryKeepsIt', async () => {
  const emoji = P.FREE_EMOJI[0];
  const expired = { e: emoji, at: NOW - 2 * P.TTL_MS };
  const db = await seed({ updatedBy: 'uA', elements: {}, reactions: { uB: expired } });
  const attempts = [];
  db.beforeTxCommit = async (attempt) => {
    attempts.push(attempt);
    if (attempt === 1) await db.doc(BOARD).update(new FieldPath('reactions', 'uB'), { e: emoji, at: NOW });
  };
  await run(db, { before: { elements: {} }, after: { updatedBy: 'uA', elements: {} } });
  assert.deepEqual(attempts, [1, 2]);
  assert.deepEqual(db.read(BOARD).reactions.uB, { e: emoji, at: NOW });
});

test('handleBoardWrite_duplicateDeliveryWritesNothingTheSecondTime', async () => {
  const doc = { updatedBy: 'uA', elements: { e1: stroke() }, reactions: {} };
  const db = await seed(doc);
  const event = { before: { elements: {} }, after: doc };
  await run(db, event);
  const afterFirst = db.snapshot();
  const writes = db.writes;
  const second = await run(db, event);
  assert.equal(second.pushKind, 'board'); // trùng sự kiện vẫn push (được gộp bởi tryConsume)
  assert.equal(db.writes, writes);
  assert.deepEqual(db.snapshot(), afterFirst);
});

test('handleBoardWrite_outOfOrderOlderEventDoesNotRevertNewerContent', async () => {
  const v1 = { updatedBy: 'uA', elements: { e1: stroke({ p: 'v1' }) }, reactions: {} };
  const v2 = { updatedBy: 'uA', elements: { e1: stroke({ p: 'v2' }) }, reactions: {} };
  const db = await seed(v2);
  await assert.rejects(run(db, { before: v1, after: v2 }), /provenance pending/); // sự kiện mới đến trước, chưa có nguồn gốc: chờ
  await run(db, { before: { elements: {} }, after: v1 }); // sự kiện cũ (bị bỏ qua) ghi nguồn gốc
  await run(db, { before: v1, after: v2 }); // chạy lại
  const afterNewer = db.snapshot();
  await run(db, { before: { elements: {} }, after: v1 }); // giao lại sự kiện cũ
  assert.deepEqual(db.snapshot(), afterNewer);
  assert.equal(db.read(BOARD).elements.e1.p, 'v2');
});

test('handleBoardWrite_twoQuickFreeWritesOfProElement_secondIsStillDowngraded', async () => {
  // Sự kiện 1 stale (current đã là bản 2); sự kiện 2 có before = element Pro chưa làm sạch, by giả.
  const neon = stroke({ b: 'neon', c: '#FF0000', w: 4, by: 'uB', z: 0 });
  const v2 = { ...neon, p: 'moved' };
  const doc = { updatedBy: 'uA', elements: { e1: v2 }, reactions: {} };
  const db = await seed(doc);
  await run(db, { before: { elements: {} }, after: { updatedBy: 'uA', elements: { e1: neon } } });
  await run(db, { before: { elements: { e1: neon } }, after: doc });
  const got = db.read(BOARD).elements.e1;
  assert.equal(got.b, 'pen');
  assert.equal(got.by, 'uA');
  assert.equal(db.read(META).prov.e1.by, 'uA');
});

test('handleBoardWrite_pro element then free geometry edit keeps pro attrs (provenance in meta)', async () => {
  const first = { updatedBy: 'uB', elements: { e1: stroke({ b: 'neon', c: '#FF0000', w: 5 }) }, reactions: {} };
  const db = await seed(first);
  await run(db, { before: { elements: {} }, after: first, senderIsPro: true });
  const stored = db.read(BOARD).elements.e1;
  const moved = { updatedBy: 'uA', elements: { e1: { ...stored, p: 'moved' } }, reactions: {} };
  await db.doc(BOARD).set(moved);
  await run(db, { before: { updatedBy: 'server', elements: { e1: stored } }, after: moved });
  assert.equal(db.read(BOARD).elements.e1.b, 'neon');
  assert.equal(db.read(BOARD).elements.e1.by, 'uB');
});

test('handleBoardWrite_nullPredecessorElementDoesNotThrow', async () => {
  const doc = { updatedBy: 'uA', elements: { e1: stroke() }, reactions: {} };
  const db = await seed(doc);
  await run(db, { before: { elements: { e1: null } }, after: doc });
  assert.equal(db.read(BOARD).elements.e1.by, 'uA');
});

test('sweepDoc prunes provenance of deleted elements; meta never touched when unchanged', async () => {
  const db = await seed({
    updatedBy: 'uA',
    elements: { old: clean({ at: NOW - 2 * P.TTL_MS }), mine: clean({ by: 'uA' }), keep: clean({ by: 'uB' }) },
    reactions: {},
  });
  const entry = (by) => ({ by, at: NOW, pro: '[]' });
  await db.doc(META).set({ prov: { old: entry('uA'), mine: entry('uA'), keep: entry('uB'), ghost: entry('uB') } });
  await rt.sweepDoc({ ...ctx(db), ref: db.doc(BOARD), nowMs: NOW, ttlMs: P.TTL_MS });
  assert.deepEqual(Object.keys(db.read(META).prov).sort(), ['keep', 'mine']);
  const writes = db.writes;
  await rt.sweepDoc({ ...ctx(db), ref: db.doc(BOARD), nowMs: NOW, ttlMs: P.TTL_MS });
  assert.equal(db.writes, writes);
});

test('handleBoardWrite_twoQuickFreeWritesOfProFrame_secondIsStillReset', async () => {
  const w1 = { updatedBy: 'uA', frameId: 'hearts', elements: {}, reactions: {} };
  const w2 = { ...w1, elements: { e1: clean() } };
  const db = await seed(w2);
  await run(db, { before: { elements: {} }, after: w1 }); // stale: current is already w2
  await run(db, { before: w1, after: w2 }); // before.frameId = 'hearts' is unsanitized
  assert.equal(db.read(BOARD).frameId, 'chalk_classic');
  assert.equal(db.read(META).frameId, 'chalk_classic');
});

test('handleBoardWrite_twoQuickFreeWritesOfProBackground_secondIsStillReset', async () => {
  const w1 = { updatedBy: 'uA', background: 'navy', elements: {}, reactions: {} };
  const w2 = { ...w1, elements: { e1: clean() } };
  const db = await seed(w2);
  await run(db, { before: { elements: {} }, after: w1 });
  await run(db, { before: w1, after: w2 });
  assert.equal(db.read(BOARD).background, 'black');
});

test('handleBoardWrite_proFrameThenFreeEditKeepsFrame', async () => {
  const first = { updatedBy: 'uB', frameId: 'hearts', elements: {}, reactions: {} };
  const db = await seed(first);
  await run(db, { before: { elements: {} }, after: first, senderIsPro: true });
  const next = { updatedBy: 'uA', frameId: 'hearts', elements: { e1: clean() }, reactions: {} };
  await db.doc(BOARD).set(next);
  await run(db, { before: first, after: next });
  assert.equal(db.read(BOARD).frameId, 'hearts');
});

// ---- sweepDoc ----
test('sweepDoc_keepsElementAddedMidTransaction', async () => {
  const db = await seed({
    updatedBy: 'uA',
    elements: { old: clean({ at: NOW - 2 * P.TTL_MS }), fresh: clean() },
    reactions: {},
  });
  db.beforeTxCommit = async (attempt) => {
    if (attempt === 1) await db.doc(BOARD).update(new FieldPath('elements', 'added'), clean());
  };
  await rt.sweepDoc({ ...ctx(db), ref: db.doc(BOARD), nowMs: NOW, ttlMs: P.TTL_MS });
  assert.deepEqual(Object.keys(db.read(BOARD).elements).sort(), ['added', 'fresh']);
  assert.equal(db.read(BOARD).updatedBy, 'server');
});

test('sweepDoc_nothingExpiredOrMissingDoc_noWrite', async () => {
  const db = await seed({ updatedBy: 'uA', elements: { fresh: clean() }, reactions: {} });
  const writes = db.writes;
  await rt.sweepDoc({ ...ctx(db), ref: db.doc(BOARD), nowMs: NOW, ttlMs: P.TTL_MS });
  await rt.sweepDoc({ ...ctx(db), ref: db.doc('relationships/none/board/current'), nowMs: NOW, ttlMs: P.TTL_MS });
  assert.equal(db.writes, writes);
});

// ---- isProUser ----
test('isProUser_resolveTrue_permissionDeniedFalse_otherRethrown', async () => {
  assert.equal(await rt.isProUser('u', async () => ({ tier: 'vip' })), true);
  assert.equal(await rt.isProUser('u', async () => { throw new HttpsError('permission-denied', 'vip-required'); }), false);
  const boom = new Error('store down');
  await assert.rejects(rt.isProUser('u', async () => { throw boom; }), boom);
  await assert.rejects(rt.isProUser('u', async () => { throw new HttpsError('unavailable', 'x'); }), (e) => e.code === 'unavailable');
});

test('gateFor_saveBoardKeepsake_freeDeniedVipResolves', async () => {
  const deps = makeDeps();
  await assert.rejects(gateFor('saveBoardKeepsake', 'uid-free', deps), (e) => e.code === 'permission-denied' && e.message === 'vip-required');
  await deps.db.collection('entitlements').doc('uid-vip').set({ adminGrant: { untilMs: T + DAY } });
  assert.deepEqual(await gateFor('saveBoardKeepsake', 'uid-vip', deps), { tier: 'vip' });
  assert.equal(await rt.isProUser('uid-vip', (uid) => gateFor('saveBoardKeepsake', uid, deps)), true);
  assert.equal(await rt.isProUser('uid-free', (uid) => gateFor('saveBoardKeepsake', uid, deps)), false);
});

// ---- sendBoardPush ----
const REL = { partnerAId: 'uA', partnerBId: 'uB', status: 'ACTIVE' };
function pushHarness({ tokens, visible = true, responses } = {}) {
  const h = { sent: null, sendCalls: 0, deleted: [], consumed: [], listed: [] };
  h.args = {
    relId: 'r1', relData: REL, senderUid: 'uA', kind: 'board', rev: 7, coalesceMs: 15000, nowMs: NOW,
    listTokens: async (uid) => { h.listed.push(uid); return tokens?.[uid] ?? []; },
    deleteToken: async (uid, docId) => { h.deleted.push([uid, docId]); },
    tryConsume: async (key) => { h.consumed.push(key); return visible; },
    sendEach: async (messages) => {
      h.sendCalls += 1;
      h.sent = messages;
      return { responses: responses ?? messages.map(() => ({ success: true })) };
    },
  };
  return h;
}

test('sendBoardPush_androidIsDataOnlyHighPriorityCollapsed', async () => {
  const h = pushHarness({ tokens: { uB: [{ docId: 'd1', token: 'T1', platform: 'android' }] } });
  await rt.sendBoardPush(h.args);
  assert.deepEqual(h.listed, ['uB']); // người gửi bị loại
  assert.deepEqual(h.consumed, ['board_push_r1']);
  assert.deepEqual(h.sent, [{
    token: 'T1',
    data: { type: 'board', relId: 'r1', rev: '7', kind: 'board', silent: '0' },
    android: { priority: 'high', collapseKey: 'board_r1' },
  }]);
});

test('sendBoardPush_iosAlertWhenVisible_reactionUsesOwnLocKey', async () => {
  const h = pushHarness({ tokens: { uB: [{ docId: 'd1', token: 'T1', platform: 'ios' }] } });
  await rt.sendBoardPush(h.args);
  assert.deepEqual(h.sent[0].apns, {
    headers: { 'apns-priority': '10', 'apns-push-type': 'alert', 'apns-collapse-id': 'board_r1' },
    payload: { aps: { alert: { 'loc-key': 'BOARD_PUSH_BODY' }, sound: 'default', 'content-available': 1 } },
  });
  assert.equal(h.sent[0].data.silent, '0');
  const r = pushHarness({ tokens: { uB: [{ docId: 'd1', token: 'T1', platform: 'ios' }] } });
  await rt.sendBoardPush({ ...r.args, kind: 'reaction' });
  assert.equal(r.sent[0].apns.payload.aps.alert['loc-key'], 'BOARD_REACTION_PUSH');
  assert.equal(r.sent[0].data.kind, 'reaction');
});

test('sendBoardPush_coalescedIsSilentBackgroundOnIosAndSilentFlagOnAndroid', async () => {
  const h = pushHarness({
    visible: false,
    tokens: { uB: [{ docId: 'd1', token: 'TI', platform: 'ios' }, { docId: 'd2', token: 'TA', platform: 'android' }] },
  });
  await rt.sendBoardPush(h.args);
  assert.deepEqual(h.sent[0].apns, {
    headers: { 'apns-priority': '5', 'apns-push-type': 'background' },
    payload: { aps: { 'content-available': 1 } },
  });
  assert.equal(h.sent[0].data.silent, '1');
  assert.equal(h.sent[1].data.silent, '1');
  assert.equal(h.sent[1].android.priority, 'high');
  assert.deepEqual(h.consumed, ['board_push_r1']); // một lượt gộp cho cả bảng, không theo token
});

test('sendBoardPush_prunesOnlyTheTwoDeadTokenCodes', async () => {
  const h = pushHarness({
    tokens: { uB: [1, 2, 3, 4].map((i) => ({ docId: `d${i}`, token: `T${i}`, platform: 'android' })) },
    responses: [
      { success: false, error: { code: 'messaging/registration-token-not-registered' } },
      { success: false, error: { code: 'messaging/invalid-registration-token' } },
      { success: false, error: { code: 'messaging/internal-error' } },
      { success: true },
    ],
  });
  await rt.sendBoardPush(h.args);
  assert.deepEqual(h.deleted, [['uB', 'd1'], ['uB', 'd2']]);
});

test('sendBoardPush_noTargetsOrNoTokens_noSendEach', async () => {
  const none = pushHarness({ tokens: {} });
  await rt.sendBoardPush(none.args);
  assert.equal(none.sendCalls, 0);
  const alone = pushHarness({ tokens: { uA: [{ docId: 'd', token: 'T', platform: 'android' }] } });
  await rt.sendBoardPush({ ...alone.args, relData: { partnerAId: 'uA', status: 'ACTIVE' } });
  assert.equal(alone.sendCalls, 0);
  assert.deepEqual(alone.listed, []);
});

// ---- nối dây tĩnh trong index.js ----
const INDEX_SRC = fs.readFileSync(path.join(__dirname, '..', '..', 'index.js'), 'utf8');
const optionsOf = (name) => {
  const start = INDEX_SRC.indexOf(`exports.${name} = `);
  assert.ok(start >= 0, `${name}: không có export`);
  return INDEX_SRC.slice(start, INDEX_SRC.indexOf('}, async', start));
};

test('index_boardFunctionsBindStoreSecrets', () => {
  for (const name of ['onBoardWritten', 'saveBoardKeepsake']) {
    assert.match(optionsOf(name), /secrets: \[\.\.\.STORE_SECRETS\]/, `${name}: thiếu secrets: [...STORE_SECRETS]`);
  }
  assert.match(optionsOf('onBoardWritten'), /retry: true/);
});

test('index_sendEachAdapterIsArrowSoThisIsKept', () => {
  assert.match(INDEX_SRC, /sendEach: \(messages\) => .*getMessaging\(\)\.sendEach\(messages\)/);
  assert.doesNotMatch(INDEX_SRC, /sendEach: [\w.()]*getMessaging\(\)\.sendEach[,\s]/);
});

test('index_saveBoardKeepsake_gateLinesAreAdjacent', () => {
  assert.match(INDEX_SRC, /await limit\('saveBoardKeepsake', uid\);\r?\n {2}const \{ tier \} = await gateFor\('saveBoardKeepsake', uid\);/);
});

test('handleBoardWrite_deferredEditThrowsThenCreationRecordsProvAndRetrySucceeds', async () => {
  const created = { updatedBy: 'uB', elements: { e1: stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'uB', z: 0, at: NOW - 1000 }) }, reactions: {} };
  const edited = { updatedBy: 'uA', elements: { e1: { ...created.elements.e1, p: 'moved' } }, reactions: {} };
  const db = await seed(edited);
  await assert.rejects(run(db, { before: created, after: edited }), /board provenance pending/);
  assert.equal(db.read(BOARD).elements.e1.b, 'neon');
  await run(db, { before: { elements: {} }, after: created, senderIsPro: true });
  assert.equal(db.read(META).prov.e1.by, 'uB');
  await run(db, { before: created, after: edited });
  assert.equal(db.read(BOARD).elements.e1.b, 'neon');
  assert.equal(db.read(BOARD).elements.e1.by, 'uB');
  assert.equal(db.read(META).prov.e1.by, 'uB');
});

// ---- tomb / rejected / pending ----
const runAt = (db, nowMs, { before, after, senderIsPro = false }) => rt.handleBoardWrite({ ...ctx(db), relId: 'r1', before, after, senderIsPro, nowMs, limits: {} });

test('recreate forgery: delayed creation of the deleted original cannot lend its prov to the free recreator', async () => {
  const aEl = stroke({ b: 'neon', c: '#FF0000', w: 5, z: 0, at: NOW - 3000 });
  const bEl = { ...aEl, at: NOW - 500 }; // B tạo lại cùng id với thuộc tính Pro
  const bDoc = (el) => ({ updatedBy: 'uB', elements: { x: el }, reactions: {} });
  const db = await seed({ updatedBy: 'uA', elements: {}, reactions: {} });
  await runAt(db, NOW - 2000, { before: { elements: { x: aEl } }, after: { updatedBy: 'uA', elements: {}, reactions: {} } });
  assert.ok(db.read(META).tomb.x);
  await db.doc(BOARD).set(bDoc({ ...bEl, p: 'moved' }));
  await runAt(db, NOW, { before: { elements: {} }, after: { updatedBy: 'uA', elements: { x: aEl } }, senderIsPro: true });
  assert.equal(db.read(META).prov?.x, undefined);
  const edit = { before: bDoc(bEl), after: bDoc({ ...bEl, p: 'moved' }) };
  await assert.rejects(runAt(db, NOW, edit), /board provenance pending/);
  await assert.rejects(runAt(db, NOW + 60000, edit), /board provenance pending/);
  await runAt(db, NOW + 301000, edit);
  const x = db.read(BOARD).elements.x;
  assert.equal(x.b, 'pen');
  assert.equal(x.by, 'uB');
  assert.equal(db.read(META).prov.x.by, 'uB');
  assert.equal(db.read(META).pending, undefined);
  assert.equal(db.read(META).tomb, undefined);
});

test('free pro-icon create + quick edit: icon deleted without an endless defer', async () => {
  const created = { t: 'icon', k: '💕', x: 10, y: 10, size: 3, r: 0, z: 0, at: NOW - 1000 };
  const mk = (x) => ({ updatedBy: 'uA', elements: { i1: { ...created, x } }, reactions: {} });
  const db = await seed(mk(50));
  await runAt(db, NOW, { before: { elements: {} }, after: mk(10) });
  assert.ok(db.read(META).rejected.i1);
  await runAt(db, NOW, { before: mk(10), after: mk(50) }); // không ném lỗi
  assert.equal(db.read(BOARD).elements.i1, undefined);
  assert.equal(db.read(META).rejected, undefined);
  assert.ok(db.read(META).tomb.i1);
});

test('sweepDoc prunes tomb/pending/rejected older than 24h and drops entries of removed ids', async () => {
  const db = await seed({ updatedBy: 'uA', elements: { a: clean({ at: NOW }), old: clean({ at: NOW - 2 * P.TTL_MS }) }, reactions: {} });
  await db.doc(META).set({ prov: {}, tomb: { t1: NOW - P.TTL_MS - 1, t2: NOW - 1000 }, pending: { a: NOW - 1000, old: NOW - 1000, gone: NOW }, rejected: { a: NOW - P.TTL_MS - 1 } });
  await rt.sweepDoc({ ...ctx(db), ref: db.doc(BOARD), nowMs: NOW, ttlMs: P.TTL_MS });
  const m = db.read(META);
  assert.deepEqual(Object.keys(m.tomb).sort(), ['old', 't2']);
  assert.deepEqual(m.pending, { a: NOW - 1000 });
  assert.equal(m.rejected, undefined);
});


// ---- saveKeepsake ----
const RELP = 'relationships/r1';
const keepsakes = (db) => Object.keys(db.snapshot()).filter((p) => p.startsWith(`${RELP}/boardKeepsakes/`));
const saveAs = (db, uid = 'uA') => rt.saveKeepsake({ ...ctx(db), relId: 'r1', uid, nowMs: NOW, ttlMs: P.TTL_MS });
const prov = { by: 'uA', at: NOW, pro: '[]' };

test('saveKeepsake_keepsOnlyProvenElementsAndMetaValidatedFrame', async () => {
  const db = await seed({ updatedBy: 'uA', frameId: 'hearts', elements: { ok: clean(), forged: clean() }, reactions: {} });
  await db.doc(RELP).set({ partnerAId: 'uA', partnerBId: 'uB', status: 'ACTIVE' });
  await db.doc(META).set({ prov: { ok: prov } });
  const res = await saveAs(db);
  assert.ok(res.id);
  const k = db.read(`${RELP}/boardKeepsakes/${res.id}`);
  assert.deepEqual(Object.keys(k.elements), ['ok']);
  assert.equal(k.frameId, 'chalk_classic'); // raw 'hearts' is not in meta.validated
  assert.equal(k.savedBy, 'uA');
});

test('saveKeepsake_nothingValidatedOrBadMember_returnsErrorWithoutWriting', async () => {
  const db = await seed({ updatedBy: 'uA', elements: { x: clean() }, reactions: {} });
  await db.doc(RELP).set({ partnerAId: 'uA', partnerBId: 'uB', status: 'ACTIVE' });
  assert.deepEqual(await saveAs(db), { error: 'empty' });
  await db.doc(META).set({ prov: { x: prov } });
  assert.deepEqual(await saveAs(db, 'stranger'), { error: 'not-member' });
  assert.deepEqual(await rt.saveKeepsake({ ...ctx(db), relId: 'nope', uid: 'uA', nowMs: NOW, ttlMs: P.TTL_MS }), { error: 'not-member' });
  assert.deepEqual(keepsakes(db), []);
});

test('saveKeepsake_relationshipTerminatedMidTransaction_isRetriedAndRefused', async () => {
  const db = await seed({ updatedBy: 'uA', elements: { x: clean() }, reactions: {} });
  await db.doc(RELP).set({ partnerAId: 'uA', partnerBId: 'uB', status: 'ACTIVE' });
  await db.doc(META).set({ prov: { x: prov } });
  db.beforeTxCommit = async (attempt) => {
    if (attempt === 1) await db.doc(RELP).set({ partnerAId: 'uA', partnerBId: 'uB', status: 'TERMINATED' });
  };
  assert.deepEqual(await saveAs(db), { error: 'not-member' });
  assert.deepEqual(keepsakes(db), []);
});

test('index_saveBoardKeepsake_usesTransactionalSaveKeepsake', () => {
  const body = INDEX_SRC.slice(INDEX_SRC.indexOf('exports.saveBoardKeepsake = '));
  assert.match(body, /board\.saveKeepsake\(/);
  assert.doesNotMatch(body, /\.add\(/);
});
