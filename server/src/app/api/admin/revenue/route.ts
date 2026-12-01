import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

const CreateRevenueSchema = z.object({
  uid: z.string().max(128).optional().nullable(),
  platform: z.enum(['google', 'apple', 'manual']),
  productId: z.enum(['vip_monthly', 'vip_yearly', 'vip_lifetime']),
  eventType: z.enum(['purchase', 'renewal', 'refund', 'manual_comp']),
  countryCode: z.string().min(2).max(8).default('GLOBAL'),
  grossAmountUsd: z.number().min(0).max(10000),
  netAmountUsd: z.number().min(0).max(10000),
  reason: z.string().min(3).max(300),
});

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const platform = (req.nextUrl.searchParams.get('platform') ?? 'ALL').toLowerCase();
    const eventType = (req.nextUrl.searchParams.get('eventType') ?? 'ALL').toLowerCase();

    let query = getSupabaseAdmin()
      .from('revenue_events')
      .select('*')
      .order('occurred_at', { ascending: false })
      .limit(150);

    if (platform !== 'all') query = query.eq('platform', platform);
    if (eventType !== 'all') query = query.eq('event_type', eventType);

    const { data, error } = await query;
    if (error) throw new Error(error.message);
    return NextResponse.json({ events: data ?? [] });
  } catch (err) {
    return jsonError(err);
  }
}

export async function POST(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const parsed = CreateRevenueSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid revenue entry');
    }
    const d = parsed.data;
    const { data, error } = await getSupabaseAdmin()
      .from('revenue_events')
      .insert({
        uid: d.uid?.trim() || null,
        platform: d.platform,
        product_id: d.productId,
        event_type: d.eventType,
        environment: 'Production',
        country_code: d.countryCode.toUpperCase(),
        gross_amount_usd: d.grossAmountUsd,
        net_amount_usd: d.netAmountUsd,
      })
      .select('*')
      .single();

    if (error) throw new HttpApiError(500, 'DB_ERROR', error.message);

    await logAdminAction({
      admin,
      action: 'revenue.manual_entry',
      targetType: 'revenue_event',
      targetId: String(data.id),
      reason: d.reason,
      payload: d,
    });

    return NextResponse.json({ ok: true, event: data });
  } catch (err) {
    return jsonError(err);
  }
}
