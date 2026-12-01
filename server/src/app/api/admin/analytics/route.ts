import { NextResponse, type NextRequest } from 'next/server';
import {
  computeAdminAnalytics,
  type AnalyticsAdTelemetryRow,
  type AnalyticsDeviceRow,
  type AnalyticsEntitlementRow,
  type AnalyticsHolidayRow,
  type AnalyticsRevenueRow,
  type AnalyticsUserRow,
} from '@/lib/adminAnalytics';
import { jsonError, requireAdminAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const daysParam = Number(req.nextUrl.searchParams.get('days') ?? 30);
    const days = Number.isFinite(daysParam) ? Math.min(Math.max(daysParam, 7), 90) : 30;
    const supabase = getSupabaseAdmin();

    const [
      { data: users, error: uErr },
      { data: devices },
      { data: entitlements },
      { data: revenueEvents },
      { data: adTelemetry },
      { data: holidays },
      { count: openAbuseAlertsCount },
    ] = await Promise.all([
      supabase
        .from('users')
        .select('uid, country_code, iana_timezone, is_banned, is_test_user, last_active_at, created_at'),
      supabase.from('user_devices').select('uid, platform'),
      supabase.from('entitlement_snapshots').select('uid, is_vip, active_product_id'),
      supabase
        .from('revenue_events')
        .select('uid, platform, product_id, event_type, environment, country_code, gross_amount_usd, net_amount_usd, occurred_at')
        .order('occurred_at', { ascending: false })
        .limit(5000),
      supabase
        .from('ad_telemetry_daily')
        .select('stat_date, platform, country_code, ad_format, impressions, clicks, estimated_revenue_usd')
        .order('stat_date', { ascending: false })
        .limit(3000),
      supabase.from('global_holidays').select('countries, is_active'),
      supabase.from('entitlement_abuse_alerts').select('id', { count: 'exact', head: true }).eq('resolved', false),
    ]);

    if (uErr) throw new Error(uErr.message);

    const analytics = computeAdminAnalytics({
      users: (users ?? []) as AnalyticsUserRow[],
      devices: (devices ?? []) as AnalyticsDeviceRow[],
      entitlements: (entitlements ?? []) as AnalyticsEntitlementRow[],
      revenueEvents: (revenueEvents ?? []) as AnalyticsRevenueRow[],
      adTelemetry: (adTelemetry ?? []) as AnalyticsAdTelemetryRow[],
      holidays: (holidays ?? []) as AnalyticsHolidayRow[],
      openAbuseAlertsCount: openAbuseAlertsCount ?? 0,
      days,
    });

    return NextResponse.json(analytics);
  } catch (err) {
    return jsonError(err);
  }
}
