import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, requireUserAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const RegisterSchema = z.object({
  deviceHash: z.string().min(8).max(128),
  platform: z.enum(['android', 'ios']),
  fcmToken: z.string().max(1024).optional().nullable(),
  ianaTimezone: z.string().min(1).max(64),
  countryCode: z.string().min(2).max(8).default('GLOBAL'),
  locale: z.enum(['vi', 'en']).default('en'),
  preferredReminderHour: z.number().int().min(7).max(21).default(20),
  remindersEnabled: z.boolean().default(true),
  coupleStartDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/).optional().nullable(),
  displayName: z.string().max(80).optional(),
  appVersion: z.string().max(32).default('1.1.0'),
});

export async function POST(req: NextRequest) {
  try {
    const actor = await requireUserAuth(req, 'device_register', 30, 60);
    const parsed = RegisterSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid input');
    }
    const d = parsed.data;
    const nowIso = new Date().toISOString();
    const supabase = getSupabaseAdmin();

    const userUpsert: Record<string, unknown> = {
      uid: actor.uid,
      email: actor.email || null,
      country_code: d.countryCode.toUpperCase(),
      iana_timezone: d.ianaTimezone,
      locale: d.locale,
      preferred_reminder_hour: d.preferredReminderHour,
      reminders_enabled: d.remindersEnabled,
      last_active_at: nowIso,
      updated_at: nowIso,
    };
    if (d.coupleStartDate !== undefined) userUpsert.couple_start_date = d.coupleStartDate;
    if (d.displayName !== undefined) userUpsert.display_name = d.displayName;

    const { error: uErr } = await supabase.from('users').upsert(userUpsert, { onConflict: 'uid' });
    if (uErr) throw new HttpApiError(500, 'DB_ERROR', uErr.message);

    const { error: dErr } = await supabase.from('user_devices').upsert(
      {
        uid: actor.uid,
        device_hash: d.deviceHash,
        platform: d.platform,
        fcm_token: d.fcmToken ?? null,
        app_version: d.appVersion,
        iana_timezone: d.ianaTimezone,
        country_code: d.countryCode.toUpperCase(),
        locale: d.locale,
        last_seen_at: nowIso,
      },
      { onConflict: 'uid,device_hash' },
    );
    if (dErr) throw new HttpApiError(500, 'DB_ERROR', dErr.message);

    return NextResponse.json({ ok: true, uid: actor.uid, syncedAtIso: nowIso });
  } catch (err) {
    return jsonError(err);
  }
}
