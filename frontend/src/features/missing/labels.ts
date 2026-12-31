// برچسب‌های فارسی این ماژول؛ همه رشته‌های نمایشی فارسی می‌مانند.

export const SEARCH_METHOD_LABELS: Record<string, string> = {
  WARD_CHECK: 'بازدید حضوری بخش‌ها',
  STAFF_ASK: 'پرس‌وجو از کارکنان بخش',
  PHONE_CALL: 'تماس تلفنی با بخش‌ها',
  INVENTORY_CHECK: 'بررسی انبار و استخر جایگزین',
  SYSTEM_CHECK: 'بررسی سوابق جابه‌جایی و دستور کار',
  CCTV_CHECK: 'بررسی دوربین‌های مداربسته',
  OTHER: 'سایر',
};

export const FOUND_CONDITION_LABELS: Record<string, string> = {
  HEALTHY: 'سالم — برگشت به سرویس',
  NEEDS_CHECK: 'نیاز به بررسی و تست قبل از سرویس',
  DAMAGED: 'آسیب‌دیده',
  FAULTY: 'خراب، نیاز به تعمیر',
  MISSING_ACCESSORY: 'کسری متعلقات',
};

export const DISPOSAL_REASON_LABELS: Record<string, string> = {
  END_OF_LIFE: 'پایان عمر مفید',
  BEYOND_REPAIR: 'تعمیرناپذیر / هزینه تعمیر بیش از ارزش دستگاه',
  LOST_UTL: 'پیدا نشد — UTL پس از جستجوی کامل',
  OBSOLETE: 'منسوخ و جایگزین‌شده با دستگاه تازه',
  UNSAFE: 'ناایمن برای بیمار و کاربر',
  OTHER: 'سایر',
};

