// برچسب‌های فارسی این ماژول؛ همه رشته‌های نمایشی فارسی می‌مانند.

// دستگاه جایگزین و جابه‌جایی بین بخش‌ها (گام ۱۱)
export const LOANER_STATE_LABELS: Record<string, string> = {
  AVAILABLE: 'جایگزین موجود',
  IN_USE: 'جایگزین در استفاده',
  OUT_OF_SERVICE: 'جایگزین خارج از سرویس',
};

export const LOANER_ASSIGNMENT_STATE_LABELS: Record<string, string> = {
  IN_USE: 'در استفاده',
  OVERDUE: 'معوق — برگشت‌نشده',
  RETURNED: 'برگشته',
};

export const LOANER_RETURN_CONDITION_LABELS: Record<string, string> = {
  HEALTHY: 'سالم',
  NEEDS_CLEANING: 'نیاز به نظافت و ضدعفونی',
  DAMAGED: 'آسیب‌دیده',
  FAULTY: 'خراب، نیاز به تعمیر',
  MISSING_ACCESSORY: 'کسری متعلقات',
};

export const TRANSFER_REASON_LABELS: Record<string, string> = {
  NEED_IN_WARD: 'نیاز بخش',
  REPAIR: 'تعمیر',
  PM: 'سرویس دوره‌ای (PM)',
  LOANER_DELIVERY: 'تحویل دستگاه جایگزین',
  LOANER_RETURN: 'برگشت دستگاه جایگزین',
  RELOCATION: 'تغییر استقرار دائمی',
  OTHER: 'سایر',
};
