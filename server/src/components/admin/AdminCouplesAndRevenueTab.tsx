'use client';

import { useState } from 'react';
import { buildSafeCsv } from '@/lib/csvExport';
import type { AdminCoupleRow, AdminFetch, RevenueEventRow } from './adminTypes';

function downloadCsvFile(filename: string, csvText: string) {
  const blob = new Blob([csvText], { type: 'text/csv;charset=utf-8;' });
  const url = URL.createObjectURL(blob);
  const a = document.createElement('a');
  a.href = url;
  a.download = filename;
  a.click();
  URL.revokeObjectURL(url);
}

export function AdminCouplesAndRevenueTab({
  couples,
  revenueEvents,
  apiFetch,
  onReload,
  onNotify,
}: {
  couples: AdminCoupleRow[];
  revenueEvents: RevenueEventRow[];
  apiFetch: AdminFetch;
  onReload: () => Promise<void>;
  onNotify: (msg: string, isError?: boolean) => void;
}) {
  const [coupleFilter, setCoupleFilter] = useState('ALL');
  const [disconnectReason, setDisconnectReason] = useState('Hỗ trợ ngắt ghép đôi theo yêu cầu');
  const [revForm, setRevForm] = useState({
    uid: '',
    platform: 'google' as 'google' | 'apple' | 'manual',
    productId: 'vip_yearly' as 'vip_monthly' | 'vip_yearly' | 'vip_lifetime',
    eventType: 'refund' as 'purchase' | 'renewal' | 'refund' | 'manual_comp',
    countryCode: 'VN',
    grossAmountUsd: 17.99,
    netAmountUsd: 15.29,
    reason: 'Đối soát thủ công',
  });
  const [busy, setBusy] = useState(false);

  const visibleCouples = coupleFilter === 'ALL' ? couples : couples.filter((c) => c.status === coupleFilter);

  async function disconnectCouple(id: string) {
    setBusy(true);
    try {
      await apiFetch(`/api/admin/couples/${id}/disconnect`, {
        method: 'POST',
        body: JSON.stringify({ reason: disconnectReason.trim() || 'Admin disconnect' }),
      });
      onNotify(`Đã ngắt ghép đôi ${id}.`);
      await onReload();
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Ngắt ghép đôi thất bại', true);
    } finally {
      setBusy(false);
    }
  }

  async function addRevenueEntry(e: React.FormEvent) {
    e.preventDefault();
    setBusy(true);
    try {
      await apiFetch('/api/admin/revenue', {
        method: 'POST',
        body: JSON.stringify({
          ...revForm,
          uid: revForm.uid.trim() || null,
          grossAmountUsd: Number(revForm.grossAmountUsd),
          netAmountUsd: Number(revForm.netAmountUsd),
        }),
      });
      onNotify('Đã ghi nhận giao dịch vào Sổ Doanh Thu.');
      await onReload();
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Ghi nhận doanh thu thất bại', true);
    } finally {
      setBusy(false);
    }
  }

  function exportRevenueCsv() {
    const csv = buildSafeCsv(
      ['id', 'uid', 'platform', 'product_id', 'event_type', 'environment', 'country_code', 'gross_usd', 'net_usd', 'occurred_at'],
      revenueEvents.map((ev) => [
        ev.id,
        ev.uid ?? '',
        ev.platform,
        ev.product_id,
        ev.event_type,
        ev.environment,
        ev.country_code,
        ev.gross_amount_usd,
        ev.net_amount_usd,
        ev.occurred_at,
      ]),
    );
    downloadCsvFile(`inlove-revenue-ledger-${new Date().toISOString().slice(0, 10)}.csv`, csv);
  }

  return (
    <div className="space-y-6">
      {/* 1. Online Couples Management */}
      <section className="rounded-2xl border border-pink-200 bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-bold text-[#1F0416]">Quản lý Cặp đôi Ghép đôi Online ({couples.length})</h2>
            <p className="text-xs text-[#4A1934]">Theo dõi trạng thái ghép đôi và hỗ trợ ngắt kết nối nếu user đổi tài khoản.</p>
          </div>
          <div className="flex flex-wrap items-center gap-2 text-xs">
            <input
              value={disconnectReason}
              onChange={(e) => setDisconnectReason(e.target.value)}
              placeholder="Lý do hỗ trợ ngắt..."
              className="rounded-xl border border-pink-200 px-3 py-1.5"
            />
            <select value={coupleFilter} onChange={(e) => setCoupleFilter(e.target.value)} className="rounded-xl border border-pink-200 px-3 py-1.5">
              <option value="ALL">Mọi trạng thái</option>
              <option value="ACTIVE">ACTIVE</option>
              <option value="PENDING_BREAKUP">PENDING_BREAKUP</option>
              <option value="TERMINATED">TERMINATED</option>
            </select>
          </div>
        </div>

        <div className="mt-4 overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-pink-100 text-[#4A1934]">
                <th className="py-2">Cặp đôi</th>
                <th>Ngày bắt đầu</th>
                <th>Trạng thái</th>
                <th>Sync v.</th>
                <th>Thao tác</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-pink-50">
              {visibleCouples.length === 0 ? (
                <tr>
                  <td colSpan={5} className="py-4 text-center text-[#4A1934]">Chưa có dữ liệu ghép đôi.</td>
                </tr>
              ) : (
                visibleCouples.map((c) => (
                  <tr key={c.id}>
                    <td className="py-2.5 pr-3">
                      <div className="font-semibold text-[#1F0416]">
                        {c.partner1.email || c.user1_uid} ↔ {c.partner2.email || c.user2_uid}
                      </div>
                      <div className="font-mono text-[11px] text-[#4A1934]">ID: {c.id}</div>
                    </td>
                    <td className="pr-3">{c.start_date ?? 'N/A'}</td>
                    <td className="pr-3">
                      <span className={`rounded px-2 py-0.5 font-semibold ${c.status === 'ACTIVE' ? 'bg-emerald-100 text-emerald-800' : 'bg-pink-100 text-[#4A1934]'}`}>
                        {c.status}
                      </span>
                    </td>
                    <td className="pr-3">v{c.sync_version}</td>
                    <td>
                      {c.status === 'ACTIVE' && (
                        <button
                          disabled={busy}
                          onClick={() => disconnectCouple(c.id)}
                          className="rounded-lg border border-red-200 px-2.5 py-1 font-semibold text-red-700 hover:bg-red-50"
                        >
                          Ngắt kết đôi
                        </button>
                      )}
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </section>

      {/* 2. Revenue Ledger & Manual Adjustments */}
      <section className="space-y-4 rounded-2xl border border-pink-200 bg-white p-5">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 className="text-base font-bold text-[#1F0416]">Sổ Kế Toán Doanh Thu (IAP &amp; Hoàn tiền)</h2>
            <p className="text-xs text-[#4A1934]">Theo dõi từng giao dịch Production, hoàn tiền (refund) và đối soát thủ công.</p>
          </div>
          <button
            onClick={exportRevenueCsv}
            className="rounded-xl border border-pink-300 px-3.5 py-1.5 text-xs font-semibold text-[#C2185B] hover:bg-pink-50"
          >
            Xuất CSV Sổ Doanh Thu
          </button>
        </div>

        <form onSubmit={addRevenueEntry} className="grid gap-2.5 rounded-xl border border-pink-100 bg-pink-50/40 p-3.5 text-xs sm:grid-cols-4">
          <input value={revForm.uid} onChange={(e) => setRevForm({ ...revForm, uid: e.target.value })} placeholder="UID user (tùy chọn)" className="rounded-lg border border-pink-200 bg-white px-2.5 py-1.5" />
          <select value={revForm.platform} onChange={(e) => setRevForm({ ...revForm, platform: e.target.value as 'google' | 'apple' | 'manual' })} className="rounded-lg border border-pink-200 bg-white px-2.5 py-1.5">
            <option value="google">Google Play</option>
            <option value="apple">App Store</option>
            <option value="manual">Manual</option>
          </select>
          <select value={revForm.productId} onChange={(e) => setRevForm({ ...revForm, productId: e.target.value as 'vip_monthly' | 'vip_yearly' | 'vip_lifetime' })} className="rounded-lg border border-pink-200 bg-white px-2.5 py-1.5">
            <option value="vip_monthly">vip_monthly</option>
            <option value="vip_yearly">vip_yearly</option>
            <option value="vip_lifetime">vip_lifetime</option>
          </select>
          <select value={revForm.eventType} onChange={(e) => setRevForm({ ...revForm, eventType: e.target.value as 'purchase' | 'renewal' | 'refund' | 'manual_comp' })} className="rounded-lg border border-pink-200 bg-white px-2.5 py-1.5">
            <option value="purchase">purchase</option>
            <option value="renewal">renewal</option>
            <option value="refund">refund</option>
            <option value="manual_comp">manual_comp</option>
          </select>
          <input value={revForm.countryCode} onChange={(e) => setRevForm({ ...revForm, countryCode: e.target.value.toUpperCase() })} placeholder="Country (VN/US)" className="rounded-lg border border-pink-200 bg-white px-2.5 py-1.5" />
          <input type="number" step="0.01" min={0} value={revForm.grossAmountUsd} onChange={(e) => setRevForm({ ...revForm, grossAmountUsd: Number(e.target.value) })} placeholder="Gross USD" className="rounded-lg border border-pink-200 bg-white px-2.5 py-1.5" />
          <input type="number" step="0.01" min={0} value={revForm.netAmountUsd} onChange={(e) => setRevForm({ ...revForm, netAmountUsd: Number(e.target.value) })} placeholder="Net USD" className="rounded-lg border border-pink-200 bg-white px-2.5 py-1.5" />
          <button type="submit" disabled={busy} className="rounded-lg bg-[#C2185B] px-3 py-1.5 font-semibold text-white">
            Ghi nhận Doanh thu / Refund
          </button>
        </form>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-pink-100 text-[#4A1934]">
                <th className="py-2">Thời gian</th>
                <th>Loại</th>
                <th>Platform · SKU</th>
                <th>Quốc gia</th>
                <th>Gross / Net</th>
                <th>UID</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-pink-50">
              {revenueEvents.length === 0 ? (
                <tr>
                  <td colSpan={6} className="py-4 text-center text-[#4A1934]">Chưa có sự kiện doanh thu nào.</td>
                </tr>
              ) : (
                revenueEvents.map((ev) => (
                  <tr key={ev.id}>
                    <td className="py-2 pr-3">{new Date(ev.occurred_at).toLocaleString()}</td>
                    <td className="pr-3">
                      <span className={`rounded px-2 py-0.5 font-semibold ${ev.event_type === 'refund' ? 'bg-red-100 text-red-700' : 'bg-emerald-100 text-emerald-800'}`}>
                        {ev.event_type}
                      </span>
                    </td>
                    <td className="pr-3">{ev.platform} · <span className="font-mono">{ev.product_id}</span></td>
                    <td className="pr-3">{ev.country_code}</td>
                    <td className="pr-3 font-semibold">${Number(ev.gross_amount_usd).toFixed(2)} / ${Number(ev.net_amount_usd).toFixed(2)}</td>
                    <td className="font-mono text-[11px] text-[#4A1934]">{ev.uid ?? '(anonymized)'}</td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>
      </section>
    </div>
  );
}
