export interface GiftCatalogRow {
  id: string;
  title_vi: string;
  title_en: string;
  subtitle_vi: string;
  subtitle_en: string;
  markets: string[];
  occasions: string[];
  budget_tier: string;
  recipient_target: string;
  love_languages: string[];
  tags: string[];
  flower_pairing: string;
  estimated_price_vnd: number;
  estimated_price_usd: number;
  is_featured: boolean;
  is_active: boolean;
}

/**
 * Serializes Admin-managed gift rows into the exact schemaVersion=1 LoveCatalogDocument
 * consumed by Android (`:shared`'s `LoveCatalogJson`) and iOS (`IosLoveCatalogService`).
 */
export function buildLoveCatalogDocument(rows: GiftCatalogRow[], version: number) {
  const active = rows.filter((r) => r.is_active);
  return {
    schemaVersion: 1,
    catalogVersion: version,
    items: active.map((r) => ({
      id: r.id,
      title: { vi: r.title_vi, en: r.title_en },
      subtitle: { vi: r.subtitle_vi, en: r.subtitle_en },
      markets: r.markets.length ? r.markets : ['GLOBAL'],
      occasions: r.occasions.length ? r.occasions : ['ANNIVERSARY'],
      budgetTier: r.budget_tier || 'MID_300K_800K',
      recipientTarget: r.recipient_target || 'BOTH',
      loveLanguages: r.love_languages.length ? r.love_languages : ['QUALITY_TIME'],
      tags: r.tags,
      flowerPairing: r.flower_pairing,
      estimatedPriceVnd: r.estimated_price_vnd,
      estimatedPriceUsd: Number(r.estimated_price_usd),
      isFeatured: r.is_featured,
      sourceOrigin: 'REMOTE_DYNAMIC',
    })),
  };
}
