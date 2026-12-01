export interface HolidayRow {
  id: string;
  code: string;
  title_vi: string;
  title_en: string;
  month: number;
  day: number;
  is_lunar: boolean;
  lunar_solar_map?: Record<string, string> | null;
  countries: string[];
  lead_days: number[];
  is_active: boolean;
}

export interface NotificationTemplateRow {
  id: string;
  category: 'holiday' | 'milestone' | 'countdown' | 'daily_spark' | 'reengage_3d' | 'reengage_7d' | 'broadcast';
  countries: string[];
  title_vi: string;
  body_vi: string;
  title_en: string;
  body_en: string;
  deeplink: string;
  priority: number;
  is_active: boolean;
}

export interface DueReminderUser {
  uid: string;
  country_code: string;
  iana_timezone: string;
  locale: 'vi' | 'en';
  couple_start_date: string | null;
  preferred_reminder_hour: number;
  last_active_at: string;
  local_date: string; // YYYY-MM-DD in user's IANA timezone
  local_hour: number;
  fcm_token: string;
}

export interface SelectedReminderNotification {
  uid: string;
  fcmToken: string;
  localDate: string;
  category: NotificationTemplateRow['category'];
  templateId: string;
  title: string;
  body: string;
  deeplink: string;
}

const LOVE_MILESTONES = [7, 30, 50, 100, 200, 300, 365, 500, 520, 730, 1000, 1314, 1500, 2000, 3650];

function parseIsoDateUtc(isoDate: string): number {
  const [y, m, d] = isoDate.split('-').map(Number);
  return Date.UTC(y, (m || 1) - 1, d || 1);
}

function diffDaysIso(laterIso: string, earlierIso: string): number {
  return Math.round((parseIsoDateUtc(laterIso) - parseIsoDateUtc(earlierIso)) / 86400000);
}

export function resolveHolidayDateForYear(holiday: HolidayRow, year: number): string | null {
  if (!holiday.is_lunar) {
    const mm = String(holiday.month).padStart(2, '0');
    const dd = String(holiday.day).padStart(2, '0');
    return `${year}-${mm}-${dd}`;
  }
  const mapped = holiday.lunar_solar_map?.[String(year)];
  return typeof mapped === 'string' && /^\d{4}-\d{2}-\d{2}$/.test(mapped) ? mapped : null;
}

export function matchesCountry(countries: string[], userCountry: string): boolean {
  const norm = (userCountry || 'GLOBAL').toUpperCase();
  const upper = countries.map((c) => c.toUpperCase());
  return upper.includes(norm) || upper.includes('GLOBAL');
}

function pickTemplate(
  templates: NotificationTemplateRow[],
  category: NotificationTemplateRow['category'],
  countryCode: string,
  dayIndexSeed: number,
): NotificationTemplateRow | null {
  const matching = templates
    .filter((t) => t.is_active && t.category === category && matchesCountry(t.countries, countryCode))
    .sort((a, b) => b.priority - a.priority || a.id.localeCompare(b.id));
  if (matching.length === 0) return null;
  if (category === 'daily_spark') {
    return matching[Math.abs(dayIndexSeed) % matching.length];
  }
  return matching[0];
}

function interpolate(text: string, vars: Record<string, string>): string {
  return text.replace(/\{\{(\w+)\}\}/g, (_, key) => vars[key] ?? '');
}

export function selectDuolingoReminder(params: {
  user: DueReminderUser;
  holidays: HolidayRow[];
  templates: NotificationTemplateRow[];
  nowMs: number;
}): SelectedReminderNotification | null {
  const { user, holidays, templates, nowMs } = params;

  // Guard: Quiet hours 22:00 - 07:59 local time
  if (user.local_hour < 8 || user.local_hour > 21) return null;
  if (user.local_hour !== user.preferred_reminder_hour) return null;

  // Guard: Anti-fatigue — pause automated pushes if inactive > 14 days
  const lastActiveMs = Date.parse(user.last_active_at);
  const inactiveDays = Number.isFinite(lastActiveMs)
    ? Math.floor((nowMs - lastActiveMs) / 86400000)
    : 0;
  if (inactiveDays > 14) return null;

  const isVi = user.locale === 'vi';
  const daysTogether = user.couple_start_date
    ? Math.max(1, diffDaysIso(user.local_date, user.couple_start_date) + 1)
    : 1;
  const year = Number(user.local_date.slice(0, 4));

  const applicableHolidays = holidays
    .filter((h) => h.is_active && matchesCountry(h.countries, user.country_code))
    .flatMap((h) => {
      const thisYear = resolveHolidayDateForYear(h, year);
      const nextYear = resolveHolidayDateForYear(h, year + 1);
      return [thisYear, nextYear]
        .filter((d): d is string => Boolean(d))
        .map((dateIso) => ({
          holiday: h,
          daysAway: diffDaysIso(dateIso, user.local_date),
        }));
    })
    .filter((item) => item.daysAway >= 0 && item.daysAway <= 7)
    .sort((a, b) => a.daysAway - b.daysAway);

  const varsBase: Record<string, string> = {
    days: String(daysTogether),
    holiday: '',
    countdown: '',
  };

  let chosenCategory: NotificationTemplateRow['category'] = 'daily_spark';

  // Priority 1: Today is a holiday or personal milestone
  const todayHoliday = applicableHolidays.find((x) => x.daysAway === 0);
  if (todayHoliday) {
    chosenCategory = 'holiday';
    varsBase.holiday = isVi ? todayHoliday.holiday.title_vi : todayHoliday.holiday.title_en;
  } else if (user.couple_start_date && LOVE_MILESTONES.includes(daysTogether)) {
    chosenCategory = 'milestone';
  } else {
    // Priority 2: Countdown nudge (1 or 3 days before holiday)
    const countdownHoliday = applicableHolidays.find(
      (x) => (x.daysAway === 1 || x.daysAway === 3) && x.holiday.lead_days.includes(x.daysAway),
    );
    if (countdownHoliday) {
      chosenCategory = 'countdown';
      varsBase.holiday = isVi ? countdownHoliday.holiday.title_vi : countdownHoliday.holiday.title_en;
      varsBase.countdown = String(countdownHoliday.daysAway);
    } else if (inactiveDays >= 7) {
      chosenCategory = 'reengage_7d';
    } else if (inactiveDays >= 3) {
      chosenCategory = 'reengage_3d';
    }
  }

  let tpl = pickTemplate(templates, chosenCategory, user.country_code, daysTogether);
  if (!tpl && chosenCategory === 'milestone') {
    tpl = pickTemplate(templates, 'daily_spark', user.country_code, daysTogether);
  }
  if (!tpl) return null;

  const rawTitle = isVi ? tpl.title_vi : tpl.title_en;
  const rawBody = isVi ? tpl.body_vi : tpl.body_en;

  return {
    uid: user.uid,
    fcmToken: user.fcm_token,
    localDate: user.local_date,
    category: chosenCategory,
    templateId: tpl.id,
    title: interpolate(rawTitle, varsBase),
    body: interpolate(rawBody, varsBase),
    deeplink: tpl.deeplink || 'inlove://home',
  };
}
