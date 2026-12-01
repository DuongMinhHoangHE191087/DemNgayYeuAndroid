import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import {
  validateCatalog,
  validateCatalogFile,
  VALID_MARKETS,
  VALID_BUDGET_TIERS,
} from '../../catalog/validate-catalog.mjs';

const REPO_ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..', '..');
const ANDROID_CATALOG_PATH = path.join(REPO_ROOT, 'app', 'src', 'main', 'assets', 'catalog', 'inlove_catalog_v1.json');
const IOS_CATALOG_PATH = path.join(
  REPO_ROOT,
  'iosApp',
  'Packages',
  'InLoveIosCore',
  'Sources',
  'InLoveIosCore',
  'Resources',
  'inlove_catalog_v1.json'
);

test('validateCatalog: Android catalog file exists and passes validation', () => {
  assert.ok(fs.existsSync(ANDROID_CATALOG_PATH), `Android catalog asset must exist at ${ANDROID_CATALOG_PATH}`);
  const result = validateCatalogFile(ANDROID_CATALOG_PATH);
  assert.equal(result.isValid, true, `Validation failed with errors: ${result.errors.join('; ')}`);
  assert.equal(result.errors.length, 0);

  // Assert minimum richness counts from research spec
  assert.equal(result.itemCounts.milestones, 76, 'Must contain exactly 76 milestones (21 day + 19 year + 14 vn + 22 intl)');
  assert.equal(result.itemCounts.giftCombos, 54, 'Must contain exactly 54 gift combos (10 flower + 16 budget + 28 recipient)');
  assert.equal(result.itemCounts.coupleItems, 18, 'Must contain exactly 18 couple items (11 subtle + 7 playful)');
  assert.equal(result.itemCounts.diningSpots, 10, 'Must contain exactly 10 dining spot concepts');
  assert.equal(result.itemCounts.outingTrends, 16, 'Must contain exactly 16 viral outing trends');
  assert.equal(result.itemCounts.totalItems, 174, 'Total structured items must be exactly 174');
  assert.equal(result.itemCounts.totalUniqueIds, 174, 'All 174 items must have globally unique IDs');
});

test('validateCatalog: iOS catalog asset exists and is byte-identical to Android asset', () => {
  assert.ok(fs.existsSync(IOS_CATALOG_PATH), `iOS catalog asset must exist at ${IOS_CATALOG_PATH}`);
  const androidBytes = fs.readFileSync(ANDROID_CATALOG_PATH);
  const iosBytes = fs.readFileSync(IOS_CATALOG_PATH);
  assert.equal(androidBytes.length, iosBytes.length, 'Android and iOS catalog files must have identical byte length');
  assert.ok(androidBytes.equals(iosBytes), 'Android and iOS catalog assets must be 100% byte-identical');
});

test('validateCatalog: taxonomy covers required markets, flower types, and tags', () => {
  const doc = JSON.parse(fs.readFileSync(ANDROID_CATALOG_PATH, 'utf8'));
  assert.ok(doc.taxonomy, 'Taxonomy must be present');

  const marketIds = new Set(doc.taxonomy.markets.map((m) => m.id));
  for (const expectedMarket of VALID_MARKETS) {
    assert.ok(marketIds.has(expectedMarket), `Taxonomy must contain market '${expectedMarket}'`);
  }

  assert.ok(doc.taxonomy.interests.length >= 16, 'Taxonomy must contain at least 16 interests');
  assert.ok(doc.taxonomy.occasions.length >= 20, 'Taxonomy must contain at least 20 occasions');
  assert.equal(doc.taxonomy.flowerTypes.length, 10, 'Taxonomy must contain exactly 10 flower types matching research B.1');
  assert.ok(doc.taxonomy.dietaryTags.length >= 8, 'Taxonomy must contain at least 8 dietary tags');
  assert.ok(doc.taxonomy.vibeTags.length >= 8, 'Taxonomy must contain at least 8 vibe tags');
});

test('validateCatalog: negative controls - invalid schemaVersion fails', () => {
  const badDoc = { schemaVersion: 99, catalogVersion: '1.0.0', updatedAtIso: '2026-11-20T00:00:00Z', taxonomy: {} };
  const res = validateCatalog(badDoc);
  assert.equal(res.isValid, false);
  assert.ok(res.errors.some((e) => e.includes('schemaVersion must be 1')));
});

test('validateCatalog: negative controls - duplicate ID fails', () => {
  const doc = JSON.parse(fs.readFileSync(ANDROID_CATALOG_PATH, 'utf8'));
  const clone = JSON.parse(JSON.stringify(doc));
  // Inject duplicate id
  clone.milestones.push({ ...clone.milestones[0] });
  const res = validateCatalog(clone);
  assert.equal(res.isValid, false);
  assert.ok(res.errors.some((e) => e.includes('Duplicate id')));
});

test('validateCatalog: negative controls - invalid budgetTier fails', () => {
  const doc = JSON.parse(fs.readFileSync(ANDROID_CATALOG_PATH, 'utf8'));
  const clone = JSON.parse(JSON.stringify(doc));
  clone.giftCombos[0].budgetTier = 'SUPER_EXPENSIVE';
  const res = validateCatalog(clone);
  assert.equal(res.isValid, false);
  assert.ok(res.errors.some((e) => e.includes('invalid budgetTier')));
});

test('validateCatalog: negative controls - invalid market code fails', () => {
  const doc = JSON.parse(fs.readFileSync(ANDROID_CATALOG_PATH, 'utf8'));
  const clone = JSON.parse(JSON.stringify(doc));
  clone.giftCombos[0].markets = ['MARS_REGION'];
  const res = validateCatalog(clone);
  assert.equal(res.isValid, false);
  assert.ok(res.errors.some((e) => e.includes('invalid market code')));
});

test('validateCatalog: negative controls - maxVnd less than minVnd fails', () => {
  const doc = JSON.parse(fs.readFileSync(ANDROID_CATALOG_PATH, 'utf8'));
  const clone = JSON.parse(JSON.stringify(doc));
  clone.giftCombos[0].minVnd = 500000;
  clone.giftCombos[0].maxVnd = 200000;
  const res = validateCatalog(clone);
  assert.equal(res.isValid, false);
  assert.ok(res.errors.some((e) => e.includes('maxVnd (200000) must be >= minVnd (500000)')));
});
