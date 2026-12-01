import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, requireUserAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const AcceptSchema = z.object({
  inviteId: z.string().uuid(),
});

export async function POST(req: NextRequest) {
  try {
    const actor = await requireUserAuth(req, 'couple_accept', 15, 60);
    const parsed = AcceptSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', 'Valid inviteId is required.');
    }
    const supabase = getSupabaseAdmin();

    const { data: invite } = await supabase
      .from('couple_invites')
      .select('*')
      .eq('id', parsed.data.inviteId)
      .maybeSingle();

    if (!invite || invite.target_uid !== actor.uid) {
      throw new HttpApiError(404, 'INVITE_NOT_FOUND', 'Couple invite not found.');
    }
    if (invite.status === 'ACCEPTED') {
      const { data: existingRel } = await supabase
        .from('couple_relationships')
        .select('*')
        .or(`user1_uid.eq.${actor.uid},user2_uid.eq.${actor.uid}`)
        .eq('status', 'ACTIVE')
        .maybeSingle();
      return NextResponse.json({ relationship: existingRel, idempotent: true });
    }
    if (invite.status !== 'PENDING') {
      throw new HttpApiError(409, 'INVITE_NOT_PENDING', 'Invite is no longer pending.');
    }

    const { data: conflict } = await supabase
      .from('couple_relationships')
      .select('id')
      .or(
        `user1_uid.eq.${actor.uid},user2_uid.eq.${actor.uid},user1_uid.eq.${invite.sender_uid},user2_uid.eq.${invite.sender_uid}`,
      )
      .eq('status', 'ACTIVE')
      .limit(1);

    if ((conflict ?? []).length > 0) {
      throw new HttpApiError(409, 'ALREADY_PAIRED', 'One of the partners is already paired.');
    }

    const nowIso = new Date().toISOString();
    const { data: rel, error: relErr } = await supabase
      .from('couple_relationships')
      .insert({
        user1_uid: invite.sender_uid,
        user2_uid: actor.uid,
        status: 'ACTIVE',
        start_date: invite.proposed_start_date,
        sync_version: 1,
        updated_at: nowIso,
      })
      .select('*')
      .single();

    if (relErr) throw new HttpApiError(500, 'PAIR_FAILED', relErr.message);

    await supabase
      .from('couple_invites')
      .update({ status: 'ACCEPTED', updated_at: nowIso })
      .eq('id', invite.id);

    return NextResponse.json({ relationship: rel, idempotent: false });
  } catch (err) {
    return jsonError(err);
  }
}
