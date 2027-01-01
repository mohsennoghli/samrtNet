// قالب‌بندی نمایشی مشترک: تاریخ شمسی، ارقام فارسی، مبلغ و حجم فایل.

import { toJalaali } from 'jalaali-js';
// حجم فایل به فارسی: «۲٫۴ مگابایت»
export function showFileSize(bytes: number): string {
  if (bytes >= 1024 * 1024) {
    return `${toFaDigits((bytes / (1024 * 1024)).toFixed(1).replace('.', '٫'))} مگابایت`;
  }
  if (bytes >= 1024) return `${toFaDigits(Math.round(bytes / 1024))} کیلوبایت`;
  return `${toFaDigits(bytes)} بایت`;
}

// نمایش تاریخ سرور به شمسی خوانا؛ تاریخ خام ISO در گریدها دیده نمی‌شود.
export function showDate(value?: string | null): string {
  if (!value) return '—';
  return value.includes('T') ? showJalaliDateTime(value) : showJalaliDate(value);
}

const FA_DIGITS = '۰۱۲۳۴۵۶۷۸۹';

// ارقام لاتین را به فارسی تبدیل می‌کند.
export function toFaDigits(value: string | number): string {
  return String(value).replace(/\d/g, (d) => FA_DIGITS[Number(d)]);
}

export const JALALI_MONTHS_FA = [
  'فروردین',
  'اردیبهشت',
  'خرداد',
  'تیر',
  'مرداد',
  'شهریور',
  'مهر',
  'آبان',
  'آذر',
  'دی',
  'بهمن',
  'اسفند',
];

// تاریخ میلادی (yyyy-mm-dd) را به شمسی برمی‌گرداند؛ مثلاً «۱۲ آذر ۱۴۰۵».
// سرور تاریخ را میلادی نگه می‌دارد؛ شمسی فقط نمایشی است.
export function showJalaliDate(value?: string | null): string {
  if (!value) return '—';
  const parts = value.split('-').map(Number);
  if (parts.length !== 3 || parts.some(Number.isNaN)) return value;
  const { jy, jm, jd } = toJalaali(new Date(parts[0], parts[1] - 1, parts[2]));
  return `${toFaDigits(jd)} ${JALALI_MONTHS_FA[jm - 1]} ${toFaDigits(jy)}`;
}

// آیا تاریخ سررسید گذشته است؟
export function isOverdue(date?: string | null): boolean {
  if (!date) return false;
  return date < new Date().toISOString().slice(0, 10);
}

// فاصله تا سررسید بر حسب روز (منفی یعنی گذشته)
export function daysUntil(date?: string | null): number | null {
  if (!date) return null;
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  const due = new Date(`${date}T00:00:00`);
  return Math.round((due.getTime() - today.getTime()) / 86400000);
}

// تاریخ و ساعت میلادی سرور (yyyy-mm-ddTHH:mm:ss) به شمسی با ساعت؛
// مثلاً «۱۰ دی ۱۴۰۵، ساعت ۱۴:۳۰». برای تاریخ تأیید تحویل و امضا.
export function showJalaliDateTime(value?: string | null): string {
  if (!value) return '—';
  const [datePart, timePart] = value.split('T');
  const jalali = showJalaliDate(datePart);
  if (!timePart) return jalali;
  return `${jalali}، ساعت ${toFaDigits(timePart.slice(0, 5))}`;
}

// مبلغ تومان با جداکننده هزارگان فارسی: «۸۵۰٬۰۰۰٬۰۰۰ تومان»
export function formatMoney(value?: number | null): string {
  if (value == null) return '—';
  return `${Math.round(value).toLocaleString('fa-IR')} تومان`;
}

// مبلغ کوتاه برای کارت‌های آماری: «۲٫۲۸۵ میلیارد تومان»
export function formatMoneyShort(value?: number | null): string {
  if (value == null) return '—';
  const abs = Math.abs(value);
  if (abs >= 1_000_000_000) {
    return `${toFaDigits((value / 1_000_000_000).toFixed(3).replace(/\.?0+$/, '').replace('.', '٫'))} میلیارد تومان`;
  }
  if (abs >= 1_000_000) {
    return `${toFaDigits((value / 1_000_000).toFixed(1).replace(/\.0$/, '').replace('.', '٫'))} میلیون تومان`;
  }
  return formatMoney(value);
}

// یکدست‌سازی متن فارسی برای جست‌وجو (ی/ک عربی به فارسی و حروف کوچک).
export function normalizeFa(value: string): string {
  return value.replace(/ي/g, 'ی').replace(/ك/g, 'ک').toLowerCase();
}

// مقدار ورودی datetime-local از تاریخ محلی.
export function toLocalInput(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
