import { NextResponse, type NextRequest } from 'next/server';
import { jsonError, requireCronAuth } from '@/lib/authGuard';
import {
  selectDuolingoReminder,
  type DueReminderUser,
  type HolidayRow,
  type NotificationTemplateRow,
} from '@/lib/duolingoReminderEngine';
import { firebaseMessaging } from '@/lib/firebaseAdmin';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    requireCronAuth(req);
    const supabase = getSupabaseAdmin();
    const nowIso = new Date().toISOString();
    const nowMs = Date.now();

    const [{ data: dueUsers, error: uErr }, { data: holidays }, { data: templates }] = await Promise.all([
      supabase.rpc('get_due_daily_reminder_users', { p_utc_now: nowIso, p_limit: 500 }),
      supabase.from('global_holidays').select('*').eq('is_active', true),
      supabase.from('notification_templates').select('*').eq('is_active', true),
    ]);

    if (uErr) throw new Error(uErr.message);

    const messaging = firebaseMessaging();
    let sentCount = 0;
    let skippedCount = 0;
    let failedCount = 0;

    for (const user of (dueUsers ?? []) as DueReminderUser[]) {
      const payload = selectDuolingoReminder({
        user,
        holidays: (holidays ?? []) as HolidayRow[],
        templates: (templates ?? []) as NotificationTemplateRow[],
        nowMs,
      });

      if (!payload) {
        skippedCount += 1;
        continue;
      }

      try {
        const messageId = await messaging.send({
          token: payload.fcmToken,
          notification: { title: payload.title, body: payload.body },
          data: {
            category: payload.category,
            deeplink: payload.deeplink,
            templateId: payload.templateId,
          },
          android: { priority: 'normal' },
          apns: { payload: { aps: { sound: 'default' } } },
        });

        await supabase.from('notification_deliveries').insert({
          uid: payload.uid,
          local_date: payload.localDate,
          category: payload.category,
          template_id: payload.templateId,
          status: 'sent',
          fcm_message_id: messageId,
        });
        sentCount += 1;
      } catch {
        failedCount += 1;
      }
    }

    return NextResponse.json({
      ok: true,
      evaluatedAtIso: nowIso,
      dueCount: (dueUsers ?? []).length,
      sentCount,
      skippedCount,
      failedCount,
    });
  } catch (err) {
    return jsonError(err);
  }
}
