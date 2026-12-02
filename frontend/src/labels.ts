// برچسب‌های فارسی برای کدهای انگلیسی بک‌اند؛ همه رشته‌های نمایشی فارسی می‌مانند.

import type { EquipmentStatus } from './types.ts';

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
  DONE: 'انجام شده',
  CLOSED: 'بسته شده',
};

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
