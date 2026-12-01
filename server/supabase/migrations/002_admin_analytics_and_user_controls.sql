-- ============================================================================
-- InLove Admin Analytics, QA Tester Controls, Plan Overrides & Ads Telemetry
-- Run AFTER 001_inlove_schema.sql in Supabase SQL Editor.
-- All new tables enable strict Row Level Security (service_role server only).
-- ============================================================================

-- 1. User Test Mode, Plan Overrides & Per-User Ads Control
ALTER TABLE public.users
  ADD COLUMN IF NOT EXISTS is_test_user BOOLEAN NOT NULL DEFAULT FALSE,
  ADD COLUMN IF NOT EXISTS test_notes TEXT NOT NULL DEFAULT '',
  ADD COLUMN IF NOT EXISTS ads_override TEXT NOT NULL DEFAULT 'default',
  ADD COLUMN IF NOT EXISTS plan_override_sku TEXT,
  ADD COLUMN IF NOT EXISTS plan_override_expires_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS plan_override_reason TEXT NOT NULL DEFAULT '';

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'users_ads_override_check'
  ) THEN
    ALTER TABLE public.users
      ADD CONSTRAINT users_ads_override_check
      CHECK (ads_override IN ('default', 'force_show', 'force_hide'));
  END IF;

  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'users_plan_override_sku_check'
  ) THEN
    ALTER TABLE public.users
      ADD CONSTRAINT users_plan_override_sku_check
      CHECK (plan_override_sku IS NULL OR plan_override_sku IN ('vip_monthly', 'vip_yearly', 'vip_lifetime'));
  END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_users_test_user ON public.users (is_test_user);
CREATE INDEX IF NOT EXISTS idx_users_country_created ON public.users (country_code, created_at DESC);

-- 2. Revenue Events Ledger (IAP Purchases, Renewals, Refunds, Manual Comps)
-- uid is intentionally NOT a cascading FK so deleting a user preserves financial accounting.
CREATE TABLE IF NOT EXISTS public.revenue_events (
  id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  uid TEXT,
  platform TEXT NOT NULL CHECK (platform IN ('google', 'apple', 'manual')),
  product_id TEXT NOT NULL CHECK (product_id IN ('vip_monthly', 'vip_yearly', 'vip_lifetime')),
  event_type TEXT NOT NULL CHECK (event_type IN ('purchase', 'renewal', 'refund', 'manual_comp')),
  environment TEXT NOT NULL DEFAULT 'Production' CHECK (environment IN ('Production', 'Sandbox')),
  country_code TEXT NOT NULL DEFAULT 'GLOBAL',
  currency TEXT NOT NULL DEFAULT 'USD',
  gross_amount_usd NUMERIC(10,2) NOT NULL DEFAULT 0,
  net_amount_usd NUMERIC(10,2) NOT NULL DEFAULT 0,
  source_purchase_key TEXT,
  occurred_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE INDEX IF NOT EXISTS idx_revenue_events_occurred ON public.revenue_events (occurred_at DESC);
CREATE INDEX IF NOT EXISTS idx_revenue_events_country ON public.revenue_events (country_code, occurred_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS idx_revenue_events_purchase_unique
  ON public.revenue_events (source_purchase_key, event_type)
  WHERE source_purchase_key IS NOT NULL;

-- 3. Daily Ad Impressions, Clicks & Estimated Revenue by Platform + Country + Format
CREATE TABLE IF NOT EXISTS public.ad_telemetry_daily (
  stat_date DATE NOT NULL,
  platform TEXT NOT NULL CHECK (platform IN ('android', 'ios')),
  country_code TEXT NOT NULL DEFAULT 'GLOBAL',
  ad_format TEXT NOT NULL CHECK (ad_format IN ('banner', 'interstitial', 'app_open', 'rewarded')),
  impressions BIGINT NOT NULL DEFAULT 0,
  clicks BIGINT NOT NULL DEFAULT 0,
  estimated_revenue_usd NUMERIC(10,4) NOT NULL DEFAULT 0,
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  PRIMARY KEY (stat_date, platform, country_code, ad_format)
);
CREATE INDEX IF NOT EXISTS idx_ad_telemetry_date ON public.ad_telemetry_daily (stat_date DESC, country_code);

CREATE OR REPLACE FUNCTION public.increment_ad_telemetry(
  p_date DATE,
  p_platform TEXT,
  p_country TEXT,
  p_format TEXT,
  p_impressions INT,
  p_clicks INT,
  p_rev_usd NUMERIC
) RETURNS VOID
LANGUAGE plpgsql
SECURITY DEFINER
AS $$
BEGIN
  INSERT INTO public.ad_telemetry_daily (
    stat_date, platform, country_code, ad_format, impressions, clicks, estimated_revenue_usd, updated_at
  )
  VALUES (
    p_date, p_platform, UPPER(COALESCE(NULLIF(p_country, ''), 'GLOBAL')), p_format,
    GREATEST(p_impressions, 0), GREATEST(p_clicks, 0), GREATEST(p_rev_usd, 0), NOW()
  )
  ON CONFLICT (stat_date, platform, country_code, ad_format) DO UPDATE
    SET impressions = ad_telemetry_daily.impressions + GREATEST(p_impressions, 0),
        clicks = ad_telemetry_daily.clicks + GREATEST(p_clicks, 0),
        estimated_revenue_usd = ad_telemetry_daily.estimated_revenue_usd + GREATEST(p_rev_usd, 0),
        updated_at = NOW();
END;
$$;

-- 4. Strict Row Level Security
ALTER TABLE public.revenue_events ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.ad_telemetry_daily ENABLE ROW LEVEL SECURITY;
