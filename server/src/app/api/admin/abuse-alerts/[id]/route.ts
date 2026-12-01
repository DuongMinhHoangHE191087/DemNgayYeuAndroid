import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { firebaseAuth } from '@/lib/firebaseAdmin';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const ResolveSchema = z.object({
  action: z.enum(['resolve', 'revoke_vip_and_resolve', 'ban_user_and_resolve']),
  reason: z.string().min(3).max(300).default('Reviewed by admin'),
});

export async function PATCH(
  req: NextRequest,
  context: { params: Promise<{ id: string }> },
) {
  try {
    const admin = await requireAdminAuth(req);
    const { id } = await context.params;
    const parsed = ResolveSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', 'Invalid alert action');
    }
    const supabase = getSupabaseAdmin();
    const { data: alert } = await supabase
      .from('entitlement_abuse_alerts')
      .select('*')
      .eq('id', id)
      .maybeSingle();

    if (!alert) throw new HttpApiError(404, 'NOT_FOUND', 'Abuse alert not found.');

    if (parsed.data.action === 'revoke_vip_and_resolve' || parsed.data.action === 'ban_user_and_resolve') {
      await supabase.from('entitlement_snapshots').upsert({
        uid: alert.uid,
        is_vip: false,
        revoked_by_admin: true,
        updated_at: new Date().toISOString(),
      });
    }
    if (parsed.data.action === 'ban_user_and_resolve') {
      await supabase
        .from('users')
        .update({ is_banned: true, ban_reason: parsed.data.reason })
        .eq('uid', alert.uid);
      await firebaseAuth().updateUser(alert.uid, { disabled: true }).catch(() => {});
    }

    await supabase
      .from('entitlement_abuse_alerts')
      .update({
        resolved: true,
        resolved_by: admin.email || admin.uid,
        resolved_at: new Date().toISOString(),
      })
      .eq('id', id);

    await logAdminAction({
      admin,
      action: `abuse_alert.${parsed.data.action}`,
      targetType: 'entitlement_abuse_alert',
      targetId: id,
      reason: parsed.data.reason,
      payload: { uid: alert.uid },
    });

    return NextResponse.json({ ok: true, id });
  } catch (err) {
    return jsonError(err);
  }
}
