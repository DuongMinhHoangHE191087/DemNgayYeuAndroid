import { NextResponse, type NextRequest } from 'next/server';
import { HttpApiError, jsonError } from '@/lib/authGuard';
import { buildPurchaseKey } from '@/lib/entitlementAntiAbuse';
import { issueEntitlementSnapshotAndJwt } from '@/lib/entitlementService';
import { decodeJwsPayload, verifyAppleSignedPayload } from '@/lib/storeVerifiers';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export async function POST(req: NextRequest) {
  try {
    const body = (await req.json()) as { signedPayload?: string };
    if (!body.signedPayload) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', 'Missing signedPayload');
    }

    const notification = await verifyAppleSignedPayload(body.signedPayload);
    const notificationType = String(notification.notificationType ?? '');
    const data = (notification.data ?? {}) as { signedTransactionInfo?: string };
    if (!data.signedTransactionInfo) {
      return NextResponse.json({ ok: true, ignored: true });
    }

    const tx = decodeJwsPayload(data.signedTransactionInfo);
    const originalTxId = String(tx.originalTransactionId ?? '');
    if (!originalTxId) return NextResponse.json({ ok: true, ignored: true });

    const purchaseKey = buildPurchaseKey('apple', originalTxId);
    const supabase = getSupabaseAdmin();
    const { data: binding } = await supabase
      .from('purchase_bindings')
      .select('owner_uid')
      .eq('purchase_key', purchaseKey)
      .maybeSingle();

    if (!binding) return NextResponse.json({ ok: true, unbound: true });

    const expiresMs = typeof tx.expiresDate === 'number' ? tx.expiresDate : null;
    const revokedMs = typeof tx.revocationDate === 'number' ? tx.revocationDate : null;
    let status: 'active' | 'grace' | 'expired' | 'refunded' | 'revoked' = 'active';
    if (revokedMs || notificationType === 'REFUND' || notificationType === 'REVOKE') {
      status = 'refunded';
    } else if (notificationType === 'EXPIRED' || (expiresMs && expiresMs <= Date.now())) {
      status = 'expired';
    } else if (notificationType === 'GRACE_PERIOD_EXPIRED') {
      status = 'expired';
    } else if (notificationType === 'DID_FAIL_TO_RENEW') {
      status = 'grace';
    }

    await supabase
      .from('purchase_bindings')
      .update({
        status,
        expires_at: expiresMs ? new Date(expiresMs).toISOString() : null,
        revoked_at: revokedMs ? new Date(revokedMs).toISOString() : null,
        last_verified_at: new Date().toISOString(),
        raw_state_json: tx,
      })
      .eq('purchase_key', purchaseKey);

    await issueEntitlementSnapshotAndJwt(binding.owner_uid);
    return NextResponse.json({ ok: true, notificationType, status });
  } catch (err) {
    return jsonError(err);
  }
}
