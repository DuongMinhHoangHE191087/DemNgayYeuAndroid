'use client';

import { useState } from 'react';
import { buildSafeCsv } from '@/lib/csvExport';
import { AdminUserDetailModal } from './AdminUserDetailModal';
import type { AdminFetch, AdminUserDetail, AdminUserRow } from './adminTypes';

export function AdminUsersTab({
  users,
  apiFetch,
  onReloadUsers,
  onNotify,
}: {
  users: AdminUserRow[];
  apiFetch: AdminFetch;
  onReloadUsers: (params?: { q?: string; filter?: string; country?: string }) => Promise<void>;
  onNotify: (msg: string, isError?: boolean) => void;
}) {
  const [q, setQ] = useState('');
  const [filter, setFilter] = useState('all');
  const [country, setCountry] = useState('ALL');
  const [selectedDetail, setSelectedDetail] = useState<AdminUserDetail | null>(null);
  const [showCreateTester, setShowCreateTester] = useState(false);
  const [testerForm, setTesterForm] = useState({
    email: '',
    password: '',
    displayName: 'InLove QA Tester',
    countryCode: 'VN',
    locale: 'vi' as 'vi' | 'en',
    grantFullPro: true,
    adsOverride: 'force_hide' as 'default' | 'force_show' | 'force_hide',
    testNotes: 'QA full feature tester',
  });
  const [creating, setCreating] = useState(false);

  async function applySearch(nextFilter = filter, nextCountry = country) {
    await onReloadUsers({ q, filter: nextFilter, country: nextCountry });
  }

  async function openInspector(uid: string) {
    try {
      const detail = await apiFetch<AdminUserDetail>(`/api/admin/users/${uid}`);
      setSelectedDetail(detail);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Không tải được chi tiết user', true);
    }
  }

  async function createTestUser(e: React.FormEvent) {
    e.preventDefault();
    setCreating(true);
    try {
      const res = await apiFetch<{ uid: string; email: string }>('/api/admin/users', {
        method: 'POST',
        body: JSON.stringify(testerForm),
      });
      onNotify(`Đã tạo tài khoản User Test Full Tính Năng: ${res.email}`);
      setShowCreateTester(false);
      setTesterForm({ ...testerForm, email: '', password: '' });
      await applySearch('tester', 'ALL');
      setFilter('tester');
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Tạo user test thất bại', true);
    } finally {
      setCreating(false);
    }
  }

  const countries = Array.from(new Set(users.map((u) => u.country_code).filter(Boolean))).sort();

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3 rounded-2xl border border-pink-200 bg-white p-5">
        <div className="flex flex-wrap items-center gap-2">
          <input
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="Tìm email, UID hoặc tên..."
            className="w-64 rounded-xl border border-pink-200 px-3.5 py-2 text-xs"
          />
          <select
            value={country}
            onChange={(e) => {
              setCountry(e.target.value);
              void applySearch(filter, e.target.value);
            }}
            className="rounded-xl border border-pink-200 px-3 py-2 text-xs"
          >
            <option value="ALL">Mọi quốc gia</option>
            {countries.map((c) => (
              <option key={c} value={c}>{c}</option>
            ))}
          </select>
          <button
            onClick={() => applySearch(filter, country)}
            className="rounded-xl bg-[#C2185B] px-4 py-2 text-xs font-semibold text-white"
          >
            Tìm kiếm
          </button>
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={() => {
              const csv = buildSafeCsv(
                ['uid', 'email', 'display_name', 'country_code', 'iana_timezone', 'locale', 'is_vip', 'active_product_id', 'is_test_user', 'is_banned', 'ads_override', 'platforms', 'last_active_at'],
                users.map((u) => [
                  u.uid,
                  u.email ?? '',
                  u.display_name,
                  u.country_code,
                  u.iana_timezone,
                  u.locale,
                  Boolean(u.entitlement?.is_vip),
                  u.entitlement?.active_product_id ?? '',
                  u.is_test_user,
                  u.is_banned,
                  u.ads_override,
                  u.platforms.join('|'),
                  u.last_active_at,
                ]),
              );
              const blob = new Blob([csv], { type: 'text/csv;charset=utf-8;' });
              const url = URL.createObjectURL(blob);
              const a = document.createElement('a');
              a.href = url;
              a.download = `inlove-users-${new Date().toISOString().slice(0, 10)}.csv`;
              a.click();
              URL.revokeObjectURL(url);
            }}
            className="rounded-xl border border-pink-300 px-3.5 py-2 text-xs font-semibold text-[#C2185B] hover:bg-pink-50"
          >
            Xuất CSV User
          </button>
          <button
            onClick={() => setShowCreateTester(!showCreateTester)}
            className="rounded-xl bg-purple-700 px-4 py-2 text-xs font-semibold text-white"
          >
            + Tạo User Test Full Tính Năng
          </button>
        </div>
      </div>

      {showCreateTester && (
        <form onSubmit={createTestUser} className="grid gap-3 rounded-2xl border border-purple-200 bg-white p-5 text-xs sm:grid-cols-3">
          <h3 className="text-sm font-bold text-[#1F0416] sm:col-span-3">Tạo Tài khoản QA Test (Firebase Auth + Full Pro)</h3>
          <input type="email" required value={testerForm.email} onChange={(e) => setTesterForm({ ...testerForm, email: e.target.value })} placeholder="Email tester (vd: qa1@inlove.app)" className="rounded-xl border border-pink-200 px-3 py-2" />
          <input type="password" required minLength={6} value={testerForm.password} onChange={(e) => setTesterForm({ ...testerForm, password: e.target.value })} placeholder="Mật khẩu (>= 6 ký tự)" className="rounded-xl border border-pink-200 px-3 py-2" />
          <input value={testerForm.displayName} onChange={(e) => setTesterForm({ ...testerForm, displayName: e.target.value })} placeholder="Tên hiển thị" className="rounded-xl border border-pink-200 px-3 py-2" />
          <input value={testerForm.countryCode} onChange={(e) => setTesterForm({ ...testerForm, countryCode: e.target.value.toUpperCase() })} placeholder="Quốc gia (VN/US)" className="rounded-xl border border-pink-200 px-3 py-2" />
          <select value={testerForm.locale} onChange={(e) => setTesterForm({ ...testerForm, locale: e.target.value as 'vi' | 'en' })} className="rounded-xl border border-pink-200 px-3 py-2">
            <option value="vi">Tiếng Việt</option>
            <option value="en">English</option>
          </select>
          <select value={testerForm.adsOverride} onChange={(e) => setTesterForm({ ...testerForm, adsOverride: e.target.value as 'default' | 'force_show' | 'force_hide' })} className="rounded-xl border border-pink-200 px-3 py-2">
            <option value="force_hide">Ads: Ẩn hoàn toàn</option>
            <option value="force_show">Ads: Ép hiện để Test Ads</option>
            <option value="default">Ads: Mặc định theo gói</option>
          </select>
          <label className="flex items-center gap-2 sm:col-span-2">
            <input type="checkbox" checked={testerForm.grantFullPro} onChange={(e) => setTesterForm({ ...testerForm, grantFullPro: e.target.checked })} />
            <span>Mở full tính năng InLove Pro Lifetime ngay khi tạo</span>
          </label>
          <button type="submit" disabled={creating} className="rounded-xl bg-purple-700 px-4 py-2 font-semibold text-white">
            {creating ? 'Đang tạo...' : 'Tạo User Test'}
          </button>
        </form>
      )}

      {/* Filter Chips */}
      <div className="flex flex-wrap gap-2">
        {(
          [
            ['all', 'Tất cả'],
            ['vip', 'Đang có VIP'],
            ['tester', 'User Test (QA)'],
            ['free', 'Miễn phí'],
            ['banned', 'Bị Block'],
          ] as const
        ).map(([id, label]) => (
          <button
            key={id}
            onClick={() => {
              setFilter(id);
              void applySearch(id, country);
            }}
            className={`rounded-xl px-3.5 py-1.5 text-xs font-semibold ${
              filter === id ? 'bg-[#4A1934] text-white' : 'border border-pink-200 bg-white text-[#4A1934]'
            }`}
          >
            {label}
          </button>
        ))}
      </div>

      {/* Users Table */}
      <div className="overflow-x-auto rounded-2xl border border-pink-200 bg-white p-5">
        <table className="w-full text-left text-xs">
          <thead>
            <tr className="border-b border-pink-100 text-[#4A1934]">
              <th className="py-2">Người dùng</th>
              <th>Quốc gia &amp; Thiết bị</th>
              <th>Gói &amp; Trạng thái</th>
              <th>Ads Override</th>
              <th>Quản trị</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-pink-50">
            {users.map((u) => (
              <tr key={u.uid} className="hover:bg-pink-50/30">
                <td className="py-2.5 pr-3">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <span className="font-semibold text-[#1F0416]">{u.email || u.display_name || '(No email)'}</span>
                    {u.is_test_user && <span className="rounded bg-purple-100 px-1.5 py-0.5 text-[10px] font-bold text-purple-800">TESTER</span>}
                    {u.is_banned && <span className="rounded bg-red-100 px-1.5 py-0.5 text-[10px] font-bold text-red-700">BLOCKED</span>}
                  </div>
                  <div className="font-mono text-[11px] text-[#4A1934]">{u.uid}</div>
                </td>
                <td className="pr-3">
                  <div>{u.country_code} · {u.iana_timezone} ({u.locale})</div>
                  <div className="text-[11px] text-[#4A1934]">{u.platforms.join(', ') || 'Chưa đk thiết bị'}</div>
                </td>
                <td className="pr-3">
                  {u.entitlement?.is_vip ? (
                    <span className="rounded bg-emerald-100 px-2 py-0.5 font-semibold text-emerald-800">
                      {u.entitlement.active_product_id ?? 'VIP'}
                    </span>
                  ) : (
                    <span className="text-[#4A1934]">Free</span>
                  )}
                  {u.plan_override_sku && (
                    <div className="mt-0.5 text-[10px] text-[#C2185B]">Override: {u.plan_override_sku}</div>
                  )}
                </td>
                <td className="pr-3 font-mono text-[11px]">{u.ads_override}</td>
                <td className="py-2">
                  <button
                    onClick={() => openInspector(u.uid)}
                    className="rounded-xl bg-[#C2185B] px-3 py-1.5 font-semibold text-white hover:bg-[#9C1249]"
                  >
                    Chi tiết &amp; Xử lý
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {selectedDetail && (
        <AdminUserDetailModal
          detail={selectedDetail}
          apiFetch={apiFetch}
          onClose={() => setSelectedDetail(null)}
          onRefreshUser={async (uid) => {
            await openInspector(uid);
            await applySearch(filter, country);
          }}
          onDeleted={async () => {
            setSelectedDetail(null);
            await applySearch(filter, country);
          }}
          onNotify={onNotify}
        />
      )}
    </div>
  );
}
