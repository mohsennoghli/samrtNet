// بازه‌های تاریخ شمسی گزارش‌ها: تبدیل شمسی به ISO میلادی برای API.
import { jalaaliMonthLength, toGregorian, toJalaali } from 'jalaali-js';

export type RangeKey = 'month' | 'months3' | 'months12' | 'custom';

export const RANGE_LABELS: Record<RangeKey, string> = {
  month: 'ماه جاری شمسی',
  months3: '۳ ماه اخیر',
  months12: '۱۲ ماه اخیر',
  custom: 'بازه دستی شمسی',
};

export function isoOf(date: Date): string {
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return `${date.getFullYear()}-${m}-${d}`;
}

export function jalaliToIso(jy: number, jm: number, jd: number): string {
  const g = toGregorian(jy, jm, jd);
  return isoOf(new Date(g.gy, g.gm - 1, g.gd));
}

/** بازه میلادی متناظر با انتخاب شمسی؛ پایان بازه امروز است. */
export function rangeOf(key: Exclude<RangeKey, 'custom'>): { from: string; to: string } {
  const today = new Date();
  const j = toJalaali(today);
  const monthsBack = key === 'month' ? 0 : key === 'months3' ? 2 : 11;
  let jy = j.jy;
  let jm = j.jm - monthsBack;
  while (jm <= 0) {
    jm += 12;
    jy -= 1;
  }
  return { from: jalaliToIso(jy, jm, 1), to: isoOf(today) };
}

/** «۱۴۰۵/۰۱/۰۱» یا «1405-1-1» را به ISO میلادی تبدیل می‌کند. */
export function parseJalaliInput(value: string): string | null {
  const normalized = value
    .replace(/[۰-۹]/g, (d) => String('۰۱۲۳۴۵۶۷۸۹'.indexOf(d)))
    .trim();
  const parts = normalized.split(/[/-]/).map(Number);
  if (parts.length !== 3 || parts.some((p) => !Number.isInteger(p))) {
    return null;
  }
  const [jy, jm, jd] = parts;
  if (jy < 1300 || jy > 1500 || jm < 1 || jm > 12) return null;
  if (jd < 1 || jd > jalaaliMonthLength(jy, jm)) return null;
  return jalaliToIso(jy, jm, jd);
}
