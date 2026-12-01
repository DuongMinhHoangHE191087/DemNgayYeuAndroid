import assert from 'node:assert/strict';
import test from 'node:test';
import { selectDuolingoReminder } from '../src/lib/duolingoReminderEngine.ts';

const HOLIDAYS = [
  {
    id: 'hol_vn_2010',
    code: 'vn_20_10',
    title_vi: 'Phụ nữ Việt Nam 20/10',
    title_en: 'Vietnamese Women Day',
    month: 10,
    day: 20,
    is_lunar: false,
    countries: ['VN'],
    lead_days: [3, 1, 0],
    is_active: true,
  },
  {
    id: 'hol_val',
    code: 'valentine',
    title_vi: 'Valentine 14/2',
    title_en: 'Valentine Day',
    month: 2,
    day: 14,
    is_lunar: false,
    countries: ['GLOBAL'],
    lead_days: [3, 1, 0],
    is_active: true,
  },
];

const TEMPLATES = [
  {
    id: 't_holiday',
    category: 'holiday',
    countries: ['GLOBAL'],
    title_vi: 'Hôm nay là {{holiday}}',
    body_vi: 'Gửi quà ngay!',
    title_en: 'Today is {{holiday}}',
    body_en: 'Send a gift!',
    deeplink: 'inlove://gifts',
    priority: 100,
    is_active: true,
  },
  {
    id: 't_countdown',
    category: 'countdown',
    countries: ['GLOBAL'],
    title_vi: 'Còn {{countdown}} ngày tới {{holiday}}',
    body_vi: 'Chuẩn bị sớm nhé',
    title_en: '{{countdown}} days until {{holiday}}',
    body_en: 'Plan ahead!',
    deeplink: 'inlove://calendar',
    priority: 90,
    is_active: true,
  },
  {
    id: 't_re3',
    category: 'reengage_3d',
    countries: ['GLOBAL'],
    title_vi: 'Nhớ bạn quá',
    body_vi: '3 ngày rồi',
    title_en: 'Miss you',
    body_en: 'Been 3 days!',
    deeplink: 'inlove://home',
    priority: 70,
    is_active: true,
  },
  {
    id: 't_daily',
    category: 'daily_spark',
    countries: ['GLOBAL'],
    title_vi: 'Ngày {{days}} bên nhau',
    body_vi: 'Chúc hai bạn vui vẻ',
    title_en: 'Day {{days}} together',
    body_en: 'Keep loving!',
    deeplink: 'inlove://home',
    priority: 50,
    is_active: true,
  },
];

test('respects local quiet hours and preferred hour', () => {
  const nowMs = Date.parse('2026-10-20T01:00:00Z');
  const blocked = selectDuolingoReminder({
    user: {
      uid: 'u1',
      country_code: 'VN',
      iana_timezone: 'Asia/Ho_Chi_Minh',
      locale: 'vi',
      couple_start_date: '2026-01-01',
      preferred_reminder_hour: 20,
      last_active_at: new Date(nowMs - 3600_000).toISOString(),
      local_date: '2026-10-20',
      local_hour: 23,
      fcm_token: 'tok',
    },
    holidays: HOLIDAYS,
    templates: TEMPLATES,
    nowMs,
  });
  assert.equal(blocked, null);
});

test('selects VN country holiday over daily spark on 20/10, while US user gets daily spark', () => {
  const nowMs = Date.parse('2026-10-20T13:00:00Z');
  const vnPush = selectDuolingoReminder({
    user: {
      uid: 'u_vn',
      country_code: 'VN',
      iana_timezone: 'Asia/Ho_Chi_Minh',
      locale: 'vi',
      couple_start_date: '2026-10-01',
      preferred_reminder_hour: 20,
      last_active_at: new Date(nowMs - 1000).toISOString(),
      local_date: '2026-10-20',
      local_hour: 20,
      fcm_token: 'tok_vn',
    },
    holidays: HOLIDAYS,
    templates: TEMPLATES,
    nowMs,
  });
  assert.equal(vnPush?.category, 'holiday');
  assert.match(vnPush?.title ?? '', /Phụ nữ Việt Nam/);

  const usPush = selectDuolingoReminder({
    user: {
      uid: 'u_us',
      country_code: 'US',
      iana_timezone: 'America/New_York',
      locale: 'en',
      couple_start_date: '2026-10-01',
      preferred_reminder_hour: 20,
      last_active_at: new Date(nowMs - 1000).toISOString(),
      local_date: '2026-10-20',
      local_hour: 20,
      fcm_token: 'tok_us',
    },
    holidays: HOLIDAYS,
    templates: TEMPLATES,
    nowMs,
  });
  assert.equal(usPush?.category, 'daily_spark');
  assert.equal(usPush?.title, 'Day 20 together');
});

test('auto-pauses reminders when inactive > 14 days to avoid fatigue', () => {
  const nowMs = Date.parse('2026-05-01T13:00:00Z');
  const res = selectDuolingoReminder({
    user: {
      uid: 'u_dormant',
      country_code: 'US',
      iana_timezone: 'America/New_York',
      locale: 'en',
      couple_start_date: '2026-01-01',
      preferred_reminder_hour: 20,
      last_active_at: new Date(nowMs - 16 * 86400_000).toISOString(),
      local_date: '2026-05-01',
      local_hour: 20,
      fcm_token: 'tok',
    },
    holidays: HOLIDAYS,
    templates: TEMPLATES,
    nowMs,
  });
  assert.equal(res, null);
});
