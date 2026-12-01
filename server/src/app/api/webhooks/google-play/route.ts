import crypto from 'node:crypto';
import { NextResponse, type NextRequest } from 'next/server';
import { HttpApiError, jsonError } from '@/lib/authGuard';
import { buildPurchaseKey } from '@/lib/entitlementAntiAbuse';
import { issueEntitlementSnapshotAndJwt } from '@/lib/entitlementService';
import { readServerEnv } from '@/lib/env';
import { verifyGooglePlayPurchase } from '@/lib/storeVerifiers';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export async function POST(req: NextRequest) {
  try {
    const env = readServerEnv();
    const token = req.nextUrl.searchParams.get('token') ?? req.headers.get('x-rtdn-token') ?? '';
    if (env.googleRtdnVerificationToken) {
      const a = Buffer.from(token, 'utf8');
      const b = Buffer.from(env.googleRtdnVerificationToken, 'utf8');
      if (a.length !== b.length || !crypto.timingSafeEqual(a, b)) {
        throw new HttpApiError(401, 'WEBHOOK_UNAUTHORIZED', 'Invalid RTDN webhook token.');
      }
    }

    const envelope = (await req.json()) as { message?: { data?: string } };
    const encoded = envelope.message?.data;
    if (!encoded) return NextResponse.json({ ok: true, ignored: true });

    const rtdn = JSON.parse(Buffer.from(encoded, 'base64').toString('utf8')) as {
      subscriptionNotification?: { purchaseToken?: string; subscriptionId?: string };
      oneTimeProductNotification?: { purchaseToken?: string; sku?: string };
    };

    const sub = rtdn.subscriptionNotification;
    const otp = rtdn.oneTimeProductNotification;
    const purchaseToken = sub?.purchaseToken ?? otp?.purchaseToken;
    const productId = sub?.subscriptionId ?? otp?.sku;
    if (!purchaseToken || !productId) {
      return NextResponse.json({ ok: true, ignored: true });
    }

    const purchaseKey = buildPurchaseKey('google', purchaseToken);
    const supabase = getSupabaseAdmin();
    const { data: binding } = await supabase
      .from('purchase_bindings')
      .select('owner_uid')
      .eq('purchase_key', purchaseKey)
      .maybeSingle();

    if (!binding) return NextResponse.json({ ok: true, unbound: true });

    const verified = await verifyGooglePlayPurchase({
      productId,
      purchaseToken,
      isSubscription: Boolean(sub),
    });

    await supabase
      .from('purchase_bindings')
      .update({
        status: verified.status,
        expires_at: verified.expiresAtIso,
        revoked_at:
          verified.status === 'revoked' || verified.status === 'refunded'
            ? new Date().toISOString()
            : null,
        last_verified_at: new Date().toISOString(),
        raw_state_json: verified.rawState,
      })
      .eq('purchase_key', purchaseKey);

    await issueEntitlementSnapshotAndJwt(binding.owner_uid);
    return NextResponse.json({ ok: true, status: verified.status });
  } catch (err) {
    return jsonError(err);
  }
}
