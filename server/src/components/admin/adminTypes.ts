export interface OverviewData {
  admin: { uid: string; email: string };
  stats: {
    totalUsers: number;
    activeCouples: number;
    activeVips: number;
    openAbuseAlerts: number;
    totalHolidays: number;
    totalGifts: number;
  };
  config: RemoteConfigRow | null;
  recentAudit: Array<{
    id: string;
    admin_email: string;
    action: string;
    target_id: string;
    reason: string;
    created_at: string;
  }>;
}

export interface RemoteConfigRow {
  catalog_version: number;
  holidays_version: number;
  notifications_version: number;
  min_supported_version_android: number;
  min_supported_version_ios: number;
  ad_policy_json: {
    androidAdsEnabled: boolean;
    iosAdsEnabled: boolean;
    sessionWarmupMs: number;
    interstitialCooldownMs: number;
    maxInterstitialsPerSession: number;
    rewardedAdFreeHours: number;
    bannerEnabled: boolean;
    appOpenEnabled: boolean;
  };
}

export interface AdminUserRow {
  uid: string;
  email: string | null;
  display_name: string;
  country_code: string;
  iana_timezone: string;
  locale: string;
  is_banned: boolean;
  ban_reason: string | null;
  is_test_user: boolean;
  test_notes: string;
  ads_override: 'default' | 'force_show' | 'force_hide';
  plan_override_sku: string | null;
  plan_override_expires_at: string | null;
  plan_override_reason: string;
  last_active_at: string;
  created_at: string;
  deviceCount: number;
  platforms: string[];
  entitlement: {
    is_vip: boolean;
    active_product_id: string | null;
    revoked_by_admin: boolean;
    expires_at?: string | null;
  } | null;
  purchases: Array<{
    purchase_key: string;
    platform: string;
    product_id: string;
    status: string;
    restore_count: number;
  }>;
}

export interface AdminUserDetail {
  user: AdminUserRow;
  firebaseAuth: {
    disabled: boolean;
    emailVerified: boolean;
    lastSignInTime: string | null;
    creationTime: string | null;
    providers: string[];
  } | null;
  devices: Array<{
    id: string;
    platform: string;
    device_hash: string;
    app_version: string;
    country_code: string;
    iana_timezone: string;
    last_seen_at: string;
  }>;
  entitlement: {
    is_vip: boolean;
    active_product_id: string | null;
    revoked_by_admin: boolean;
    expires_at: string | null;
  } | null;
  purchases: Array<{
    purchase_key: string;
    platform: string;
    product_id: string;
    status: string;
    environment: string;
    restore_count: number;
    bound_at: string;
  }>;
  restoreAttempts: Array<{
    id: string;
    outcome: string;
    device_hash: string;
    created_at: string;
  }>;
  abuseAlerts: AbuseAlertRow[];
  couple: {
    id: string;
    user1_uid: string;
    user2_uid: string;
    status: string;
    start_date: string | null;
  } | null;
}

export interface CountryMetric {
  countryCode: string;
  users: number;
  sharePct: number;
  vips: number;
  conversionPct: number;
  iapGrossUsd: number;
  adImpressions: number;
  adsRevenueUsd: number;
  totalRevenueUsd: number;
  topTimezone: string;
}

export interface DailyMetricPoint {
  date: string;
  newUsers: number;
  iapRevenueUsd: number;
  adsRevenueUsd: number;
  impressions: number;
}

export interface GrowthInsight {
  id: string;
  severity: 'info' | 'opportunity' | 'warning';
  titleVi: string;
  titleEn: string;
  detailVi: string;
  detailEn: string;
}

export interface AnalyticsDashboardData {
  windowDays: number;
  kpis: {
    totalUsers: number;
    newUsersToday: number;
    newUsers7d: number;
    newUsers30d: number;
    dau: number;
    wau: number;
    mau: number;
    activeVips: number;
    testUsers: number;
    bannedUsers: number;
    vipConversionPct: number;
    platformSplit: { android: number; ios: number };
  };
  revenue: {
    iapGrossUsd: number;
    iapNetUsd: number;
    adsRevenueUsd: number;
    totalCombinedRevenueUsd: number;
    estimatedMrrUsd: number;
    totalAdImpressions: number;
    totalAdClicks: number;
    adCtrPct: number;
    paidPurchaseCount: number;
    refundCount: number;
    refundRatePct: number;
    manualCompCount: number;
    bySku: Record<string, { grossUsd: number; count: number }>;
    byPlatform: Record<string, number>;
    byAdFormat: Record<string, { impressions: number; clicks: number; revenueUsd: number }>;
  };
  countries: CountryMetric[];
  dailySeries: DailyMetricPoint[];
  insights: GrowthInsight[];
}

export interface AbuseAlertRow {
  id: string;
  uid: string;
  purchase_key: string;
  alert_type: string;
  severity: string;
  details: Record<string, unknown>;
  resolved: boolean;
  created_at: string;
}

export interface HolidayItem {
  id: string;
  code: string;
  title_vi: string;
  title_en: string;
  description_vi: string;
  description_en: string;
  month: number;
  day: number;
  is_lunar: boolean;
  countries: string[];
  is_active: boolean;
}

export interface GiftItem {
  id: string;
  title_vi: string;
  title_en: string;
  subtitle_vi: string;
  subtitle_en: string;
  markets: string[];
  occasions: string[];
  budget_tier: string;
  recipient_target: string;
  estimated_price_vnd: number;
  estimated_price_usd: number;
  is_featured: boolean;
  is_active: boolean;
}

export interface NotificationTemplateItem {
  id: string;
  category: string;
  countries: string[];
  title_vi: string;
  body_vi: string;
  title_en: string;
  body_en: string;
  deeplink: string;
  priority: number;
  is_active: boolean;
}

export interface AdminCoupleRow {
  id: string;
  user1_uid: string;
  user2_uid: string;
  status: string;
  start_date: string | null;
  sync_version: number;
  updated_at: string;
  partner1: { uid: string; email: string | null; display_name: string; country_code: string };
  partner2: { uid: string; email: string | null; display_name: string; country_code: string };
}

export interface RevenueEventRow {
  id: string;
  uid: string | null;
  platform: string;
  product_id: string;
  event_type: string;
  environment: string;
  country_code: string;
  gross_amount_usd: number;
  net_amount_usd: number;
  occurred_at: string;
}

export type AdminFetch = <T>(path: string, init?: RequestInit) => Promise<T>;
