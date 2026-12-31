// برچسب‌های فارسی این ماژول؛ همه رشته‌های نمایشی فارسی می‌مانند.

// ---- فراخوان (Recall) دستگاه و قطعه (گام ۹) ----

export const RECALL_SOURCE_LABELS: Record<string, string> = {
  MANUFACTURER: 'سازنده',
  MINISTRY: 'وزارت بهداشت',
  INTERNAL: 'داخلی بیمارستان',
};

export const RECALL_SEVERITY_LABELS: Record<string, string> = {
  LOW: 'کم',
  MEDIUM: 'متوسط',
  HIGH: 'زیاد',
  CRITICAL: 'بحرانی',
};

export const RECALL_ACTION_LABELS: Record<string, string> = {
  IDENTIFIED: 'شناسایی‌شده',
  OUT_OF_SERVICE: 'خارج از سرویس',
  CORRECTED: 'اصلاح‌شده',
  RETURNED_TO_SERVICE: 'برگشت به سرویس',
};

