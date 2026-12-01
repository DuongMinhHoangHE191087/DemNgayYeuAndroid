import assert from 'node:assert/strict';
import test from 'node:test';
import { buildSafeCsv, sanitizeCsvCell } from '../src/lib/csvExport.ts';

test('neutralizes formula injection prefixes in CSV cells', () => {
  assert.equal(sanitizeCsvCell('=SUM(A1:A2)'), "'=SUM(A1:A2)");
  assert.equal(sanitizeCsvCell('+cmd'), "'+cmd");
  assert.equal(sanitizeCsvCell('-1+1'), "'-1+1");
  assert.equal(sanitizeCsvCell('@evil'), "'@evil");
});

test('emits UTF-8 BOM, quotes commas/quotes, and preserves Vietnamese text', () => {
  const csv = buildSafeCsv(
    ['Quốc gia', 'Ghi chú'],
    [['VN', 'Khách "VIP", ưu tiên']],
  );
  assert.ok(csv.startsWith('\uFEFF'));
  assert.ok(csv.includes('Quốc gia,Ghi chú'));
  assert.ok(csv.includes('VN,"Khách ""VIP"", ưu tiên"'));
});
