import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { bumpConfigVersion } from '@/lib/configVersion';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

const HolidaySchema = z.object({
  id: z.string().min(2).max(64).optional(),
  code: z.string().min(2).max(64),
  title_vi: z.string().min(1).max(120),
  title_en: z.string().min(1).max(120),
  description_vi: z.string().max(400).default(''),
  description_en: z.string().max(400).default(''),
  month: z.number().int().min(1).max(12),
  day: z.number().int().min(1).max(31),
  is_lunar: z.boolean().default(false),
  lunar_solar_map: z.record(z.string()).default({}),
  countries: z.array(z.string().min(2).max(8)).min(1).default(['GLOBAL']),
  category: z.string().default('romantic'),
  lead_days: z.array(z.number().int().min(0).max(30)).default([7, 3, 1, 0]),
  is_active: z.boolean().default(true),
});

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const { data, error } = await getSupabaseAdmin()
      .from('global_holidays')
      .select('*')
      .order('month', { ascending: true })
      .order('day', { ascending: true });
    if (error) throw new Error(error.message);
    return NextResponse.json({ holidays: data ?? [] });
  } catch (err) {
    return jsonError(err);
  }
}

export async function POST(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const parsed = HolidaySchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid holiday');
    }
    const d = parsed.data;
    const id = d.id || `hol_${d.code.replace(/[^a-zA-Z0-9_]/g, '_')}`;
    const version = await bumpConfigVersion('holidays_version');

    const { data, error } = await getSupabaseAdmin()
      .from('global_holidays')
      .upsert({
        ...d,
        id,
        countries: d.countries.map((c) => c.toUpperCase()),
        version,
        updated_at: new Date().toISOString(),
      })
      .select('*')
      .single();

    if (error) throw new HttpApiError(500, 'DB_ERROR', error.message);
    await logAdminAction({ admin, action: 'holiday.upsert', targetType: 'holiday', targetId: id });
    return NextResponse.json({ holiday: data, version });
  } catch (err) {
    return jsonError(err);
  }
}

export async function DELETE(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const id = req.nextUrl.searchParams.get('id')?.trim();
    if (!id) throw new HttpApiError(400, 'MISSING_ID', 'Holiday id is required.');

    await getSupabaseAdmin().from('global_holidays').delete().eq('id', id);
    const version = await bumpConfigVersion('holidays_version');
    await logAdminAction({ admin, action: 'holiday.delete', targetType: 'holiday', targetId: id });
    return NextResponse.json({ ok: true, id, version });
  } catch (err) {
    return jsonError(err);
  }
}
