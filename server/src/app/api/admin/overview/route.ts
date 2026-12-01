import { NextResponse, type NextRequest } from 'next/server';
import { jsonError, requireAdminAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const supabase = getSupabaseAdmin();

    const [
      { count: totalUsers },
      { count: activeCouples },
      { count: activeVips },
      { count: openAbuseAlerts },
      { count: totalHolidays },
      { count: totalGifts },
      { data: config },
      { data: recentAudit },
    ] = await Promise.all([
      supabase.from('users').select('uid', { count: 'exact', head: true }),
      supabase.from('couple_relationships').select('id', { count: 'exact', head: true }).eq('status', 'ACTIVE'),
      supabase.from('entitlement_snapshots').select('uid', { count: 'exact', head: true }).eq('is_vip', true),
      supabase.from('entitlement_abuse_alerts').select('id', { count: 'exact', head: true }).eq('resolved', false),
      supabase.from('global_holidays').select('id', { count: 'exact', head: true }).eq('is_active', true),
      supabase.from('gift_catalog_items').select('id', { count: 'exact', head: true }).eq('is_active', true),
      supabase.from('remote_app_config').select('*').eq('id', 1).maybeSingle(),
      supabase.from('admin_audit_logs').select('*').order('created_at', { ascending: false }).limit(10),
    ]);

    return NextResponse.json({
      admin: { uid: admin.uid, email: admin.email },
      stats: {
        totalUsers: totalUsers ?? 0,
        activeCouples: activeCouples ?? 0,
        activeVips: activeVips ?? 0,
        openAbuseAlerts: openAbuseAlerts ?? 0,
        totalHolidays: totalHolidays ?? 0,
        totalGifts: totalGifts ?? 0,
      },
      config,
      recentAudit: recentAudit ?? [],
    });
  } catch (err) {
    return jsonError(err);
  }
}
