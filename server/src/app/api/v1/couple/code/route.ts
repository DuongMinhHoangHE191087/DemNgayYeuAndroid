import crypto from 'node:crypto';
import { NextResponse, type NextRequest } from 'next/server';
import { HttpApiError, jsonError, requireUserAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

const ALPHABET = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';

function generateCoupleCode(): string {
  const bytes = crypto.randomBytes(6);
  let out = '';
  for (let i = 0; i < 6; i++) out += ALPHABET[bytes[i] % ALPHABET.length];
  return `INL-${out}`;
}

export async function POST(req: NextRequest) {
  try {
    const actor = await requireUserAuth(req, 'couple_code', 20, 60);
    const supabase = getSupabaseAdmin();
    await supabase.from('users').upsert({ uid: actor.uid }, { onConflict: 'uid' });

    const { data: existing } = await supabase
      .from('couple_codes')
      .select('code')
      .eq('uid', actor.uid)
      .maybeSingle();

    if (existing?.code) {
      return NextResponse.json({ code: existing.code });
    }

    for (let attempt = 0; attempt < 5; attempt++) {
      const code = generateCoupleCode();
      const { error } = await supabase.from('couple_codes').insert({ code, uid: actor.uid });
      if (!error) return NextResponse.json({ code });
    }
    throw new HttpApiError(500, 'CODE_GEN_FAILED', 'Could not allocate unique couple code.');
  } catch (err) {
    return jsonError(err);
  }
}
