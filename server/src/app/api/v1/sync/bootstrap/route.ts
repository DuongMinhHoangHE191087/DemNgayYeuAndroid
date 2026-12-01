import crypto from 'node:crypto';
import { NextResponse, type NextRequest } from 'next/server';
import { jsonError, tryOptionalUserAuth } from '@/lib/authGuard';
import { buildLoveCatalogDocument, type GiftCatalogRow } from '@/lib/catalogSerializer';
import { matchesCountry } from '@/lib/duolingoReminderEngine';
import { issueEntitlementSnapshotAndJwt } from '@/lib/entitlementService';
import { getSupabaseAdmin } from '@/lib/supabaseAdmin';

export const dynamic = 'force-dynamic';

export async function GET(req: NextRequest) {
  try {
    const supabase = getSupabaseAdmin();
    const country = (req.nextUrl.searchParams.get('country') ?? 'GLOBAL').toUpperCase();
    const locale = req.nextUrl.searchParams.get('locale') === 'vi' ? 'vi' : 'en';
    const actor = await tryOptionalUserAuth(req);

    const [{ data: config }, { data: holidays }, { data: gifts }, { data: templates }] = await Promise.all([
      supabase.from('remote_app_config').select('*').eq('id', 1).maybeSingle(),
      supabase.from('global_holidays').select('*').eq('is_active', true),
      supabase.from('gift_catalog_items').select('*').eq('is_active', true),
      supabase.from('notification_templates').select('*').eq('is_active', true),
    ]);

    const filteredHolidays = (holidays ?? []).filter((h) =>
      matchesCountry(Array.isArray(h.countries) ? h.countries : ['GLOBAL'], country),
    );
    const filteredTemplates = (templates ?? []).filter((t) =>
      matchesCountry(Array.isArray(t.countries) ? t.countries : ['GLOBAL'], country),
    );
    const catalogDoc = buildLoveCatalogDocument(
      (gifts ?? []) as GiftCatalogRow[],
      Number(config?.catalog_version ?? 1),
    );

    const publicFingerprint = JSON.stringify({
      cfg: config?.updated_at,
      cv: config?.catalog_version,
      hv: config?.holidays_version,
      nv: config?.notifications_version,
      country,
      locale,
    });
    const etag = `"${crypto.createHash('sha1').update(publicFingerprint).digest('hex')}"`;

    let entitlement = null;
    let coupleSnapshot = null;
    let effectiveAdPolicy = config?.ad_policy_json ?? null;
    let userControls: { isTestUser: boolean; adsOverride: string } | null = null;
    if (actor) {
      entitlement = await issueEntitlementSnapshotAndJwt(actor.uid);
      userControls = {
        isTestUser: Boolean(entitlement.isTestUser),
        adsOverride: entitlement.adsOverride ?? 'default',
      };
      if (effectiveAdPolicy && typeof effectiveAdPolicy === 'object') {
        if (entitlement.adsOverride === 'force_hide') {
          effectiveAdPolicy = { ...effectiveAdPolicy, androidAdsEnabled: false, iosAdsEnabled: false };
        } else if (entitlement.adsOverride === 'force_show') {
          effectiveAdPolicy = {
            ...effectiveAdPolicy,
            androidAdsEnabled: true,
            iosAdsEnabled: true,
            bannerEnabled: true,
          };
        }
      }
      const { data: rel } = await supabase
        .from('couple_relationships')
        .select('*')
        .or(`user1_uid.eq.${actor.uid},user2_uid.eq.${actor.uid}`)
        .eq('status', 'ACTIVE')
        .maybeSingle();
      coupleSnapshot = rel ?? null;
    } else if (req.headers.get('if-none-match') === etag) {
      return new NextResponse(null, { status: 304, headers: { ETag: etag } });
    }

    return NextResponse.json(
      {
        serverTimeMs: Date.now(),
        versions: {
          catalogVersion: Number(config?.catalog_version ?? 1),
          holidaysVersion: Number(config?.holidays_version ?? 1),
          notificationsVersion: Number(config?.notifications_version ?? 1),
        },
        adPolicy: effectiveAdPolicy,
        minSupportedVersions: {
          android: Number(config?.min_supported_version_android ?? 1),
          ios: Number(config?.min_supported_version_ios ?? 1),
        },
        holidays: filteredHolidays,
        giftCatalog: catalogDoc,
        notificationTemplates: filteredTemplates,
        entitlement,
        coupleSnapshot,
        userControls,
      },
      { headers: { ETag: etag, 'Cache-Control': 'private, max-age=60' } },
    );
  } catch (err) {
    return jsonError(err);
  }
}
