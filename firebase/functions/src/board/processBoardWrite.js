'use strict';

// Làm sạch một lần ghi bảng vẽ đôi (thuần: không import firebase-admin). T15 chạy trong transaction trên `current`.
// Trả { patch, pushKind, prov, validated }; patch = [{ path: ['elements', id] | ['reactions', uid] | ['frameId'] | ['background'], value | DELETE }].
// Đường dẫn là mảng phân đoạn, KHÔNG nối bằng '.', nên id chứa '.' không thể trỏ vào trường lồng.
const P = require('./boardPolicy');

const DELETE = Symbol('board.delete');
const ID_RE = /^[A-Za-z0-9_-]{1,24}$/;

const COMMON_DEFAULTS = Object.freeze({ maxElements: P.MAX_ELEMENTS, maxDocBytes: P.MAX_DOC_BYTES, ttlMs: P.TTL_MS, futureSkewMs: P.FUTURE_SKEW_MS, deferProvMs: 300000, maxTomb: 1000 });
const COLOR_RE = /^#[0-9a-fA-F]{6}$/;

// Trả đối tượng thường hoặc {} (giá trị lạ/null/mảng không làm ném lỗi).
const obj = (v) => (v != null && typeof v === 'object' && !Array.isArray(v) ? v : {});
const own = (o, k) => o != null && typeof o === 'object' && Object.prototype.hasOwnProperty.call(o, k);
const get = (o, k) => (own(o, k) ? o[k] : undefined);

// Stringify ổn định (khoá đã sắp xếp) để so sánh sâu.
function stable(v) {
  if (v === undefined) return 'undefined';
  if (v === null || typeof v !== 'object') return JSON.stringify(v);
  if (Array.isArray(v)) return `[${v.map(stable).join(',')}]`;
  return `{${Object.keys(v).sort().map((k) => `${JSON.stringify(k)}:${stable(v[k])}`).join(',')}}`;
}

// Số hữu hạn -> làm tròn + kẹp; ngược lại trả `def` (undefined = không hợp lệ).
function num(v, lo, hi, def) {
  if (typeof v !== 'number' || !Number.isFinite(v)) return def;
  return Math.min(hi, Math.max(lo, Math.round(v)));
}

const color = (c) => (typeof c === 'string' && COLOR_RE.test(c) ? c : '#FFFFFF');

function truncate(s, max) {
  if (s.length <= max) return s;
  let out = s.slice(0, max);
  const last = out.charCodeAt(out.length - 1);
  if (last >= 0xd800 && last <= 0xdbff) out = out.slice(0, -1); // không cắt đôi cặp surrogate
  return out;
}

// Dựng lại element theo dạng chuẩn (bỏ trường lạ). Trả null nếu thiếu/sai trường bắt buộc hoặc `t` lạ.
function canonical(e) {
  if (e == null || typeof e !== 'object') return null;
  const z = num(e.z, 0, 100000, 0);
  if (e.t === 'stroke') {
    if (typeof e.p !== 'string' || e.p.length === 0 || e.p.length > P.MAX_STROKE_B64) return null;
    const b = P.FREE_BRUSHES.includes(e.b) || P.PRO_BRUSHES.includes(e.b) ? e.b : 'pen';
    return { t: 'stroke', z, c: color(e.c), w: num(e.w, 1, 5, 2), b, p: e.p };
  }
  if (e.t === 'text') {
    const x = num(e.x, 0, P.COORD_MAX); const y = num(e.y, 0, P.COORD_MAX);
    if (typeof e.s !== 'string' || e.s.length === 0 || x === undefined || y === undefined) return null;
    const f = P.FONTS.includes(e.f) ? e.f : 'hand';
    return { t: 'text', z, s: truncate(e.s, P.MAX_TEXT), x, y, size: num(e.size, 1, 5, 3), c: color(e.c), f };
  }
  if (e.t === 'icon') {
    const x = num(e.x, 0, P.COORD_MAX); const y = num(e.y, 0, P.COORD_MAX);
    if (!P.isValidEmoji(e.k) || x === undefined || y === undefined) return null;
    return { t: 'icon', z, k: e.k, x, y, size: num(e.size, 1, 5, 3), r: num(e.r, -180, 180, 0) };
  }
  return null;
}

const safeAt = (v, nowMs, skew) => (Number.isSafeInteger(v) && v <= nowMs + skew ? v : nowMs);

// Phần Pro của element: so với `prov` (nguồn gốc do server xác nhận) để cho phép sửa hình học của element Pro của người kia.
const proAttrs = (e) => stable([e.b, e.c, e.w, e.k]);
// Nguồn gốc của element đã làm sạch: do server ghi ở board/meta, KHÔNG BAO GIỜ lấy từ `before` do client gửi.
// `t` = giờ server lúc ghi prov: dùng so với tomb (by/at/thuộc tính do client viết nên không so khớp được).
const provOf = (e, t) => (t === undefined ? { by: e.by, at: e.at, pro: proAttrs(e) } : { by: e.by, at: e.at, pro: proAttrs(e), t });
const validProv = (p) => (p != null && typeof p === 'object' && typeof p.by === 'string' && typeof p.pro === 'string' ? p : undefined);
// Bản đồ {id: serverMs} (tomb/pending/rejected): chỉ giữ mục là số và chưa quá ttlMs.
const pruneAged = (m, nowMs, ttlMs) => Object.fromEntries(Object.entries(obj(m)).filter(([, t]) => typeof t === 'number' && nowMs - t < ttlMs));

function rebuildElement(cur, prev, sender, senderIsPro, nowMs, skew) {
  const el = canonical(cur);
  if (!el) return DELETE;
  const isNew = prev === undefined;
  el.by = isNew ? sender : prev.by;
  el.at = safeAt(isNew ? cur.at : prev.at, nowMs, skew);
  if (senderIsPro) return el;
  const touchedPro = isNew || proAttrs(el) !== prev.pro;
  if (touchedPro && P.isProElement(el)) return P.downgrade(el) || DELETE;
  return el;
}

// Loại push theo góc nhìn sự kiện (before -> after), không phụ thuộc có cần vá hay không, kể cả chỉ xoá element.
function eventPushKind(before, after, sender) {
  if (after == null) return null;
  if (stable(obj(get(before, 'elements'))) !== stable(obj(get(after, 'elements')))
    || get(after, 'frameId') !== get(before, 'frameId') || get(after, 'background') !== get(before, 'background')) return 'board';
  const r = typeof sender === 'string' ? get(obj(get(after, 'reactions')), sender) : undefined;
  if (r != null && typeof r === 'object' && P.isValidEmoji(r.e)
    && stable(r) !== stable(get(obj(get(before, 'reactions')), sender))) return 'reaction';
  return null;
}

// `prov`: nguồn gốc element do server giữ ({ id: {by, at, pro} }); trả `prov` mới trong kết quả.
// `tomb` {id: serverMs}: id server từng thấy bị xoá (sự kiện tạo bị bỏ qua không được ghi prov cho id này).
// `rejected` {id: serverMs}: sự kiện tạo bị bỏ qua đã bị bác (Pro của người free) -> sửa sau đó coi là mới ngay.
// `pending` {id: serverMs}: lần đầu thấy sửa phải chờ sự kiện tạo; cửa sổ chờ đo bằng giờ server, không phải `before.at` của client.
// `validated`: { frameId, background } server đã xác nhận (board/meta); người gửi free chỉ giữ được frame/nền Pro nếu trùng giá trị đó.
function processBoardWrite({ before, after, current, senderIsPro, nowMs, limits, prov, validated, tomb, rejected, pending }) {
  const sender = after == null ? undefined : after.updatedBy;
  const pushKind = eventPushKind(before, after, sender);
  const provIn = obj(prov);
  const valIn = obj(validated);
  const tombM = { ...obj(tomb) }; const rejM = { ...obj(rejected) }; const pendM = { ...obj(pending) };
  if (current == null || after == null) return { patch: [], pushKind, prov: provIn, validated: valIn, tomb: tombM, rejected: rejM, pending: pendM };
  const lim = { ...COMMON_DEFAULTS, ...(limits || {}) };
  const bEls = obj(get(before, 'elements'));
  const aEls = obj(get(after, 'elements'));
  const cEls = obj(get(current, 'elements'));
  const cReact = obj(get(current, 'reactions'));

  // 1-4: element đổi trong sự kiện, còn là bản mới nhất trong `current`.
  const elOut = new Map(); // id -> element | DELETE (chỉ id đã xử lý)
  const processed = [];
  const recorded = {}; // id -> prov ghi từ sự kiện tạo bị bỏ qua (không vá current)
  const newPending = {}; // id -> giờ server lần đầu phải chờ trong sự kiện này
  const isEl = (v) => v != null && typeof v === 'object' && !Array.isArray(v);
  for (const id of new Set([...Object.keys(bEls), ...Object.keys(aEls)])) {
    if (stable(get(bEls, id)) === stable(get(aEls, id))) continue;
    const b = get(bEls, id);
    if (!own(cEls, id) || stable(cEls[id]) !== stable(get(aEls, id))) { // bản mới hơn tự được làm sạch ở trigger của nó
      // Sự kiện tạo bị bỏ qua vẫn phải ghi nguồn gốc, nếu không trigger sửa đến trước sẽ coi element là mới của người sửa.
      // Id đã từng bị xoá (tomb): sự kiện tạo trễ có thể là của lần tạo trước, không ghi prov.
      if (own(cEls, id) && ID_RE.test(id) && !isEl(b) && isEl(get(aEls, id)) && !validProv(get(provIn, id)) && !own(tombM, id)) {
        const el = rebuildElement(aEls[id], undefined, sender, senderIsPro, nowMs, lim.futureSkewMs);
        if (el !== DELETE) recorded[id] = provOf(el, nowMs);
        else if (!own(rejM, id)) rejM[id] = nowMs;
      }
      if (ID_RE.test(id) && isEl(b) && !isEl(get(aEls, id))) tombM[id] = nowMs; // sự kiện xoá
      continue;
    }
    // Chỉ coi là "đã có" khi element có trong `before` VÀ server từng xác nhận nó; null/không phải object = element mới.
    const known = isEl(b) ? validProv(get(provIn, id)) : undefined;
    // Sửa element vừa tạo mà trigger tạo chưa ghi nguồn gốc: chờ (retry) thay vì coi là mới. Dữ liệu cũ không có prov vẫn xử lý như cũ.
    // Lần đầu: `before.at` gần đây thì bắt đầu chờ; từ đó cửa sổ đo bằng giờ server (pending), client không gia hạn được.
    const waiting = own(pendM, id) ? nowMs - pendM[id] < lim.deferProvMs
      : typeof b?.at === 'number' && b.at > nowMs - lim.deferProvMs && b.at <= nowMs + lim.futureSkewMs;
    if (isEl(b) && !known && !own(rejM, id) && waiting) {
      newPending[id] = own(pendM, id) ? pendM[id] : nowMs;
      continue;
    }
    processed.push(id);
    elOut.set(id, ID_RE.test(id) ? rebuildElement(cEls[id], known, sender, senderIsPro, nowMs, lim.futureSkewMs) : DELETE);
  }

  if (Object.keys(newPending).length > 0) {
    return { patch: [], pushKind, prov: provIn, validated: valIn, tomb: tombM, rejected: rejM, pending: { ...pendM, ...newPending }, defer: true };
  }

  // 4: frameId / background (chỉ khi current == after cho trường đó).
  const field = (name, def, isKnown, isPro) => {
    const v = get(current, name);
    // Chỉ khi CHÍNH sự kiện này đổi trường: phản ứng không liên quan không được xác nhận/đặt lại frame của người kia.
    if (v === undefined || stable(v) !== stable(get(after, name)) || stable(get(before, name)) === stable(get(after, name))) return undefined;
    if (typeof v !== 'string' || !isKnown(v)) return def;
    return !senderIsPro && isPro(v) && v !== get(valIn, name) ? def : v;
  };
  const frame = field('frameId', P.DEFAULT_FRAME, P.isKnownFrame, P.isProFrame);
  const background = field('background', P.DEFAULT_BACKGROUND, P.isKnownBackground, P.isProBackground);

  // 5: reaction của người gửi.
  const reactOut = new Map();
  if (typeof sender === 'string' && own(cReact, sender) && stable(cReact[sender]) === stable(get(get(after, 'reactions'), sender))) {
    const r = cReact[sender];
    reactOut.set(sender, r != null && typeof r === 'object' && P.isValidEmoji(r.e) ? { e: r.e, at: safeAt(r.at, nowMs, lim.futureSkewMs) } : DELETE);
  }

  // 6: cả doc hiện tại: id sai dạng và mục hết hạn.
  const expiredAt = nowMs - lim.ttlMs;
  for (const id of Object.keys(cEls)) {
    const v = elOut.has(id) ? elOut.get(id) : cEls[id];
    if (!ID_RE.test(id) || (v !== DELETE && v != null && typeof v.at === 'number' && v.at <= expiredAt)) elOut.set(id, DELETE);
  }
  for (const uid of Object.keys(cReact)) {
    const v = reactOut.has(uid) ? reactOut.get(uid) : cReact[uid];
    if (v !== DELETE && v != null && typeof v.at === 'number' && v.at <= expiredAt) reactOut.set(uid, DELETE);
  }

  // 7: giới hạn trên board sau patch; xoá element cũ nhất theo `at` (hoà: theo id).
  const view = () => {
    const els = {};
    for (const id of Object.keys(cEls)) {
      const v = elOut.has(id) ? elOut.get(id) : cEls[id];
      if (v !== DELETE) els[id] = v;
    }
    for (const [id, v] of elOut) if (v !== DELETE) els[id] = v;
    const reactions = {};
    for (const uid of Object.keys(cReact)) {
      const v = reactOut.has(uid) ? reactOut.get(uid) : cReact[uid];
      if (v === DELETE) continue;
      // Reaction của người kia chưa được làm sạch: chỉ tính bản chiếu {e, at}, không tính phần thừa/quá khổ của nó.
      if (reactOut.has(uid)) reactions[uid] = v;
      else if (v != null && typeof v === 'object' && P.isValidEmoji(v.e)) reactions[uid] = { e: v.e, at: typeof v.at === 'number' ? v.at : 0 };
    }
    const doc = { ...current, elements: els, reactions };
    if (frame !== undefined) doc.frameId = frame;
    if (background !== undefined) doc.background = background;
    return doc;
  };
  // ponytail: dựng lại + stringify cả doc mỗi vòng; tối đa vài trăm vòng, đủ cho giới hạn hiện tại.
  let doc;
  for (;;) {
    doc = view();
    const ids = Object.keys(doc.elements);
    if (ids.length === 0 || (ids.length <= lim.maxElements && Buffer.byteLength(JSON.stringify(doc)) <= lim.maxDocBytes)) break;
    const atOf = (id) => (typeof doc.elements[id]?.at === 'number' ? doc.elements[id].at : 0);
    ids.sort((a, b) => atOf(a) - atOf(b) || (a < b ? -1 : 1));
    elOut.set(ids[0], DELETE);
  }

  // 8: chỉ phát các mục khác `current`.
  const patch = [];
  const emit = (path, value, curValue) => {
    if (value === DELETE ? curValue === undefined : stable(value) === stable(curValue)) return;
    patch.push({ path, value });
  };
  for (const [id, v] of elOut) {
    emit(['elements', id], v, get(cEls, id));
    if (v === DELETE && own(cEls, id) && ID_RE.test(id)) tombM[id] = nowMs; // xoá do server (bác/hết hạn/giới hạn)
  }
  for (const [uid, v] of reactOut) emit(['reactions', uid], v, get(cReact, uid));
  if (frame !== undefined) emit(['frameId'], frame, get(current, 'frameId'));
  if (background !== undefined) emit(['background'], background, get(current, 'background'));

  // 9: nguồn gốc mới: element vừa xử lý -> ghi theo bản đã làm sạch; còn lại giữ nếu vẫn tồn tại và không bị sự kiện xoá.
  const done = new Set(processed);
  const provOut = {};
  for (const id of Object.keys(doc.elements)) {
    if (done.has(id)) provOut[id] = provOf(doc.elements[id], nowMs);
    // id có tomb: prov chỉ giữ nếu được ghi SAU khi server thấy xoá (prov.t > tomb); prov cũ không có `t` coi như cũ hơn mọi tomb.
    else if (validProv(get(provIn, id)) && (!own(tombM, id) || provIn[id].t > tombM[id])) provOut[id] = provIn[id];
    else if (own(recorded, id)) provOut[id] = recorded[id];
    if (own(provOut, id)) { delete pendM[id]; delete rejM[id]; }
    if (done.has(id)) delete tombM[id]; // tạo (hoặc coi như tạo) đã được xử lý: tự chứng minh nguồn gốc
  }
  for (const id of Object.keys(pendM)) if (!own(doc.elements, id)) delete pendM[id];
  for (const id of Object.keys(rejM)) if (!own(doc.elements, id)) delete rejM[id];
  const validatedOut = { ...valIn };
  if (frame !== undefined) validatedOut.frameId = frame;
  if (background !== undefined) validatedOut.background = background;
  const age = (m) => pruneAged(m, nowMs, lim.ttlMs);
  // ponytail: trần cứng tomb trong một meta doc (1000, mới nhất trước); vượt thì quên id cũ nhất, thêm shard nếu cần nhiều hơn.
  const tombOut = Object.fromEntries(Object.entries(age(tombM)).sort((a, b) => b[1] - a[1]).slice(0, lim.maxTomb));
  return { patch, pushKind, prov: provOut, validated: validatedOut, tomb: tombOut, rejected: age(rejM), pending: age(pendM) };
}

module.exports = { DELETE, ID_RE, processBoardWrite, provOf, pruneAged, stable, validProv };
