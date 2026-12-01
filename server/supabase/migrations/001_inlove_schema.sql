-- ============================================================================
-- InLove Supabase Free PostgreSQL Schema & Strict RLS
-- Run in Supabase SQL Editor (Dashboard -> SQL Editor -> New Query)
-- All tables enable RLS with zero public anon/authenticated policies:
-- only Vercel server routes using SUPABASE_SERVICE_ROLE_KEY can read/write.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- 1. Users & Duolingo Timezone/Country Preferences
CREATE TABLE IF NOT EXISTS public.users (
  uid TEXT PRIMARY KEY,
  email TEXT,
  display_name TEXT NOT NULL DEFAULT '',
  country_code TEXT NOT NULL DEFAULT 'GLOBAL',
  iana_timezone TEXT NOT NULL DEFAULT 'UTC',
  locale TEXT NOT NULL DEFAULT 'en' CHECK (locale IN ('vi', 'en')),
  couple_start_date DATE,
  preferred_reminder_hour SMALLINT NOT NULL DEFAULT 20 CHECK (preferred_reminder_hour BETWEEN 7 AND 21),
  reminders_enabled BOOLEAN NOT NULL DEFAULT TRUE,
  is_banned BOOLEAN NOT NULL DEFAULT FALSE,
  ban_reason TEXT,
  last_active_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_users_country_tz ON public.users (country_code, iana_timezone);
CREATE INDEX IF NOT EXISTS idx_users_reminders ON public.users (reminders_enabled, is_banned, preferred_reminder_hour);

-- 2. Registered Devices (FCM Push + Device Hash for Anti-Abuse)
CREATE TABLE IF NOT EXISTS public.user_devices (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  device_hash TEXT NOT NULL,
  platform TEXT NOT NULL CHECK (platform IN ('android', 'ios')),
  fcm_token TEXT,
  app_version TEXT NOT NULL DEFAULT '',
  iana_timezone TEXT NOT NULL DEFAULT 'UTC',
  country_code TEXT NOT NULL DEFAULT 'GLOBAL',
  locale TEXT NOT NULL DEFAULT 'en',
  last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (uid, device_hash)
);
CREATE INDEX IF NOT EXISTS idx_user_devices_uid ON public.user_devices (uid);
CREATE INDEX IF NOT EXISTS idx_user_devices_hash ON public.user_devices (device_hash);

-- 3. Admin Users & Immutable Audit Logs
CREATE TABLE IF NOT EXISTS public.admin_users (
  uid TEXT PRIMARY KEY,
  email TEXT UNIQUE NOT NULL,
  role TEXT NOT NULL DEFAULT 'editor' CHECK (role IN ('super_admin', 'editor', 'support')),
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.admin_audit_logs (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  admin_uid TEXT NOT NULL,
  admin_email TEXT NOT NULL,
  action TEXT NOT NULL,
  target_type TEXT NOT NULL,
  target_id TEXT NOT NULL,
  reason TEXT NOT NULL DEFAULT '',
  payload_json JSONB NOT NULL DEFAULT '{}'::jsonb,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_admin_audit_created ON public.admin_audit_logs (created_at DESC);

-- 4. Online Couple Pairing & Sync
CREATE TABLE IF NOT EXISTS public.couple_codes (
  code TEXT PRIMARY KEY,
  uid TEXT UNIQUE NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.couple_invites (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  sender_uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  target_uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  target_code TEXT NOT NULL,
  proposed_start_date DATE,
  love_note TEXT NOT NULL DEFAULT '',
  status TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'CANCELLED')),
  client_mutation_id TEXT,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (sender_uid, client_mutation_id)
);
CREATE INDEX IF NOT EXISTS idx_couple_invites_target ON public.couple_invites (target_uid, status);

CREATE TABLE IF NOT EXISTS public.couple_relationships (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  user1_uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  user2_uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  status TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'PENDING_BREAKUP', 'TERMINATED')),
  start_date DATE,
  shared_milestones JSONB NOT NULL DEFAULT '[]'::jsonb,
  sync_version BIGINT NOT NULL DEFAULT 1,
  breakup_requested_by TEXT,
  terminated_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_couple_rel_users ON public.couple_relationships (user1_uid, user2_uid, status);

CREATE TABLE IF NOT EXISTS public.couple_sync_mutations (
  uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  client_mutation_id TEXT NOT NULL,
  relationship_id UUID REFERENCES public.couple_relationships(id) ON DELETE CASCADE,
  applied_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (uid, client_mutation_id)
);

-- 5. Anti-Abuse Subscription & Restore Ledger (Canonical SKUs only)
CREATE TABLE IF NOT EXISTS public.purchase_bindings (
  purchase_key TEXT PRIMARY KEY,
  platform TEXT NOT NULL CHECK (platform IN ('google', 'apple')),
  product_id TEXT NOT NULL CHECK (product_id IN ('vip_monthly', 'vip_yearly', 'vip_lifetime')),
  owner_uid TEXT NOT NULL REFERENCES public.users(uid),
  account_token TEXT,
  environment TEXT NOT NULL DEFAULT 'Production' CHECK (environment IN ('Production', 'Sandbox')),
  status TEXT NOT NULL CHECK (status IN ('active', 'grace', 'on_hold', 'expired', 'revoked', 'refunded')),
  expires_at TIMESTAMPTZ,
  revoked_at TIMESTAMPTZ,
  bound_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  restore_count INT NOT NULL DEFAULT 0,
  last_verified_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  raw_state_json JSONB NOT NULL DEFAULT '{}'::jsonb
);
CREATE INDEX IF NOT EXISTS idx_purchase_owner ON public.purchase_bindings (owner_uid, status);

CREATE TABLE IF NOT EXISTS public.entitlement_snapshots (
  uid TEXT PRIMARY KEY REFERENCES public.users(uid) ON DELETE CASCADE,
  is_vip BOOLEAN NOT NULL DEFAULT FALSE,
  active_product_id TEXT CHECK (active_product_id IS NULL OR active_product_id IN ('vip_monthly', 'vip_yearly', 'vip_lifetime')),
  expires_at TIMESTAMPTZ,
  revoked_by_admin BOOLEAN NOT NULL DEFAULT FALSE,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.restore_attempts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  purchase_key TEXT NOT NULL,
  device_hash TEXT NOT NULL DEFAULT '',
  ip_hash TEXT NOT NULL DEFAULT '',
  outcome TEXT NOT NULL,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_restore_attempts_uid_time ON public.restore_attempts (uid, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_restore_attempts_pk_time ON public.restore_attempts (purchase_key, created_at DESC);

CREATE TABLE IF NOT EXISTS public.entitlement_abuse_alerts (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  purchase_key TEXT NOT NULL,
  alert_type TEXT NOT NULL CHECK (alert_type IN (
    'MULTI_ACCOUNT_RESTORE', 'EXCESSIVE_RESTORES_24H', 'TOO_MANY_DEVICES', 'SANDBOX_ABUSE', 'REFUND_LOOP'
  )),
  severity TEXT NOT NULL DEFAULT 'high' CHECK (severity IN ('low', 'medium', 'high', 'critical')),
  details JSONB NOT NULL DEFAULT '{}'::jsonb,
  resolved BOOLEAN NOT NULL DEFAULT FALSE,
  resolved_by TEXT,
  resolved_at TIMESTAMPTZ,
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_abuse_alerts_open ON public.entitlement_abuse_alerts (resolved, created_at DESC);

-- 6. Admin-Managed Dynamic Content (Holidays, Gift Suggestions, Notifications, Remote Config)
CREATE TABLE IF NOT EXISTS public.global_holidays (
  id TEXT PRIMARY KEY,
  code TEXT UNIQUE NOT NULL,
  title_vi TEXT NOT NULL,
  title_en TEXT NOT NULL,
  description_vi TEXT NOT NULL DEFAULT '',
  description_en TEXT NOT NULL DEFAULT '',
  month SMALLINT NOT NULL CHECK (month BETWEEN 1 AND 12),
  day SMALLINT NOT NULL CHECK (day BETWEEN 1 AND 31),
  is_lunar BOOLEAN NOT NULL DEFAULT FALSE,
  lunar_solar_map JSONB NOT NULL DEFAULT '{}'::jsonb,
  countries TEXT[] NOT NULL DEFAULT ARRAY['GLOBAL'],
  category TEXT NOT NULL DEFAULT 'romantic',
  lead_days INT[] NOT NULL DEFAULT ARRAY[7, 3, 1, 0],
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  version BIGINT NOT NULL DEFAULT 1,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.gift_catalog_items (
  id TEXT PRIMARY KEY,
  title_vi TEXT NOT NULL,
  title_en TEXT NOT NULL,
  subtitle_vi TEXT NOT NULL DEFAULT '',
  subtitle_en TEXT NOT NULL DEFAULT '',
  markets TEXT[] NOT NULL DEFAULT ARRAY['GLOBAL'],
  occasions TEXT[] NOT NULL DEFAULT ARRAY['ANNIVERSARY'],
  budget_tier TEXT NOT NULL DEFAULT 'MID_300K_800K',
  recipient_target TEXT NOT NULL DEFAULT 'BOTH',
  love_languages TEXT[] NOT NULL DEFAULT ARRAY['QUALITY_TIME'],
  tags TEXT[] NOT NULL DEFAULT ARRAY[]::TEXT[],
  flower_pairing TEXT NOT NULL DEFAULT '',
  estimated_price_vnd INT NOT NULL DEFAULT 500000,
  estimated_price_usd NUMERIC(8,2) NOT NULL DEFAULT 25.00,
  is_featured BOOLEAN NOT NULL DEFAULT FALSE,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  version BIGINT NOT NULL DEFAULT 1,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.notification_templates (
  id TEXT PRIMARY KEY,
  category TEXT NOT NULL CHECK (category IN (
    'holiday', 'milestone', 'countdown', 'daily_spark', 'reengage_3d', 'reengage_7d', 'broadcast'
  )),
  countries TEXT[] NOT NULL DEFAULT ARRAY['GLOBAL'],
  title_vi TEXT NOT NULL,
  body_vi TEXT NOT NULL,
  title_en TEXT NOT NULL,
  body_en TEXT NOT NULL,
  deeplink TEXT NOT NULL DEFAULT 'inlove://home',
  priority SMALLINT NOT NULL DEFAULT 50,
  is_active BOOLEAN NOT NULL DEFAULT TRUE,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.notification_deliveries (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  uid TEXT NOT NULL REFERENCES public.users(uid) ON DELETE CASCADE,
  local_date DATE NOT NULL,
  category TEXT NOT NULL,
  template_id TEXT,
  status TEXT NOT NULL DEFAULT 'sent',
  fcm_message_id TEXT,
  sent_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  UNIQUE (uid, local_date, category)
);

CREATE TABLE IF NOT EXISTS public.remote_app_config (
  id INT PRIMARY KEY DEFAULT 1 CHECK (id = 1),
  catalog_version BIGINT NOT NULL DEFAULT 1,
  holidays_version BIGINT NOT NULL DEFAULT 1,
  notifications_version BIGINT NOT NULL DEFAULT 1,
  ad_policy_json JSONB NOT NULL DEFAULT '{
    "androidAdsEnabled": true,
    "iosAdsEnabled": true,
    "sessionWarmupMs": 60000,
    "interstitialCooldownMs": 120000,
    "maxInterstitialsPerSession": 3,
    "rewardedAdFreeHours": 24,
    "bannerEnabled": true,
    "appOpenEnabled": true
  }'::jsonb,
  min_supported_version_android INT NOT NULL DEFAULT 1,
  min_supported_version_ios INT NOT NULL DEFAULT 1,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

-- 7. Postgres Sliding-Window Rate Limiting
CREATE TABLE IF NOT EXISTS public.api_rate_limits (
  bucket_key TEXT PRIMARY KEY,
  window_start TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  hit_count INT NOT NULL DEFAULT 1
);

CREATE OR REPLACE FUNCTION public.check_rate_limit(
  p_key TEXT,
  p_limit INT,
  p_window_sec INT
) RETURNS BOOLEAN
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
DECLARE
  v_now TIMESTAMPTZ := NOW();
  v_count INT;
BEGIN
  INSERT INTO public.api_rate_limits (bucket_key, window_start, hit_count)
  VALUES (p_key, v_now, 1)
  ON CONFLICT (bucket_key) DO UPDATE
    SET hit_count = CASE
      WHEN api_rate_limits.window_start + make_interval(secs => p_window_sec) <= v_now THEN 1
      ELSE api_rate_limits.hit_count + 1
    END,
    window_start = CASE
      WHEN api_rate_limits.window_start + make_interval(secs => p_window_sec) <= v_now THEN v_now
      ELSE api_rate_limits.window_start
    END
  RETURNING hit_count INTO v_count;

  RETURN v_count <= p_limit;
END;
$$;

-- 8. RPC: Select users whose local wall-clock hour matches preferred_reminder_hour (Duolingo style)
CREATE OR REPLACE FUNCTION public.get_due_daily_reminder_users(
  p_utc_now TIMESTAMPTZ DEFAULT NOW(),
  p_limit INT DEFAULT 500
) RETURNS TABLE (
  uid TEXT,
  country_code TEXT,
  iana_timezone TEXT,
  locale TEXT,
  couple_start_date DATE,
  preferred_reminder_hour SMALLINT,
  last_active_at TIMESTAMPTZ,
  local_date DATE,
  local_hour INT,
  fcm_token TEXT,
  platform TEXT
)
LANGUAGE sql
STABLE
SECURITY DEFINER
AS $$
  SELECT
    u.uid,
    u.country_code,
    u.iana_timezone,
    u.locale,
    u.couple_start_date,
    u.preferred_reminder_hour,
    u.last_active_at,
    (p_utc_now AT TIME ZONE u.iana_timezone)::DATE AS local_date,
    EXTRACT(HOUR FROM (p_utc_now AT TIME ZONE u.iana_timezone))::INT AS local_hour,
    d.fcm_token,
    d.platform
  FROM public.users u
  INNER JOIN LATERAL (
    SELECT ud.fcm_token, ud.platform
    FROM public.user_devices ud
    WHERE ud.uid = u.uid AND ud.fcm_token IS NOT NULL AND ud.fcm_token <> ''
    ORDER BY ud.last_seen_at DESC
    LIMIT 1
  ) d ON TRUE
  WHERE u.reminders_enabled = TRUE
    AND u.is_banned = FALSE
    AND EXTRACT(HOUR FROM (p_utc_now AT TIME ZONE u.iana_timezone))::INT = u.preferred_reminder_hour
    AND EXTRACT(HOUR FROM (p_utc_now AT TIME ZONE u.iana_timezone))::INT BETWEEN 8 AND 21
    AND NOT EXISTS (
      SELECT 1 FROM public.notification_deliveries nd
      WHERE nd.uid = u.uid
        AND nd.local_date = (p_utc_now AT TIME ZONE u.iana_timezone)::DATE
    )
  ORDER BY u.last_active_at DESC
  LIMIT p_limit;
$$;

-- 9. Strict Row Level Security on ALL tables (Zero direct anon/authenticated access)
ALTER TABLE public.users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.user_devices ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.admin_users ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.admin_audit_logs ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.couple_codes ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.couple_invites ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.couple_relationships ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.couple_sync_mutations ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.purchase_bindings ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.entitlement_snapshots ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.restore_attempts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.entitlement_abuse_alerts ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.global_holidays ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.gift_catalog_items ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notification_templates ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.notification_deliveries ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.remote_app_config ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.api_rate_limits ENABLE ROW LEVEL SECURITY;

-- 10. Seed Initial Global Config, Core Holidays & Duolingo-Style Templates
INSERT INTO public.remote_app_config (id) VALUES (1) ON CONFLICT (id) DO NOTHING;

INSERT INTO public.global_holidays (id, code, title_vi, title_en, description_vi, description_en, month, day, is_lunar, countries, category)
VALUES
  ('hol_valentine', 'valentine_14_02', 'Lễ Tình Nhân Valentine', 'Valentine''s Day', 'Ngày ngọt ngào để nói lời yêu và hẹn hò lãng mạn.', 'A sweet day to celebrate your love and plan a date.', 2, 14, FALSE, ARRAY['GLOBAL'], 'romantic'),
  ('hol_women_08_03', 'womens_day_08_03', 'Quốc tế Phụ nữ 8/3', 'International Women''s Day', 'Gửi lời tri ân và món quà nhỏ đến người thương.', 'Share appreciation and a thoughtful surprise.', 3, 8, FALSE, ARRAY['VN', 'GLOBAL'], 'appreciation'),
  ('hol_white_14_03', 'white_day_14_03', 'Valentine Trắng 14/3', 'White Day', 'Ngày đáp lại tình cảm ngọt ngào dành cho người ấy.', 'Return the sweetness with a heartfelt gesture.', 3, 14, FALSE, ARRAY['VN', 'JP', 'KR'], 'romantic'),
  ('hol_vn_women_20_10', 'vn_womens_day_20_10', 'Phụ nữ Việt Nam 20/10', 'Vietnamese Women''s Day', 'Dịp đặc biệt để dành tặng hoa và lời chúc ấm áp.', 'A special day in Vietnam to cherish your partner.', 10, 20, FALSE, ARRAY['VN'], 'appreciation'),
  ('hol_qixi_07_07', 'qixi_07_07_lunar', 'Lễ Thất Tịch 7/7 ÂL', 'Qixi Festival', 'Đêm Ngưu Lang Chức Nữ — cùng nhau ước nguyện bền lâu.', 'Traditional East Asian love festival.', 7, 7, TRUE, ARRAY['VN', 'CN', 'TW'], 'romantic')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.notification_templates (id, category, countries, title_vi, body_vi, title_en, body_en, deeplink, priority)
VALUES
  ('tpl_daily_1', 'daily_spark', ARRAY['GLOBAL'], 'Ngày thứ {{days}} bên nhau 💕', 'Hôm nay hai bạn đã đi cùng nhau {{days}} ngày. Gửi người ấy một tin nhắn ấm áp nhé!', 'Day {{days}} together 💕', 'You have shared {{days}} days side by side. Send your partner a warm note today!', 'inlove://home', 50),
  ('tpl_daily_2', 'daily_spark', ARRAY['GLOBAL'], 'Nhắc nhỏ về tình yêu ✨', 'Một lời hỏi thăm dịu dàng lúc cuối ngày giúp tình cảm thêm gắn kết.', 'A gentle love check-in ✨', 'A small kind word tonight keeps your bond growing stronger.', 'inlove://home', 50),
  ('tpl_holiday_today', 'holiday', ARRAY['GLOBAL'], 'Hôm nay là {{holiday}} 🎉', 'Đừng quên dành chút thời gian bên nhau và xem gợi ý quà hợp dịp nhé!', 'Happy {{holiday}} 🎉', 'Make time for each other today—check out curated gift ideas ready for you!', 'inlove://gifts', 100),
  ('tpl_countdown', 'countdown', ARRAY['GLOBAL'], 'Còn {{countdown}} ngày tới {{holiday}} ⏳', 'Chuẩn bị sớm một món quà nhỏ hoặc đặt bàn hẹn hò để khỏi vội vàng nhé!', '{{countdown}} days until {{holiday}} ⏳', 'Plan ahead with a thoughtful gift or date idea so you are never rushed!', 'inlove://calendar', 90),
  ('tpl_reengage_3d', 'reengage_3d', ARRAY['GLOBAL'], 'Người ấy đang chờ kỷ niệm mới 💌', 'Đã 3 ngày chưa ghé InLove! Cập nhật thêm một kỷ niệm hoặc lời nhắn yêu thương nhé.', 'Keep your love story alive 💌', 'It has been 3 days! Drop by to save a sweet memory or check your countdown.', 'inlove://home', 70),
  ('tpl_reengage_7d', 'reengage_7d', ARRAY['GLOBAL'], 'Đã {{days}} ngày yêu nhau rồi đấy 🌹', 'Mở InLove xem cột mốc sắp tới của hai bạn và những gợi ý mới nhất nhé.', 'You are at {{days}} days together 🌹', 'Open InLove to see your upcoming milestone and fresh couple ideas.', 'inlove://home', 75)
ON CONFLICT (id) DO NOTHING;
