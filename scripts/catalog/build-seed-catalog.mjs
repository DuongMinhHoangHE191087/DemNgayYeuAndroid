#!/usr/bin/env node
/**
 * InLove Seed Catalog Generator
 * Compiles all 174 structured research items into canonical JSON assets:
 *   - app/src/main/assets/catalog/inlove_catalog_v1.json
 *   - iosApp/Packages/InLoveIosCore/Sources/InLoveIosCore/Resources/inlove_catalog_v1.json
 */

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import { taxonomy } from './data/taxonomy.mjs';
import { allMilestones } from './data/milestones.mjs';
import { allGiftCombos } from './data/giftCombos.mjs';
import { allCoupleItems } from './data/coupleItems.mjs';
import { diningSpots, outingTrends } from './data/diningAndOutings.mjs';
import { validateCatalog } from './validate-catalog.mjs';

const REPO_ROOT = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..', '..');

const catalogDocument = {
  schemaVersion: 1,
  catalogVersion: '1.0.0',
  updatedAtIso: '2026-11-20T00:00:00Z',
  taxonomy,
  milestones: allMilestones,
  giftCombos: allGiftCombos,
  coupleItems: allCoupleItems,
  diningSpots,
  outingTrends,
};

console.log('Validating compiled catalog document...');
const validation = validateCatalog(catalogDocument);

if (!validation.isValid) {
  console.error(`❌ Validation FAILED with ${validation.errors.length} errors:`);
  validation.errors.forEach((err, idx) => console.error(`  ${idx + 1}. ${err}`));
  process.exit(1);
}

console.log(`✅ Validation PASSED!`);
console.log(`   - Milestones:   ${validation.itemCounts.milestones}`);
console.log(`   - Gift Combos:  ${validation.itemCounts.giftCombos}`);
console.log(`   - Couple Items: ${validation.itemCounts.coupleItems}`);
console.log(`   - Dining Spots: ${validation.itemCounts.diningSpots}`);
console.log(`   - Outing Trends:${validation.itemCounts.outingTrends}`);
console.log(`   ---------------------------------`);
console.log(`   Total Content Items: ${validation.itemCounts.totalItems}`);
console.log(`   Total Unique IDs:    ${validation.itemCounts.totalUniqueIds}`);

if (validation.itemCounts.totalItems !== 174) {
  console.warn(`⚠️ Warning: Expected 174 items, got ${validation.itemCounts.totalItems}`);
}

const jsonString = JSON.stringify(catalogDocument, null, 2) + '\n';

const androidOut = path.join(REPO_ROOT, 'app', 'src', 'main', 'assets', 'catalog', 'inlove_catalog_v1.json');
const iosOut = path.join(REPO_ROOT, 'iosApp', 'Packages', 'InLoveIosCore', 'Sources', 'InLoveIosCore', 'Resources', 'inlove_catalog_v1.json');

fs.mkdirSync(path.dirname(androidOut), { recursive: true });
fs.writeFileSync(androidOut, jsonString, 'utf8');
console.log(`Wrote Android asset: ${androidOut} (${(jsonString.length / 1024).toFixed(1)} KB)`);

fs.mkdirSync(path.dirname(iosOut), { recursive: true });
fs.writeFileSync(iosOut, jsonString, 'utf8');
console.log(`Wrote iOS bundled asset: ${iosOut} (${(jsonString.length / 1024).toFixed(1)} KB)`);

console.log('Build completed successfully!');
