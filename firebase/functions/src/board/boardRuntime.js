'use strict';

// Phần chạy của bảng vẽ đôi (T15): ghi vào Firestore qua transaction, dọn hết hạn, lưu keepsake, gửi push.
// Không import firebase-admin: FieldPath / FieldValue / db / messaging đều được truyền vào để test bằng đồ giả.
const { DELETE, ID_RE, processBoardWrite, pruneAged, stable } = require('./processBoardWrite');
const { memberUids, isActiveMember, sweepPatch, buildKeepsake } = require('./boardMaintenance');

const BAD_TOKEN_CODES = new Set(['messaging/registration-token-not-registered', 'messaging/invalid-registration-token']);

// Mảng đối số xen kẽ cho `update`: luôn dùng FieldPath (id là dữ liệu, không phải đường dẫn chấm), kèm dấu 'server' chống vòng lặp trigger.
function toAdminUpdateArgs(patch, FieldPath, FieldValue) {
  const args = [];
  for (const { path, value } of patch) args.push(new FieldPath(...path), value === DELETE ? FieldValue.delete() : value);
  args.push('updatedBy', 'server', 'updatedAt', FieldValue.serverTimestamp());
  return args;
}

// Nguồn gốc element (server-only): doc board/meta = { prov: { id: {by, at, pro} } }. Rules không cho client đọc/ghi doc này.
const metaRefOf = (db, ref) => db.doc(ref.path.replace(/\/[^/]+$/, '/meta'));

// Bỏ tomb/pending/rejected rỗng để meta không đổi hình khi chưa dùng tới.
const compactMeta = (m) => Object.fromEntries(Object.entries(m).filter(([k, v]) => !(['tomb', 'pending', 'rejected'].includes(k) && Object.keys(v || {}).length === 0)));

// Một transaction trên `ref`: đọc lại doc + meta, tính patch từ doc đó, chỉ ghi khi có thay đổi. Firestore chạy lại callback khi tranh chấp.
// compute(current, meta) -> { patch, extra, meta? }; meta = { prov, frameId, background }; meta mới khác cũ thì ghi lại board/meta.
async function patchInTx({ db, FieldPath, FieldValue, ref, compute }) {
  const metaRef = metaRefOf(db, ref);
  let result;
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const metaSnap = await tx.get(metaRef);
    const metaIn = { prov: {}, ...(metaSnap.exists ? metaSnap.data() : {}) };
    const { patch, extra, meta } = compute(snap.exists ? snap.data() : null, metaIn);
    result = extra;
    if (patch.length > 0) tx.update(ref, ...toAdminUpdateArgs(patch, FieldPath, FieldValue));
    if (meta !== undefined && stable(meta) !== stable(metaIn)) tx.set(metaRef, meta);
  });
  return result;
}

async function handleBoardWrite({ db, FieldPath, FieldValue, relId, before, after, senderIsPro, nowMs, limits }) {
  const ref = db.doc(`relationships/${relId}/board/current`);
  const out = await patchInTx({
    db, FieldPath, FieldValue, ref,
    compute: (current, meta) => {
      const r = processBoardWrite({ before, after, current, senderIsPro, nowMs, limits, prov: meta.prov, validated: { frameId: meta.frameId, background: meta.background }, tomb: meta.tomb, rejected: meta.rejected, pending: meta.pending });
      const out = compactMeta({ prov: r.prov, ...Object.fromEntries(Object.entries(r.validated).filter(([, v]) => v !== undefined)), tomb: r.tomb, rejected: r.rejected, pending: r.pending });
      // Defer: không vá board, chỉ ghi `pending` (giờ server) rồi ném lỗi sau transaction để trigger chạy lại.
      if (r.defer) return { patch: [], extra: { defer: true }, meta: out };
      return { patch: r.patch, extra: { pushKind: r.pushKind }, meta: out };
    },
  });
  // Sửa element vừa tạo mà trigger tạo chưa ghi nguồn gốc: onBoardWritten có retry:true nên ném lỗi để chạy lại sau.
  if (out.defer) throw new Error('board provenance pending');
  return { pushKind: out.pushKind ?? null };
}

// Sau khi vá: chỉ giữ nguồn gốc của element còn tồn tại; id bị server xoá vào `tomb`; pending/rejected của id không còn bị bỏ; mục quá ttlMs bị cắt.
function tidyMeta(current, patch, meta, nowMs, ttlMs) {
  const has = (o, k) => Object.prototype.hasOwnProperty.call(o, k);
  const gone = new Set(patch.filter((p) => p.value === DELETE && p.path[0] === 'elements').map((p) => p.path[1]));
  const els = (current && current.elements) || {};
  const alive = (id) => has(els, id) && !gone.has(id);
  const keepAlive = (m) => Object.fromEntries(Object.entries(m || {}).filter(([id]) => alive(id)));
  const tomb = { ...meta.tomb, ...Object.fromEntries([...gone].filter((id) => has(els, id) && ID_RE.test(id)).map((id) => [id, nowMs])) };
  return compactMeta({
    ...meta,
    prov: keepAlive(meta.prov),
    tomb: pruneAged(tomb, nowMs, ttlMs),
    rejected: pruneAged(keepAlive(meta.rejected), nowMs, ttlMs),
    pending: pruneAged(keepAlive(meta.pending), nowMs, ttlMs),
  });
}

async function sweepDoc({ db, FieldPath, FieldValue, ref, nowMs, ttlMs }) {
  await patchInTx({
    db, FieldPath, FieldValue, ref,
    compute: (current, meta) => {
      const patch = current ? sweepPatch(current, nowMs, ttlMs) : [];
      return { patch, meta: tidyMeta(current, patch, meta, nowMs, ttlMs) };
    },
  });
}

// Lưu keepsake: đọc relationship + board/current + board/meta và tạo keepsake trong CÙNG một transaction,
// nên không lưu được sau khi cặp bị ngắt và chỉ đóng băng phần đã được server xác nhận. Trả { id } | { error: 'not-member' | 'empty' }.
async function saveKeepsake({ db, FieldValue, relId, uid, nowMs, ttlMs }) {
  const relRef = db.doc(`relationships/${relId}`);
  const boardRef = db.doc(`relationships/${relId}/board/current`);
  const metaRef = metaRefOf(db, boardRef);
  const newRef = db.collection(`relationships/${relId}/boardKeepsakes`).doc();
  return db.runTransaction(async (tx) => {
    const rel = await tx.get(relRef);
    const current = await tx.get(boardRef);
    const meta = await tx.get(metaRef);
    if (!isActiveMember(rel.exists ? rel.data() : null, uid)) return { error: 'not-member' };
    const keepsake = buildKeepsake(current.exists ? current.data() : null, meta.exists ? meta.data() : null, { uid, nowMs, ttlMs });
    if (!keepsake) return { error: 'empty' };
    tx.create(newRef, { ...keepsake, savedAt: FieldValue.serverTimestamp() });
    return { id: newRef.id };
  });
}

// evaluate chạy cổng `vip` phía server: resolve = Pro, permission-denied = không Pro, lỗi khác ném tiếp.
async function isProUser(uid, evaluate) {
  try {
    await evaluate(uid);
    return true;
  } catch (e) {
    if (e?.code === 'permission-denied') return false;
    throw e;
  }
}

function pushMessage(token, platform, data, visible, relId, kind) {
  if (platform !== 'ios') return { token, data, android: { priority: 'high', collapseKey: `board_${relId}` } };
  if (!visible) {
    return {
      token, data,
      apns: { headers: { 'apns-priority': '5', 'apns-push-type': 'background' }, payload: { aps: { 'content-available': 1 } } },
    };
  }
  return {
    token, data,
    apns: {
      headers: { 'apns-priority': '10', 'apns-push-type': 'alert', 'apns-collapse-id': `board_${relId}` },
      payload: {
        aps: {
          alert: { 'loc-key': kind === 'reaction' ? 'BOARD_REACTION_PUSH' : 'BOARD_PUSH_BODY' },
          sound: 'default',
          'content-available': 1,
        },
      },
    },
  };
}

// Gửi push cho người kia. `tryConsume` gộp (coalesce): lượt đầu trong cửa sổ hiện thông báo, các lượt sau chỉ đánh thức app (silent '1').
async function sendBoardPush({ relId, relData, senderUid, kind, rev, listTokens, deleteToken, tryConsume, sendEach }) {
  const targets = memberUids(relData).filter((u) => u !== senderUid);
  const messages = [];
  const owners = []; // song song với messages: { uid, docId }
  let visible;
  for (const uid of targets) {
    for (const { docId, token, platform } of await listTokens(uid)) {
      visible ??= await tryConsume(`board_push_${relId}`);
      const data = { type: 'board', relId, rev: String(rev), kind, silent: visible ? '0' : '1' };
      messages.push(pushMessage(token, platform, data, visible, relId, kind));
      owners.push({ uid, docId });
    }
  }
  if (messages.length === 0) return;
  const res = await sendEach(messages);
  const responses = res?.responses ?? [];
  for (let i = 0; i < responses.length; i += 1) {
    if (!responses[i].success && BAD_TOKEN_CODES.has(responses[i].error?.code)) await deleteToken(owners[i].uid, owners[i].docId);
  }
}

module.exports = { toAdminUpdateArgs, handleBoardWrite, sweepDoc, saveKeepsake, isProUser, sendBoardPush };
