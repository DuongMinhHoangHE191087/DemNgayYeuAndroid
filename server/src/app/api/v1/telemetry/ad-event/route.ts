import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { estimateAdImpressionRevenueUsd } from '@/lib/adminAnalytics';
import { enforceRateLimit, hashIp, HttpApiError, jsonError, tryOptionalUserAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const AdEventSchema = z.object({
  platform: z.enum(['android', 'ios']),
  countryCode: z.string().min(2).max(8).default('GLOBAL'),
  adFormat: z.enum(['banner', 'interstitial', 'app_open', 'rewarded']),
  event: z.enum(['impression', 'click', 'rewarded_complete']),
  estimatedRevenueUsd: z.number().min(0).max(5).optional(),
});

export async function POST(req: NextRequest) {
  try {
    const actor = await tryOptionalUserAuth(req);
    const ipHash = hashIp(req);
    await enforceRateLimit(`ad_tel:${actor?.uid ?? ipHash}`, 120, 60);

    const parsed = AdEventSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid ad event');
    }

    const d = parsed.data;
    const isImp = d.event === 'impression' || d.event === 'rewarded_complete';
    const impressions = isImp ? 1 : 0;
    const clicks = d.event === 'click' ? 1 : 0;
    const revUsd =
      d.estimatedRevenueUsd !== undefined
        ? d.estimatedRevenueUsd
        : isImp
          ? estimateAdImpressionRevenueUsd(d.countryCode, 1)
          : 0;

    const todayIso = new Date().toISOString().slice(0, 10);
    const { error } = await getSupabaseAdmin().rpc('increment_ad_telemetry', {
      p_date: todayIso,
      p_platform: d.platform,
      p_country: d.countryCode.toUpperCase(),
      p_format: d.adFormat,
      p_impressions: impressions,
      p_clicks: clicks,
      p_rev_usd: revUsd,
    });

    if (error) throw new HttpApiError(500, 'TELEMETRY_ERROR', error.message);
    return NextResponse.json({ ok: true });
  } catch (err) {
    return jsonError(err);
  }
}
