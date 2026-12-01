import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const AdsLogSchema = z.object({
  statDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/),
  platform: z.enum(['android', 'ios']),
  countryCode: z.string().min(2).max(8).default('GLOBAL'),
  adFormat: z.enum(['banner', 'interstitial', 'app_open', 'rewarded']),
  impressions: z.number().int().min(0),
  clicks: z.number().int().min(0),
  revenueUsd: z.number().min(0).max(100000),
});

export async function POST(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const parsed = AdsLogSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid ads telemetry log');
    }
    const d = parsed.data;
    const country = d.countryCode.toUpperCase();

    const { error } = await getSupabaseAdmin()
      .from('ad_telemetry_daily')
      .upsert(
        {
          stat_date: d.statDate,
          platform: d.platform,
          country_code: country,
          ad_format: d.adFormat,
          impressions: d.impressions,
          clicks: d.clicks,
          estimated_revenue_usd: d.revenueUsd,
          updated_at: new Date().toISOString(),
        },
        { onConflict: 'stat_date,platform,country_code,ad_format' },
      );

    if (error) throw new HttpApiError(500, 'DB_ERROR', error.message);

    await logAdminAction({
      admin,
      action: 'analytics.ads_log',
      targetType: 'ad_telemetry_daily',
      targetId: `${d.statDate}:${d.platform}:${country}:${d.adFormat}`,
      payload: d,
    });

    return NextResponse.json({ ok: true });
  } catch (err) {
    return jsonError(err);
  }
}
