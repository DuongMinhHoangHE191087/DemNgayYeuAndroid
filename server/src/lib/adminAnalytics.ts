export const SKU_PRICE_USD: Record<'vip_monthly' | 'vip_yearly' | 'vip_lifetime', number> = {
  vip_monthly: 2.99,
  vip_yearly: 17.99,
  vip_lifetime: 39.99,
};

export const COUNTRY_DEFAULT_ECPM_USD: Record<string, number> = {
  US: 8.5,
  GB: 6.2,
  AU: 6.5,
  CA: 6.0,
  JP: 5.5,
  KR: 5.2,
  SG: 4.8,
  DE: 5.0,
  FR: 4.5,
  VN: 1.8,
  TH: 2.0,
  ID: 1.6,
  PH: 1.7,
  GLOBAL: 2.5,
};

export function estimateAdImpressionRevenueUsd(countryCode: string, impressions: number): number {
  const norm = (countryCode || 'GLOBAL').toUpperCase();
  const ecpm = COUNTRY_DEFAULT_ECPM_USD[norm] ?? COUNTRY_DEFAULT_ECPM_USD.GLOBAL;
  return Number((((Math.max(0, impressions) / 1000) * ecpm)).toFixed(4));
}

export interface EffectiveEntitlementInput {
  revokedByAdmin: boolean;
  isTestUser: boolean;
  planOverrideSku: string | null;
  planOverrideExpiresAt: string | null;
  activeStoreBinding: { product_id: string; expires_at: string | null } | null;
  nowMs: number;
}

export interface EffectiveEntitlementOutput {
  isVip: boolean;
  activeProductId: string | null;
  expiresAtIso: string | null;
  entitlementSource: 'none' | 'revoked_by_admin' | 'test_account' | 'admin_override' | 'store';
}

export function resolveEffectiveEntitlement(input: EffectiveEntitlementInput): EffectiveEntitlementOutput {
  if (input.revokedByAdmin) {
    return {
      isVip: false,
      activeProductId: null,
      expiresAtIso: null,
      entitlementSource: 'revoked_by_admin',
    };
  }

  const overrideNotExpired =
    Boolean(input.planOverrideSku) &&
    (!input.planOverrideExpiresAt || Date.parse(input.planOverrideExpiresAt) > input.nowMs);

  if (overrideNotExpired && input.planOverrideSku) {
    return {
      isVip: true,
      activeProductId: input.planOverrideSku,
      expiresAtIso: input.planOverrideExpiresAt,
      entitlementSource: input.isTestUser ? 'test_account' : 'admin_override',
    };
  }

  if (input.isTestUser) {
    return {
      isVip: true,
      activeProductId: 'vip_lifetime',
      expiresAtIso: null,
      entitlementSource: 'test_account',
    };
  }

  if (input.activeStoreBinding) {
    return {
      isVip: true,
      activeProductId: input.activeStoreBinding.product_id,
      expiresAtIso: input.activeStoreBinding.expires_at,
      entitlementSource: 'store',
    };
  }

  return {
    isVip: false,
    activeProductId: null,
    expiresAtIso: null,
    entitlementSource: 'none',
  };
}

export interface AnalyticsUserRow {
  uid: string;
  country_code: string;
  iana_timezone: string;
  is_banned: boolean;
  is_test_user?: boolean;
  last_active_at: string;
  created_at: string;
}

export interface AnalyticsDeviceRow {
  uid: string;
  platform: 'android' | 'ios';
}

export interface AnalyticsEntitlementRow {
  uid: string;
  is_vip: boolean;
  active_product_id: string | null;
}

export interface AnalyticsRevenueRow {
  uid: string | null;
  platform: 'google' | 'apple' | 'manual';
  product_id: 'vip_monthly' | 'vip_yearly' | 'vip_lifetime';
  event_type: 'purchase' | 'renewal' | 'refund' | 'manual_comp';
  environment: 'Production' | 'Sandbox';
  country_code: string;
  gross_amount_usd: number;
  net_amount_usd: number;
  occurred_at: string;
}

export interface AnalyticsAdTelemetryRow {
  stat_date: string;
  platform: 'android' | 'ios';
  country_code: string;
  ad_format: 'banner' | 'interstitial' | 'app_open' | 'rewarded';
  impressions: number;
  clicks: number;
  estimated_revenue_usd: number;
}

export interface AnalyticsHolidayRow {
  countries: string[];
  is_active: boolean;
}

export interface GrowthInsight {
  id: string;
  severity: 'info' | 'opportunity' | 'warning';
  titleVi: string;
  titleEn: string;
  detailVi: string;
  detailEn: string;
}

export function computeAdminAnalytics(params: {
  users: AnalyticsUserRow[];
  devices: AnalyticsDeviceRow[];
  entitlements: AnalyticsEntitlementRow[];
  revenueEvents: AnalyticsRevenueRow[];
  adTelemetry: AnalyticsAdTelemetryRow[];
  holidays: AnalyticsHolidayRow[];
  openAbuseAlertsCount: number;
  days: number;
  nowMs?: number;
}) {
  const nowMs = params.nowMs ?? Date.now();
  const dayMs = 86_400_000;
  const windowDays = Math.min(Math.max(params.days || 30, 7), 90);
  const windowStartMs = nowMs - windowDays * dayMs;
  const todayIso = new Date(nowMs).toISOString().slice(0, 10);

  const vipSet = new Set(params.entitlements.filter((e) => e.is_vip).map((e) => e.uid));
  const vipSkuMap = new Map(params.entitlements.map((e) => [e.uid, e.active_product_id]));

  let newUsersToday = 0;
  let newUsers7d = 0;
  let newUsers30d = 0;
  let dau = 0;
  let wau = 0;
  let mau = 0;
  let testUsers = 0;
  let bannedUsers = 0;

  const userCountryMap = new Map<string, string>();
  const countryBuckets = new Map<
    string,
    {
      users: number;
      vips: number;
      iapGrossUsd: number;
      adImpressions: number;
      adsRevenueUsd: number;
      tzCounts: Map<string, number>;
    }
  >();

  const ensureBucket = (cc: string) => {
    const key = (cc || 'GLOBAL').toUpperCase();
    let b = countryBuckets.get(key);
    if (!b) {
      b = { users: 0, vips: 0, iapGrossUsd: 0, adImpressions: 0, adsRevenueUsd: 0, tzCounts: new Map() };
      countryBuckets.set(key, b);
    }
    return b;
  };

  for (const u of params.users) {
    const cc = (u.country_code || 'GLOBAL').toUpperCase();
    userCountryMap.set(u.uid, cc);
    const createdMs = Date.parse(u.created_at);
    const activeMs = Date.parse(u.last_active_at);

    if (u.created_at?.slice(0, 10) === todayIso) newUsersToday += 1;
    if (Number.isFinite(createdMs) && nowMs - createdMs <= 7 * dayMs) newUsers7d += 1;
    if (Number.isFinite(createdMs) && nowMs - createdMs <= 30 * dayMs) newUsers30d += 1;

    if (Number.isFinite(activeMs) && nowMs - activeMs <= dayMs) dau += 1;
    if (Number.isFinite(activeMs) && nowMs - activeMs <= 7 * dayMs) wau += 1;
    if (Number.isFinite(activeMs) && nowMs - activeMs <= 30 * dayMs) mau += 1;

    if (u.is_test_user) testUsers += 1;
    if (u.is_banned) bannedUsers += 1;

    const b = ensureBucket(cc);
    b.users += 1;
    if (vipSet.has(u.uid)) b.vips += 1;
    if (u.iana_timezone) {
      b.tzCounts.set(u.iana_timezone, (b.tzCounts.get(u.iana_timezone) ?? 0) + 1);
    }
  }

  let androidDevices = 0;
  let iosDevices = 0;
  for (const d of params.devices) {
    if (d.platform === 'android') androidDevices += 1;
    else if (d.platform === 'ios') iosDevices += 1;
  }

  // Daily trend skeleton
  const dailyMap = new Map<
    string,
    { date: string; newUsers: number; iapRevenueUsd: number; adsRevenueUsd: number; impressions: number }
  >();
  for (let i = windowDays - 1; i >= 0; i--) {
    const iso = new Date(nowMs - i * dayMs).toISOString().slice(0, 10);
    dailyMap.set(iso, { date: iso, newUsers: 0, iapRevenueUsd: 0, adsRevenueUsd: 0, impressions: 0 });
  }
  for (const u of params.users) {
    const iso = u.created_at?.slice(0, 10);
    const day = iso ? dailyMap.get(iso) : undefined;
    if (day) day.newUsers += 1;
  }

  // IAP Revenue aggregation (Production paid events only; Sandbox & manual_comp tracked separately)
  let iapGrossUsd = 0;
  let iapNetUsd = 0;
  let paidPurchaseCount = 0;
  let refundCount = 0;
  let manualCompCount = 0;

  const bySku: Record<string, { grossUsd: number; count: number }> = {
    vip_monthly: { grossUsd: 0, count: 0 },
    vip_yearly: { grossUsd: 0, count: 0 },
    vip_lifetime: { grossUsd: 0, count: 0 },
  };
  const byPlatform: Record<string, number> = { google: 0, apple: 0, manual: 0 };

  for (const ev of params.revenueEvents) {
    const evMs = Date.parse(ev.occurred_at);
    if (ev.environment === 'Sandbox') continue;

    if (ev.event_type === 'manual_comp') {
      manualCompCount += 1;
      continue;
    }

    const gross = Number(ev.gross_amount_usd) || 0;
    const net = Number(ev.net_amount_usd) || 0;

    if (ev.event_type === 'refund') {
      refundCount += 1;
      iapGrossUsd -= Math.abs(gross);
      iapNetUsd -= Math.abs(net);
      continue;
    }

    paidPurchaseCount += 1;
    if (!Number.isFinite(evMs) || evMs >= windowStartMs) {
      iapGrossUsd += gross;
      iapNetUsd += net;
      if (bySku[ev.product_id]) {
        bySku[ev.product_id].grossUsd += gross;
        bySku[ev.product_id].count += 1;
      }
      byPlatform[ev.platform] = (byPlatform[ev.platform] ?? 0) + gross;

      const cc = (ev.country_code || (ev.uid ? userCountryMap.get(ev.uid) : undefined) || 'GLOBAL').toUpperCase();
      ensureBucket(cc).iapGrossUsd += gross;

      const day = dailyMap.get(ev.occurred_at.slice(0, 10));
      if (day) day.iapRevenueUsd += gross;
    }
  }

  // Estimated MRR from active store subscriptions
  let estimatedMrrUsd = 0;
  for (const uid of vipSet) {
    const sku = vipSkuMap.get(uid);
    if (sku === 'vip_monthly') estimatedMrrUsd += SKU_PRICE_USD.vip_monthly;
    else if (sku === 'vip_yearly') estimatedMrrUsd += SKU_PRICE_USD.vip_yearly / 12;
  }

  // Ads Telemetry aggregation
  let totalAdImpressions = 0;
  let totalAdClicks = 0;
  let adsRevenueUsd = 0;
  const byAdFormat: Record<string, { impressions: number; clicks: number; revenueUsd: number }> = {
    banner: { impressions: 0, clicks: 0, revenueUsd: 0 },
    interstitial: { impressions: 0, clicks: 0, revenueUsd: 0 },
    app_open: { impressions: 0, clicks: 0, revenueUsd: 0 },
    rewarded: { impressions: 0, clicks: 0, revenueUsd: 0 },
  };

  for (const row of params.adTelemetry) {
    const rowMs = Date.parse(`${row.stat_date}T00:00:00Z`);
    if (Number.isFinite(rowMs) && rowMs < windowStartMs) continue;

    const imp = Number(row.impressions) || 0;
    const clk = Number(row.clicks) || 0;
    const rev = Number(row.estimated_revenue_usd) || 0;
    totalAdImpressions += imp;
    totalAdClicks += clk;
    adsRevenueUsd += rev;

    if (byAdFormat[row.ad_format]) {
      byAdFormat[row.ad_format].impressions += imp;
      byAdFormat[row.ad_format].clicks += clk;
      byAdFormat[row.ad_format].revenueUsd += rev;
    }
    const b = ensureBucket(row.country_code);
    b.adImpressions += imp;
    b.adsRevenueUsd += rev;

    const day = dailyMap.get(row.stat_date);
    if (day) {
      day.adsRevenueUsd += rev;
      day.impressions += imp;
    }
  }

  const totalUsers = params.users.length;
  const countries = Array.from(countryBuckets.entries())
    .map(([countryCode, b]) => {
      const topTimezone =
        Array.from(b.tzCounts.entries()).sort((a, z) => z[1] - a[1])[0]?.[0] ?? 'UTC';
      const totalRev = b.iapGrossUsd + b.adsRevenueUsd;
      return {
        countryCode,
        users: b.users,
        sharePct: totalUsers > 0 ? Number(((b.users / totalUsers) * 100).toFixed(1)) : 0,
        vips: b.vips,
        conversionPct: b.users > 0 ? Number(((b.vips / b.users) * 100).toFixed(1)) : 0,
        iapGrossUsd: Number(b.iapGrossUsd.toFixed(2)),
        adImpressions: b.adImpressions,
        adsRevenueUsd: Number(b.adsRevenueUsd.toFixed(2)),
        totalRevenueUsd: Number(totalRev.toFixed(2)),
        topTimezone,
      };
    })
    .sort((a, b) => b.users - a.users || b.totalRevenueUsd - a.totalRevenueUsd);

  // Actionable App Growth Insights
  const insights: GrowthInsight[] = [];
  const coveredCountries = new Set(
    params.holidays.filter((h) => h.is_active).flatMap((h) => h.countries.map((c) => c.toUpperCase())),
  );

  for (const c of countries.slice(0, 5)) {
    if (c.countryCode !== 'GLOBAL' && c.sharePct >= 10 && !coveredCountries.has(c.countryCode)) {
      insights.push({
        id: `missing_holiday_${c.countryCode}`,
        severity: 'opportunity',
        titleVi: `Thị trường ${c.countryCode} chiếm ${c.sharePct}% user nhưng chưa có ngày lễ riêng`,
        titleEn: `${c.countryCode} represents ${c.sharePct}% of users without localized holidays`,
        detailVi: `Thêm ngày lễ đặc trưng của ${c.countryCode} trong tab Ngày lễ để tăng tỷ lệ mở app và giữ chân cặp đôi.`,
        detailEn: `Add regional couple holidays for ${c.countryCode} to boost daily retention.`,
      });
    }
  }

  const topRevenueCountry = [...countries].sort((a, b) => b.totalRevenueUsd - a.totalRevenueUsd)[0];
  if (topRevenueCountry && topRevenueCountry.totalRevenueUsd > 0) {
    insights.push({
      id: `top_rev_${topRevenueCountry.countryCode}`,
      severity: 'info',
      titleVi: `${topRevenueCountry.countryCode} dẫn đầu doanh thu ($${topRevenueCountry.totalRevenueUsd.toFixed(2)})`,
      titleEn: `${topRevenueCountry.countryCode} leads total revenue ($${topRevenueCountry.totalRevenueUsd.toFixed(2)})`,
      detailVi: `Tỷ lệ VIP đạt ${topRevenueCountry.conversionPct}%. Ưu tiên tối ưu ASO & gói gợi ý quà cho thị trường này.`,
      detailEn: `VIP conversion is ${topRevenueCountry.conversionPct}%. Prioritize ASO and gift picks for this market.`,
    });
  }

  const refundRatePct = paidPurchaseCount > 0 ? Number(((refundCount / paidPurchaseCount) * 100).toFixed(1)) : 0;
  if (params.openAbuseAlertsCount > 0 || refundRatePct >= 5) {
    insights.push({
      id: 'abuse_or_refund_alert',
      severity: 'warning',
      titleVi: `Cần rà soát ${params.openAbuseAlertsCount} cảnh báo lạm dụng / ${refundRatePct}% hoàn tiền`,
      titleEn: `Review ${params.openAbuseAlertsCount} open abuse alerts / ${refundRatePct}% refund rate`,
      detailVi: 'Kiểm tra tab Chống lạm dụng VIP để thu hồi quyền đối với các giao dịch hoàn tiền hoặc khôi phục nhiều máy.',
      detailEn: 'Check the Anti-Abuse tab to revoke refunded or multi-device shared subscriptions.',
    });
  }

  const activeVips = vipSet.size;
  const vipConversionPct = totalUsers > 0 ? Number(((activeVips / totalUsers) * 100).toFixed(1)) : 0;

  return {
    windowDays,
    kpis: {
      totalUsers,
      newUsersToday,
      newUsers7d,
      newUsers30d,
      dau,
      wau,
      mau,
      activeVips,
      testUsers,
      bannedUsers,
      vipConversionPct,
      platformSplit: { android: androidDevices, ios: iosDevices },
    },
    revenue: {
      iapGrossUsd: Number(Math.max(0, iapGrossUsd).toFixed(2)),
      iapNetUsd: Number(Math.max(0, iapNetUsd).toFixed(2)),
      adsRevenueUsd: Number(adsRevenueUsd.toFixed(2)),
      totalCombinedRevenueUsd: Number((Math.max(0, iapGrossUsd) + adsRevenueUsd).toFixed(2)),
      estimatedMrrUsd: Number(estimatedMrrUsd.toFixed(2)),
      totalAdImpressions,
      totalAdClicks,
      adCtrPct: totalAdImpressions > 0 ? Number(((totalAdClicks / totalAdImpressions) * 100).toFixed(2)) : 0,
      paidPurchaseCount,
      refundCount,
      refundRatePct,
      manualCompCount,
      bySku,
      byPlatform,
      byAdFormat,
    },
    countries,
    dailySeries: Array.from(dailyMap.values()).map((d) => ({
      ...d,
      iapRevenueUsd: Number(d.iapRevenueUsd.toFixed(2)),
      adsRevenueUsd: Number(d.adsRevenueUsd.toFixed(2)),
    })),
    insights,
  };
}
