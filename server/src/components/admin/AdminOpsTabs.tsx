'use client';

import { useState } from 'react';
import type { AbuseAlertRow, AdminFetch, OverviewData, RemoteConfigRow } from './adminTypes';

export function AbuseMonitorTab({
  overview,
  alerts,
  apiFetch,
  onReload,
  onNotify,
}: {
  overview: OverviewData | null;
  alerts: AbuseAlertRow[];
  apiFetch: AdminFetch;
  onReload: () => Promise<void>;
  onNotify: (msg: string, isError?: boolean) => void;
}) {
  async function handleAlert(id: string, action: 'resolve' | 'revoke_vip_and_resolve' | 'ban_user_and_resolve') {
    try {
      await apiFetch(`/api/admin/abuse-alerts/${id}`, {
        method: 'PATCH',
        body: JSON.stringify({ action, reason: `Admin action: ${action}` }),
      });
      onNotify(`Đã xử lý cảnh báo (${action}).`);
      await onReload();
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Xử lý cảnh báo thất bại', true);
    }
  }

  return (
    <div className="space-y-6">
      <section className="rounded-2xl border border-pink-200 bg-white p-5">
        <h2 className="text-base font-bold text-[#1F0416]">Cảnh báo Lạm dụng Khôi phục Gói VIP</h2>
        <div className="mt-3 space-y-2">
          {alerts.filter((a) => !a.resolved).length === 0 ? (
            <p className="text-sm text-[#4A1934]">Không có cảnh báo lạm dụng nào đang mở.</p>
          ) : (
            alerts
              .filter((a) => !a.resolved)
              .map((a) => (
                <div
                  key={a.id}
                  className="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-pink-100 bg-pink-50/40 p-3 text-xs"
                >
                  <div>
                    <span className="rounded bg-red-100 px-2 py-0.5 font-semibold text-red-700">{a.alert_type}</span>
                    <span className="ml-2 font-mono text-[#1F0416]">uid: {a.uid}</span>
                    <p className="mt-1 text-[#4A1934]">{JSON.stringify(a.details)}</p>
                  </div>
                  <div className="flex gap-2">
                    <button onClick={() => handleAlert(a.id, 'resolve')} className="rounded-lg border border-pink-300 px-2.5 py-1 font-semibold">
                      Bỏ qua
                    </button>
                    <button onClick={() => handleAlert(a.id, 'revoke_vip_and_resolve')} className="rounded-lg bg-amber-600 px-2.5 py-1 font-semibold text-white">
                      Thu hồi VIP
                    </button>
                    <button onClick={() => handleAlert(a.id, 'ban_user_and_resolve')} className="rounded-lg bg-red-600 px-2.5 py-1 font-semibold text-white">
                      Block User
                    </button>
                  </div>
                </div>
              ))
          )}
        </div>
      </section>

      <section className="rounded-2xl border border-pink-200 bg-white p-5">
        <h2 className="text-base font-bold text-[#1F0416]">Nhật ký Quản trị (Audit Logs gần nhất)</h2>
        <div className="mt-3 space-y-2 text-xs">
          {(overview?.recentAudit ?? []).length === 0 ? (
            <p className="text-[#4A1934]">Chưa có nhật ký nào.</p>
          ) : (
            overview?.recentAudit.map((log) => (
              <div key={log.id} className="flex flex-wrap justify-between gap-2 border-b border-pink-50 py-2">
                <div>
                  <span className="rounded bg-pink-100 px-2 py-0.5 font-semibold text-[#C2185B]">{log.action}</span>{' '}
                  <span className="font-mono text-[#1F0416]">{log.target_id}</span>
                  {log.reason && <span className="ml-2 text-[#4A1934]">— {log.reason}</span>}
                </div>
                <span className="text-[11px] text-[#4A1934]">{log.admin_email} · {new Date(log.created_at).toLocaleString()}</span>
              </div>
            ))
          )}
        </div>
      </section>
    </div>
  );
}

export function AdsConfigTab({
  config,
  apiFetch,
  onReload,
  onNotify,
}: {
  config: RemoteConfigRow | null;
  apiFetch: AdminFetch;
  onReload: () => Promise<void>;
  onNotify: (msg: string, isError?: boolean) => void;
}) {
  const [adPolicy, setAdPolicy] = useState(
    config?.ad_policy_json ?? {
      androidAdsEnabled: true,
      iosAdsEnabled: true,
      sessionWarmupMs: 60000,
      interstitialCooldownMs: 120000,
      maxInterstitialsPerSession: 3,
      rewardedAdFreeHours: 24,
      bannerEnabled: true,
      appOpenEnabled: true,
    },
  );
  const [minAndroid, setMinAndroid] = useState(config?.min_supported_version_android ?? 1);
  const [minIos, setMinIos] = useState(config?.min_supported_version_ios ?? 1);

  async function save(e: React.FormEvent) {
    e.preventDefault();
    try {
      await apiFetch('/api/admin/config', {
        method: 'PUT',
        body: JSON.stringify({
          adPolicy,
          minSupportedVersionAndroid: Number(minAndroid),
          minSupportedVersionIos: Number(minIos),
        }),
      });
      onNotify('Đã lưu cấu hình Quảng cáo & Phiên bản tối thiểu!');
      await onReload();
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Lưu cấu hình thất bại', true);
    }
  }

  return (
    <form onSubmit={save} className="space-y-4 rounded-2xl border border-pink-200 bg-white p-5 text-sm">
      <h2 className="text-base font-bold text-[#1F0416]">Quản trị Hiển thị Quảng cáo Toàn cục (Android &amp; iOS)</h2>
      <div className="grid gap-3 sm:grid-cols-2">
        {(
          [
            ['androidAdsEnabled', 'Bật Quảng cáo Android'],
            ['iosAdsEnabled', 'Bật Quảng cáo iOS'],
            ['bannerEnabled', 'Hiển thị Banner Ads'],
            ['appOpenEnabled', 'Hiển thị App Open Ads'],
          ] as const
        ).map(([key, label]) => (
          <label key={key} className="flex items-center gap-2 rounded-xl border border-pink-100 p-3">
            <input
              type="checkbox"
              checked={adPolicy[key]}
              onChange={(e) => setAdPolicy({ ...adPolicy, [key]: e.target.checked })}
            />
            <span>{label}</span>
          </label>
        ))}
      </div>
      <div className="grid gap-3 sm:grid-cols-3">
        <label className="text-xs">
          Warmup đầu phiên (ms)
          <input type="number" value={adPolicy.sessionWarmupMs} onChange={(e) => setAdPolicy({ ...adPolicy, sessionWarmupMs: Number(e.target.value) })} className="mt-1 w-full rounded-xl border border-pink-200 px-3 py-2" />
        </label>
        <label className="text-xs">
          Giãn cách Interstitial (ms)
          <input type="number" value={adPolicy.interstitialCooldownMs} onChange={(e) => setAdPolicy({ ...adPolicy, interstitialCooldownMs: Number(e.target.value) })} className="mt-1 w-full rounded-xl border border-pink-200 px-3 py-2" />
        </label>
        <label className="text-xs">
          Tối đa Interstitial / phiên
          <input type="number" value={adPolicy.maxInterstitialsPerSession} onChange={(e) => setAdPolicy({ ...adPolicy, maxInterstitialsPerSession: Number(e.target.value) })} className="mt-1 w-full rounded-xl border border-pink-200 px-3 py-2" />
        </label>
        <label className="text-xs">
          Giờ miễn quảng cáo khi xem Rewarded
          <input type="number" value={adPolicy.rewardedAdFreeHours} onChange={(e) => setAdPolicy({ ...adPolicy, rewardedAdFreeHours: Number(e.target.value) })} className="mt-1 w-full rounded-xl border border-pink-200 px-3 py-2" />
        </label>
        <label className="text-xs">
          Version Android tối thiểu
          <input type="number" value={minAndroid} onChange={(e) => setMinAndroid(Number(e.target.value))} className="mt-1 w-full rounded-xl border border-pink-200 px-3 py-2" />
        </label>
        <label className="text-xs">
          Version iOS tối thiểu
          <input type="number" value={minIos} onChange={(e) => setMinIos(Number(e.target.value))} className="mt-1 w-full rounded-xl border border-pink-200 px-3 py-2" />
        </label>
      </div>
      <button type="submit" className="rounded-xl bg-[#C2185B] px-5 py-2.5 text-sm font-semibold text-white">
        Lưu cấu hình Ads &amp; Remote Config
      </button>
    </form>
  );
}
