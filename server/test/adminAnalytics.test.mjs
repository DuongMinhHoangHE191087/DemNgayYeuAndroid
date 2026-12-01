import assert from 'node:assert/strict';
import test from 'node:test';
import {
  computeAdminAnalytics,
  estimateAdImpressionRevenueUsd,
  resolveEffectiveEntitlement,
} from '../src/lib/adminAnalytics.ts';

test('resolveEffectiveEntitlement prioritizes admin revoke > override > tester > store', () => {
  const nowMs = Date.parse('2026-11-29T12:00:00Z');

  const revoked = resolveEffectiveEntitlement({
    revokedByAdmin: true,
    isTestUser: true,
    planOverrideSku: 'vip_lifetime',
    planOverrideExpiresAt: null,
    activeStoreBinding: { product_id: 'vip_yearly', expires_at: null },
    nowMs,
  });
  assert.equal(revoked.isVip, false);
  assert.equal(revoked.entitlementSource, 'revoked_by_admin');

  const tester = resolveEffectiveEntitlement({
    revokedByAdmin: false,
    isTestUser: true,
    planOverrideSku: null,
    planOverrideExpiresAt: null,
    activeStoreBinding: null,
    nowMs,
  });
  assert.equal(tester.isVip, true);
  assert.equal(tester.activeProductId, 'vip_lifetime');
  assert.equal(tester.entitlementSource, 'test_account');

  const expiredOverrideFallsBack = resolveEffectiveEntitlement({
    revokedByAdmin: false,
    isTestUser: false,
    planOverrideSku: 'vip_monthly',
    planOverrideExpiresAt: '2026-11-01T00:00:00Z',
    activeStoreBinding: { product_id: 'vip_yearly', expires_at: '2027-11-01T00:00:00Z' },
    nowMs,
  });
  assert.equal(expiredOverrideFallsBack.isVip, true);
  assert.equal(expiredOverrideFallsBack.activeProductId, 'vip_yearly');
  assert.equal(expiredOverrideFallsBack.entitlementSource, 'store');
});

test('computeAdminAnalytics computes IAP + Ads revenue, MRR, country breakdown, and missing-holiday insights', () => {
  const nowMs = Date.parse('2026-11-29T12:00:00Z');
  const analytics = computeAdminAnalytics({
    users: [
      { uid: 'u1', country_code: 'VN', iana_timezone: 'Asia/Ho_Chi_Minh', is_banned: false, is_test_user: false, last_active_at: '2026-11-29T10:00:00Z', created_at: '2026-11-29T08:00:00Z' },
      { uid: 'u2', country_code: 'VN', iana_timezone: 'Asia/Ho_Chi_Minh', is_banned: false, is_test_user: true, last_active_at: '2026-11-25T10:00:00Z', created_at: '2026-11-20T08:00:00Z' },
      { uid: 'u3', country_code: 'JP', iana_timezone: 'Asia/Tokyo', is_banned: false, is_test_user: false, last_active_at: '2026-11-29T09:00:00Z', created_at: '2026-11-28T08:00:00Z' },
    ],
    devices: [
      { uid: 'u1', platform: 'android' },
      { uid: 'u2', platform: 'android' },
      { uid: 'u3', platform: 'ios' },
    ],
    entitlements: [
      { uid: 'u1', is_vip: true, active_product_id: 'vip_monthly' },
      { uid: 'u2', is_vip: true, active_product_id: 'vip_lifetime' },
    ],
    revenueEvents: [
      { uid: 'u1', platform: 'google', product_id: 'vip_monthly', event_type: 'purchase', environment: 'Production', country_code: 'VN', gross_amount_usd: 2.99, net_amount_usd: 2.54, occurred_at: '2026-11-29T09:00:00Z' },
      { uid: 'u2', platform: 'manual', product_id: 'vip_lifetime', event_type: 'manual_comp', environment: 'Production', country_code: 'VN', gross_amount_usd: 39.99, net_amount_usd: 0, occurred_at: '2026-11-28T09:00:00Z' },
      { uid: 'u3', platform: 'apple', product_id: 'vip_yearly', event_type: 'purchase', environment: 'Sandbox', country_code: 'JP', gross_amount_usd: 17.99, net_amount_usd: 15.29, occurred_at: '2026-11-28T09:00:00Z' },
    ],
    adTelemetry: [
      { stat_date: '2026-11-29', platform: 'ios', country_code: 'JP', ad_format: 'banner', impressions: 1000, clicks: 20, estimated_revenue_usd: 5.5 },
    ],
    holidays: [{ countries: ['VN'], is_active: true }],
    openAbuseAlertsCount: 1,
    days: 30,
    nowMs,
  });

  assert.equal(analytics.kpis.totalUsers, 3);
  assert.equal(analytics.kpis.testUsers, 1);
  assert.equal(analytics.kpis.dau, 2);
  assert.equal(analytics.revenue.iapGrossUsd, 2.99);
  assert.equal(analytics.revenue.adsRevenueUsd, 5.5);
  assert.equal(analytics.revenue.totalCombinedRevenueUsd, 8.49);
  assert.equal(analytics.revenue.estimatedMrrUsd, 2.99);
  assert.equal(analytics.revenue.manualCompCount, 1);
  assert.equal(analytics.countries[0].countryCode, 'VN');
  assert.ok(analytics.insights.some((i) => i.id === 'missing_holiday_JP'));
  assert.ok(analytics.insights.some((i) => i.id === 'abuse_or_refund_alert'));
});

test('estimateAdImpressionRevenueUsd scales by country eCPM', () => {
  assert.equal(estimateAdImpressionRevenueUsd('US', 1000), 8.5);
  assert.equal(estimateAdImpressionRevenueUsd('VN', 1000), 1.8);
});
