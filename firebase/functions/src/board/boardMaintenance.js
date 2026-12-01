'use strict';

// Bảo trì bảng vẽ đôi (thuần: không import firebase-admin): thành viên, dọn hết hạn, bản lưu kỷ niệm.
// Patch cùng định dạng với processBoardWrite: [{ path: [...], value: DELETE }].
const P = require('./boardPolicy');
const { DELETE, ID_RE, validProv } = require('./processBoardWrite');

const MEMBER_FIELDS = ['partnerAId', 'partnerBId', 'user1', 'user2', 'user1Uid', 'user2Uid'];

const entries = (o) => (o != null && typeof o === 'object' ? Object.entries(o) : []);
// Giống processBoardWrite: chỉ `at` là số mới có thể hết hạn; hết hạn khi at <= nowMs - ttlMs.
const expired = (v, nowMs, ttlMs) => v != null && typeof v.at === 'number' && v.at <= nowMs - ttlMs;

function memberUids(relData) {
  if (relData == null || typeof relData !== 'object') return [];
  return [...new Set(MEMBER_FIELDS.map((f) => relData[f]).filter((u) => typeof u === 'string' && u !== ''))];
}

const isActiveMember = (relData, uid) => relData != null && relData.status === 'ACTIVE' && memberUids(relData).includes(uid);

function sweepPatch(board, nowMs, ttlMs) {
  const patch = [];
  for (const [id, v] of entries(board && board.elements)) {
    if (!ID_RE.test(id) || expired(v, nowMs, ttlMs)) patch.push({ path: ['elements', id], value: DELETE });
  }
  for (const [uid, v] of entries(board && board.reactions)) {
    if (expired(v, nowMs, ttlMs)) patch.push({ path: ['reactions', uid], value: DELETE });
  }
  return patch;
}

// Keepsake chỉ lấy phần server đã xác nhận: element có prov hợp lệ trong board/meta, frame/nền do meta ghi (mặc định nếu chưa có),
// reaction đúng dạng như processBoardWrite chấp nhận (emoji hợp lệ + `at` số). Board thô chưa được trigger làm sạch thì không bị đóng băng.
function buildKeepsake(board, meta, { uid, nowMs, ttlMs }) {
  const prov = (meta && meta.prov) || {};
  const elements = {};
  for (const [id, v] of entries(board && board.elements)) {
    if (ID_RE.test(id) && v != null && Object.prototype.hasOwnProperty.call(prov, id) && validProv(prov[id]) && !expired(v, nowMs, ttlMs)) elements[id] = v;
  }
  if (Object.keys(elements).length === 0) return null;
  const reactions = {};
  for (const [u, v] of entries(board.reactions)) {
    if (v != null && P.isValidEmoji(v.e) && typeof v.at === 'number' && !expired(v, nowMs, ttlMs)) reactions[u] = v;
  }
  return {
    schema: 1,
    frameId: (meta && P.isKnownFrame(meta.frameId) && meta.frameId) || P.DEFAULT_FRAME,
    background: (meta && P.isKnownBackground(meta.background) && meta.background) || P.DEFAULT_BACKGROUND,
    elements,
    reactions,
    savedBy: uid,
  };
}

module.exports = { memberUids, isActiveMember, sweepPatch, buildKeepsake };
