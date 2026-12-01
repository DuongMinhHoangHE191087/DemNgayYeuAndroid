import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, requireUserAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const InviteSchema = z.object({
  targetCode: z.string().min(4).max(24),
  proposedStartDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/).optional().nullable(),
  loveNote: z.string().max(300).default(''),
  clientMutationId: z.string().min(4).max(64).optional(),
});

export async function POST(req: NextRequest) {
  try {
    const actor = await requireUserAuth(req, 'couple_invite', 15, 60);
    const parsed = InviteSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid invite');
    }
    const { targetCode, proposedStartDate, loveNote, clientMutationId } = parsed.data;
    const normalizedCode = targetCode.trim().toUpperCase();
    const supabase = getSupabaseAdmin();

    const { data: codeRow } = await supabase
      .from('couple_codes')
      .select('uid, code')
      .eq('code', normalizedCode)
      .maybeSingle();

    if (!codeRow) {
      throw new HttpApiError(404, 'CODE_NOT_FOUND', 'Couple invite code not found.');
    }
    if (codeRow.uid === actor.uid) {
      throw new HttpApiError(400, 'SELF_INVITE', 'Cannot pair with your own invite code.');
    }

    const { data: activeRel } = await supabase
      .from('couple_relationships')
      .select('id')
      .or(`user1_uid.eq.${actor.uid},user2_uid.eq.${actor.uid}`)
      .eq('status', 'ACTIVE')
      .maybeSingle();

    if (activeRel) {
      throw new HttpApiError(409, 'ALREADY_PAIRED', 'You already have an active couple connection.');
    }

    const { data: invite, error } = await supabase
      .from('couple_invites')
      .upsert(
        {
          sender_uid: actor.uid,
          target_uid: codeRow.uid,
          target_code: normalizedCode,
          proposed_start_date: proposedStartDate ?? null,
          love_note: loveNote,
          status: 'PENDING',
          client_mutation_id: clientMutationId ?? null,
        },
        { onConflict: 'sender_uid,client_mutation_id' },
      )
      .select('*')
      .single();

    if (error) throw new HttpApiError(500, 'INVITE_FAILED', error.message);
    return NextResponse.json({ invite });
  } catch (err) {
    return jsonError(err);
  }
}
