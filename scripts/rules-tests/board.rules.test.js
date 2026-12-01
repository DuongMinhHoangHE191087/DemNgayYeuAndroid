const fs = require('fs');
const path = require('path');
const os = require('os');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require('@firebase/rules-unit-testing');
const { serverTimestamp } = require('firebase/firestore');
const compat = require('firebase/compat/app');
require('firebase/compat/firestore');

// RULES_PATH lets a mutation check point at a scratch copy of the rules; default is the real file.
const RULES_PATH = process.env.RULES_PATH || path.resolve(__dirname, '../../firestore.rules');

describe('board + pushTokens rules', function () {
  this.timeout(20000);
  let testEnv;

  const A = 'uid_a';
  const B = 'uid_b';
  const OTHER = 'uid_other';
  const REL = 'rel_1';

  const db = (uid) => testEnv.authenticatedContext(uid).firestore();
  const board = (uid, id = 'current') => db(uid).collection('relationships').doc(REL).collection('board').doc(id);
  const seedDoc = (docPath, data) =>
    testEnv.withSecurityRulesDisabled((ctx) => ctx.firestore().doc(docPath).set(data));
  const seedRel = (data = {}) =>
    seedDoc(`relationships/${REL}`, {
      partnerAId: A, partnerBId: B, user1: A, user2: B, user1Uid: A, user2Uid: B, status: 'ACTIVE', ...data,
    });
  const el = { t: 'text', x: 1, y: 2 };
  const doc = (uid, extra = {}) => ({
    schema: 1, updatedBy: uid, updatedAt: serverTimestamp(), elements: { a: el }, ...extra,
  });
  const seedBoard = (data = {}) =>
    seedDoc(`relationships/${REL}/board/current`, {
      schema: 1, rev: 1, updatedBy: A, updatedAt: new Date(), elements: { a: el }, reactions: {}, ...data,
    });

  before(async () => {
    testEnv = await initializeTestEnvironment({
      projectId: 'inlove-board-rules-test',
      firestore: { rules: fs.readFileSync(RULES_PATH, 'utf8') },
    });
  });
  after(async () => { await testEnv.cleanup(); });
  beforeEach(async () => {
    await testEnv.clearFirestore();
    await seedRel();
  });

  describe('board create', () => {
    it('1. member creates current', async () => {
      await assertSucceeds(board(A).set(doc(A)));
      await assertSucceeds(board(B).set(doc(B)));
    });
    it('2. docId other than current is denied', async () => {
      await assertFails(board(A, 'x').set(doc(A)));
    });
    it('3. non-member get/set denied', async () => {
      await seedBoard();
      await assertFails(board(OTHER).get());
      await assertFails(board(OTHER).set(doc(OTHER)));
    });
    it('4. updatedBy = partner denied', async () => {
      await assertFails(board(A).set(doc(B)));
    });
    it('5. extra key denied', async () => {
      await assertFails(board(A).set(doc(A, { foo: 1 })));
    });
    it('6. 301 elements denied, 300 allowed', async () => {
      const mk = (n) => Object.fromEntries(Array.from({ length: n }, (_, i) => [`e${i}`, el]));
      await assertFails(board(A).set(doc(A, { elements: mk(301) })));
      await assertSucceeds(board(A).set(doc(A, { elements: mk(300) })));
    });
  });

  describe('board update, reactions, delete, list', () => {
    beforeEach(() => seedBoard());
    it('7. own reaction allowed, partner reaction denied', async () => {
      await assertSucceeds(board(A).set(doc(A, { rev: 2, reactions: { [A]: 'heart' } })));
      await assertFails(board(A).set(doc(A, { rev: 2, reactions: { [B]: 'heart' } })));
    });
    it('8. delete denied', async () => {
      await assertFails(board(A).delete());
    });
    it('9. list denied', async () => {
      await assertFails(db(A).collection('relationships').doc(REL).collection('board').get());
    });
    it('10. TERMINATED relationship: get denied', async () => {
      await assertSucceeds(board(A).get());
      await seedRel({ status: 'TERMINATED' });
      await assertFails(board(A).get());
    });
    it('13. merge-style update with rev increment allowed', async () => {
      await assertSucceeds(board(B).set(
        { elements: { b: el }, updatedBy: B, updatedAt: serverTimestamp(), rev: 2 },
        { merge: true },
      ));
    });
    it('14. element id check (A37)', async () => {
      const fp = (id) => new compat.firestore.FieldPath('elements', id);
      const put = (id) => board(A).update(fp(id), el, 'updatedBy', A, 'updatedAt', serverTimestamp());
      await assertFails(put('a.b'));
      await assertFails(put('x'.repeat(25)));
      await assertSucceeds(put('Ab_9-x'));
    });
  });

  describe('boardKeepsakes', () => {
    beforeEach(() => seedDoc(`relationships/${REL}/boardKeepsakes/k1`, { url: 'u' }));
    const ks = (uid) => db(uid).collection('relationships').doc(REL).collection('boardKeepsakes').doc('k1');
    it('11. member get allowed, write denied, non-member get denied', async () => {
      await assertSucceeds(ks(A).get());
      await assertFails(ks(A).set({ url: 'v' }));
      await assertFails(ks(OTHER).get());
    });
  });

  describe('pushTokens', () => {
    const tok = (uid, owner = uid) => db(uid).collection('users').doc(owner).collection('pushTokens').doc('t1');
    const valid = (extra = {}) => ({ token: 'abc', platform: 'android', updatedAt: serverTimestamp(), ...extra });
    it('12. owner valid allowed; bad platform, other user get, missing key denied', async () => {
      await assertSucceeds(tok(A).set(valid()));
      await assertFails(tok(A).set(valid({ platform: 'web' })));
      await assertFails(tok(B, A).get());
      await assertFails(tok(A).set({ token: 'abc', platform: 'ios' }));
    });
  });

  describe('mutation check', () => {
    it('15. a broad {document=**} grant makes the non-member get succeed', async () => {
      const src = fs.readFileSync(RULES_PATH, 'utf8');
      const mutated = src.replace(
        'match /databases/{database}/documents {',
        'match /databases/{database}/documents {\n match /{document=**} { allow read, write: if true; }',
      );
      if (mutated === src) throw new Error('mutation anchor not found');
      const tmp = path.join(os.tmpdir(), `board-mutant-${process.pid}.rules`);
      fs.writeFileSync(tmp, mutated);
      const env2 = await initializeTestEnvironment({
        projectId: 'inlove-board-rules-mutant',
        firestore: { rules: fs.readFileSync(tmp, 'utf8') },
      });
      try {
        await env2.withSecurityRulesDisabled((ctx) =>
          ctx.firestore().doc(`relationships/${REL}/board/current`).set({ schema: 1 }));
        await assertSucceeds(
          env2.authenticatedContext(OTHER).firestore().doc(`relationships/${REL}/board/current`).get());
      } finally {
        await env2.cleanup();
        fs.rmSync(tmp, { force: true });
      }
    });
  });
});
