// برچسب‌های فارسی این ماژول؛ همه رشته‌های نمایشی فارسی می‌مانند.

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
