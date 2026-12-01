'use strict';

// processBoardWrite: làm sạch ghi bảng vẽ đôi (plan couple-board T12).
const test = require('node:test');
const assert = require('node:assert/strict');
const { processBoardWrite, DELETE, ID_RE, provOf } = require('../../src/board/processBoardWrite');

const NOW = 1_700_000_000_000;
const LIM = { maxElements: 300, maxDocBytes: 300000, ttlMs: 86400000, futureSkewMs: 300000 };
const stroke = (o = {}) => ({ t: 'stroke', by: 'A', at: NOW - 1000, z: 1, c: '#FFFFFF', w: 2, b: 'pen', p: 'AAAA', ...o });
const text = (o = {}) => ({ t: 'text', by: 'A', at: NOW - 1000, z: 1, s: 'hi', x: 10, y: 10, size: 3, c: '#FFFFFF', f: 'hand', ...o });
const icon = (o = {}) => ({ t: 'icon', by: 'A', at: NOW - 1000, z: 1, k: '❤️', x: 10, y: 10, size: 3, r: 0, ...o });

// Mặc định: người gửi 'A' (miễn phí) ghi doc đã được áp dụng nguyên văn (current == after).
// prov mặc định: mọi element trong `before` đã được server xác nhận (dạng sạch); truyền prov: {} để mô phỏng `before` chưa qua làm sạch.
const provFrom = (doc) => Object.fromEntries(Object.entries((doc && doc.elements) || {}).map(([id, e]) => [id, provOf(e)]));
const validFrom = (doc) => ({ frameId: doc && doc.frameId, background: doc && doc.background });
function run({ before = null, after, current, pro = false, limits = LIM, nowMs = NOW, prov, validated }) {
  after = { updatedBy: 'A', ...after };
  return processBoardWrite({ before, after, current: current === undefined ? after : current, senderIsPro: pro, nowMs, limits, prov: prov ?? provFrom(before), validated: validated ?? validFrom(before) });
}
const find = (r, ...path) => r.patch.find((p) => p.path.join('/') === path.join('/'));

test('free sender neon stroke is downgraded to pen with nearest color', () => {
  const r = run({ after: { elements: { s1: stroke({ b: 'neon', c: '#FF0000', w: 5 }) } } });
  const v = find(r, 'elements', 's1').value;
  assert.equal(v.b, 'pen');
  assert.equal(v.c, '#FF5C8A');
  assert.equal(v.w, 4);
  assert.equal(r.pushKind, 'board');
});

test('pro sender is untouched', () => {
  const el = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'A' });
  const r = run({ after: { elements: { s1: el } }, pro: true });
  assert.deepEqual(r.patch, []);
});

test('free sender moving partner pro stroke (p only) is untouched', () => {
  const pro = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B' });
  const r = run({ before: { elements: { s1: pro } }, after: { elements: { s1: { ...pro, p: 'BBBB' } } } });
  assert.deepEqual(r.patch, []);
});

test('free sender moving partner pro text/icon geometry is untouched', () => {
  const t = text({ by: 'B', c: '#FF0000' });
  const i = icon({ by: 'B', k: '💕' });
  const r = run({
    before: { elements: { t1: t, i1: i } },
    after: { elements: { t1: { ...t, x: 99 }, i1: { ...i, y: 77 } } },
  });
  assert.deepEqual(r.patch, []);
});

test('free sender changing partner pro stroke color is downgraded', () => {
  const pro = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B' });
  const r = run({ before: { elements: { s1: pro } }, after: { elements: { s1: { ...pro, c: '#00BFA5' } } } });
  const v = find(r, 'elements', 's1').value;
  assert.equal(v.b, 'pen');
  assert.equal(v.by, 'B');
});

test('pro emoji from a free sender is DELETE, from a pro sender is kept', () => {
  const els = { i1: icon({ k: '💕' }) };
  assert.equal(find(run({ after: { elements: els } }), 'elements', 'i1').value, DELETE);
  assert.deepEqual(run({ after: { elements: els }, pro: true }).patch, []);
});

test('invalid emoji is DELETE even for a pro sender', () => {
  const r = run({ after: { elements: { i1: icon({ k: 'x' }) } }, pro: true });
  assert.equal(find(r, 'elements', 'i1').value, DELETE);
  assert.equal(r.pushKind, 'board'); // push theo sự kiện, không theo kết quả làm sạch
});

test('forged by is restored (new id gets sender, existing keeps before)', () => {
  const r1 = run({ after: { elements: { s1: stroke({ by: 'Z' }) } } });
  assert.equal(find(r1, 'elements', 's1').value.by, 'A');
  const old = stroke({ by: 'B' });
  const r2 = run({ before: { elements: { s1: old } }, after: { elements: { s1: { ...old, by: 'Z', p: 'CCCC' } } } });
  assert.equal(find(r2, 'elements', 's1').value.by, 'B');
});

test('future at is clamped to nowMs', () => {
  const r = run({ after: { elements: { s1: stroke({ at: NOW + 10_000_000 }) } } });
  assert.equal(find(r, 'elements', 's1').value.at, NOW);
  const ok = run({ after: { elements: { s1: stroke({ at: NOW + 1000 }) } } });
  assert.deepEqual(ok.patch, []);
});

test('expired element is DELETE (boundary exactly ttl)', () => {
  const r = run({ after: { elements: { old: stroke({ at: NOW - LIM.ttlMs }), fresh: stroke({ at: NOW - LIM.ttlMs + 1 }) } } });
  assert.equal(find(r, 'elements', 'old').value, DELETE);
  assert.equal(find(r, 'elements', 'fresh'), undefined);
});

test('301 elements: the oldest is DELETE', () => {
  const els = {};
  for (let i = 0; i < 301; i += 1) els[`e${i}`] = stroke({ at: NOW - 5000 + i });
  const r = run({ after: { elements: els } });
  assert.equal(r.patch.length, 1);
  assert.equal(find(r, 'elements', 'e0').value, DELETE);
});

test('pro frame / background from a free sender is reset, unknown reset for all', () => {
  const r = run({ before: { frameId: 'chalk_classic', background: 'black' }, after: { frameId: 'hearts', background: 'navy' } });
  assert.equal(find(r, 'frameId').value, 'chalk_classic');
  assert.equal(find(r, 'background').value, 'black');
  assert.equal(r.pushKind, 'board');
  const p = run({ before: { frameId: 'none' }, after: { frameId: 'hearts', background: 'weird' }, pro: true });
  assert.equal(find(p, 'frameId'), undefined);
  assert.equal(find(p, 'background').value, 'black');
  assert.equal(p.pushKind, 'board');
});

test('free sender editing elements keeps partner pro frame', () => {
  const r = run({
    before: { frameId: 'hearts', elements: {} },
    after: { frameId: 'hearts', elements: { s1: stroke() } },
  });
  assert.deepEqual(r.patch, []);
  assert.equal(r.pushKind, 'board');
});

test('reaction-only change gives pushKind reaction', () => {
  const r = run({ before: { reactions: {} }, after: { reactions: { A: { e: '😍', at: NOW } } } });
  assert.deepEqual(r.patch, []);
  assert.equal(r.pushKind, 'reaction');
});

test('no changes: empty patch, null push', () => {
  const doc = { elements: { s1: stroke() }, frameId: 'none', reactions: { A: { e: '😍', at: NOW } } };
  const r = run({ before: doc, after: doc });
  assert.deepEqual([r.patch, r.pushKind], [[], null]);
});

test('malformed values take defaults or DELETE', () => {
  const r = run({
    after: {
      elements: {
        t1: text({ x: '5', y: 5 }),
        t2: text({ size: NaN, c: { a: 1 }, f: 'comic', x: 5000.4, y: -9, z: 'q', s: 'a'.repeat(200) }),
        s1: stroke({ w: 'x', b: 'laser', c: 'red', p: '' }),
        s2: stroke({ w: 'x', b: 'laser', c: 'red' }),
        u1: { t: 'zzz' },
      },
    },
  });
  assert.equal(find(r, 'elements', 't1').value, DELETE);
  assert.equal(find(r, 'elements', 's1').value, DELETE);
  assert.equal(find(r, 'elements', 'u1').value, DELETE);
  const t2 = find(r, 'elements', 't2').value;
  assert.deepEqual([t2.size, t2.c, t2.f, t2.x, t2.y, t2.z, t2.s.length], [3, '#FFFFFF', 'hand', 1023, 0, 0, 120]);
  const s2 = find(r, 'elements', 's2').value;
  assert.deepEqual([s2.w, s2.b, s2.c], [2, 'pen', '#FFFFFF']);
});

test('extra fields (foo, html) are stripped from an element', () => {
  const r = run({ after: { elements: { s1: { ...stroke(), foo: 1, html: '<b>' }, i1: { ...icon(), foo: 1 } } } });
  assert.deepEqual(Object.keys(find(r, 'elements', 's1').value).sort(), ['at', 'b', 'by', 'c', 'p', 't', 'w', 'z']);
  assert.equal('foo' in find(r, 'elements', 'i1').value, false);
});

test('oversized or extra-field reaction is rebuilt as {e, at}', () => {
  const r = run({ after: { reactions: { A: { e: '😍', at: NOW, junk: 'x'.repeat(1000) } } } });
  assert.deepEqual(find(r, 'reactions', 'A').value, { e: '😍', at: NOW });
  assert.equal(r.pushKind, 'reaction');
  const bad = run({ after: { reactions: { A: { e: 'nope', at: NOW } } } });
  assert.equal(find(bad, 'reactions', 'A').value, DELETE);
  assert.equal(bad.pushKind, null); // emoji sai: không push
});

test('edit of an existing element keeps the original at', () => {
  const old = stroke({ at: NOW - 5000 });
  const r = run({ before: { elements: { s1: old } }, after: { elements: { s1: { ...old, at: NOW, p: 'DDDD' } } } });
  assert.equal(find(r, 'elements', 's1').value.at, NOW - 5000);
});

test('future reaction at is clamped to nowMs', () => {
  const r = run({ after: { reactions: { A: { e: '😍', at: NOW + 99_000_000 } } } });
  assert.equal(find(r, 'reactions', 'A').value.at, NOW);
});

test('ids a.b and a 25-char id are DELETE with segmented path', () => {
  const long = 'x'.repeat(25);
  const r = run({ after: { elements: { 'a.b': stroke(), [long]: stroke(), ok_1: stroke() } } });
  const p = find(r, 'elements', 'a.b');
  assert.deepEqual(p.path, ['elements', 'a.b']);
  assert.equal(p.value, DELETE);
  assert.equal(find(r, 'elements', long).value, DELETE);
  assert.equal(find(r, 'elements', 'ok_1'), undefined);
  assert.ok(ID_RE.test('a-B_9') && !ID_RE.test('a.b') && !ID_RE.test(long) && !ID_RE.test(''));
});

test('ids in current that were never in the event are still DELETE', () => {
  const doc = { elements: { 'a.b': stroke() } };
  const r = run({ before: doc, after: doc });
  assert.equal(find(r, 'elements', 'a.b').value, DELETE);
});

test('newer-edit skip: current differs from after gives no entry', () => {
  const after = { elements: { s1: stroke({ b: 'neon' }) } };
  const current = { updatedBy: 'B', elements: { s1: stroke({ b: 'neon', p: 'NEWER' }) } };
  const r = run({ after, current });
  assert.equal(find(r, 'elements', 's1'), undefined);
  assert.equal(r.pushKind, 'board');
});

test('current null gives empty patch', () => {
  const r = processBoardWrite({ before: null, after: { updatedBy: 'A', elements: { s1: stroke() } }, current: null, senderIsPro: false, nowMs: NOW, limits: LIM });
  assert.deepEqual([r.patch, r.pushKind], [[], 'board']);
});

function apply(doc, patch) {
  const out = JSON.parse(JSON.stringify(doc));
  for (const { path, value } of patch) {
    const parent = path.length === 2 ? out[path[0]] : out;
    const key = path[path.length - 1];
    if (value === DELETE) delete parent[key]; else parent[key] = value;
  }
  return out;
}

test('idempotent: re-running on the patched doc yields an empty patch', () => {
  const after = {
    updatedBy: 'A',
    frameId: 'hearts',
    elements: { s1: stroke({ b: 'neon', c: '#FF0000' }), 'a.b': stroke(), i1: icon({ k: '💕' }) },
    reactions: { A: { e: '😍', at: NOW + 99_000_000, x: 1 } },
  };
  const r1 = run({ before: { frameId: 'none' }, after });
  assert.ok(r1.patch.length > 0);
  const patched = apply(after, r1.patch);
  const r2 = processBoardWrite({ before: { frameId: 'none' }, after, current: patched, senderIsPro: false, nowMs: NOW, limits: LIM, prov: r1.prov });
  assert.deepEqual(r2.patch, []);
});

test('whole-doc size over maxDocBytes (reactions/frame) trims the oldest element', () => {
  const els = {};
  for (let i = 0; i < 5; i += 1) els[`e${i}`] = stroke({ p: 'A'.repeat(1000), at: NOW - 5000 + i });
  const after = { elements: els, reactions: { B: { e: '😍', at: NOW } }, frameId: 'none' };
  const sized = Buffer.byteLength(JSON.stringify({ updatedBy: 'A', ...after }));
  const elementsOnly = Buffer.byteLength(JSON.stringify(els));
  const limits = { ...LIM, maxDocBytes: sized - 1 };
  assert.ok(elementsOnly < limits.maxDocBytes);
  const r = run({ after, limits });
  assert.equal(r.patch.length, 1);
  assert.equal(find(r, 'elements', 'e0').value, DELETE);
});

test('expired reaction is DELETE', () => {
  const r = run({ before: {}, after: { reactions: { B: { e: '😍', at: NOW - LIM.ttlMs } } } });
  assert.equal(find(r, 'reactions', 'B').value, DELETE);
});

// ---- Codex review: nguồn gốc do server xác nhận, predecessor null, push theo sự kiện ----
test('forged before: unvalidated pro element from a free sender is downgraded and by is reset', () => {
  // Sự kiện 1 bị bỏ qua (stale); sự kiện 2 thấy `before` là element Pro chưa làm sạch, có by giả. prov rỗng => element mới.
  const forged = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 3_600_000 }); // cũ hơn deferProvMs: không chờ
  const r = run({ before: { elements: { s1: forged } }, after: { elements: { s1: { ...forged, p: 'MOVE' } } }, prov: {} });
  const v = find(r, 'elements', 's1').value;
  assert.equal(v.b, 'pen');
  assert.equal(v.by, 'A');
  assert.equal(r.prov.s1.by, 'A');
  assert.equal(r.prov.s1.pro, provOf(v).pro);
});

test('validated provenance keeps pro geometry edit and original by/at; prov is returned', () => {
  const pro = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 5000 });
  const r = run({ before: { elements: { s1: pro } }, after: { elements: { s1: { ...pro, by: 'Z', at: NOW, p: 'MOVE' } } } });
  const v = find(r, 'elements', 's1').value;
  assert.deepEqual([v.b, v.by, v.at], ['neon', 'B', NOW - 5000]);
  assert.deepEqual(r.prov.s1, provOf(pro, NOW));
});

test('prov entries of deleted or event-removed elements are pruned', () => {
  const a = stroke({ by: 'B' });
  const r = run({
    before: { elements: { s1: a, s2: stroke({ by: 'B' }) } },
    after: { elements: { s2: stroke({ by: 'B' }) } },
    current: { updatedBy: 'A', elements: { s2: stroke({ by: 'B' }) } },
  });
  assert.deepEqual(Object.keys(r.prov), ['s2']);
});

test('null / non-object predecessor does not throw and is treated as new', () => {
  for (const bad of [null, 5, 'x', [1]]) {
    const after = { elements: { s1: stroke({ b: 'neon', by: 'Z' }) } };
    const r = run({ before: { elements: { s1: bad } }, after, prov: { s1: provOf(stroke({ b: 'neon' })) } });
    const v = find(r, 'elements', 's1').value;
    assert.deepEqual([v.b, v.by], ['pen', 'A']);
  }
  const r = run({ before: { elements: null, reactions: 7 }, after: { elements: { s1: stroke() } } });
  assert.deepEqual(r.patch, []);
});

test('delete-only edit still yields pushKind board; before == after yields null', () => {
  const doc = { elements: { s1: stroke(), s2: stroke() } };
  const r = run({ before: doc, after: { elements: { s1: doc.elements.s1 } } });
  assert.equal(r.pushKind, 'board');
  assert.equal(run({ before: doc, after: doc }).pushKind, null);
});

test('pushKind comes from the event even when current already differs (retry after sanitize)', () => {
  const bad = stroke({ b: 'neon' });
  const sanitized = { updatedBy: 'server', elements: { s1: { ...bad, b: 'pen' } } };
  const r = run({ before: { elements: {} }, after: { elements: { s1: bad } }, current: sanitized });
  assert.deepEqual(r.patch, []);
  assert.equal(r.pushKind, 'board');
  const re = run({ before: { reactions: {} }, after: { reactions: { A: { e: '😍', at: NOW } } }, current: { updatedBy: 'server', reactions: { A: { e: '😍', at: NOW } } } });
  assert.equal(re.pushKind, 'reaction');
});

test('forged before frame/background: a pro value is kept only if the server-validated value equals it', () => {
  // before.frameId/background is the unsanitized doc (the previous event was skipped as stale): never trusted.
  const after = { frameId: 'hearts', background: 'navy', elements: { s1: stroke() } };
  const forged = run({ before: { frameId: 'none', background: 'black' }, after, validated: {} });
  assert.equal(find(forged, 'frameId').value, 'chalk_classic');
  assert.equal(find(forged, 'background').value, 'black');
  assert.deepEqual(forged.validated, { frameId: 'chalk_classic', background: 'black' });
  const ok = run({ before: { frameId: 'x', background: 'x' }, after, validated: { frameId: 'hearts', background: 'navy' } });
  assert.equal(find(ok, 'frameId'), undefined);
  assert.equal(find(ok, 'background'), undefined);
  assert.deepEqual(ok.validated, { frameId: 'hearts', background: 'navy' });
});

test('pro sender frame is recorded as validated; stale frame keeps the old validated value', () => {
  const p = run({ before: {}, after: { frameId: 'hearts' }, pro: true, validated: {} });
  assert.equal(p.validated.frameId, 'hearts');
  const stale = run({ after: { frameId: 'none' }, current: { updatedBy: 'B', frameId: 'hearts' }, validated: { frameId: 'hearts' } });
  assert.equal(stale.validated.frameId, 'hearts');
});

// ---- Bug B: sự kiện xoá đến muộn không được xoá nguồn gốc của element tạo lại ----
test('delayed delete event fails closed: prov is dropped even for a recreated validated element (indistinguishable by server time from a forged recreation)', () => {
  const neon = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 3_600_000 });
  // element đã được tạo lại + xác nhận: prov có sẵn; current có element đó
  const prov = { s1: provOf(neon, NOW - 1000) };
  const del = processBoardWrite({
    before: { elements: { s1: neon } }, after: { updatedBy: 'B', elements: {} }, current: { updatedBy: 'server', elements: { s1: neon } },
    senderIsPro: true, nowMs: NOW, limits: LIM, prov,
  });
  assert.equal(del.prov.s1, undefined);
  const moved = { ...neon, p: 'MOVE' };
  const edit = processBoardWrite({
    before: { elements: { s1: neon } }, after: { updatedBy: 'A', elements: { s1: moved } }, current: { updatedBy: 'A', elements: { s1: moved } },
    senderIsPro: false, nowMs: NOW, limits: LIM, prov: del.prov,
  });
  assert.equal(edit.prov.s1.by, 'A');
  assert.equal(find(edit, 'elements', 's1').value.b, 'pen');
});

test('F2: forged recreation with identical by/at/pro attrs does not keep the old prov (legacy prov without t, or t older than tomb)', () => {
  const neonA = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'A', at: NOW - 3_600_000 });
  const forged = { ...neonA, p: 'FORGED' };
  for (const prov of [provOf(neonA), provOf(neonA, NOW - 1000)]) {
    const del = call({ before: { elements: { s1: neonA } }, after: { updatedBy: 'A', elements: {} }, current: { updatedBy: 'B', elements: { s1: forged } }, senderIsPro: true, prov: { s1: prov } });
    assert.equal(del.prov.s1, undefined);
    const doc = { updatedBy: 'B', elements: { s1: { ...forged, p: 'MOVE' } } };
    const e = call({ before: { elements: { s1: forged } }, after: doc, current: doc, prov: del.prov, tomb: del.tomb });
    assert.equal(find(e, 'elements', 's1').value.b, 'pen');
    assert.equal(find(e, 'elements', 's1').value.by, 'B');
  }
});

test('F2: prov recorded after the tomb (prov.t > tomb) is kept', () => {
  const el = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 1000 });
  const doc = { updatedBy: 'B', elements: { s1: el } };
  const r = call({ before: doc, after: doc, current: doc, senderIsPro: true, prov: { s1: provOf(el, NOW - 10) }, tomb: { s1: NOW - 500 } });
  assert.equal(r.prov.s1.by, 'B');
});

// ---- Bug C: đua giữa trigger tạo và trigger sửa ----
test('creation/edit race: edit defers, skipped creation records pro prov, retried edit keeps brush and author', () => {
  const created = { updatedBy: 'B', elements: { s1: stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 1000 }) } };
  const edited = { updatedBy: 'A', elements: { s1: { ...created.elements.s1, p: 'MOVE' } } };
  const call = (before, after, pro, prov) => processBoardWrite({ before, after, current: edited, senderIsPro: pro, nowMs: NOW, limits: LIM, prov });
  const e1 = call(created, edited, false, {});
  assert.equal(e1.defer, true);
  assert.deepEqual(e1.patch, []);
  assert.deepEqual(e1.prov, {});
  const c1 = call({ updatedBy: 'x', elements: {} }, created, true, e1.prov);
  assert.deepEqual(c1.patch, []);
  assert.equal(c1.prov.s1.by, 'B');
  assert.equal(c1.prov.s1.pro, provOf(created.elements.s1).pro);
  const e2 = call(created, edited, false, c1.prov);
  assert.equal(e2.defer, undefined);
  assert.deepEqual(e2.patch, []);
  assert.equal(e2.prov.s1.by, 'B');
  assert.equal(e2.prov.s1.pro, provOf(created.elements.s1).pro);
});

test('skipped creation does not overwrite existing valid prov or record for a deleted element', () => {
  const el = stroke({ by: 'B' });
  const have = { s1: { by: 'Q', at: 1, pro: '[]' } };
  const r = processBoardWrite({
    before: {}, after: { updatedBy: 'B', elements: { s1: el, s2: el } },
    current: { updatedBy: 'A', elements: { s1: { ...el, p: 'MOVE' } } }, senderIsPro: false, nowMs: NOW, limits: LIM, prov: have,
  });
  assert.deepEqual(r.prov, { s1: have.s1 });
});

test('legacy element without prov (older than deferProvMs) is still processed as new', () => {
  const old = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 10 * 60_000 });
  const r = run({ before: { elements: { s1: old } }, after: { elements: { s1: { ...old, p: 'MOVE' } } }, prov: {} });
  assert.equal(r.defer, undefined);
  assert.equal(find(r, 'elements', 's1').value.b, 'pen');
  assert.equal(find(r, 'elements', 's1').value.by, 'A');
});

// ---- tomb / rejected / pending (meta do server giữ) ----
const DAY_MS = 86400000;
const call = (o) => processBoardWrite({ limits: LIM, nowMs: NOW, senderIsPro: false, validated: {}, ...o });

test('skipped creation does not record prov for an id in tomb', () => {
  const created = { updatedBy: 'A', elements: { s1: stroke({ b: 'neon', c: '#FF0000', w: 5 }) } };
  const current = { updatedBy: 'B', elements: { s1: { ...created.elements.s1, p: 'MOVE' } } };
  const r = call({ before: { elements: {} }, after: created, current, senderIsPro: true, prov: {}, tomb: { s1: NOW - 1000 } });
  assert.deepEqual(r.prov, {});
  assert.deepEqual(r.tomb, { s1: NOW - 1000 });
});

test('processed delete event writes tomb; processed creation clears it and records prov', () => {
  const del = call({ before: { elements: { s1: stroke() } }, after: { updatedBy: 'A', elements: {} }, current: { updatedBy: 'A', elements: {} }, prov: {} });
  assert.ok(typeof del.tomb.s1 === 'number');
  const after = { updatedBy: 'A', elements: { s1: stroke() } };
  const r = call({ before: { elements: {} }, after, current: after, prov: {}, tomb: del.tomb });
  assert.deepEqual(r.tomb, {});
  assert.equal(r.prov.s1.by, 'A');
});

test('server-side deletes (expiry) land in tomb', () => {
  const old = stroke({ at: NOW - 2 * DAY_MS });
  const after = { updatedBy: 'A', elements: { s1: old, s2: stroke() } };
  const r = call({ before: after, after, current: after, prov: provFrom(after) });
  assert.deepEqual(Object.keys(r.tomb), ['s1']);
});

test('skipped creation that rebuilds to DELETE records rejected; the next edit is processed as new without deferring', () => {
  const created = icon({ k: '💕', at: NOW - 1000 });
  const edited = { updatedBy: 'A', elements: { i1: { ...created, x: 50 } } };
  const c = call({ before: { elements: {} }, after: { updatedBy: 'A', elements: { i1: created } }, current: edited, prov: {} });
  assert.deepEqual(Object.keys(c.rejected), ['i1']);
  const e = call({ before: { updatedBy: 'A', elements: { i1: created } }, after: edited, current: edited, prov: c.prov, rejected: c.rejected });
  assert.equal(e.defer, undefined);
  assert.equal(find(e, 'elements', 'i1').value, DELETE);
  assert.deepEqual(e.rejected, {});
});

test('defer window runs on server time: refreshed client at cannot renew it', () => {
  const el = (at) => stroke({ at, b: 'neon', c: '#FF0000', w: 5, by: 'B' });
  const mk = (nowMs, pending) => {
    const before = { updatedBy: 'B', elements: { s1: el(nowMs - 10) } };
    const after = { updatedBy: 'A', elements: { s1: { ...el(nowMs - 10), p: 'MOVE' } } };
    return call({ before, after, current: after, nowMs, prov: {}, pending });
  };
  const d1 = mk(NOW);
  assert.equal(d1.defer, true);
  assert.deepEqual(d1.pending, { s1: NOW });
  const d2 = mk(NOW + 240000, d1.pending);
  assert.equal(d2.defer, true);
  assert.deepEqual(d2.pending, { s1: NOW });
  const r = mk(NOW + 301000, d1.pending);
  assert.equal(r.defer, undefined);
  assert.equal(r.prov.s1.by, 'A');
  assert.deepEqual(r.pending, {});
  assert.equal(find(r, 'elements', 's1').value.b, 'pen');
});

test('tomb, pending and rejected older than ttlMs are pruned', () => {
  const els = { s1: stroke(), s2: stroke(), s3: stroke() };
  const doc = { updatedBy: 'A', elements: els };
  const r = call({
    before: doc, after: doc, current: doc, prov: provFrom(doc),
    tomb: { g1: NOW - DAY_MS - 1, g2: NOW - 1000 },
    pending: { s1: NOW - DAY_MS - 1, s2: NOW - 1000 },
    rejected: { s3: NOW - DAY_MS - 1 },
  });
  assert.deepEqual(r.tomb, { g2: NOW - 1000 });
  assert.deepEqual(r.rejected, {});
});

// ---- F2: element tạo lại không được thừa hưởng prov của lần tạo trước ----
test('F2: late delete event drops stale prov; recreated free element with pro attrs is sanitized on edit as new (by=B)', () => {
  const neonA = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'A', at: NOW - 3_600_000 });
  const recreated = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 600_000 });
  const del = call({
    before: { elements: { s1: neonA } }, after: { updatedBy: 'A', elements: {} }, current: { updatedBy: 'B', elements: { s1: recreated } },
    senderIsPro: true, prov: { s1: provOf(neonA) },
  });
  assert.ok(typeof del.tomb.s1 === 'number');
  assert.equal(del.prov.s1, undefined);
  const moved = { ...recreated, p: 'MOVE' };
  const doc = { updatedBy: 'B', elements: { s1: moved } };
  const edit = call({ before: { elements: { s1: recreated } }, after: doc, current: doc, prov: del.prov, tomb: del.tomb });
  assert.equal(find(edit, 'elements', 's1').value.b, 'pen');
  assert.equal(find(edit, 'elements', 's1').value.by, 'B');
  assert.equal(edit.prov.s1.by, 'B');
});

test('F2: stale prov (by another author) is not retained while an id sits in tomb', () => {
  const neonA = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'A', at: NOW - 3_600_000 });
  const recreated = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 600_000 });
  const doc = { updatedBy: 'A', elements: { s1: recreated } };
  const r = call({ before: doc, after: doc, current: doc, prov: { s1: provOf(neonA) }, tomb: { s1: NOW - 1000 } });
  assert.equal(r.prov.s1, undefined);
});

test('F2: delete event before recreate: recreated pro element of a free sender is downgraded and edits keep by=B', () => {
  const neonA = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'A', at: NOW - 3_600_000 });
  const del = call({
    before: { elements: { s1: neonA } }, after: { updatedBy: 'A', elements: {} }, current: { updatedBy: 'A', elements: {} },
    senderIsPro: true, prov: { s1: provOf(neonA) },
  });
  assert.equal(del.prov.s1, undefined);
  const recreated = stroke({ b: 'neon', c: '#FF0000', w: 5, by: 'B', at: NOW - 600_000 });
  const doc = { updatedBy: 'B', elements: { s1: recreated } };
  const c = call({ before: { elements: {} }, after: doc, current: doc, prov: del.prov, tomb: del.tomb });
  assert.equal(find(c, 'elements', 's1').value.b, 'pen');
  assert.equal(c.prov.s1.by, 'B');
  assert.deepEqual(c.tomb, {});
  const clean = find(c, 'elements', 's1').value;
  const moved = { updatedBy: 'B', elements: { s1: { ...clean, p: 'MOVE' } } };
  const e = call({ before: { elements: { s1: clean } }, after: moved, current: moved, prov: c.prov, tomb: c.tomb });
  assert.equal(e.prov.s1.by, 'B');
  assert.equal(find(e, 'elements', 's1'), undefined);
});

// ---- F3: frame/background chỉ được xác nhận khi chính sự kiện này đổi trường ----
test('F3: unrelated reaction by a pro partner does not validate a free partner pro frame', () => {
  const before = { frameId: 'hearts', background: 'navy', elements: {}, reactions: {} };
  const after = { updatedBy: 'B', frameId: 'hearts', background: 'navy', elements: {}, reactions: { B: { e: '😍', at: NOW } } };
  const r = call({ before, after, current: after, senderIsPro: true, prov: {} });
  assert.equal(r.validated.frameId, undefined);
  assert.equal(r.validated.background, undefined);
  assert.equal(find(r, 'frameId'), undefined);
});

test('F3: unrelated reaction by a free partner does not reset a pro partner new frame', () => {
  const before = { frameId: 'hearts', background: 'navy', elements: {}, reactions: {} };
  const after = { updatedBy: 'A', frameId: 'hearts', background: 'navy', elements: {}, reactions: { A: { e: '😍', at: NOW } } };
  const r = call({ before, after, current: after, senderIsPro: false, prov: {} });
  assert.equal(find(r, 'frameId'), undefined);
  assert.equal(find(r, 'background'), undefined);
  assert.deepEqual(r.validated, {});
});

// ---- F8: trần kích thước tính trên bản chiếu đã xác nhận ----
test('F8: oversized pending partner reaction does not evict valid drawings', () => {
  const els = {};
  for (let i = 0; i < 3; i += 1) els[`e${i}`] = stroke({ p: 'A'.repeat(1000), at: NOW - 5000 + i });
  const clean = { updatedBy: 'A', elements: els, reactions: { B: { e: '😍', at: NOW } } };
  const limits = { ...LIM, maxDocBytes: Buffer.byteLength(JSON.stringify(clean)) + 50 };
  const after = { ...clean, reactions: { B: { e: '😍', at: NOW, junk: 'x'.repeat(5000) } } };
  const r = call({ before: after, after, current: after, limits, prov: provFrom(after) });
  assert.equal(r.patch.filter((p) => p.path[0] === 'elements').length, 0);
});

test('F8: null element in current does not throw while enforcing the element cap', () => {
  const els = { n1: null };
  for (let i = 0; i < 3; i += 1) els[`e${i}`] = stroke({ at: NOW - 5000 + i });
  const doc = { updatedBy: 'A', elements: els };
  let r;
  assert.doesNotThrow(() => { r = call({ before: doc, after: doc, current: doc, limits: { ...LIM, maxElements: 2 }, prov: {} }); });
  assert.ok(r.patch.some((p) => p.value === DELETE && p.path[1] === 'e0'));
});

// ---- F9: tomb có trần ----
test('F9: tomb is capped to the newest 1000 entries', () => {
  const tomb = {};
  for (let i = 0; i < 1100; i += 1) tomb[`g${i}`] = NOW - 100_000 + i;
  const doc = { updatedBy: 'A', elements: {} };
  const r = call({ before: doc, after: doc, current: doc, prov: {}, tomb });
  assert.equal(Object.keys(r.tomb).length, 1000);
  assert.equal(r.tomb.g0, undefined);
  assert.equal(r.tomb.g99, undefined);
  assert.equal(r.tomb.g100, NOW - 100_000 + 100);
  assert.equal(r.tomb.g1099, NOW - 100_000 + 1099);
});
