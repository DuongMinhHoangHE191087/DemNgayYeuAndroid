'use strict';

// Luật Pro + hằng số của bảng vẽ đôi (src/board/boardPolicy.js). Khớp §4 của plan couple-board.
const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const P = require('../../src/board/boardPolicy');

const SRC = fs.readFileSync(path.join(__dirname, '..', '..', 'src', 'board', 'boardPolicy.js'), 'utf8');

test('constants match section 4', () => {
  assert.deepEqual([...P.FREE_COLORS], ['#FFFFFF', '#FF5C8A', '#FFD166', '#06D6A0', '#4CC9F0', '#B388FF']);
  assert.deepEqual([...P.FREE_WIDTHS], [2, 4]);
  assert.deepEqual([...P.STROKE_WIDTH_UNITS], [3, 6, 10, 16, 24]);
  assert.deepEqual([...P.TEXT_SIZE_UNITS], [32, 44, 60, 80, 104]);
  assert.deepEqual([...P.ICON_SIZE_UNITS], [48, 72, 96, 128, 176]);
  assert.deepEqual([...P.FREE_BRUSHES], ['pen']);
  assert.deepEqual([...P.PRO_BRUSHES], ['marker', 'neon', 'chalk']);
  assert.deepEqual([...P.FONTS], ['hand', 'serif']);
  assert.deepEqual([...P.FREE_FRAMES], ['chalk_classic', 'none']);
  assert.equal(P.PRO_FRAMES.length, 10);
  assert.deepEqual([...P.FREE_BACKGROUNDS], ['black']);
  assert.deepEqual([...P.PRO_BACKGROUNDS], ['slate_green', 'navy', 'plum', 'kraft']);
  assert.equal(P.DEFAULT_FRAME, 'chalk_classic');
  assert.equal(P.DEFAULT_BACKGROUND, 'black');
  assert.deepEqual(
    [P.MAX_ELEMENTS, P.MAX_TEXT, P.MAX_STROKE_B64, P.TTL_MS, P.MAX_UNDO, P.COORD_MAX, P.MAX_DOC_BYTES, P.FUTURE_SKEW_MS, P.PUSH_COALESCE_MS],
    [300, 120, 8192, 86400000, 50, 1023, 300000, 300000, 15000],
  );
  assert.deepEqual([...P.WIDGET_REACTIONS], ['❤️', '\u{1F60D}', '\u{1F602}']);
});

test('emoji sets: counts 24 and 126, no overlap, no duplicates, VS16 kept', () => {
  assert.equal(P.FREE_EMOJI.length, 24);
  assert.equal(P.PRO_EMOJI.length, 126);
  assert.equal(new Set([...P.FREE_EMOJI, ...P.PRO_EMOJI]).size, 150);
  assert.equal(P.FREE_EMOJI[0], '❤️');
  for (const k of ['❣️', '\u{1F54A}️', '☁️', '\u{1F327}️', '❄️', '✈️', '\u{1F3D6}️', '\u{1F3D5}️', '\u{1F6CD}️', '\u{1F397}️', '\u{1F5DD}️']) {
    assert.ok(P.PRO_EMOJI.includes(k), `missing ${[...k].map((c) => c.codePointAt(0).toString(16))}`);
  }
  assert.equal(P.PRO_EMOJI[0], '\u{1F495}');
  assert.equal(P.PRO_EMOJI[125], '\u{1F390}');
});

test('each list is on one line as Object.freeze([...])', () => {
  for (const n of ['FREE_COLORS', 'FREE_EMOJI', 'PRO_EMOJI', 'FREE_BRUSHES', 'PRO_BRUSHES', 'FREE_WIDTHS', 'FREE_FRAMES', 'PRO_FRAMES', 'FREE_BACKGROUNDS', 'PRO_BACKGROUNDS']) {
    assert.match(SRC, new RegExp(`^const ${n} = Object\\.freeze\\(\\[[^\\n]*\\]\\);$`, 'm'), n);
  }
});

test('isProElement per type', () => {
  const stroke = { t: 'stroke', b: 'pen', c: '#FFFFFF', w: 2 };
  assert.equal(P.isProElement(stroke), false);
  assert.equal(P.isProElement({ ...stroke, b: 'neon' }), true);
  assert.equal(P.isProElement({ ...stroke, c: '#FF0000' }), true);
  assert.equal(P.isProElement({ ...stroke, w: 3 }), true);
  assert.equal(P.isProElement({ t: 'text', c: '#FF5C8A' }), false);
  assert.equal(P.isProElement({ t: 'text', c: '#FF0000' }), true);
  assert.equal(P.isProElement({ t: 'icon', k: '❤️' }), false);
  assert.equal(P.isProElement({ t: 'icon', k: '\u{1F495}' }), true);
});

test('isValidEmoji', () => {
  assert.equal(P.isValidEmoji('\u{1F525}'), true);
  assert.equal(P.isValidEmoji('\u{1F495}'), true);
  assert.equal(P.isValidEmoji('❤'), false);
  assert.equal(P.isValidEmoji('x'), false);
  assert.equal(P.isValidEmoji(undefined), false);
});

test('nearestFreeColor: exact, nearest, invalid', () => {
  assert.equal(P.nearestFreeColor('#FF5C8A'), '#FF5C8A');
  assert.equal(P.nearestFreeColor('#ff5c8a'), '#FF5C8A');
  assert.equal(P.nearestFreeColor('#FF0000'), '#FF5C8A');
  assert.equal(P.nearestFreeColor('#000000'), '#06D6A0');
  assert.equal(P.nearestFreeColor('#00B0FF'), '#4CC9F0');
  for (const bad of ['nope', '#FFF', '', null, undefined, 5, '#GGGGGG']) assert.equal(P.nearestFreeColor(bad), '#FFFFFF');
});

test('nearestFreeWidth: tie goes to the lower value', () => {
  assert.deepEqual([1, 2, 3, 4, 5].map(P.nearestFreeWidth), [2, 2, 2, 4, 4]);
});

test('downgrade: returns a new object or null', () => {
  const s = { t: 'stroke', by: 'u', at: 1, b: 'neon', c: '#FF0000', w: 5, p: 'AAAA' };
  const d = P.downgrade(s);
  assert.deepEqual(d, { t: 'stroke', by: 'u', at: 1, b: 'pen', c: '#FF5C8A', w: 4, p: 'AAAA' });
  assert.notEqual(d, s);
  assert.equal(s.b, 'neon');
  assert.equal(P.isProElement(d), false);
  const t = { t: 'text', s: 'hi', c: '#FF0000' };
  assert.deepEqual(P.downgrade(t), { t: 'text', s: 'hi', c: '#FF5C8A' });
  assert.equal(P.downgrade({ t: 'icon', k: '\u{1F495}' }), null);
  const free = { t: 'icon', k: '\u{1F525}', x: 1 };
  assert.deepEqual(P.downgrade(free), free);
  assert.notEqual(P.downgrade(free), free);
});

test('frames and backgrounds', () => {
  for (const id of P.PRO_FRAMES) assert.deepEqual([P.isProFrame(id), P.isKnownFrame(id)], [true, true]);
  for (const id of P.FREE_FRAMES) assert.deepEqual([P.isProFrame(id), P.isKnownFrame(id)], [false, true]);
  assert.deepEqual([P.isProFrame('x'), P.isKnownFrame('x')], [false, false]);
  for (const id of P.PRO_BACKGROUNDS) assert.deepEqual([P.isProBackground(id), P.isKnownBackground(id)], [true, true]);
  assert.deepEqual([P.isProBackground('black'), P.isKnownBackground('black')], [false, true]);
  assert.deepEqual([P.isProBackground('x'), P.isKnownBackground('x')], [false, false]);
});
