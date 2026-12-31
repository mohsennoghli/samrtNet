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
  PM_GUIDE_PHOTO: 'عکس راهنمای مرحله PM',
  PM_RESULT_PHOTO: 'عکس نتیجه مرحله PM',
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
  MISSING: 'پیدا نشد',
  UNABLE_TO_LOCATE: 'UTL — پیدا نشد',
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

// چک‌لیست PM تصویری مرحله‌ای (گام ۷)
export const PM_STEP_RESULT_TYPE_LABELS: Record<string, string> = {
  PASS_FAIL: 'انجام شد / نشد',
  MEASUREMENT: 'عدد اندازه‌گیری',
  TEXT: 'متن مشاهده',
};

export const PM_STEP_OUTCOME_LABELS: Record<string, string> = {
  PENDING: 'ثبت نشده',
  PASSED: 'انجام شد',
  FAILED: 'انجام نشد',
  IN_RANGE: 'داخل محدوده مجاز',
  OUT_OF_RANGE: 'خارج از محدوده مجاز',
  RECORDED: 'ثبت شد',
};

export const PM_CHECKLIST_STATUS_LABELS: Record<string, string> = {
  IN_PROGRESS: 'در حال اجرا',
  COMPLETED: 'تمام‌شده',
  COMPLETED_WITH_ISSUES: 'تمام‌شده با ایراد',
};

// محدوده مجاز اندازه‌گیری به فارسی: «مجاز: ۴۵۰ تا ۵۵۰ ml»
export function showAllowedRange(step: {
  minValue?: number | null;
  maxValue?: number | null;
  unit?: string | null;
}): string {
  const unit = step.unit ? ` ${step.unit}` : '';
  if (step.minValue != null && step.maxValue != null) {
    return `مجاز: ${toFaDigits(step.minValue)} تا ${toFaDigits(step.maxValue)}${unit}`;
  }
  if (step.minValue != null) return `مجاز: دست‌کم ${toFaDigits(step.minValue)}${unit}`;
  if (step.maxValue != null) return `مجاز: حداکثر ${toFaDigits(step.maxValue)}${unit}`;
  return '';
}

// ---- کلاس خطر و AEM دستگاه‌ها (گام ۸) ----

export const DEVICE_RISK_CLASS_LABELS: Record<string, string> = {
  CLASS_I: 'کلاس I',
  CLASS_IIA: 'کلاس IIa',
  CLASS_IIB: 'کلاس IIb',
  CLASS_III: 'کلاس III',
};

export const DEVICE_RISK_CLASS_DESCRIPTIONS: Record<string, string> = {
  CLASS_I: 'کم‌خطر؛ سقف فاصله PM یک سال',
  CLASS_IIA: 'خطر کم تا متوسط؛ سقف فاصله PM یک سال',
  CLASS_IIB: 'خطر متوسط تا بالا؛ سقف فاصله PM شش ماه',
  CLASS_III: 'پرخطر و حیاتی؛ سقف فاصله PM سه ماه',
};

export const AEM_RISK_CLASS_LABELS: Record<string, string> = {
  HIGH: 'بالا',
  MEDIUM: 'متوسط',
  LOW: 'کم',
};

export const AEM_DECISION_LABELS: Record<string, string> = {
  FULL_PM: 'PM کامل طبق سازنده',
  ALTERNATIVE: 'راهبرد جایگزین (بازرسی و آزمون عملکرد)',
};

// چهار عامل امتیاز AEM با سقف هر عامل؛ جمع آن‌ها امتیاز AEM (از ۱۰۰) است.
export const AEM_FACTORS = [
  {
    key: 'functionScore',
    label: 'کارکرد دستگاه',
    max: 30,
    hint: 'پشتیبانی حیات بالاترین امتیاز را می‌گیرد؛ دستگاه تشخیصی ساده پایین‌تر.',
  },
  {
    key: 'physicalRiskScore',
    label: 'خطر فیزیکی',
    max: 25,
    hint: 'برق، فشار، تشعشع، گرما و انرژی‌های خطرناک دستگاه.',
  },
  {
    key: 'maintenanceNeedScore',
    label: 'نیاز نگهداری',
    max: 25,
    hint: 'پیچیدگی دستگاه و حساسیت آن به سرویس دوره‌ای و کالیبراسیون.',
  },
  {
    key: 'failureHistoryScore',
    label: 'سابقه خرابی',
    max: 20,
    hint: 'از دستور کارهای تعمیری ۱۲ ماه گذشته پیشنهاد می‌شود و قابل ویرایش است.',
  },
] as const;

export type AemFactorKey = (typeof AEM_FACTORS)[number]['key'];

// پیش‌نمایش محاسبه AEM در فرم ویرایش؛ عدد نهایی را سرور محاسبه می‌کند
// و این‌جا فقط همان قاعده برای دیدن زنده نتیجه تکرار شده است.
export function previewAem(
  deviceRiskClass: string,
  factors: Record<AemFactorKey, number>,
): {
  aemScore: number;
  riskClass: string;
  aemDecision: string;
  suggestedPmIntervalDays: number;
} {
  const aemScore =
    factors.functionScore +
    factors.physicalRiskScore +
    factors.maintenanceNeedScore +
    factors.failureHistoryScore;
  const riskClass = aemScore >= 70 ? 'HIGH' : aemScore >= 40 ? 'MEDIUM' : 'LOW';
  const aemDecision =
    aemScore >= 50 || deviceRiskClass === 'CLASS_III' ? 'FULL_PM' : 'ALTERNATIVE';
  const base =
    aemScore >= 80 ? 30 : aemScore >= 65 ? 90 : aemScore >= 50 ? 180 : 365;
  const cap =
    deviceRiskClass === 'CLASS_III' ? 90 : deviceRiskClass === 'CLASS_IIB' ? 180 : 365;
  return {
    aemScore,
    riskClass,
    aemDecision,
    suggestedPmIntervalDays: Math.min(base, cap),
  };
}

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

export const RECALL_STATUS_LABELS: Record<string, string> = {
  OPEN: 'باز',
  CLOSED: 'بسته‌شده',
};

// ---- قرارداد سرویس و گارانتی (گام ۱۰) ----

export const SERVICE_LEVEL_LABELS: Record<string, string> = {
  BASIC: 'پایه',
  STANDARD: 'استاندارد',
  PREMIUM: 'ویژه',
  FULL: 'کامل',
};

export const CONTRACT_EXPIRY_LABELS: Record<string, string> = {
  ACTIVE: 'فعال',
  EXPIRING: 'رو به انقضا (۹۰ روز آینده)',
  EXPIRED: 'منقضی (معوق)',
  UPCOMING: 'شروع‌نشده',
  TERMINATED: 'فسخ‌شده',
  RENEWED: 'تمدیدشده',
};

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

export const NOTIFICATION_LOG_STATUS_LABELS: Record<string, string> = {
  SENT: 'ارسال‌شده',
  DRY_RUN: 'حالت تست (ارسال واقعی نشده)',
  NOT_CONFIGURED: 'پیکربندی نشده',
  FAILED: 'ناموفق',
  SKIPPED: 'بدون مقصد',
};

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

// «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲)
export const MISSING_CASE_STATE_LABELS: Record<string, string> = {
  SEARCHING: 'در حال جستجو',
  FOUND: 'پیدا شد',
  UTL: 'UTL — پیدا نشد (Unable To Locate)',
  SCRAPPED: 'اسقاط‌شده از دارایی',
};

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

export const DISPOSAL_STATE_LABELS: Record<string, string> = {
  PENDING: 'در انتظار تأیید اسقاط',
  APPROVED: 'اسقاط تأیید و از دارایی حذف شد',
  REJECTED: 'درخواست اسقاط رد شد',
};

// اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳)
export const SAME_MODEL_ACTION_LABELS: Record<string, string> = {
  PM_PLAN: 'برنامه PM گروهی',
  PM_WORK_ORDERS: 'دستور کار PM گروهی',
  ALERT: 'هشدار گروهی',
};

export const SAME_MODEL_PM_STATE_LABELS: Record<string, string> = {
  OVERDUE: 'PM معوق',
  DUE_SOON: 'سررسید نزدیک',
  OK: 'برنامه دارد',
  NO_PLAN: 'بدون برنامه PM',
  SCRAPPED: 'اسقاط‌شده',
};

// انبار قطعات کامل (گام ۱۴)
export const PART_STOCK_STATE_LABELS: Record<string, string> = {
  OK: 'کافی',
  LOW: 'زیر حداقل',
  OUT: 'تمام‌شده',
};

export const PART_ORDER_STATUS_LABELS: Record<string, string> = {
  REGISTERED: 'ثبت‌شده',
  ORDERED: 'سفارش‌شده',
  PARTIAL: 'تحویل جزئی',
  FULFILLED: 'تحویل کامل',
  CANCELLED: 'لغو شده',
};
