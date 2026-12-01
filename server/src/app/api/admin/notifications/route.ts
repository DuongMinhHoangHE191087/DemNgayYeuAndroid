import crypto from 'node:crypto';
import { NextResponse, type NextRequest } from 'next/server';
import { z } from 'zod';
import { HttpApiError, jsonError, logAdminAction, requireAdminAuth } from '@/lib/authGuard';
import { bumpConfigVersion } from '@/lib/configVersion';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

const TemplateSchema = z.object({
  id: z.string().min(2).max(64).optional(),
  category: z.enum(['holiday', 'milestone', 'countdown', 'daily_spark', 'reengage_3d', 'reengage_7d', 'broadcast']),
  countries: z.array(z.string()).min(1).default(['GLOBAL']),
  title_vi: z.string().min(1).max(120),
  body_vi: z.string().min(1).max(300),
  title_en: z.string().min(1).max(120),
  body_en: z.string().min(1).max(300),
  deeplink: z.string().default('inlove://home'),
  priority: z.number().int().min(1).max(100).default(50),
  is_active: z.boolean().default(true),
});

export async function GET(req: NextRequest) {
  try {
    await requireAdminAuth(req);
    const { data, error } = await getSupabaseAdmin()
      .from('notification_templates')
      .select('*')
      .order('priority', { ascending: false });
    if (error) throw new Error(error.message);
    return NextResponse.json({ templates: data ?? [] });
  } catch (err) {
    return jsonError(err);
  }
}

export async function POST(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const parsed = TemplateSchema.safeParse(await req.json());
    if (!parsed.success) {
      throw new HttpApiError(400, 'INVALID_PAYLOAD', parsed.error.issues[0]?.message ?? 'Invalid template');
    }
    const d = parsed.data;
    const id = d.id || `tpl_${crypto.randomBytes(5).toString('hex')}`;
    const version = await bumpConfigVersion('notifications_version');

    const { data, error } = await getSupabaseAdmin()
      .from('notification_templates')
      .upsert({
        ...d,
        id,
        countries: d.countries.map((c) => c.toUpperCase()),
        updated_at: new Date().toISOString(),
      })
      .select('*')
      .single();

    if (error) throw new HttpApiError(500, 'DB_ERROR', error.message);
    await logAdminAction({ admin, action: 'notification_template.upsert', targetType: 'notification_template', targetId: id });
    return NextResponse.json({ template: data, version });
  } catch (err) {
    return jsonError(err);
  }
}

export async function DELETE(req: NextRequest) {
  try {
    const admin = await requireAdminAuth(req);
    const id = req.nextUrl.searchParams.get('id')?.trim();
    if (!id) throw new HttpApiError(400, 'MISSING_ID', 'Template id is required.');

    await getSupabaseAdmin().from('notification_templates').delete().eq('id', id);
    const version = await bumpConfigVersion('notifications_version');
    await logAdminAction({ admin, action: 'notification_template.delete', targetType: 'notification_template', targetId: id });
    return NextResponse.json({ ok: true, id, version });
  } catch (err) {
    return jsonError(err);
  }
}
