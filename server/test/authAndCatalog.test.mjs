import assert from 'node:assert/strict';
import test from 'node:test';
import { buildLoveCatalogDocument } from '../src/lib/catalogSerializer.ts';

test('serializes active admin gifts into LoveCatalogDocument schema v1', () => {
  const doc = buildLoveCatalogDocument(
    [
      {
        id: 'g_1',
        title_vi: 'Nến thơm hoa hồng',
        title_en: 'Rose Scented Candle',
        subtitle_vi: 'Dịu nhẹ cho buổi tối',
        subtitle_en: 'Warm evening ambiance',
        markets: ['VN', 'US'],
        occasions: ['ANNIVERSARY'],
        budget_tier: 'MID_300K_800K',
        recipient_target: 'HER',
        love_languages: ['QUALITY_TIME'],
        tags: ['scent'],
        flower_pairing: 'Red Roses',
        estimated_price_vnd: 450000,
        estimated_price_usd: 22,
        is_featured: true,
        is_active: true,
      },
      {
        id: 'g_inactive',
        title_vi: 'Hidden',
        title_en: 'Hidden',
        subtitle_vi: '',
        subtitle_en: '',
        markets: ['GLOBAL'],
        occasions: ['ANNIVERSARY'],
        budget_tier: 'FLEXIBLE',
        recipient_target: 'BOTH',
        love_languages: [],
        tags: [],
        flower_pairing: '',
        estimated_price_vnd: 0,
        estimated_price_usd: 0,
        is_featured: false,
        is_active: false,
      },
    ],
    7,
  );

  assert.equal(doc.schemaVersion, 1);
  assert.equal(doc.catalogVersion, 7);
  assert.equal(doc.items.length, 1);
  assert.equal(doc.items[0].id, 'g_1');
  assert.equal(doc.items[0].title.en, 'Rose Scented Candle');
  assert.equal(doc.items[0].sourceOrigin, 'REMOTE_DYNAMIC');
});
