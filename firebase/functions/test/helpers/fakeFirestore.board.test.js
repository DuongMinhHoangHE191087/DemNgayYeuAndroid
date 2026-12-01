'use strict';

// Firestore giả: db.doc, update nhiều đối số với FieldPath/chuỗi, FieldValue.delete, runTransaction có phiên bản + retry + beforeTxCommit.
const test = require('node:test');
const assert = require('node:assert/strict');
const { FieldPath, FieldValue } = require('firebase-admin/firestore');
const { createFakeFirestore } = require('./fakeFirestore');

test('db_doc_resolvesFullPath', async () => {
  const db = createFakeFirestore();
  await db.doc('r/1/board/current').set({ a: 1 });
  assert.deepEqual(db.read('r/1/board/current'), { a: 1 });
  assert.equal((await db.collection('r').doc('1').collection('board').doc('current').get()).exists, true);
});

test('update_fieldPathSetsNestedKeyEvenWithDots', async () => {
  const db = createFakeFirestore();
  await db.doc('c/d').set({ elements: { keep: 1 } });
  await db.doc('c/d').update(new FieldPath('elements', 'a.b'), { t: 'x' }, 'rev', 2);
  assert.deepEqual(db.read('c/d'), { elements: { keep: 1, 'a.b': { t: 'x' } }, rev: 2 });
});

test('update_stringPathKeepsDottedAndSingleObjectForms', async () => {
  const db = createFakeFirestore();
  await db.doc('c/d').set({ n: { x: 1 } });
  await db.doc('c/d').update('n.y', 2);
  assert.deepEqual(db.read('c/d'), { n: { x: 1, y: 2 } });
  await db.doc('c/d').update({ 'flat.key': 3 });
  assert.equal(db.read('c/d')['flat.key'], 3);
});

test('update_doesNotMutateObjectsHandedOutEarlier', async () => {
  const db = createFakeFirestore();
  await db.doc('c/d').set({ m: { a: 1 } });
  const snap = await db.doc('c/d').get();
  await db.doc('c/d').update(new FieldPath('m', 'a'), 2);
  assert.deepEqual(snap.data().m, { a: 1 });
  assert.deepEqual(db.read('c/d').m, { a: 2 });
});

test('update_fieldValueDeleteRemovesNestedAndTopLevelKeys', async () => {
  const db = createFakeFirestore();
  await db.doc('c/d').set({ elements: { a: 1, b: 2 }, top: 1 });
  await db.doc('c/d').update(new FieldPath('elements', 'a'), FieldValue.delete(), 'top', FieldValue.delete());
  assert.deepEqual(db.read('c/d'), { elements: { b: 2 } });
});

test('tx_update_alternatingArgsAppliedOnCommit', async () => {
  const db = createFakeFirestore();
  await db.doc('c/d').set({ m: { a: 1 } });
  const ref = db.doc('c/d');
  await db.runTransaction(async (tx) => {
    await tx.get(ref);
    tx.update(ref, new FieldPath('m', 'b'), 2);
    assert.deepEqual(db.read('c/d'), { m: { a: 1 } });
  });
  assert.deepEqual(db.read('c/d'), { m: { a: 1, b: 2 } });
});

test('tx_retriesWhenReadDocChangedBeforeCommit', async () => {
  const db = createFakeFirestore();
  const ref = db.doc('c/d');
  await ref.set({ n: 1 });
  const seen = [];
  const attempts = [];
  db.beforeTxCommit = async (attempt) => {
    attempts.push(attempt);
    if (attempt === 1) await ref.update({ n: 10 });
  };
  await db.runTransaction(async (tx) => {
    const n = (await tx.get(ref)).get('n');
    seen.push(n);
    tx.update(ref, { n: n + 1 });
  });
  assert.deepEqual(seen, [1, 10]);
  assert.deepEqual(attempts, [1, 2]);
  assert.equal(db.read('c/d').n, 11);
});

test('tx_abortsAfterFiveContendedAttempts', async () => {
  const db = createFakeFirestore();
  const ref = db.doc('c/d');
  await ref.set({ n: 0 });
  let runs = 0;
  db.beforeTxCommit = () => ref.update({ n: runs });
  await assert.rejects(
    db.runTransaction(async (tx) => {
      runs += 1;
      await tx.get(ref);
      tx.update(ref, { n: -1 });
    }),
    (e) => e.code === 'aborted',
  );
  assert.equal(runs, 5);
  assert.equal(db.read('c/d').n, 5); // ghi của transaction không bao giờ được áp
});

test('tx_noRetryWhenOnlyUnreadDocsChange', async () => {
  const db = createFakeFirestore();
  await db.doc('c/a').set({ n: 1 });
  let runs = 0;
  db.beforeTxCommit = () => db.doc('c/other').set({ x: 1 });
  await db.runTransaction(async (tx) => {
    runs += 1;
    await tx.get(db.doc('c/a'));
  });
  assert.equal(runs, 1);
});
