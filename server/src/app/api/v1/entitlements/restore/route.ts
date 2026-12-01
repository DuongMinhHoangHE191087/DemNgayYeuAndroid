import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, requireUserAuth } from '@/lib/authGuard';
import { processVerifiedPurchaseClaim } from '@/lib/entitlementService';
import { verifyAppleTransaction, verifyGooglePlayPurchase } from '@/lib/storeVerifiers';

const RestoreSchema = z.object({
  platform: z.enum(['google', 'apple']),
  productId: z.enum(['vip_monthly', 'vip_yearly', 'vip_lifetime']),
  purchaseToken: z.string().min(4).max(4096).optional(),
  transactionId: z.string().min(2).max(256).optional(),
  sandbox: z.boolean().optional(),
  deviceHash: z.string().min(4).max(128).default('unknown'),
});

export async function POST(req: NextRequest) {
  try {
    // Stricter rate limit on restore to block brute-force account-sharing
    const actor = await requireUserAuth(req, 'entitlement_restore', 6, 300);
    const parsed = RestoreSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid restore');
    }
    const d = parsed.data;
    const verified =
      d.platform === 'google'
        ? await verifyGooglePlayPurchase({
            productId: d.productId,
            purchaseToken: d.purchaseToken ?? '',
            isSubscription: d.productId !== 'vip_lifetime',
          })
        : await verifyAppleTransaction({
            transactionId: d.transactionId ?? '',
            sandbox: d.sandbox,
          });

    const result = await processVerifiedPurchaseClaim({
      uid: actor.uid,
      deviceHash: d.deviceHash,
      ipHash: actor.ipHash,
      isRestore: true,
      verified,
    });

    if (!result.ok) {
      throw new HttpApiError(403, result.code, result.message);
    }
    return NextResponse.json(result.entitlement);
  } catch (err) {
    return jsonError(err);
  }
}
