'use client';

import { useCallback, useEffect, useState } from 'react';
import { AdminAnalyticsTab } from '@/components/admin/AdminAnalyticsTab';
import { AdminAuthPanel } from '@/components/admin/AdminAuthPanel';
import { GiftsTab, HolidaysTab, NotificationsTab } from '@/components/admin/AdminContentTabs';
import { AdminCouplesAndRevenueTab } from '@/components/admin/AdminCouplesAndRevenueTab';
import { AbuseMonitorTab, AdsConfigTab } from '@/components/admin/AdminOpsTabs';
import { AdminUsersTab } from '@/components/admin/AdminUsersTab';
import type {
  AbuseAlertRow,
  AdminCoupleRow,
  AdminUserRow,
  AnalyticsDashboardData,
  GiftItem,
  HolidayItem,
  NotificationTemplateItem,
  OverviewData,
  RevenueEventRow,
} from '@/components/admin/adminTypes';

type TabId = 'analytics' | 'users' | 'couples_revenue' | 'abuse' | 'ads' | 'holidays' | 'gifts' | 'notifications';

export default function AdminDashboardPage() {
  const [token, setToken] = useState<string | null>(null);
  const [tab, setTab] = useState<TabId>('analytics');
  const [days, setDays] = useState<number>(30);
  const [overview, setOverview] = useState<OverviewData | null>(null);
  const [analytics, setAnalytics] = useState<AnalyticsDashboardData | null>(null);
  const [alerts, setAlerts] = useState<AbuseAlertRow[]>([]);
  const [users, setUsers] = useState<AdminUserRow[]>([]);
  const [couples, setCouples] = useState<AdminCoupleRow[]>([]);
  const [revenueEvents, setRevenueEvents] = useState<RevenueEventRow[]>([]);
  const [holidays, setHolidays] = useState<HolidayItem[]>([]);
  const [gifts, setGifts] = useState<GiftItem[]>([]);
  const [templates, setTemplates] = useState<NotificationTemplateItem[]>([]);
  const [toast, setToast] = useState<{ text: string; isError: boolean } | null>(null);

  const notify = useCallback((text: string, isError = false) => {
    setToast({ text, isError });
  }, []);

  const apiFetch = useCallback(
    async <T,>(path: string, init?: RequestInit): Promise<T> => {
      const res = await fetch(path, {
        ...init,
        headers: {
          'content-type': 'application/json',
          authorization: `Bearer ${token ?? ''}`,
          ...(init?.headers ?? {}),
        },
      });
      const json = (await res.json()) as T & { message?: string };
      if (!res.ok) throw new Error(json.message ?? `HTTP ${res.status}`);
      return json;
    },
    [token],
  );

  const loadUsers = useCallback(
    async (params?: { q?: string; filter?: string; country?: string }) => {
      const sp = new URLSearchParams();
      if (params?.q) sp.set('q', params.q);
      if (params?.filter) sp.set('filter', params.filter);
      if (params?.country) sp.set('country', params.country);
      const res = await apiFetch<{ users: AdminUserRow[] }>(`/api/admin/users?${sp.toString()}`);
      setUsers(res.users);
    },
    [apiFetch],
  );

  const loadAll = useCallback(async () => {
    if (!token) return;
    try {
      const [ov, an, al, us, cp, rv, ho, gi, nt] = await Promise.all([
        apiFetch<OverviewData>('/api/admin/overview'),
        apiFetch<AnalyticsDashboardData>(`/api/admin/analytics?days=${days}`),
        apiFetch<{ alerts: AbuseAlertRow[] }>('/api/admin/abuse-alerts'),
        apiFetch<{ users: AdminUserRow[] }>('/api/admin/users'),
        apiFetch<{ couples: AdminCoupleRow[] }>('/api/admin/couples'),
        apiFetch<{ events: RevenueEventRow[] }>('/api/admin/revenue'),
        apiFetch<{ holidays: HolidayItem[] }>('/api/admin/holidays'),
        apiFetch<{ gifts: GiftItem[] }>('/api/admin/gifts'),
        apiFetch<{ templates: NotificationTemplateItem[] }>('/api/admin/notifications'),
      ]);
      setOverview(ov);
      setAnalytics(an);
      setAlerts(al.alerts);
      setUsers(us.users);
      setCouples(cp.couples);
      setRevenueEvents(rv.events);
      setHolidays(ho.holidays);
      setGifts(gi.gifts);
      setTemplates(nt.templates);
    } catch (err) {
      notify(err instanceof Error ? err.message : 'Không tải được dữ liệu Admin Console', true);
    }
  }, [apiFetch, days, notify, token]);

  useEffect(() => {
    void loadAll();
  }, [loadAll]);

  if (!token) {
    return (
      <main className="px-6 py-16">
        <AdminAuthPanel onAuthenticated={(t) => setToken(t)} />
      </main>
    );
  }

  const openAlerts = alerts.filter((a) => !a.resolved).length;
  const navItems: Array<[TabId, string, number?]> = [
    ['analytics', 'Tổng quan & Doanh thu'],
    ['users', 'Người dùng & User Test'],
    ['couples_revenue', 'Ghép đôi & Sổ Doanh Thu'],
    ['abuse', 'Chống lạm dụng VIP', openAlerts],
    ['ads', 'Quảng cáo & Cấu hình'],
    ['holidays', 'Ngày lễ & Kỷ niệm'],
    ['gifts', 'Kho gợi ý quà tặng'],
    ['notifications', 'Nhắc hẹn Duolingo'],
  ];

  return (
    <div className="min-h-screen bg-[#FFF5F8]">
      <header className="border-b border-pink-200 bg-white px-6 py-4">
        <div className="mx-auto flex max-w-7xl flex-wrap items-center justify-between gap-4">
          <div>
            <h1 className="text-lg font-bold text-[#1F0416]">InLove Executive &amp; Admin Console</h1>
            <p className="text-xs text-[#4A1934]">
              Quản trị: {overview?.admin.email ?? 'Admin'} · {overview?.stats.totalUsers ?? 0} Users · {overview?.stats.activeVips ?? 0} VIP · {overview?.stats.activeCouples ?? 0} Cặp đôi
            </p>
          </div>
          <div className="flex items-center gap-2">
            <button onClick={() => void loadAll()} className="rounded-xl border border-pink-200 px-3.5 py-1.5 text-xs font-semibold text-[#4A1934]">
              Làm mới
            </button>
            <button onClick={() => setToken(null)} className="rounded-xl border border-pink-200 px-3.5 py-1.5 text-xs font-semibold text-[#C2185B]">
              Đăng xuất
            </button>
          </div>
        </div>
      </header>

      <div className="mx-auto grid max-w-7xl gap-6 px-6 py-6 lg:grid-cols-[240px_1fr]">
        <aside className="space-y-1.5">
          {navItems.map(([id, label, badge]) => (
            <button
              key={id}
              onClick={() => setTab(id)}
              className={`flex w-full items-center justify-between rounded-xl px-4 py-2.5 text-left text-xs font-semibold transition ${
                tab === id
                  ? 'bg-[#C2185B] text-white shadow-sm'
                  : 'border border-pink-200 bg-white text-[#4A1934] hover:bg-pink-50'
              }`}
            >
              <span>{label}</span>
              {badge !== undefined && badge > 0 && (
                <span className={`rounded-full px-2 py-0.5 text-[10px] font-bold ${tab === id ? 'bg-white text-[#C2185B]' : 'bg-red-600 text-white'}`}>
                  {badge}
                </span>
              )}
            </button>
          ))}
        </aside>

        <section className="min-w-0 space-y-4">
          {toast && (
            <div
              className={`flex items-center justify-between rounded-xl border px-4 py-2.5 text-xs font-semibold ${
                toast.isError
                  ? 'border-red-200 bg-red-50 text-red-700'
                  : 'border-emerald-200 bg-emerald-50 text-emerald-800'
              }`}
            >
              <span>{toast.text}</span>
              <button onClick={() => setToast(null)} className="ml-4 underline">Đóng</button>
            </div>
          )}

          {tab === 'analytics' && (
            <AdminAnalyticsTab
              analytics={analytics}
              days={days}
              onChangeDays={(d) => setDays(d)}
              apiFetch={apiFetch}
              onReload={loadAll}
              onNotify={notify}
            />
          )}
          {tab === 'users' && (
            <AdminUsersTab
              users={users}
              apiFetch={apiFetch}
              onReloadUsers={loadUsers}
              onNotify={notify}
            />
          )}
          {tab === 'couples_revenue' && (
            <AdminCouplesAndRevenueTab
              couples={couples}
              revenueEvents={revenueEvents}
              apiFetch={apiFetch}
              onReload={loadAll}
              onNotify={notify}
            />
          )}
          {tab === 'abuse' && (
            <AbuseMonitorTab
              overview={overview}
              alerts={alerts}
              apiFetch={apiFetch}
              onReload={loadAll}
              onNotify={notify}
            />
          )}
          {tab === 'ads' && (
            <AdsConfigTab
              config={overview?.config ?? null}
              apiFetch={apiFetch}
              onReload={loadAll}
              onNotify={notify}
            />
          )}
          {tab === 'holidays' && <HolidaysTab holidays={holidays} apiFetch={apiFetch} onReload={loadAll} />}
          {tab === 'gifts' && <GiftsTab gifts={gifts} apiFetch={apiFetch} onReload={loadAll} />}
          {tab === 'notifications' && (
            <NotificationsTab templates={templates} apiFetch={apiFetch} onReload={loadAll} onNotify={notify} />
          )}
        </section>
      </div>
    </div>
  );
}
