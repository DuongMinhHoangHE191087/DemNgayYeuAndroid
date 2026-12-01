import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { SKU_PRICE_USD } from '@/lib/adminAnalytics';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { issueEntitlementSnapshotAndJwt } from '@/lib/entitlementService';
import { firebaseAuth } from '@/lib/firebaseAdmin';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

const PatchUserSchema = z.object({
  action: z.enum([
    'ban',
    'unban',
    'revoke_tokens',
    'revoke_vip',
    'restore_vip',
    'rebind_purchase',
    'grant_plan',
    'clear_plan_override',
    'set_tester',
    'set_ads_override',
  ]),
  reason: z.string().min(2).max(300).default('Admin action'),
  purchaseKey: z.string().optional(),
  targetUid: z.string().optional(),
  sku: z.enum(['vip_monthly', 'vip_yearly', 'vip_lifetime']).optional(),
  durationDays: z.number().int().min(1).max(3650).nullable().optional(),
  recordManualComp: z.boolean().optional(),
  isTestUser: z.boolean().optional(),
  testNotes: z.string().max(300).optional(),
  adsOverride: z.enum(['default', 'force_show', 'force_hide']).optional(),
});

const DeleteUserSchema = z.object({
  confirmUid: z.string().min(1),
  reason: z.string().min(3).max(300),
});

export async function GET(
  req: NextRequest,
  context: { params: Promise<{ uid: string }> },
) {
  try {
    await requireAdminAuth(req);
    const { uid } = await context.params;
    const supabase = getSupabaseAdmin();

    const [
      { data: user, error: uErr },
      { data: devices },
      { data: entitlement },
      { data: purchases },
      { data: restoreAttempts },
      { data: abuseAlerts },
      { data: couple },
      firebaseRecord,
    ] = await Promise.all([
      supabase.from('users').select('*').eq('uid', uid).maybeSingle(),
      supabase.from('user_devices').select('*').eq('uid', uid).order('last_seen_at', { ascending: false }),
      supabase.from('entitlement_snapshots').select('*').eq('uid', uid).maybeSingle(),
      supabase.from('purchase_bindings').select('*').eq('owner_uid', uid),
      supabase.from('restore_attempts').select('*').eq('uid', uid).order('created_at', { ascending: false }).limit(20),
      supabase.from('entitlement_abuse_alerts').select('*').eq('uid', uid).order('created_at', { ascending: false }),
      supabase
        .from('couple_relationships')
        .select('*')
        .or(`user1_uid.eq.${uid},user2_uid.eq.${uid}`)
        .order('updated_at', { ascending: false })
        .limit(1)
        .maybeSingle(),
      firebaseAuth().getUser(uid).catch(() => null),
    ]);

    if (uErr) throw new Error(uErr.message);
    if (!user) throw new HttpApiError(404, 'USER_NOT_FOUND', 'User not found.');

    return NextResponse.json({
      user,
      firebaseAuth: firebaseRecord
        ? {
            disabled: firebaseRecord.disabled,
            emailVerified: firebaseRecord.emailVerified,
            lastSignInTime: firebaseRecord.metadata.lastSignInTime,
            creationTime: firebaseRecord.metadata.creationTime,
            providers: firebaseRecord.providerData.map((p) => p.providerId),
          }
        : null,
      devices: devices ?? [],
      entitlement,
      purchases: purchases ?? [],
      restoreAttempts: restoreAttempts ?? [],
      abuseAlerts: abuseAlerts ?? [],
      couple,
    });
  } catch (err) {
    return jsonError(err);
  }
}

export async function PATCH(
  req: NextRequest,
  context: { params: Promise<{ uid: string }> },
) {
  try {
    const admin = await requireAdminAuth(req);
    const { uid } = await context.params;
    const parsed = PatchUserSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid admin user patch');
    }
    const d = parsed.data;
    const supabase = getSupabaseAdmin();
    const nowIso = new Date().toISOString();

    if (d.action === 'ban') {
      await supabase.from('users').update({ is_banned: true, ban_reason: d.reason, updated_at: nowIso }).eq('uid', uid);
      await firebaseAuth().updateUser(uid, { disabled: true }).catch(() => {});
      await firebaseAuth().revokeRefreshTokens(uid).catch(() => {});
    } else if (d.action === 'unban') {
      await supabase.from('users').update({ is_banned: false, ban_reason: null, updated_at: nowIso }).eq('uid', uid);
      await firebaseAuth().updateUser(uid, { disabled: false }).catch(() => {});
    } else if (d.action === 'revoke_tokens') {
      await firebaseAuth().revokeRefreshTokens(uid);
    } else if (d.action === 'revoke_vip') {
      await supabase
        .from('entitlement_snapshots')
        .upsert({ uid, is_vip: false, revoked_by_admin: true, updated_at: nowIso });
    } else if (d.action === 'restore_vip') {
      await supabase
        .from('entitlement_snapshots')
        .upsert({ uid, revoked_by_admin: false, updated_at: nowIso });
      await issueEntitlementSnapshotAndJwt(uid);
    } else if (d.action === 'grant_plan') {
      if (!d.sku) throw new HttpApiError(400, 'MISSING_SKU', 'SKU is required to grant plan.');
      const expiresAtIso =
        d.durationDays && d.sku !== 'vip_lifetime'
          ? new Date(Date.now() + d.durationDays * 86_400_000).toISOString()
          : null;
      await supabase
        .from('users')
        .update({
          plan_override_sku: d.sku,
          plan_override_expires_at: expiresAtIso,
          plan_override_reason: d.reason,
          updated_at: nowIso,
        })
        .eq('uid', uid);
      await supabase
        .from('entitlement_snapshots')
        .upsert({ uid, revoked_by_admin: false, updated_at: nowIso });
      await issueEntitlementSnapshotAndJwt(uid);

      if (d.recordManualComp) {
        const gross = SKU_PRICE_USD[d.sku] ?? 0;
        const { data: u } = await supabase.from('users').select('country_code').eq('uid', uid).maybeSingle();
        await supabase.from('revenue_events').insert({
          uid,
          platform: 'manual',
          product_id: d.sku,
          event_type: 'manual_comp',
          environment: 'Production',
          country_code: String(u?.country_code ?? 'GLOBAL').toUpperCase(),
          gross_amount_usd: gross,
          net_amount_usd: 0,
        });
      }
    } else if (d.action === 'clear_plan_override') {
      await supabase
        .from('users')
        .update({
          plan_override_sku: null,
          plan_override_expires_at: null,
          plan_override_reason: '',
          updated_at: nowIso,
        })
        .eq('uid', uid);
      await issueEntitlementSnapshotAndJwt(uid);
    } else if (d.action === 'set_tester') {
      const enabled = d.isTestUser ?? true;
      const patch: Record<string, unknown> = {
        is_test_user: enabled,
        test_notes: d.testNotes ?? (enabled ? 'QA Full-Feature Tester' : ''),
        updated_at: nowIso,
      };
      if (enabled) {
        patch.plan_override_sku = 'vip_lifetime';
        patch.plan_override_expires_at = null;
        patch.plan_override_reason = 'QA Tester Full Access';
        await supabase.from('entitlement_snapshots').upsert({ uid, revoked_by_admin: false, updated_at: nowIso });
      }
      await supabase.from('users').update(patch).eq('uid', uid);
      await issueEntitlementSnapshotAndJwt(uid);
    } else if (d.action === 'set_ads_override') {
      if (!d.adsOverride) throw new HttpApiError(400, 'MISSING_ADS_OVERRIDE', 'adsOverride is required.');
      await supabase
        .from('users')
        .update({ ads_override: d.adsOverride, updated_at: nowIso })
        .eq('uid', uid);
    } else if (d.action === 'rebind_purchase') {
      if (!d.purchaseKey || !d.targetUid) {
        throw new HttpApiError(400, 'MISSING_REBIND_PARAMS', 'purchaseKey and targetUid are required.');
      }
      await supabase.from('purchase_bindings').update({ owner_uid: d.targetUid }).eq('purchase_key', d.purchaseKey);
      await issueEntitlementSnapshotAndJwt(uid);
      await issueEntitlementSnapshotAndJwt(d.targetUid);
    }

    await logAdminAction({
      admin,
      action: `user.${d.action}`,
      targetType: 'user',
      targetId: uid,
      reason: d.reason,
      payload: { sku: d.sku, durationDays: d.durationDays, adsOverride: d.adsOverride, isTestUser: d.isTestUser },
    });

    const entitlement = await issueEntitlementSnapshotAndJwt(uid);
    return NextResponse.json({ ok: true, uid, action: d.action, entitlement });
  } catch (err) {
    return jsonError(err);
  }
}

export async function DELETE(
  req: NextRequest,
  context: { params: Promise<{ uid: string }> },
) {
  try {
    const admin = await requireAdminAuth(req);
    const { uid } = await context.params;
    const parsed = DeleteUserSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', 'confirmUid and reason (>= 3 chars) are required.');
    }
    if (parsed.data.confirmUid.trim() !== uid) {
      throw new HttpApiError(400, 'CONFIRM_MISMATCH', 'confirmUid must match target uid.');
    }

    const supabase = getSupabaseAdmin();
    const nowIso = new Date().toISOString();

    await supabase
      .from('couple_relationships')
      .update({
        status: 'TERMINATED',
        breakup_requested_by: admin.uid,
        terminated_at: nowIso,
        updated_at: nowIso,
      })
      .or(`user1_uid.eq.${uid},user2_uid.eq.${uid}`)
      .eq('status', 'ACTIVE');

    await supabase.from('purchase_bindings').delete().eq('owner_uid', uid);
    await supabase.from('users').delete().eq('uid', uid);
    await firebaseAuth().deleteUser(uid).catch(() => {});

    await logAdminAction({
      admin,
      action: 'user.hard_delete',
      targetType: 'user',
      targetId: uid,
      reason: parsed.data.reason,
    });

    return NextResponse.json({ ok: true, deletedUid: uid });
  } catch (err) {
    return jsonError(err);
  }
}
