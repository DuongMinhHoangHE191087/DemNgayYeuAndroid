import { NextResponse, type NextRequest } from 'next/server';
import { jsonError, requireAdminAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const status = (req.nextUrl.searchParams.get('status') ?? 'ALL').toUpperCase();
    const q = (req.nextUrl.searchParams.get('q') ?? '').trim().toLowerCase();
    const supabase = getSupabaseAdmin();

    let query = supabase
      .from('couple_relationships')
      .select('*')
      .order('updated_at', { ascending: false })
      .limit(100);

    if (status !== 'ALL') {
      query = query.eq('status', status);
    }

    const { data: rels, error } = await query;
    if (error) throw new Error(error.message);

    const uids = Array.from(
      new Set((rels ?? []).flatMap((r) => [String(r.user1_uid), String(r.user2_uid)]).filter(Boolean)),
    );
    const { data: users } = uids.length
      ? await supabase
          .from('users')
          .select('uid, email, display_name, country_code')
          .in('uid', uids)
      : { data: [] };

    const uMap = new Map((users ?? []).map((u) => [u.uid, u]));
    let enriched = (rels ?? []).map((r) => ({
      ...r,
      partner1: uMap.get(r.user1_uid) ?? { uid: r.user1_uid, email: null, display_name: '', country_code: 'GLOBAL' },
      partner2: uMap.get(r.user2_uid) ?? { uid: r.user2_uid, email: null, display_name: '', country_code: 'GLOBAL' },
    }));

    if (q) {
      enriched = enriched.filter((r) =>
        [
          r.id,
          r.user1_uid,
          r.user2_uid,
          r.partner1.email ?? '',
          r.partner2.email ?? '',
          r.partner1.display_name ?? '',
          r.partner2.display_name ?? '',
        ]
          .join(' ')
          .toLowerCase()
          .includes(q),
      );
    }

    return NextResponse.json({ couples: enriched });
  } catch (err) {
    return jsonError(err);
  }
}
