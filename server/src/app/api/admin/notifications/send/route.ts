import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { firebaseMessaging } from '@/lib/firebaseAdmin';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const SendSchema = z.object({
  countryCode: z.string().default('ALL'),
  targetUid: z.string().optional(),
  titleVi: z.string().min(1).max(120),
  bodyVi: z.string().min(1).max(300),
  titleEn: z.string().min(1).max(120),
  bodyEn: z.string().min(1).max(300),
  deeplink: z.string().default('inlove://home'),
});

export async function POST(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const parsed = SendSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid send payload');
    }
    const d = parsed.data;
    const supabase = getSupabaseAdmin();

    let deviceQuery = supabase
      .from('user_devices')
      .select('uid, fcm_token, locale, country_code')
      .not('fcm_token', 'is', null)
      .neq('fcm_token', '')
      .limit(500);

    if (d.targetUid) deviceQuery = deviceQuery.eq('uid', d.targetUid);
    else if (d.countryCode !== 'ALL') deviceQuery = deviceQuery.eq('country_code', d.countryCode.toUpperCase());

    const { data: devices, error } = await deviceQuery;
    if (error) throw new HttpApiError(500, 'DB_ERROR', error.message);

    const messaging = firebaseMessaging();
    let sent = 0;
    let failed = 0;

    for (const dev of devices ?? []) {
      const isVi = dev.locale === 'vi';
      try {
        await messaging.send({
          token: dev.fcm_token,
          notification: {
            title: isVi ? d.titleVi : d.titleEn,
            body: isVi ? d.bodyVi : d.bodyEn,
          },
          data: { category: 'broadcast', deeplink: d.deeplink },
        });
        sent += 1;
      } catch {
        failed += 1;
      }
    }

    await logAdminAction({
      admin,
      action: 'notification.manual_send',
      targetType: 'broadcast',
      targetId: d.targetUid ?? d.countryCode,
      payload: { sent, failed },
    });

    return NextResponse.json({ ok: true, sent, failed });
  } catch (err) {
    return jsonError(err);
  }
}
