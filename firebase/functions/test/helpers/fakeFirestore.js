'use strict';

// Firestore giả trong bộ nhớ, đủ cho test của Functions: doc/collection/doc con, truy vấn where/orderBy/limit, transaction, batch.
// Transaction: tuần tự hoá bằng mutex + phiên bản theo doc; doc đã đọc đổi phiên bản trước commit thì chạy lại callback (tối đa 5 lần).
// ponytail: không mô phỏng lock thật; chỉ doc đọc bằng tx.get(docRef) được theo dõi phiên bản (truy vấn thì không).
// Khi cần kiểm hành vi đó thì dùng emulator.
const { FieldValue } = require('firebase-admin/firestore');

const ONE = FieldValue.increment(1);
const isIncrement = (v) => !!v?.isEqual?.(ONE);
const DEL = FieldValue.delete();
const isDelete = (v) => !!v?.isEqual?.(DEL);
const MAX_TX_ATTEMPTS = 5;

// Gán `value` tại đường dẫn `segs` (sao chép dọc đường, không sửa đối tượng đang lưu); giá trị delete thì xoá khoá.
function setPath(base, segs, value) {
  const out = { ...base };
  const [head, ...rest] = segs;
  if (rest.length === 0) {
    if (isDelete(value)) delete out[head];
    else out[head] = isIncrement(value) ? (typeof base[head] === 'number' ? base[head] : 0) + 1 : value;
    return out;
  }
  const child = base[head];
  out[head] = setPath(child !== null && typeof child === 'object' ? child : {}, rest, value);
  return out;
}

// Áp một lần ghi lên dữ liệu cũ: increment cộng 1, delete xoá khoá, các giá trị khác (kể cả serverTimestamp) lưu nguyên.
function apply(base, data) {
  let out = { ...base };
  for (const [k, v] of Object.entries(data)) out = setPath(out, [k], v);
  return out;
}

// update(data) hoặc update(path, value, path, value, ...): path là FieldPath (đọc `.segments`) hoặc chuỗi chấm.
function applyUpdate(base, args) {
  if (args.length === 1 && !Array.isArray(args[0]?.segments)) return apply(base, args[0]);
  if (args.length % 2 !== 0) throw new Error('fake: update cần cặp path/value');
  let out = base;
  for (let i = 0; i < args.length; i += 2) {
    const p = args[i];
    out = setPath(out, Array.isArray(p?.segments) ? p.segments : String(p).split('.'), args[i + 1]);
  }
  return out;
}

function createFakeFirestore() {
  const store = new Map(); // path -> dữ liệu
  const versions = new Map(); // path -> số lần ghi (cho runTransaction)
  const bump = (path) => versions.set(path, (versions.get(path) ?? 0) + 1);
  let chain = Promise.resolve(); // mutex của runTransaction
  let nextCommitError = null;
  let autoId = 0; // id tự sinh cho collection.doc() không tham số

  const db = {
    writes: 0,
    // Tuỳ chọn: hàm (attempt) chạy trước mỗi lần commit của runTransaction, để test xen một ghi vào giữa.
    beforeTxCommit: null,
    // Lần commit kế tiếp reject với err; dữ liệu và bộ đếm writes giữ nguyên.
    failNextCommit(err) { nextCommitError = err; },
    // Đọc dữ liệu đã lưu (bản sao nông) hoặc undefined.
    read: (path) => (store.has(path) ? { ...store.get(path) } : undefined),
    // Ảnh chụp toàn bộ dữ liệu, để so "không đổi".
    snapshot: () => Object.fromEntries([...store].map(([p, d]) => [p, { ...d }])),
  };

  const snapOf = (path, data) => ({
    id: path.split('/').pop(),
    ref: docRef(path),
    exists: data !== undefined,
    data: () => (data === undefined ? undefined : { ...data }),
    get: (field) => data?.[field],
  });

  const querySnap = (docs) => ({ docs, size: docs.length, empty: docs.length === 0, forEach: (fn) => docs.forEach(fn) });

  // update: `data` là mảng đối số của update(...); set/merge: một đối tượng.
  function write(path, kind, data, opts) {
    const old = store.get(path);
    if (kind === 'update' && !old) throw new Error(`NOT_FOUND: ${path}`);
    store.set(path, kind === 'update' ? applyUpdate(old, data) : apply(opts?.merge ? old ?? {} : {}, data));
    bump(path);
    db.writes += 1;
  }

  // Xoá doc (không lỗi nếu doc chưa có, như SDK thật); vẫn tính là một lần ghi.
  function remove(path) {
    store.delete(path);
    bump(path);
    db.writes += 1;
  }

  // Áp các ghi đã xếp hàng khi commit. Lần commit kế tiếp (transaction hoặc batch) reject nếu đã đặt failNextCommit.
  function commitWrites(queued) {
    if (nextCommitError) {
      const err = nextCommitError;
      nextCommitError = null;
      throw err;
    }
    queued.forEach((w) => w());
  }

  function docRef(path) {
    return {
      path,
      id: path.split('/').pop(),
      collection: (name) => collectionRef(`${path}/${name}`),
      get: async () => snapOf(path, store.get(path)),
      set: async (data, opts) => write(path, 'set', data, opts),
      update: async (...args) => write(path, 'update', args),
      delete: async () => remove(path),
    };
  }

  // Truy vấn: where (==, in), orderBy (một trường, asc hoặc desc), limit. Mỗi lời gọi trả truy vấn mới.
  // ponytail: không orderBy thì giữ thứ tự chèn (Firestore thật sắp theo id); orderBy so sánh thô (số, chuỗi, Date).
  // Cần thứ tự hoặc so sánh đúng như Firestore thì dùng emulator.
  function collectionRef(path, filters = [], order = null, max = Infinity) {
    const run = () => {
      const hits = [];
      for (const [p, data] of store) {
        const inCol = p.startsWith(`${path}/`) && !p.slice(path.length + 1).includes('/');
        const ok = filters.every(([f, op, v]) => (op === 'in' ? v.includes(data[f]) : data[f] === v));
        // orderBy bỏ doc thiếu trường đó, như Firestore thật.
        if (inCol && ok && (!order || data[order.field] !== undefined)) hits.push([p, data]);
      }
      if (order) {
        const { field, sign } = order;
        hits.sort(([, a], [, b]) => sign * (a[field] < b[field] ? -1 : a[field] > b[field] ? 1 : 0));
      }
      return querySnap(hits.slice(0, max).map(([p, data]) => snapOf(p, data)));
    };
    return {
      path,
      doc: (id = `auto${++autoId}`) => docRef(`${path}/${id}`),
      where: (field, op, v) => {
        if (op !== '==' && op !== 'in') throw new Error(`fake: toán tử ${op} chưa hỗ trợ`);
        return collectionRef(path, [...filters, [field, op, v]], order, max);
      },
      orderBy: (field, dir = 'asc') => {
        if (order) throw new Error('fake: chỉ hỗ trợ một orderBy');
        if (dir !== 'asc' && dir !== 'desc') throw new Error(`fake: chiều sắp xếp ${dir} chưa hỗ trợ`);
        return collectionRef(path, filters, { field, sign: dir === 'desc' ? -1 : 1 }, max);
      },
      limit: (n) => collectionRef(path, filters, order, n),
      get: async () => run(),
      _run: run,
    };
  }

  db.collection = (name) => collectionRef(name);
  db.doc = (path) => docRef(path);

  db.runTransaction = (fn) => {
    const result = chain.then(async () => {
      for (let attempt = 1; attempt <= MAX_TX_ATTEMPTS; attempt += 1) {
        const queued = [];
        const reads = new Map(); // path -> phiên bản lúc đọc
        const tx = {
          get: async (ref) => {
            if (ref._run) return ref._run();
            if (!reads.has(ref.path)) reads.set(ref.path, versions.get(ref.path) ?? 0);
            return snapOf(ref.path, store.get(ref.path));
          },
          // Đồng bộ như SDK thật: chỉ xếp hàng, trả tx, áp dụng khi commit.
          set(ref, data, opts) { queued.push(() => write(ref.path, 'set', data, opts)); return tx; },
          update(ref, ...args) { queued.push(() => write(ref.path, 'update', args)); return tx; },
          delete(ref) { queued.push(() => remove(ref.path)); return tx; },
          // create: như SDK thật, lỗi ALREADY_EXISTS nếu doc đã có lúc commit.
          create(ref, data) {
            queued.push(() => {
              if (store.has(ref.path)) throw Object.assign(new Error(`ALREADY_EXISTS: ${ref.path}`), { code: 'already-exists' });
              write(ref.path, 'set', data);
            });
            return tx;
          },
        };
        const value = await fn(tx);
        if (db.beforeTxCommit) await db.beforeTxCommit(attempt);
        if ([...reads].some(([p, v]) => (versions.get(p) ?? 0) !== v)) continue; // doc đã đọc bị đổi: chạy lại callback
        commitWrites(queued);
        return value;
      }
      throw Object.assign(new Error('fake: transaction aborted (quá nhiều lần tranh chấp)'), { code: 'aborted' });
    });
    chain = result.catch(() => {});
    return result;
  };

  // WriteBatch như SDK thật: set/delete chỉ xếp hàng, áp dụng khi commit; commit lỗi thì không ghi gì.
  // ponytail: commit hai lần sẽ áp lại (SDK thật ném lỗi); chưa có code nào làm vậy, thêm guard khi cần.
  db.batch = () => {
    const queued = [];
    const batch = {
      set(ref, data, opts) { queued.push(() => write(ref.path, 'set', data, opts)); return batch; },
      delete(ref) { queued.push(() => remove(ref.path)); return batch; },
      commit: async () => commitWrites(queued),
    };
    return batch;
  };

  return db;
}

module.exports = { createFakeFirestore };
