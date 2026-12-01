import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const DisconnectSchema = z.object({
  reason: z.string().min(3).max(300).default('Admin support disconnect'),
});

export async function POST(
  req: NextRequest,
  context: { params: Promise<{ id: string }> },
) {
  try {
    const admin = await requireAdminAuth(req);
    const { id } = await context.params;
    const parsed = DisconnectSchema.safeParse(await req.json().catch(() => ({})));
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', 'Reason must be 3-300 characters.');
    }

    const nowIso = new Date().toISOString();
    const { data, error } = await getSupabaseAdmin()
      .from('couple_relationships')
      .update({
        status: 'TERMINATED',
        breakup_requested_by: admin.uid,
        terminated_at: nowIso,
        updated_at: nowIso,
      })
      .eq('id', id)
      .select('*')
      .maybeSingle();

    if (error) throw new HttpApiError(500, 'DB_ERROR', error.message);
    if (!data) throw new HttpApiError(404, 'NOT_FOUND', 'Couple relationship not found.');

    await logAdminAction({
      admin,
      action: 'couple.admin_disconnect',
      targetType: 'couple_relationship',
      targetId: id,
      reason: parsed.data.reason,
      payload: { user1_uid: data.user1_uid, user2_uid: data.user2_uid },
    });

    return NextResponse.json({ ok: true, relationship: data });
  } catch (err) {
    return jsonError(err);
  }
}
