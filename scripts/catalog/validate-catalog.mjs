#!/usr/bin/env node
/**
 * Catalog Validator for InLove (DemNgayYeuAndroid)
 *
 * Validates JSON syntax, schema conformance, non-empty bilingual fields,
 * unique IDs across all categories, valid market codes, and valid budget tiers.
 *
 * Usage:
 *   node scripts/catalog/validate-catalog.mjs [path-to-catalog.json] [optional-second-path-to-compare]
 */

import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

export const VALID_MARKETS = new Set(['VN', 'US', 'EU', 'KR', 'JP', 'GLOBAL']);
export const VALID_BUDGET_TIERS = new Set([
  'UNDER_300K',
  'MID_300K_800K',
  'PREMIUM_800K_2M',
  'LUXURY_2M_PLUS',
  'FLEXIBLE',
]);
export const VALID_RECIPIENTS = new Set(['FOR_HER', 'FOR_HIM', 'FOR_BOTH', 'ANY']);
export const VALID_SUBTLETY_LEVELS = new Set([
  'SUBTLE_EVERYDAY',
  'BALANCED',
  'PLAYFUL_STATEMENT',
]);
export const VALID_MILESTONE_KINDS = new Set([
  'DAY_MILESTONE',
  'YEAR_ANNIVERSARY',
  'COUPLE_OCCASION',
]);
export const VALID_LOVE_LANGUAGES = new Set([
  'WORDS_OF_AFFIRMATION',
  'QUALITY_TIME',
  'RECEIVING_GIFTS',
  'ACTS_OF_SERVICE',
  'PHYSICAL_TOUCH',
]);

function isNonEmptyString(val) {
  return typeof val === 'string' && val.trim().length > 0;
}

function validateLocalizedText(fieldPath, loc, errors) {
  if (!loc || typeof loc !== 'object') {
    errors.push(`${fieldPath} must be a LocalizedText object with 'vi' and 'en'`);
    return;
  }
  if (!isNonEmptyString(loc.vi)) {
    errors.push(`${fieldPath}.vi must be a non-empty string`);
  }
  if (!isNonEmptyString(loc.en)) {
    errors.push(`${fieldPath}.en must be a non-empty string`);
  }
}

function validateMarkets(fieldPath, markets, errors) {
  if (!Array.isArray(markets) || markets.length === 0) {
    errors.push(`${fieldPath}.markets must be a non-empty array of market codes`);
    return;
  }
  for (const m of markets) {
    if (!VALID_MARKETS.has(m)) {
      errors.push(`${fieldPath}.markets contains invalid market code '${m}'. Valid: ${Array.from(VALID_MARKETS).join(', ')}`);
    }
  }
}

export function validateCatalog(doc) {
  const errors = [];
  const warnings = [];
  const seenIds = new Map(); // id -> category path

  if (!doc || typeof doc !== 'object') {
    return {
      isValid: false,
      errors: ['Catalog document must be a JSON object'],
      warnings: [],
      itemCounts: {},
    };
  }

  // 1. Schema & Version
  if (doc.schemaVersion !== 1) {
    errors.push(`schemaVersion must be 1, got ${doc.schemaVersion}`);
  }
  if (!isNonEmptyString(doc.catalogVersion)) {
    errors.push(`catalogVersion must be a non-empty string`);
  }
  if (!isNonEmptyString(doc.updatedAtIso)) {
    errors.push(`updatedAtIso must be a non-empty ISO 8601 string`);
  }

  // 2. Taxonomy
  if (!doc.taxonomy || typeof doc.taxonomy !== 'object') {
    errors.push('Missing taxonomy object');
  } else {
    const requiredTaxonomyLists = [
      'markets',
      'interests',
      'occasions',
      'flowerTypes',
      'dietaryTags',
      'vibeTags',
    ];
    for (const key of requiredTaxonomyLists) {
      const list = doc.taxonomy[key];
      if (!Array.isArray(list) || list.length === 0) {
        errors.push(`taxonomy.${key} must be a non-empty array`);
      } else {
        list.forEach((opt, idx) => {
          if (!isNonEmptyString(opt.id)) {
            errors.push(`taxonomy.${key}[${idx}].id must be non-empty`);
          }
          validateLocalizedText(`taxonomy.${key}[${idx}].label`, opt.label, errors);
        });
      }
    }
  }

  function trackId(id, categoryPath) {
    if (!isNonEmptyString(id)) {
      errors.push(`${categoryPath}: id must be a non-empty string`);
      return;
    }
    if (seenIds.has(id)) {
      errors.push(`Duplicate id '${id}' found in ${categoryPath} (previously seen in ${seenIds.get(id)})`);
    } else {
      seenIds.set(id, categoryPath);
    }
  }

  // 3. Milestones
  const milestones = doc.milestones ?? [];
  if (!Array.isArray(milestones)) {
    errors.push('milestones must be an array');
  } else {
    milestones.forEach((item, idx) => {
      const p = `milestones[${idx}] (${item.id ?? 'unknown'})`;
      trackId(item.id, p);
      if (!VALID_MILESTONE_KINDS.has(item.kind)) {
        errors.push(`${p}: invalid kind '${item.kind}'. Valid: ${Array.from(VALID_MILESTONE_KINDS).join(', ')}`);
      }
      validateLocalizedText(`${p}.title`, item.title, errors);
      validateMarkets(p, item.markets, errors);
    });
  }

  // 4. Gift Combos
  const giftCombos = doc.giftCombos ?? [];
  if (!Array.isArray(giftCombos)) {
    errors.push('giftCombos must be an array');
  } else {
    giftCombos.forEach((item, idx) => {
      const p = `giftCombos[${idx}] (${item.id ?? 'unknown'})`;
      trackId(item.id, p);
      validateLocalizedText(`${p}.title`, item.title, errors);
      validateLocalizedText(`${p}.summary`, item.summary, errors);
      if (!VALID_RECIPIENTS.has(item.recipient)) {
        errors.push(`${p}: invalid recipient '${item.recipient}'. Valid: ${Array.from(VALID_RECIPIENTS).join(', ')}`);
      }
      if (!VALID_BUDGET_TIERS.has(item.budgetTier)) {
        errors.push(`${p}: invalid budgetTier '${item.budgetTier}'. Valid: ${Array.from(VALID_BUDGET_TIERS).join(', ')}`);
      }
      if (typeof item.minVnd !== 'number' || item.minVnd < 0) {
        errors.push(`${p}: minVnd must be a non-negative number`);
      }
      if (typeof item.maxVnd !== 'number' || (item.maxVnd > 0 && item.maxVnd < item.minVnd)) {
        errors.push(`${p}: maxVnd (${item.maxVnd}) must be >= minVnd (${item.minVnd})`);
      }
      validateMarkets(p, item.markets, errors);
      if (item.flowerPairing) {
        const fp = `${p}.flowerPairing`;
        if (!isNonEmptyString(item.flowerPairing.flowerTypeId)) {
          errors.push(`${fp}.flowerTypeId must be non-empty`);
        }
        validateLocalizedText(`${fp}.flowerName`, item.flowerPairing.flowerName, errors);
        validateLocalizedText(`${fp}.flowerMeaning`, item.flowerPairing.flowerMeaning, errors);
        validateLocalizedText(`${fp}.companionGift`, item.flowerPairing.companionGift, errors);
        validateLocalizedText(`${fp}.whyItWorks`, item.flowerPairing.whyItWorks, errors);
      }
    });
  }

  // 5. Couple Items
  const coupleItems = doc.coupleItems ?? [];
  if (!Array.isArray(coupleItems)) {
    errors.push('coupleItems must be an array');
  } else {
    coupleItems.forEach((item, idx) => {
      const p = `coupleItems[${idx}] (${item.id ?? 'unknown'})`;
      trackId(item.id, p);
      validateLocalizedText(`${p}.title`, item.title, errors);
      validateLocalizedText(`${p}.subtitle`, item.subtitle, errors);
      if (!VALID_SUBTLETY_LEVELS.has(item.subtlety)) {
        errors.push(`${p}: invalid subtlety '${item.subtlety}'. Valid: ${Array.from(VALID_SUBTLETY_LEVELS).join(', ')}`);
      }
      if (!VALID_BUDGET_TIERS.has(item.budgetTier)) {
        errors.push(`${p}: invalid budgetTier '${item.budgetTier}'`);
      }
      if (typeof item.minVnd !== 'number' || item.minVnd < 0) {
        errors.push(`${p}: minVnd must be a non-negative number`);
      }
      if (typeof item.maxVnd !== 'number' || (item.maxVnd > 0 && item.maxVnd < item.minVnd)) {
        errors.push(`${p}: maxVnd must be >= minVnd`);
      }
      validateMarkets(p, item.markets, errors);
    });
  }

  // 6. Dining Spots
  const diningSpots = doc.diningSpots ?? [];
  if (!Array.isArray(diningSpots)) {
    errors.push('diningSpots must be an array');
  } else {
    diningSpots.forEach((item, idx) => {
      const p = `diningSpots[${idx}] (${item.id ?? 'unknown'})`;
      trackId(item.id, p);
      validateLocalizedText(`${p}.title`, item.title, errors);
      validateLocalizedText(`${p}.cuisineCategory`, item.cuisineCategory, errors);
      if (!VALID_BUDGET_TIERS.has(item.budgetTier)) {
        errors.push(`${p}: invalid budgetTier '${item.budgetTier}'`);
      }
      validateMarkets(p, item.markets, errors);
    });
  }

  // 7. Outing Trends
  const outingTrends = doc.outingTrends ?? [];
  if (!Array.isArray(outingTrends)) {
    errors.push('outingTrends must be an array');
  } else {
    outingTrends.forEach((item, idx) => {
      const p = `outingTrends[${idx}] (${item.id ?? 'unknown'})`;
      trackId(item.id, p);
      validateLocalizedText(`${p}.title`, item.title, errors);
      validateLocalizedText(`${p}.vibeSummary`, item.vibeSummary, errors);
      if (!VALID_BUDGET_TIERS.has(item.budgetTier)) {
        errors.push(`${p}: invalid budgetTier '${item.budgetTier}'`);
      }
      validateMarkets(p, item.markets, errors);
    });
  }

  const totalItems = milestones.length + giftCombos.length + coupleItems.length + diningSpots.length + outingTrends.length;

  return {
    isValid: errors.length === 0,
    errors,
    warnings,
    itemCounts: {
      milestones: milestones.length,
      giftCombos: giftCombos.length,
      coupleItems: coupleItems.length,
      diningSpots: diningSpots.length,
      outingTrends: outingTrends.length,
      totalItems,
      totalUniqueIds: seenIds.size,
    },
  };
}

export function validateCatalogFile(filePath) {
  if (!fs.existsSync(filePath)) {
    return {
      isValid: false,
      errors: [`File does not exist: ${filePath}`],
      warnings: [],
      itemCounts: {},
    };
  }
  let raw;
  try {
    raw = fs.readFileSync(filePath, 'utf8');
  } catch (err) {
    return {
      isValid: false,
      errors: [`Failed to read file ${filePath}: ${err.message}`],
      warnings: [],
      itemCounts: {},
    };
  }
  let doc;
  try {
    doc = JSON.parse(raw);
  } catch (err) {
    return {
      isValid: false,
      errors: [`JSON syntax error in ${filePath}: ${err.message}`],
      warnings: [],
      itemCounts: {},
    };
  }
  return validateCatalog(doc);
}

// CLI Execution
if (process.argv[1] && fileURLToPath(import.meta.url) === path.resolve(process.argv[1])) {
  const args = process.argv.slice(2);
  const defaultPath = path.resolve('app/src/main/assets/catalog/inlove_catalog_v1.json');
  const targetFile = args[0] ? path.resolve(args[0]) : defaultPath;

  console.log(`Validating InLove Catalog: ${targetFile}`);
  const result = validateCatalogFile(targetFile);

  if (!result.isValid) {
    console.error(`\n❌ Catalog validation FAILED with ${result.errors.length} error(s):`);
    result.errors.forEach((err, idx) => console.error(`  ${idx + 1}. ${err}`));
    process.exit(1);
  }

  console.log(`\n✅ Catalog validation PASSED!`);
  console.log(`   - Milestones:   ${result.itemCounts.milestones}`);
  console.log(`   - Gift Combos:  ${result.itemCounts.giftCombos}`);
  console.log(`   - Couple Items: ${result.itemCounts.coupleItems}`);
  console.log(`   - Dining Spots: ${result.itemCounts.diningSpots}`);
  console.log(`   - Outing Trends:${result.itemCounts.outingTrends}`);
  console.log(`   ---------------------------------`);
  console.log(`   Total Content Items: ${result.itemCounts.totalItems}`);
  console.log(`   Total Unique IDs:    ${result.itemCounts.totalUniqueIds}`);

  // Optional: compare two files (e.g. Android vs iOS copy)
  if (args[1]) {
    const compareFile = path.resolve(args[1]);
    console.log(`\nComparing with: ${compareFile}`);
    if (!fs.existsSync(compareFile)) {
      console.error(`❌ Compare target does not exist: ${compareFile}`);
      process.exit(1);
    }
    const raw1 = fs.readFileSync(targetFile, 'utf8');
    const raw2 = fs.readFileSync(compareFile, 'utf8');
    if (raw1 !== raw2) {
      console.error(`❌ Files differ! ${targetFile} and ${compareFile} are not identical.`);
      process.exit(1);
    }
    console.log(`✅ Bundled catalog copies are 100% byte-identical!`);
  }

  process.exit(0);
}
