// برچسب‌های فارسی برای کدهای انگلیسی بک‌اند؛ همه رشته‌های نمایشی فارسی می‌مانند.

import { toJalaali } from 'jalaali-js';
import type { AttachmentDocType, EquipmentStatus } from './types.ts';

export const ATTACHMENT_DOC_TYPE_LABELS: Record<AttachmentDocType, string> = {
  EQUIPMENT_PHOTO: 'عکس دستگاه',
  WORK_PHOTO: 'عکس کار',
  BEFORE_PHOTO: 'عکس قبل از تعمیر',
  AFTER_PHOTO: 'عکس بعد از تعمیر',
  MANUAL: 'دفترچه راهنما',
  WARRANTY: 'گارانتی',
  INVOICE: 'فاکتور',
  MINUTES: 'صورت‌جلسه',
  CERTIFICATE: 'گواهی / مجوز',
  SERVICE_REPORT: 'گزارش سرویس / تعمیر',
  CONTRACT: 'قرارداد',
  OTHER: 'سایر',
};

// حجم فایل به فارسی: «۲٫۴ مگابایت»
export function showFileSize(bytes: number): string {
  if (bytes >= 1024 * 1024) {
    return `${toFaDigits((bytes / (1024 * 1024)).toFixed(1).replace('.', '٫'))} مگابایت`;
  }
  if (bytes >= 1024) return `${toFaDigits(Math.round(bytes / 1024))} کیلوبایت`;
  return `${toFaDigits(bytes)} بایت`;
}

export const EQUIPMENT_STATUS_LABELS: Record<EquipmentStatus, string> = {
  ACTIVE: 'فعال',
  IN_REPAIR: 'در حال تعمیر',
  STOPPED: 'متوقف',
  RESERVED: 'رزرو شده',
  SCRAPPED: 'اسقاط شده',
};

export const WORK_ORDER_STATUS_LABELS: Record<string, string> = {
  NEW: 'جدید',
  ASSIGNED: 'ارجاع شده',
  IN_PROGRESS: 'در حال انجام',
  WAITING_PART: 'در انتظار قطعه',
  WAITING_DECISION: 'در انتظار تصمیم',
  DONE: 'انجام‌شده، در انتظار تأیید بخش',
  RETURNED: 'برگشت برای اصلاح',
  CLOSED: 'بسته شده',
};

// برچسب وضعیت دستور کار؛ بسته‌شده‌ای که سابقه تأیید تحویل دارد
// «بسته‌شده با تأیید بخش» است تا از بستن دستی/لغو جدا دیده شود (گام ۶).
export function workOrderStatusLabel(order: {
  status: string;
  acceptances?: { decision: string }[] | null;
}): string {
  if (
    order.status === 'CLOSED' &&
    (order.acceptances ?? []).some((a) => a.decision === 'APPROVED')
  ) {
    return 'بسته‌شده با تأیید بخش';
  }
  return WORK_ORDER_STATUS_LABELS[order.status] ?? order.status;
}

export const WORK_ORDER_STATUSES = Object.keys(WORK_ORDER_STATUS_LABELS);

export const WORK_ORDER_PRIORITY_LABELS: Record<string, string> = {
  LOW: 'کم',
  MEDIUM: 'متوسط',
  HIGH: 'بالا',
  URGENT: 'فوری',
};

export const WORK_ORDER_TYPE_LABELS: Record<string, string> = {
  REPAIR: 'تعمیر',
  PM: 'سرویس دوره‌ای',
  CALIBRATION: 'کالیبراسیون',
  INSTALLATION: 'نصب',
  INSPECTION: 'بازرسی',
};

export const REQUEST_STATUS_LABELS: Record<string, string> = {
  NEW: 'جدید',
  TRIAGE: 'در بررسی',
  CONVERTED: 'تبدیل به دستور کار',
  REJECTED: 'رد شده',
};

export const SEVERITY_LABELS: Record<string, string> = {
  FULL_STOP: 'توقف کامل',
  DEGRADED: 'کارکرد ناقص',
  TOLERABLE: 'قابل تحمل',
};

export const PM_INTERVAL_LABELS: Record<string, string> = {
  TIME: 'زمانی',
  METER: 'بر اساس کارکرد',
  BOTH: 'زمانی و کارکرد',
};

// نمایش ساده تاریخ (همان رشته‌ای که سرور می‌فرستد؛ بدون کتابخانه تاریخ)
export function showDate(value?: string | null): string {
  return value ?? '—';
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
