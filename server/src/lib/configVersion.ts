import { getSupabaseAdmin } from './supabaseAdmin';

export async function bumpConfigVersion(
  field: 'catalog_version' | 'holidays_version' | 'notifications_version',
): Promise<number> {
  const supabase = getSupabaseAdmin();
  const { data } = await supabase.from('remote_app_config').select('*').eq('id', 1).maybeSingle();
  const next = Number(data?.[field] ?? 1) + 1;
  await supabase
    .from('remote_app_config')
    .upsert({ id: 1, [field]: next, updated_at: new Date().toISOString() }, { onConflict: 'id' });
  return next;
}
