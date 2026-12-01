'use strict';

// Hằng số và luật Pro của bảng vẽ đôi. PHẢI khớp byte-for-byte với Kotlin và Swift (test parity kiểm).
// Mỗi danh sách nằm trên MỘT dòng để regex parity đơn giản. Emoji giữ nguyên VS16 (U+FE0F).
const FREE_COLORS = Object.freeze(['#FFFFFF', '#FF5C8A', '#FFD166', '#06D6A0', '#4CC9F0', '#B388FF']);
const FREE_WIDTHS = Object.freeze([2, 4]);
const STROKE_WIDTH_UNITS = Object.freeze([3, 6, 10, 16, 24]);
const TEXT_SIZE_UNITS = Object.freeze([32, 44, 60, 80, 104]);
const ICON_SIZE_UNITS = Object.freeze([48, 72, 96, 128, 176]);
const FREE_BRUSHES = Object.freeze(['pen']);
const PRO_BRUSHES = Object.freeze(['marker', 'neon', 'chalk']);
const FONTS = Object.freeze(['hand', 'serif']);
const FREE_FRAMES = Object.freeze(['chalk_classic', 'none']);
const PRO_FRAMES = Object.freeze(['hearts', 'polaroid', 'gold_line', 'neon_pink', 'lace', 'stars', 'film', 'washi', 'double_line', 'sunset']);
const FREE_BACKGROUNDS = Object.freeze(['black']);
const PRO_BACKGROUNDS = Object.freeze(['slate_green', 'navy', 'plum', 'kraft']);
const DEFAULT_FRAME = 'chalk_classic';
const DEFAULT_BACKGROUND = 'black';
const MAX_ELEMENTS = 300;
const MAX_TEXT = 120;
const MAX_STROKE_B64 = 8192;
const TTL_MS = 86400000;
const MAX_UNDO = 50;
const COORD_MAX = 1023;
const MAX_DOC_BYTES = 300000;
const FUTURE_SKEW_MS = 300000;
const PUSH_COALESCE_MS = 15000;
const WIDGET_REACTIONS = Object.freeze(['❤️', '😍', '😂']);
const FREE_EMOJI = Object.freeze(['❤️', '😍', '😘', '😚', '😂', '😊', '😢', '😡', '👍', '👏', '🙏', '🔥', '✨', '🌹', '🎁', '🎂', '🍀', '☕', '🍕', '🌙', '⭐', '🎵', '💋', '🤗']);
const PRO_EMOJI = Object.freeze(['💕', '💞', '💓', '💗', '💖', '💘', '💝', '💟', '❣️', '💌', '💑', '💏', '💍', '💐', '🌷', '🌸', '🌺', '🌻', '🦋', '🕊️', '💒', '😁', '😆', '😅', '🤣', '😉', '😇', '🙂', '🙃', '😋', '😛', '😜', '😝', '😏', '🤐', '🤔', '😴', '😔', '😭', '😳', '🤠', '😎', '🍰', '🍮', '🍫', '🍬', '🍭', '🍩', '🍪', '🍓', '🍒', '🍑', '🍉', '🍦', '🍜', '🍣', '🍔', '🍟', '🍿', '🍵', '🍷', '🥂', '🍾', '🌞', '🌈', '☁️', '🌧️', '❄️', '⛄', '🌊', '🌴', '🌵', '🍁', '🍂', '🌼', '🌛', '🌟', '💫', '⚡', '🌍', '🐶', '🐱', '🐰', '🐻', '🎉', '🎊', '🎈', '🎀', '🎶', '🎸', '🎮', '🎬', '📷', '📚', '✈️', '🚗', '🏖️', '🏕️', '⚽', '🏀', '🎯', '🎨', '🎲', '🛍️', '🎡', '💯', '💢', '💤', '💦', '💨', '💥', '✅', '❌', '❓', '❗', '🔔', '🎗️', '🏆', '🥇', '👑', '💎', '🔑', '🗝️', '⏰', '📍', '🎐']);

const has = (list, v) => list.includes(v);

function isValidEmoji(k) { return has(FREE_EMOJI, k) || has(PRO_EMOJI, k); }

function isProElement(e) {
  if (e.t === 'stroke') return !has(FREE_BRUSHES, e.b) || !has(FREE_COLORS, e.c) || !has(FREE_WIDTHS, e.w);
  if (e.t === 'text') return !has(FREE_COLORS, e.c);
  if (e.t === 'icon') return !has(FREE_EMOJI, e.k);
  return false;
}

function rgb(hex) {
  const m = /^#([0-9a-fA-F]{6})$/.exec(typeof hex === 'string' ? hex : '');
  if (!m) return null;
  const n = parseInt(m[1], 16);
  return [(n >> 16) & 255, (n >> 8) & 255, n & 255];
}

// Màu miễn phí gần nhất theo khoảng cách Euclid RGB; hex sai -> #FFFFFF. Hoà: giữ màu đứng trước trong danh sách.
function nearestFreeColor(hex) {
  const a = rgb(hex);
  if (!a) return '#FFFFFF';
  let best = FREE_COLORS[0];
  let bestD = Infinity;
  for (const c of FREE_COLORS) {
    const b = rgb(c);
    const d = (a[0] - b[0]) ** 2 + (a[1] - b[1]) ** 2 + (a[2] - b[2]) ** 2;
    if (d < bestD) { bestD = d; best = c; }
  }
  return best;
}

// Độ dày miễn phí gần nhất; hoà thì lấy giá trị thấp hơn (3 -> 2).
function nearestFreeWidth(w) {
  let best = FREE_WIDTHS[0];
  for (const f of FREE_WIDTHS) if (Math.abs(f - w) < Math.abs(best - w)) best = f;
  return best;
}

// Trả bản sao đã hạ về gói miễn phí, hoặc null nếu phải bỏ (icon Pro).
function downgrade(e) {
  if (e.t === 'stroke') return { ...e, b: 'pen', c: nearestFreeColor(e.c), w: nearestFreeWidth(e.w) };
  if (e.t === 'text') return { ...e, c: nearestFreeColor(e.c) };
  if (e.t === 'icon') return has(FREE_EMOJI, e.k) ? { ...e } : null;
  return null;
}

const isProFrame = (id) => has(PRO_FRAMES, id);
const isProBackground = (id) => has(PRO_BACKGROUNDS, id);
const isKnownFrame = (id) => has(FREE_FRAMES, id) || isProFrame(id);
const isKnownBackground = (id) => has(FREE_BACKGROUNDS, id) || isProBackground(id);

module.exports = {
  FREE_COLORS, FREE_WIDTHS, STROKE_WIDTH_UNITS, TEXT_SIZE_UNITS, ICON_SIZE_UNITS, FREE_BRUSHES, PRO_BRUSHES, FONTS,
  FREE_FRAMES, PRO_FRAMES, FREE_BACKGROUNDS, PRO_BACKGROUNDS, DEFAULT_FRAME, DEFAULT_BACKGROUND,
  MAX_ELEMENTS, MAX_TEXT, MAX_STROKE_B64, TTL_MS, MAX_UNDO, COORD_MAX, MAX_DOC_BYTES, FUTURE_SKEW_MS, PUSH_COALESCE_MS,
  WIDGET_REACTIONS, FREE_EMOJI, PRO_EMOJI,
  isProElement, isValidEmoji, nearestFreeColor, nearestFreeWidth, downgrade,
  isProFrame, isProBackground, isKnownFrame, isKnownBackground,
};
