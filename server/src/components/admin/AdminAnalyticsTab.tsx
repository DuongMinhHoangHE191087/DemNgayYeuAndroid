'use client';

import { useState } from 'react';
import { buildSafeCsv } from '@/lib/csvExport';
import { CountryShareBars, RevenueAndUsersChart } from './AdminCharts';
import type { AdminFetch, AnalyticsDashboardData } from './adminTypes';

export function AdminAnalyticsTab({
  analytics,
  days,
  onChangeDays,
  apiFetch,
  onReload,
  onNotify,
}: {
  analytics: AnalyticsDashboardData | null;
  days: number;
  onChangeDays: (days: number) => void;
  apiFetch: AdminFetch;
  onReload: () => Promise<void>;
  onNotify: (msg: string, isError?: boolean) => void;
}) {
  const [adLog, setAdLog] = useState({
    statDate: new Date().toISOString().slice(0, 10),
    platform: 'android' as 'android' | 'ios',
    countryCode: 'VN',
    adFormat: 'banner' as 'banner' | 'interstitial' | 'app_open' | 'rewarded',
    impressions: 1000,
    clicks: 18,
    revenueUsd: 1.8,
  });
  const [saving, setSaving] = useState(false);

  async function submitAdsLog(e: React.FormEvent) {
    e.preventDefault();
    setSaving(true);
    try {
      await apiFetch('/api/admin/analytics/ads-log', {
        method: 'POST',
        body: JSON.stringify({
          ...adLog,
          impressions: Number(adLog.impressions),
          clicks: Number(adLog.clicks),
          revenueUsd: Number(adLog.revenueUsd),
        }),
      });
      onNotify('Đã cập nhật doanh thu quảng cáo vào hệ thống thống kê.');
      await onReload();
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Lỗi cập nhật Ads telemetry', true);
    } finally {
      setSaving(false);
    }
  }

  const k = analytics?.kpis;
  const r = analytics?.revenue;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-[#1F0416]">Trung tâm Tăng trưởng, Doanh thu &amp; Thị trường</h2>
          <p className="text-xs text-[#4A1934]">
            Theo dõi doanh thu IAP + Ads, tỷ lệ chuyển đổi VIP, người dùng theo quốc gia và gợi ý phát triển app.
          </p>
        </div>
        <div className="flex gap-1.5 rounded-xl border border-pink-200 bg-white p-1">
          {[7, 14, 30, 90].map((d) => (
            <button
              key={d}
              onClick={() => onChangeDays(d)}
              className={`rounded-lg px-3 py-1.5 text-xs font-semibold ${
                days === d ? 'bg-[#C2185B] text-white' : 'text-[#4A1934] hover:bg-pink-50'
              }`}
            >
              {d} ngày
            </button>
          ))}
        </div>
      </div>

      {/* 6 Executive KPIs */}
      <div className="grid grid-cols-2 gap-4 lg:grid-cols-6">
        <div className="rounded-2xl border border-pink-200 bg-white p-4">
          <p className="text-xs text-[#4A1934]">Tổng Doanh Thu ({days}d)</p>
          <p className="mt-1 text-2xl font-bold text-[#C2185B]">${(r?.totalCombinedRevenueUsd ?? 0).toFixed(2)}</p>
          <p className="mt-1 text-[11px] text-[#4A1934]">IAP Net: ${(r?.iapNetUsd ?? 0).toFixed(2)}</p>
        </div>
        <div className="rounded-2xl border border-pink-200 bg-white p-4">
          <p className="text-xs text-[#4A1934]">MRR Ước Tính</p>
          <p className="mt-1 text-2xl font-bold text-[#1F0416]">${(r?.estimatedMrrUsd ?? 0).toFixed(2)}</p>
          <p className="mt-1 text-[11px] text-[#4A1934]">{r?.paidPurchaseCount ?? 0} giao dịch · Hoàn {r?.refundRatePct ?? 0}%</p>
        </div>
        <div className="rounded-2xl border border-pink-200 bg-white p-4">
          <p className="text-xs text-[#4A1934]">Doanh Thu Quảng Cáo</p>
          <p className="mt-1 text-2xl font-bold text-[#1F0416]">${(r?.adsRevenueUsd ?? 0).toFixed(2)}</p>
          <p className="mt-1 text-[11px] text-[#4A1934]">
            {(r?.totalAdImpressions ?? 0).toLocaleString()} hiển thị · CTR {r?.adCtrPct ?? 0}%
          </p>
        </div>
        <div className="rounded-2xl border border-pink-200 bg-white p-4">
          <p className="text-xs text-[#4A1934]">Tổng Người Dùng</p>
          <p className="mt-1 text-2xl font-bold text-[#1F0416]">{k?.totalUsers ?? 0}</p>
          <p className="mt-1 text-[11px] text-[#4A1934]">
            Android {k?.platformSplit.android ?? 0} · iOS {k?.platformSplit.ios ?? 0}
          </p>
        </div>
        <div className="rounded-2xl border border-pink-200 bg-white p-4">
          <p className="text-xs text-[#4A1934]">DAU / WAU / MAU</p>
          <p className="mt-1 text-2xl font-bold text-[#1F0416]">{k?.dau ?? 0} / {k?.wau ?? 0}</p>
          <p className="mt-1 text-[11px] text-[#4A1934]">MAU: {k?.mau ?? 0} · Mới 7d: +{k?.newUsers7d ?? 0}</p>
        </div>
        <div className="rounded-2xl border border-pink-200 bg-white p-4">
          <p className="text-xs text-[#4A1934]">VIP &amp; QA Tester</p>
          <p className="mt-1 text-2xl font-bold text-[#1F0416]">{k?.activeVips ?? 0} ({k?.vipConversionPct ?? 0}%)</p>
          <p className="mt-1 text-[11px] text-[#4A1934]">Test: {k?.testUsers ?? 0} · Bị chặn: {k?.bannedUsers ?? 0}</p>
        </div>
      </div>

      {/* Charts */}
      <div className="grid gap-5 lg:grid-cols-3">
        <div className="lg:col-span-2">
          <RevenueAndUsersChart series={analytics?.dailySeries ?? []} />
        </div>
        <CountryShareBars countries={analytics?.countries ?? []} />
      </div>

      {/* Growth Insights + Breakdown */}
      <div className="grid gap-5 lg:grid-cols-2">
        <section className="rounded-2xl border border-pink-200 bg-white p-5">
          <h3 className="text-sm font-bold text-[#1F0416]">Đề xuất Phát triển App (Auto Growth Insights)</h3>
          <div className="mt-3 space-y-2.5">
            {(analytics?.insights ?? []).length === 0 ? (
              <p className="text-xs text-[#4A1934]">Hệ thống ổn định — chưa phát hiện điểm nghẽn tăng trưởng.</p>
            ) : (
              analytics?.insights.map((ins) => (
                <div
                  key={ins.id}
                  className={`rounded-xl border p-3 text-xs ${
                    ins.severity === 'warning'
                      ? 'border-red-200 bg-red-50'
                      : ins.severity === 'opportunity'
                        ? 'border-pink-200 bg-pink-50'
                        : 'border-emerald-200 bg-emerald-50'
                  }`}
                >
                  <p className="font-bold text-[#1F0416]">{ins.titleVi}</p>
                  <p className="mt-1 text-[#4A1934]">{ins.detailVi}</p>
                </div>
              ))
            )}
          </div>
        </section>

        <section className="rounded-2xl border border-pink-200 bg-white p-5">
          <h3 className="text-sm font-bold text-[#1F0416]">Cơ cấu Doanh thu theo Gói &amp; Định dạng Ads</h3>
          <div className="mt-3 grid grid-cols-2 gap-4 text-xs">
            <div className="space-y-1.5">
              <p className="font-semibold text-[#4A1934]">Gói InLove Pro (IAP)</p>
              {Object.entries(r?.bySku ?? {}).map(([sku, item]) => (
                <div key={sku} className="flex justify-between rounded-lg bg-pink-50/60 px-2.5 py-1.5">
                  <span className="font-mono">{sku}</span>
                  <span className="font-semibold">${item.grossUsd.toFixed(2)} ({item.count})</span>
                </div>
              ))}
              <p className="pt-1 text-[11px] text-[#4A1934]">
                Google: ${(r?.byPlatform.google ?? 0).toFixed(2)} · Apple: ${(r?.byPlatform.apple ?? 0).toFixed(2)}
              </p>
            </div>
            <div className="space-y-1.5">
              <p className="font-semibold text-[#4A1934]">Quảng cáo theo vị trí</p>
              {Object.entries(r?.byAdFormat ?? {}).map(([fmt, item]) => (
                <div key={fmt} className="flex justify-between rounded-lg bg-pink-50/60 px-2.5 py-1.5">
                  <span className="capitalize">{fmt}</span>
                  <span className="font-semibold">${item.revenueUsd.toFixed(2)} ({item.impressions})</span>
                </div>
              ))}
            </div>
          </div>
        </section>
      </div>

      {/* Country Intelligence Table */}
      <section className="rounded-2xl border border-pink-200 bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="text-sm font-bold text-[#1F0416]">Chi tiết Người dùng &amp; Doanh thu theo Quốc gia</h3>
          <button
            type="button"
            onClick={() => {
              const csv = buildSafeCsv(
                ['country', 'users', 'share_pct', 'vips', 'conversion_pct', 'iap_usd', 'ad_impressions', 'ads_usd', 'total_usd', 'top_timezone'],
                (analytics?.countries ?? []).map((c) => [
                  c.countryCode,
                  c.users,
                  c.sharePct,
                  c.vips,
                  c.conversionPct,
                  c.iapGrossUsd,
                  c.adImpressions,
                  c.adsRevenueUsd,
                  c.totalRevenueUsd,
                  c.topTimezone,
                ]),
              );
              const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
              const url = URL.createObjectURL(blob);
              const a = document.createElement('a');
              a.href = url;
              a.download = `inlove-countries-${new Date().toISOString().slice(0, 10)}.csv`;
              a.click();
              URL.revokeObjectURL(url);
            }}
            className="rounded-xl border border-pink-300 px-3 py-1.5 text-xs font-semibold text-[#C2185B] hover:bg-pink-50"
          >
            Xuất CSV Quốc Gia
          </button>
        </div>
        <div className="mt-3 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-pink-100 text-[#4A1934]">
                <th className="py-2">Quốc gia</th>
                <th>User</th>
                <th>Tỷ trọng</th>
                <th>VIP</th>
                <th>CR %</th>
                <th>IAP (USD)</th>
                <th>Ads Impr.</th>
                <th>Ads (USD)</th>
                <th>Tổng (USD)</th>
                <th>Múi giờ chính</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-pink-50">
              {(analytics?.countries ?? []).map((c) => (
                <tr key={c.countryCode} className="hover:bg-pink-50/30">
                  <td className="py-2 font-bold text-[#1F0416]">{c.countryCode}</td>
                  <td>{c.users}</td>
                  <td>{c.sharePct}%</td>
                  <td>{c.vips}</td>
                  <td>{c.conversionPct}%</td>
                  <td>${c.iapGrossUsd.toFixed(2)}</td>
                  <td>{c.adImpressions.toLocaleString()}</td>
                  <td>${c.adsRevenueUsd.toFixed(2)}</td>
                  <td className="font-bold text-[#C2185B]">${c.totalRevenueUsd.toFixed(2)}</td>
                  <td className="font-mono text-[11px] text-[#4A1934]">{c.topTimezone}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {/* Reconcile Real AdMob / AppLovin Revenue */}
      <form onSubmit={submitAdsLog} className="grid gap-3 rounded-2xl border border-pink-200 bg-white p-5 text-xs sm:grid-cols-7">
        <div className="sm:col-span-7">
          <h3 className="text-sm font-bold text-[#1F0416]">Nhập / Đối soát Doanh thu Ads Thực tế (AdMob / AppLovin)</h3>
        </div>
        <input type="date" value={adLog.statDate} onChange={(e) => setAdLog({ ...adLog, statDate: e.target.value })} className="rounded-xl border border-pink-200 px-3 py-2" />
        <select value={adLog.platform} onChange={(e) => setAdLog({ ...adLog, platform: e.target.value as 'android' | 'ios' })} className="rounded-xl border border-pink-200 px-3 py-2">
          <option value="android">Android</option>
          <option value="ios">iOS</option>
        </select>
        <input value={adLog.countryCode} onChange={(e) => setAdLog({ ...adLog, countryCode: e.target.value })} placeholder="Country (VN/US)" className="rounded-xl border border-pink-200 px-3 py-2" />
        <select value={adLog.adFormat} onChange={(e) => setAdLog({ ...adLog, adFormat: e.target.value as 'banner' | 'interstitial' | 'app_open' | 'rewarded' })} className="rounded-xl border border-pink-200 px-3 py-2">
          <option value="banner">Banner</option>
          <option value="interstitial">Interstitial</option>
          <option value="app_open">App Open</option>
          <option value="rewarded">Rewarded</option>
        </select>
        <input type="number" min={0} value={adLog.impressions} onChange={(e) => setAdLog({ ...adLog, impressions: Number(e.target.value) })} placeholder="Impressions" className="rounded-xl border border-pink-200 px-3 py-2" />
        <input type="number" step="0.01" min={0} value={adLog.revenueUsd} onChange={(e) => setAdLog({ ...adLog, revenueUsd: Number(e.target.value) })} placeholder="USD" className="rounded-xl border border-pink-200 px-3 py-2" />
        <button type="submit" disabled={saving} className="rounded-xl bg-[#C2185B] px-4 py-2 font-semibold text-white">
          {saving ? 'Đang lưu...' : 'Lưu Ads Stats'}
        </button>
      </form>
    </div>
  );
}
