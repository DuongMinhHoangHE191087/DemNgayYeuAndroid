import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, requireUserAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const MutationSchema = z.object({
  mutationId: z.string().min(4).max(80),
  startDate: z.string().regex(/^\d{4}-\d{2}-\d{2}$/).optional().nullable(),
  sharedMilestones: z.array(z.record(z.unknown())).max(100).optional(),
  clientTimestampMs: z.number().int().positive(),
});

const SyncBodySchema = z.object({
  mutations: z.array(MutationSchema).max(50).default([]),
});

export async function POST(req: NextRequest) {
  try {
    const actor = await requireUserAuth(req, 'couple_sync', 45, 60);
    const parsed = SyncBodySchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid sync body');
    }
    const supabase = getSupabaseAdmin();

    const { data: rel } = await supabase
      .from('couple_relationships')
      .select('*')
      .or(`user1_uid.eq.${actor.uid},user2_uid.eq.${actor.uid}`)
      .eq('status', 'ACTIVE')
      .maybeSingle();

    const ackedMutationIds: string[] = [];
    if (!rel) {
      return NextResponse.json({ relationship: null, ackedMutationIds });
    }

    let currentRel = rel;
    for (const mut of parsed.data.mutations) {
      const { data: seen } = await supabase
        .from('couple_sync_mutations')
        .select('client_mutation_id')
        .eq('uid', actor.uid)
        .eq('client_mutation_id', mut.mutationId)
        .maybeSingle();

      if (seen) {
        ackedMutationIds.push(mut.mutationId);
        continue;
      }

      const nextVersion = Number(currentRel.sync_version ?? 1) + 1;
      const patch: Record<string, unknown> = {
        sync_version: nextVersion,
        updated_at: new Date().toISOString(),
      };
      if (mut.startDate !== undefined) patch.start_date = mut.startDate;
      if (mut.sharedMilestones !== undefined) patch.shared_milestones = mut.sharedMilestones;

      const { data: updated, error: updErr } = await supabase
        .from('couple_relationships')
        .update(patch)
        .eq('id', currentRel.id)
        .select('*')
        .single();

      if (updErr) throw new HttpApiError(500, 'SYNC_UPDATE_FAILED', updErr.message);
      currentRel = updated;

      await supabase.from('couple_sync_mutations').insert({
        uid: actor.uid,
        client_mutation_id: mut.mutationId,
        relationship_id: currentRel.id,
      });
      ackedMutationIds.push(mut.mutationId);
    }

    return NextResponse.json({ relationship: currentRel, ackedMutationIds });
  } catch (err) {
    return jsonError(err);
  }
}
