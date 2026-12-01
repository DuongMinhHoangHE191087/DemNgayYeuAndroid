import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { issueEntitlementSnapshotAndJwt } from '@/lib/entitlementService';
import { firebaseAuth } from '@/lib/firebaseAdmin';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

const CreateTestUserSchema = z.object({
  email: z.string().email(),
  password: z.string().min(6).max(128),
  displayName: z.string().min(1).max(80).default('InLove QA Tester'),
  countryCode: z.string().min(2).max(8).default('VN'),
  locale: z.enum(['vi', 'en']).default('vi'),
  grantFullPro: z.boolean().default(true),
  adsOverride: z.enum(['default', 'force_show', 'force_hide']).default('force_hide'),
  testNotes: z.string().max(300).default('QA full-feature tester account'),
});

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const q = (req.nextUrl.searchParams.get('q') ?? '').trim();
    const filter = (req.nextUrl.searchParams.get('filter') ?? 'all').toLowerCase();
    const country = (req.nextUrl.searchParams.get('country') ?? '').trim().toUpperCase();
    const supabase = getSupabaseAdmin();

    let query = supabase
      .from('users')
      .select(
        'uid, email, display_name, country_code, iana_timezone, locale, is_banned, ban_reason, is_test_user, test_notes, ads_override, plan_override_sku, plan_override_expires_at, plan_override_reason, last_active_at, created_at',
      )
      .order('last_active_at', { ascending: false })
      .limit(100);

    if (q) {
      query = query.or(`email.ilike.%${q}%,uid.ilike.%${q}%,display_name.ilike.%${q}%`);
    }
    if (country && country !== 'ALL') {
      query = query.eq('country_code', country);
    }
    if (filter === 'tester') query = query.eq('is_test_user', true);
    else if (filter === 'banned') query = query.eq('is_banned', true);

    const { data: users, error } = await query;
    if (error) throw new Error(error.message);

    const uids = (users ?? []).map((u) => u.uid);
    const [{ data: entitlements }, { data: bindings }, { data: devices }] = await Promise.all([
      uids.length ? supabase.from('entitlement_snapshots').select('*').in('uid', uids) : Promise.resolve({ data: [] }),
      uids.length
        ? supabase
            .from('purchase_bindings')
            .select('purchase_key, owner_uid, platform, product_id, status, restore_count, bound_at')
            .in('owner_uid', uids)
        : Promise.resolve({ data: [] }),
      uids.length ? supabase.from('user_devices').select('uid, platform').in('uid', uids) : Promise.resolve({ data: [] }),
    ]);

    const entMap = new Map((entitlements ?? []).map((e) => [e.uid, e]));
    const bindMap = new Map<string, unknown[]>();
    for (const b of bindings ?? []) {
      const list = bindMap.get(b.owner_uid) ?? [];
      list.push(b);
      bindMap.set(b.owner_uid, list);
    }
    const devMap = new Map<string, Set<string>>();
    const devCountMap = new Map<string, number>();
    for (const d of devices ?? []) {
      const set = devMap.get(d.uid) ?? new Set<string>();
      set.add(String(d.platform));
      devMap.set(d.uid, set);
      devCountMap.set(d.uid, (devCountMap.get(d.uid) ?? 0) + 1);
    }

    let enriched = (users ?? []).map((u) => ({
      ...u,
      entitlement: entMap.get(u.uid) ?? null,
      purchases: bindMap.get(u.uid) ?? [],
      deviceCount: devCountMap.get(u.uid) ?? 0,
      platforms: Array.from(devMap.get(u.uid) ?? []),
    }));

    if (filter === 'vip') {
      enriched = enriched.filter((u) => Boolean(u.entitlement?.is_vip));
    } else if (filter === 'free') {
      enriched = enriched.filter((u) => !u.entitlement?.is_vip && !u.is_banned);
    }

    return NextResponse.json({ users: enriched });
  } catch (err) {
    return jsonError(err);
  }
}

export async function POST(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const parsed = CreateTestUserSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid test user input');
    }
    const d = parsed.data;

    let fbUser;
    try {
      fbUser = await firebaseAuth().createUser({
        email: d.email.trim(),
        password: d.password,
        displayName: d.displayName.trim(),
        emailVerified: true,
      });
    } catch (err) {
      const msg = err instanceof Error ? err.message : 'Firebase Auth createUser failed';
      throw new HttpApiError(400, 'FIREBASE_CREATE_FAILED', msg);
    }

    const nowIso = new Date().toISOString();
    const supabase = getSupabaseAdmin();
    const { error: uErr } = await supabase.from('users').upsert({
      uid: fbUser.uid,
      email: d.email.trim().toLowerCase(),
      display_name: d.displayName.trim(),
      country_code: d.countryCode.toUpperCase(),
      iana_timezone: d.countryCode.toUpperCase() === 'VN' ? 'Asia/Ho_Chi_Minh' : 'UTC',
      locale: d.locale,
      is_test_user: true,
      test_notes: d.testNotes,
      ads_override: d.adsOverride,
      plan_override_sku: d.grantFullPro ? 'vip_lifetime' : null,
      plan_override_expires_at: null,
      plan_override_reason: d.grantFullPro ? 'QA Test Account Full Features' : '',
      last_active_at: nowIso,
      created_at: nowIso,
      updated_at: nowIso,
    });

    if (uErr) throw new HttpApiError(500, 'DB_ERROR', uErr.message);

    const entitlement = await issueEntitlementSnapshotAndJwt(fbUser.uid);

    await logAdminAction({
      admin,
      action: 'user.create_test_user',
      targetType: 'user',
      targetId: fbUser.uid,
      reason: d.testNotes,
      payload: { email: d.email, grantFullPro: d.grantFullPro, adsOverride: d.adsOverride },
    });

    return NextResponse.json({
      ok: true,
      uid: fbUser.uid,
      email: d.email.trim().toLowerCase(),
      entitlement,
    });
  } catch (err) {
    return jsonError(err);
  }
}
