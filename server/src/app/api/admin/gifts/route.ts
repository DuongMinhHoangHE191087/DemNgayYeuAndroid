import crypto from 'node:crypto';
import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { bumpConfigVersion } from '@/lib/configVersion';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

const GiftSchema = z.object({
  id: z.string().min(2).max(64).optional(),
  title_vi: z.string().min(1).max(140),
  title_en: z.string().min(1).max(140),
  subtitle_vi: z.string().max(400).default(''),
  subtitle_en: z.string().max(400).default(''),
  markets: z.array(z.string()).min(1).default(['GLOBAL']),
  occasions: z.array(z.string()).min(1).default(['ANNIVERSARY']),
  budget_tier: z.enum(['UNDER_300K', 'MID_300K_800K', 'PREMIUM_800K_2M', 'LUXURY_2M_PLUS', 'FLEXIBLE']).default('MID_300K_800K'),
  recipient_target: z.enum(['HER', 'HIM', 'BOTH']).default('BOTH'),
  love_languages: z.array(z.string()).default(['QUALITY_TIME']),
  tags: z.array(z.string()).default([]),
  flower_pairing: z.string().max(120).default(''),
  estimated_price_vnd: z.number().int().min(0).default(500000),
  estimated_price_usd: z.number().min(0).default(25),
  is_featured: z.boolean().default(false),
  is_active: z.boolean().default(true),
});

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const { data, error } = await getSupabaseAdmin()
      .from('gift_catalog_items')
      .select('*')
      .order('updated_at', { ascending: false });
    if (error) throw new Error(error.message);
    return NextResponse.json({ gifts: data ?? [] });
  } catch (err) {
    return jsonError(err);
  }
}

export async function POST(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const parsed = GiftSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid gift item');
    }
    const d = parsed.data;
    const id = d.id || `gift_${crypto.randomBytes(5).toString('hex')}`;
    const version = await bumpConfigVersion('catalog_version');

    const { data, error } = await getSupabaseAdmin()
      .from('gift_catalog_items')
      .upsert({
        ...d,
        id,
        markets: d.markets.map((m) => m.toUpperCase()),
        version,
        updated_at: new Date().toISOString(),
      })
      .select('*')
      .single();

    if (error) throw new HttpApiError(500, 'DB_ERROR', error.message);
    await logAdminAction({ admin, action: 'gift.upsert', targetType: 'gift', targetId: id });
    return NextResponse.json({ gift: data, version });
  } catch (err) {
    return jsonError(err);
  }
}

export async function DELETE(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const id = req.nextUrl.searchParams.get('id')?.trim();
    if (!id) throw new HttpApiError(400, 'MISSING_ID', 'Gift id is required.');

    await getSupabaseAdmin().from('gift_catalog_items').delete().eq('id', id);
    const version = await bumpConfigVersion('catalog_version');
    await logAdminAction({ admin, action: 'gift.delete', targetType: 'gift', targetId: id });
    return NextResponse.json({ ok: true, id, version });
  } catch (err) {
    return jsonError(err);
  }
}
