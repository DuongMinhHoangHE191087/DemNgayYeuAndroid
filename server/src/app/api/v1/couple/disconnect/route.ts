import { NextResponse, type NextRequest } from 'next/server';
import { jsonError, requireUserAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export async function POST(req: NextRequest) {
  try {
    const actor = await requireUserAuth(req, 'couple_disconnect', 10, 60);
    const supabase = getSupabaseAdmin();
    const nowIso = new Date().toISOString();

    const { data: updated } = await supabase
      .from('couple_relationships')
      .update({
        status: 'TERMINATED',
        breakup_requested_by: actor.uid,
        terminated_at: nowIso,
        updated_at: nowIso,
      })
      .or(`user1_uid.eq.${actor.uid},user2_uid.eq.${actor.uid}`)
      .eq('status', 'ACTIVE')
      .select('id, status, terminated_at');

    return NextResponse.json({ ok: true, terminated: updated ?? [] });
  } catch (err) {
    return jsonError(err);
  }
}
