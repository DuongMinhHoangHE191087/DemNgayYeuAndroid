'use client';

import { useState } from 'react';
import type { AdminFetch, GiftItem, HolidayItem, NotificationTemplateItem } from './adminTypes';

export function HolidaysTab({
  holidays,
  apiFetch,
  onReload,
}: {
  holidays: HolidayItem[];
  apiFetch: AdminFetch;
  onReload: () => Promise<void>;
}) {
  const [form, setForm] = useState({
    code: '',
    title_vi: '',
    title_en: '',
    month: 2,
    day: 14,
    countries: 'GLOBAL',
  });

  async function addHoliday(e: React.FormEvent) {
    e.preventDefault();
    await apiFetch('/api/admin/holidays', {
      method: 'POST',
      body: JSON.stringify({
        ...form,
        month: Number(form.month),
        day: Number(form.day),
        countries: form.countries.split(',').map((s) => s.trim().toUpperCase()).filter(Boolean),
      }),
    });
    setForm({ code: '', title_vi: '', title_en: '', month: 2, day: 14, countries: 'GLOBAL' });
    await onReload();
  }

  async function remove(id: string) {
    await apiFetch(`/api/admin/holidays?id=${encodeURIComponent(id)}`, { method: 'DELETE' });
    await onReload();
  }

  return (
    <div className="space-y-5">
      <form onSubmit={addHoliday} className="grid gap-3 rounded-2xl border border-pink-200 bg-white p-5 sm:grid-cols-3">
        <input required value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} placeholder="Code (e.g. anniversary_special)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={form.title_vi} onChange={(e) => setForm({ ...form, title_vi: e.target.value })} placeholder="Tiêu đề VI" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={form.title_en} onChange={(e) => setForm({ ...form, title_en: e.target.value })} placeholder="Title EN" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input type="number" min={1} max={12} value={form.month} onChange={(e) => setForm({ ...form, month: Number(e.target.value) })} placeholder="Month" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input type="number" min={1} max={31} value={form.day} onChange={(e) => setForm({ ...form, day: Number(e.target.value) })} placeholder="Day" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input value={form.countries} onChange={(e) => setForm({ ...form, countries: e.target.value })} placeholder="Countries (VN,US,GLOBAL)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <button type="submit" className="rounded-xl bg-[#C2185B] px-4 py-2 text-xs font-semibold text-white sm:col-span-3">
          Add / Update Anniversary Holiday (Auto-syncs to Apps)
        </button>
      </form>

      <div className="space-y-2 rounded-2xl border border-pink-200 bg-white p-5 text-xs">
        {holidays.map((h) => (
          <div key={h.id} className="flex items-center justify-between border-b border-pink-50 py-2">
            <div>
              <strong>{h.title_vi}</strong> / {h.title_en} — {h.day}/{h.month} ({h.countries.join(', ')})
            </div>
            <button onClick={() => remove(h.id)} className="text-red-600 hover:underline">Delete</button>
          </div>
        ))}
      </div>
    </div>
  );
}

export function GiftsTab({
  gifts,
  apiFetch,
  onReload,
}: {
  gifts: GiftItem[];
  apiFetch: AdminFetch;
  onReload: () => Promise<void>;
}) {
  const [form, setForm] = useState({
    title_vi: '',
    title_en: '',
    subtitle_vi: '',
    subtitle_en: '',
    markets: 'VN,GLOBAL',
    budget_tier: 'MID_300K_800K',
    estimated_price_vnd: 500000,
    estimated_price_usd: 25,
  });

  async function addGift(e: React.FormEvent) {
    e.preventDefault();
    await apiFetch('/api/admin/gifts', {
      method: 'POST',
      body: JSON.stringify({
        ...form,
        markets: form.markets.split(',').map((s) => s.trim().toUpperCase()).filter(Boolean),
        estimated_price_vnd: Number(form.estimated_price_vnd),
        estimated_price_usd: Number(form.estimated_price_usd),
      }),
    });
    setForm({ ...form, title_vi: '', title_en: '', subtitle_vi: '', subtitle_en: '' });
    await onReload();
  }

  async function remove(id: string) {
    await apiFetch(`/api/admin/gifts?id=${encodeURIComponent(id)}`, { method: 'DELETE' });
    await onReload();
  }

  return (
    <div className="space-y-5">
      <form onSubmit={addGift} className="grid gap-3 rounded-2xl border border-pink-200 bg-white p-5 sm:grid-cols-2">
        <input required value={form.title_vi} onChange={(e) => setForm({ ...form, title_vi: e.target.value })} placeholder="Tên quà (VI)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={form.title_en} onChange={(e) => setForm({ ...form, title_en: e.target.value })} placeholder="Gift Title (EN)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input value={form.subtitle_vi} onChange={(e) => setForm({ ...form, subtitle_vi: e.target.value })} placeholder="Mô tả ngắn (VI)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input value={form.subtitle_en} onChange={(e) => setForm({ ...form, subtitle_en: e.target.value })} placeholder="Subtitle (EN)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input value={form.markets} onChange={(e) => setForm({ ...form, markets: e.target.value })} placeholder="Markets (VN,US,GLOBAL)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <select value={form.budget_tier} onChange={(e) => setForm({ ...form, budget_tier: e.target.value })} className="rounded-xl border border-pink-200 px-3 py-2 text-xs">
          <option value="UNDER_300K">UNDER_300K</option>
          <option value="MID_300K_800K">MID_300K_800K</option>
          <option value="PREMIUM_800K_2M">PREMIUM_800K_2M</option>
          <option value="LUXURY_2M_PLUS">LUXURY_2M_PLUS</option>
        </select>
        <button type="submit" className="rounded-xl bg-[#C2185B] px-4 py-2 text-xs font-semibold text-white sm:col-span-2">
          Save Gift Suggestion (Auto-syncs to Catalog)
        </button>
      </form>

      <div className="space-y-2 rounded-2xl border border-pink-200 bg-white p-5 text-xs">
        {gifts.map((g) => (
          <div key={g.id} className="flex items-center justify-between border-b border-pink-50 py-2">
            <div>
              <strong>{g.title_vi}</strong> / {g.title_en} · {g.budget_tier} ({g.markets.join(', ')})
            </div>
            <button onClick={() => remove(g.id)} className="text-red-600 hover:underline">Delete</button>
          </div>
        ))}
      </div>
    </div>
  );
}

export function NotificationsTab({
  templates,
  apiFetch,
  onReload,
  onNotify,
}: {
  templates: NotificationTemplateItem[];
  apiFetch: AdminFetch;
  onReload: () => Promise<void>;
  onNotify?: (msg: string, isError?: boolean) => void;
}) {
  const [pushForm, setPushForm] = useState({
    countryCode: 'ALL',
    titleVi: '',
    bodyVi: '',
    titleEn: '',
    bodyEn: '',
  });
  const [tplForm, setTplForm] = useState({
    category: 'daily_spark',
    countries: 'GLOBAL',
    title_vi: '',
    body_vi: '',
    title_en: '',
    body_en: '',
  });

  async function sendManualPush(e: React.FormEvent) {
    e.preventDefault();
    try {
      const res = await apiFetch<{ sent: number; failed: number }>('/api/admin/notifications/send', {
        method: 'POST',
        body: JSON.stringify(pushForm),
      });
      onNotify?.(`Đã gửi Push: ${res.sent} thành công, ${res.failed} thất bại.`);
    } catch (err) {
      onNotify?.(err instanceof Error ? err.message : 'Gửi Push thất bại', true);
    }
  }

  async function saveTemplate(e: React.FormEvent) {
    e.preventDefault();
    await apiFetch('/api/admin/notifications', {
      method: 'POST',
      body: JSON.stringify({
        ...tplForm,
        countries: tplForm.countries.split(',').map((s) => s.trim().toUpperCase()).filter(Boolean),
      }),
    });
    setTplForm({ ...tplForm, title_vi: '', body_vi: '', title_en: '', body_en: '' });
    await onReload();
  }

  return (
    <div className="space-y-6">
      <form onSubmit={sendManualPush} className="grid gap-3 rounded-2xl border border-pink-200 bg-white p-5 sm:grid-cols-2">
        <h3 className="text-sm font-bold text-[#1F0416] sm:col-span-2">Instant Broadcast by Country</h3>
        <input value={pushForm.countryCode} onChange={(e) => setPushForm({ ...pushForm, countryCode: e.target.value })} placeholder="Country (ALL, VN, US)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs sm:col-span-2" />
        <input required value={pushForm.titleVi} onChange={(e) => setPushForm({ ...pushForm, titleVi: e.target.value })} placeholder="Title VI" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={pushForm.titleEn} onChange={(e) => setPushForm({ ...pushForm, titleEn: e.target.value })} placeholder="Title EN" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={pushForm.bodyVi} onChange={(e) => setPushForm({ ...pushForm, bodyVi: e.target.value })} placeholder="Body VI" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={pushForm.bodyEn} onChange={(e) => setPushForm({ ...pushForm, bodyEn: e.target.value })} placeholder="Body EN" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <button type="submit" className="rounded-xl bg-[#C2185B] px-4 py-2 text-xs font-semibold text-white sm:col-span-2">Send Push Notification Now</button>
      </form>

      <form onSubmit={saveTemplate} className="grid gap-3 rounded-2xl border border-pink-200 bg-white p-5 sm:grid-cols-2">
        <h3 className="text-sm font-bold text-[#1F0416] sm:col-span-2">Duolingo Daily &amp; Holiday Templates</h3>
        <select value={tplForm.category} onChange={(e) => setTplForm({ ...tplForm, category: e.target.value })} className="rounded-xl border border-pink-200 px-3 py-2 text-xs">
          <option value="daily_spark">daily_spark</option>
          <option value="holiday">holiday</option>
          <option value="countdown">countdown</option>
          <option value="milestone">milestone</option>
          <option value="reengage_3d">reengage_3d</option>
          <option value="reengage_7d">reengage_7d</option>
        </select>
        <input value={tplForm.countries} onChange={(e) => setTplForm({ ...tplForm, countries: e.target.value })} placeholder="Countries (GLOBAL, VN)" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={tplForm.title_vi} onChange={(e) => setTplForm({ ...tplForm, title_vi: e.target.value })} placeholder="Title VI (supports {{days}}, {{holiday}})" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={tplForm.title_en} onChange={(e) => setTplForm({ ...tplForm, title_en: e.target.value })} placeholder="Title EN" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={tplForm.body_vi} onChange={(e) => setTplForm({ ...tplForm, body_vi: e.target.value })} placeholder="Body VI" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <input required value={tplForm.body_en} onChange={(e) => setTplForm({ ...tplForm, body_en: e.target.value })} placeholder="Body EN" className="rounded-xl border border-pink-200 px-3 py-2 text-xs" />
        <button type="submit" className="rounded-xl bg-[#4A1934] px-4 py-2 text-xs font-semibold text-white sm:col-span-2">Add Template</button>
      </form>

      <div className="space-y-2 rounded-2xl border border-pink-200 bg-white p-5 text-xs">
        {templates.map((t) => (
          <div key={t.id} className="border-b border-pink-50 py-2">
            <span className="rounded bg-pink-100 px-1.5 py-0.5 font-semibold text-[#C2185B]">{t.category}</span>{' '}
            <strong>{t.title_vi}</strong> / {t.title_en} ({t.countries.join(', ')})
          </div>
        ))}
      </div>
    </div>
  );
}
