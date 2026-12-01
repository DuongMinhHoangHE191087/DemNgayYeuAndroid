import { NextResponse, type NextRequest } from 'next/server';
import { jsonError, requireAdminAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const { data, error } = await getSupabaseAdmin()
      .from('entitlement_abuse_alerts')
      .select('*')
      .order('resolved', { ascending: true })
      .order('created_at', { ascending: false })
      .limit(100);
    if (error) throw new Error(error.message);
    return NextResponse.json({ alerts: data ?? [] });
  } catch (err) {
    return jsonError(err);
  }
}
