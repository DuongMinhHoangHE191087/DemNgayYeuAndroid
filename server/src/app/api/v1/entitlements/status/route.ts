import { NextResponse, type NextRequest } from 'next/server';
import { jsonError, requireUserAuth } from '@/lib/authGuard';
import { issueEntitlementSnapshotAndJwt } from '@/lib/entitlementService';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    const actor = await requireUserAuth(req, 'entitlement_status', 60, 60);
    const entitlement = await issueEntitlementSnapshotAndJwt(actor.uid);
    return NextResponse.json(entitlement);
  } catch (err) {
    return jsonError(err);
  }
}
