import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

const ConfigSchema = z.object({
  adPolicy: z.object({
    androidAdsEnabled: z.boolean(),
    iosAdsEnabled: z.boolean(),
    sessionWarmupMs: z.number().int().min(30000).max(300000),
    interstitialCooldownMs: z.number().int().min(60000).max(600000),
    maxInterstitialsPerSession: z.number().int().min(0).max(5),
    rewardedAdFreeHours: z.number().int().min(1).max(72),
    bannerEnabled: z.boolean(),
    appOpenEnabled: z.boolean(),
  }),
  minSupportedVersionAndroid: z.number().int().min(1),
  minSupportedVersionIos: z.number().int().min(1),
});

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const { data, error } = await getSupabaseAdmin()
      .from('remote_app_config')
      .select('*')
      .eq('id', 1)
      .maybeSingle();
    if (error) throw new Error(error.message);
    return NextResponse.json({ config: data });
  } catch (err) {
    return jsonError(err);
  }
}

export async function PUT(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const parsed = ConfigSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid config');
    }
    const d = parsed.data;
    const { data, error } = await getSupabaseAdmin()
      .from('remote_app_config')
      .upsert({
        id: 1,
        ad_policy_json: d.adPolicy,
        min_supported_version_android: d.minSupportedVersionAndroid,
        min_supported_version_ios: d.minSupportedVersionIos,
        updated_at: new Date().toISOString(),
      })
      .select('*')
      .single();

    if (error) throw new HttpApiError(500, 'DB_ERROR', error.message);
    await logAdminAction({ admin, action: 'config.update', targetType: 'remote_app_config', targetId: '1', payload: d });
    return NextResponse.json({ config: data });
  } catch (err) {
    return jsonError(err);
  }
}
