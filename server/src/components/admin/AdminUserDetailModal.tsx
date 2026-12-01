'use client';

import { useState } from 'react';
import type { AdminFetch, AdminUserDetail } from './adminTypes';

export function AdminUserDetailModal({
  detail,
  apiFetch,
  onClose,
  onRefreshUser,
  onDeleted,
  onNotify,
}: {
  detail: AdminUserDetail;
  apiFetch: AdminFetch;
  onClose: () => void;
  onRefreshUser: (uid: string) => Promise<void>;
  onDeleted: () => Promise<void>;
  onNotify: (msg: string, isError?: boolean) => void;
}) {
  const u = detail.user;
  const [sku, setSku] = useState<'vip_monthly' | 'vip_yearly' | 'vip_lifetime'>(
    (u.plan_override_sku as 'vip_monthly' | 'vip_yearly' | 'vip_lifetime') || 'vip_lifetime',
  );
  const [durationDays, setDurationDays] = useState<string>('30');
  const [reason, setReason] = useState('Admin support update');
  const [recordComp, setRecordComp] = useState(false);
  const [rebindKey, setRebindKey] = useState(detail.purchases[0]?.purchase_key ?? '');
  const [rebindTargetUid, setRebindTargetUid] = useState('');
  const [confirmDeleteUid, setConfirmDeleteUid] = useState('');
  const [busy, setBusy] = useState(false);

  async function runPatch(body: Record<string, unknown>, okMsg: string) {
    setBusy(true);
    try {
      await apiFetch(`/api/admin/users/${u.uid}`, {
        method: 'PATCH',
        body: JSON.stringify(body),
      });
      onNotify(okMsg);
      await onRefreshUser(u.uid);
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Thao tác thất bại', true);
    } finally {
      setBusy(false);
    }
  }

  async function handleHardDelete() {
    if (confirmDeleteUid.trim() !== u.uid) {
      onNotify('Vui lòng nhập chính xác UID để xác nhận xóa vĩnh viễn.', true);
      return;
    }
    setBusy(true);
    try {
      await apiFetch(`/api/admin/users/${u.uid}`, {
        method: 'DELETE',
        body: JSON.stringify({ confirmUid: confirmDeleteUid.trim(), reason: reason.trim() || 'Admin delete' }),
      });
      onNotify(`Đã xóa vĩnh viễn tài khoản ${u.email || u.uid}.`);
      await onDeleted();
    } catch (err) {
      onNotify(err instanceof Error ? err.message : 'Xóa user thất bại', true);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/40 p-4">
      <div className="max-h-[90vh] w-full max-w-3xl overflow-y-auto rounded-3xl border border-pink-200 bg-white p-6 shadow-xl">
        <div className="flex items-start justify-between gap-4 border-b border-pink-100 pb-4">
          <div>
            <div className="flex flex-wrap items-center gap-2">
              <h3 className="text-lg font-bold text-[#1F0416]">{u.display_name || u.email || u.uid}</h3>
              {u.is_test_user && <span className="rounded-full bg-purple-100 px-2.5 py-0.5 text-[11px] font-bold text-purple-800">QA TESTER (FULL)</span>}
              {detail.entitlement?.is_vip && <span className="rounded-full bg-emerald-100 px-2.5 py-0.5 text-[11px] font-bold text-emerald-800">VIP: {detail.entitlement.active_product_id}</span>}
              {u.is_banned && <span className="rounded-full bg-red-100 px-2.5 py-0.5 text-[11px] font-bold text-red-700">ĐANG BỊ CHẶN</span>}
            </div>
            <p className="mt-1 font-mono text-xs text-[#4A1934]">{u.email || '(Chưa có email)'} · UID: {u.uid}</p>
            <p className="text-xs text-[#4A1934]">
              Quốc gia: <strong>{u.country_code}</strong> · Múi giờ: {u.iana_timezone} · Ngôn ngữ: {u.locale} · Thiết bị: {detail.devices.length}
            </p>
          </div>
          <button onClick={onClose} className="rounded-xl border border-pink-200 px-3 py-1.5 text-xs font-semibold text-[#4A1934]">
            Đóng
          </button>
        </div>

        <div className="mt-5 grid gap-5 md:grid-cols-2">
          {/* 1. Plan Upgrade & QA Tester Mode */}
          <section className="space-y-3 rounded-2xl border border-pink-100 bg-pink-50/40 p-4 text-xs">
            <h4 className="text-sm font-bold text-[#1F0416]">1. Nâng gói VIP &amp; Chế độ User Test</h4>
            <div className="grid grid-cols-2 gap-2">
              <select value={sku} onChange={(e) => setSku(e.target.value as 'vip_monthly' | 'vip_yearly' | 'vip_lifetime')} className="rounded-xl border border-pink-200 bg-white px-2.5 py-2">
                <option value="vip_monthly">vip_monthly (Tháng)</option>
                <option value="vip_yearly">vip_yearly (Năm)</option>
                <option value="vip_lifetime">vip_lifetime (Trọn đời)</option>
              </select>
              <select value={durationDays} onChange={(e) => setDurationDays(e.target.value)} className="rounded-xl border border-pink-200 bg-white px-2.5 py-2" disabled={sku === 'vip_lifetime'}>
                <option value="7">7 ngày</option>
                <option value="30">30 ngày</option>
                <option value="365">365 ngày</option>
                <option value="">Không giới hạn</option>
              </select>
            </div>
            <input value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Lý do nâng/hạ gói" className="w-full rounded-xl border border-pink-200 bg-white px-3 py-2" />
            <label className="flex items-center gap-2 text-[#4A1934]">
              <input type="checkbox" checked={recordComp} onChange={(e) => setRecordComp(e.target.checked)} />
              <span>Ghi nhận lượt cấp thủ công vào sổ kế toán</span>
            </label>
            <div className="flex flex-wrap gap-2">
              <button
                disabled={busy}
                onClick={() =>
                  runPatch(
                    {
                      action: 'grant_plan',
                      sku,
                      durationDays: sku === 'vip_lifetime' || !durationDays ? null : Number(durationDays),
                      recordManualComp: recordComp,
                      reason,
                    },
                    `Đã nâng gói ${sku} cho user!`,
                  )
                }
                className="rounded-xl bg-[#C2185B] px-3 py-2 font-semibold text-white"
              >
                Nâng / Cấp gói ngay
              </button>
              <button
                disabled={busy}
                onClick={() => runPatch({ action: 'clear_plan_override', reason }, 'Đã gỡ gói cấp thủ công.')}
                className="rounded-xl border border-pink-200 bg-white px-3 py-2 font-semibold"
              >
                Gỡ gói thủ công
              </button>
              <button
                disabled={busy}
                onClick={() =>
                  runPatch(
                    { action: 'set_tester', isTestUser: !u.is_test_user, reason },
                    u.is_test_user ? 'Đã tắt chế độ User Test.' : 'Đã bật Full Tính Năng User Test!',
                  )
                }
                className="rounded-xl bg-purple-700 px-3 py-2 font-semibold text-white"
              >
                {u.is_test_user ? 'Tắt QA Tester' : 'Bật QA Tester Full'}
              </button>
            </div>
          </section>

          {/* 2. Per-User Ads Control & Security */}
          <section className="space-y-3 rounded-2xl border border-pink-100 bg-pink-50/40 p-4 text-xs">
            <h4 className="text-sm font-bold text-[#1F0416]">2. Điều khiển Ads &amp; Bảo mật Firebase</h4>
            <p className="text-[#4A1934]">Chế độ Ads riêng của user (hiện tại: <strong>{u.ads_override}</strong>)</p>
            <div className="flex flex-wrap gap-1.5">
              {(
                [
                  ['default', 'Mặc định'],
                  ['force_show', 'Ép hiện Ads (Test)'],
                  ['force_hide', 'Ẩn Ads hoàn toàn'],
                ] as const
              ).map(([mode, label]) => (
                <button
                  key={mode}
                  disabled={busy}
                  onClick={() => runPatch({ action: 'set_ads_override', adsOverride: mode, reason: `Ads override -> ${mode}` }, `Đã đặt Ads: ${label}`)}
                  className={`rounded-xl px-2.5 py-1.5 font-semibold ${
                    u.ads_override === mode ? 'bg-[#4A1934] text-white' : 'border border-pink-200 bg-white text-[#4A1934]'
                  }`}
                >
                  {label}
                </button>
              ))}
            </div>

            <div className="flex flex-wrap gap-2 border-t border-pink-100 pt-3">
              <button
                disabled={busy}
                onClick={() => runPatch({ action: 'revoke_tokens', reason }, 'Đã thu hồi toàn bộ phiên đăng nhập Firebase.')}
                className="rounded-xl border border-pink-200 bg-white px-3 py-1.5 font-semibold"
              >
                Đăng xuất mọi thiết bị
              </button>
              <button
                disabled={busy}
                onClick={() => runPatch({ action: u.is_banned ? 'unban' : 'ban', reason }, u.is_banned ? 'Đã mở khóa tài khoản.' : 'Đã block tài khoản & vô hiệu hóa Firebase.')}
                className={`rounded-xl px-3 py-1.5 font-semibold text-white ${u.is_banned ? 'bg-emerald-600' : 'bg-amber-600'}`}
              >
                {u.is_banned ? 'Mở Block User' : 'Block User'}
              </button>
              <button
                disabled={busy}
                onClick={() =>
                  runPatch(
                    { action: detail.entitlement?.revoked_by_admin ? 'restore_vip' : 'revoke_vip', reason },
                    detail.entitlement?.revoked_by_admin ? 'Đã khôi phục quyền VIP.' : 'Đã khóa quyền VIP của user.',
                  )
                }
                className="rounded-xl border border-red-200 bg-white px-3 py-1.5 font-semibold text-red-700"
              >
                {detail.entitlement?.revoked_by_admin ? 'Mở lại VIP' : 'Thu hồi VIP'}
              </button>
            </div>
          </section>
        </div>

        {/* Devices, Couple & Purchases */}
        <div className="mt-5 grid gap-4 md:grid-cols-2 text-xs">
          <div className="rounded-2xl border border-pink-100 p-4">
            <h4 className="font-bold text-[#1F0416]">Thiết bị &amp; Ghép đôi</h4>
            <p className="mt-1 text-[#4A1934]">
              Firebase Auth: {detail.firebaseAuth ? (detail.firebaseAuth.disabled ? 'Disabled' : 'Active') : 'Chưa đồng bộ'} ·
              Ghép đôi: {detail.couple ? `${detail.couple.status} (${detail.couple.start_date ?? 'N/A'})` : 'Độc thân'}
            </p>
            <ul className="mt-2 space-y-1 text-[11px] text-[#4A1934]">
              {detail.devices.map((d) => (
                <li key={d.id} className="rounded bg-pink-50/50 px-2 py-1">
                  {d.platform.toUpperCase()} · v{d.app_version} · {d.country_code} · {d.iana_timezone}
                </li>
              ))}
            </ul>
          </div>

          <div className="rounded-2xl border border-pink-100 p-4">
            <h4 className="font-bold text-[#1F0416]">Giao dịch Store ({detail.purchases.length}) &amp; Chuyển giao dịch</h4>
            <ul className="mt-1 space-y-1 text-[11px] text-[#4A1934]">
              {detail.purchases.map((p) => (
                <li key={p.purchase_key} className="rounded bg-pink-50/50 px-2 py-1">
                  {p.platform} · {p.product_id} · {p.status} · restore: {p.restore_count}
                </li>
              ))}
            </ul>
            {detail.purchases.length > 0 && (
              <div className="mt-2 flex gap-1.5">
                <input value={rebindTargetUid} onChange={(e) => setRebindTargetUid(e.target.value)} placeholder="UID đích để chuyển gói" className="flex-1 rounded-lg border border-pink-200 px-2 py-1" />
                <button
                  disabled={busy || !rebindTargetUid.trim()}
                  onClick={() => runPatch({ action: 'rebind_purchase', purchaseKey: rebindKey, targetUid: rebindTargetUid.trim(), reason }, 'Đã chuyển giao dịch sang UID mới.')}
                  className="rounded-lg bg-[#4A1934] px-2.5 py-1 font-semibold text-white"
                >
                  Rebind
                </button>
              </div>
            )}
          </div>
        </div>

        {/* Hard Delete Zone */}
        <section className="mt-5 rounded-2xl border border-red-200 bg-red-50/60 p-4 text-xs">
          <h4 className="font-bold text-red-800">Vùng nguy hiểm: Xóa vĩnh viễn User (Supabase + Firebase Auth)</h4>
          <p className="mt-1 text-red-700">
            Xóa toàn bộ thiết bị, liên kết cặp đôi, token thông báo và tài khoản Firebase. Dữ liệu doanh thu kế toán được giữ ẩn danh.
          </p>
          <div className="mt-3 flex flex-wrap gap-2">
            <input
              value={confirmDeleteUid}
              onChange={(e) => setConfirmDeleteUid(e.target.value)}
              placeholder={`Nhập chính xác UID: ${u.uid}`}
              className="flex-1 rounded-xl border border-red-200 bg-white px-3 py-2 font-mono"
            />
            <button
              disabled={busy || confirmDeleteUid.trim() !== u.uid}
              onClick={handleHardDelete}
              className="rounded-xl bg-red-600 px-4 py-2 font-semibold text-white disabled:opacity-50"
            >
              Xóa vĩnh viễn User
            </button>
          </div>
        </section>
      </div>
    </div>
  );
}
