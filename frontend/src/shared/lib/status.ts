// نظام یکدست رنگ و نشان وضعیت در همه صفحه‌ها (ظاهر کاربرپسند ۴).
//
// پنج لحن بیشتر نداریم و معنای هر رنگ در کل برنامه ثابت است:
//   danger  قرمز  — معوق، خراب، بحرانی، ردشده؛ نیازمند اقدام فوری
//   warning زرد   — نزدیک سررسید، هشدار، در انتظار قطعه/تصمیم، زیر حداقل موجودی
//   success سبز   — انجام‌شده، سالم، فعال، موجود
//   info    آبی   — در انتظار تأیید، در حال بررسی/انجام، رزرو و ارجاع
//   muted   خاکستری — خنثی، بسته، اسقاط، لغوشده، بدون داده
//
// هر صفحه فقط از نگاشت‌های همین فایل استفاده می‌کند تا یک وضعیت
// در خانه، جدول، کارت و جست‌وجوی سراسری همیشه یک رنگ داشته باشد.
// نشان همیشه متن فارسی + آیکون دارد؛ معنا فقط با رنگ منتقل نمی‌شود.

export type StatusTone = 'danger' | 'warning' | 'success' | 'info' | 'muted';

export const STATUS_TONE_LABELS: Record<StatusTone, string> = {
  danger: 'معوق / خراب / بحرانی',
  warning: 'نزدیک سررسید / هشدار',
  success: 'انجام‌شده / سالم / فعال',
  info: 'در انتظار تأیید / در حال بررسی',
  muted: 'خنثی / بسته / اسقاط',
};

// رنگ خالص هر لحن برای نمودارها و نقطه‌های رنگی (هم‌خانواده با نشان‌ها).
export const STATUS_TONE_COLORS: Record<StatusTone, string> = {
  danger: '#d63939',
  warning: '#f59f00',
  success: '#2fb344',
  info: '#206bc4',
  muted: '#6c7a91',
};

function toneOf(map: Record<string, StatusTone>, value?: string | null): StatusTone {
  if (!value) return 'muted';
  return map[value] ?? 'muted';
}

// ---- دستگاه ----
export function equipmentStatusTone(status?: string | null): StatusTone {
  return toneOf(
    {
      ACTIVE: 'success',
      IN_REPAIR: 'warning',
      RESERVED: 'info',
      STOPPED: 'danger',
      MISSING: 'danger',
      UNABLE_TO_LOCATE: 'danger',
      SCRAPPED: 'muted',
    },
    status,
  );
}

// ---- دستور کار و درخواست تعمیر ----
export function workOrderStatusTone(status?: string | null): StatusTone {
  return toneOf(
    {
      NEW: 'info',
      ASSIGNED: 'info',
      IN_PROGRESS: 'info',
      WAITING_PART: 'warning',
      WAITING_DECISION: 'warning',
      // انجام‌شده ولی هنوز تأیید بخش را نگرفته: آبی «در انتظار تأیید».
      DONE: 'info',
      RETURNED: 'danger',
      CLOSED: 'success',
    },
    status,
  );
}

export function repairRequestTone(status?: string | null): StatusTone {
  return toneOf(
    {
      NEW: 'info',
      TRIAGE: 'info',
      CONVERTED: 'success',
      REJECTED: 'danger',
    },
    status,
  );
}

// اولویت دستور کار: فوری قرمز، بالا زرد، متوسط آبی، کم خاکستری.
export function priorityTone(priority?: string | null): StatusTone {
  return toneOf(
    { URGENT: 'danger', HIGH: 'warning', MEDIUM: 'info', LOW: 'muted' },
    priority,
  );
}

// شدت خرابی درخواست تعمیر.
export function requestSeverityTone(severity?: string | null): StatusTone {
  return toneOf(
    { FULL_STOP: 'danger', DEGRADED: 'warning', TOLERABLE: 'info' },
    severity,
  );
}

// تأیید/رد تحویل دستور کار.
export function acceptanceTone(decision?: string | null): StatusTone {
  return toneOf({ APPROVED: 'success', REJECTED: 'danger', RETURNED: 'danger' }, decision);
}

// ---- سررسید (PM، کالیبراسیون، قرارداد، جایگزین، فراخوان) ----
// daysLeft منفی یعنی سررسید گذشته (معوق قرمز)؛ صفر تا آستانه یعنی
// نزدیک سررسید (زرد)؛ بیشتر از آستانه در موعد (سبز).
export function dueTone(daysLeft?: number | null, soonDays = 30): StatusTone {
  if (daysLeft == null) return 'muted';
  if (daysLeft < 0) return 'danger';
  if (daysLeft <= soonDays) return 'warning';
  return 'success';
}

export function pmDueStateTone(state?: string | null): StatusTone {
  return toneOf(
    {
      OVERDUE: 'danger',
      DUE_SOON: 'warning',
      DUE_TODAY: 'warning',
      OK: 'success',
      NO_PLAN: 'muted',
      SCRAPPED: 'muted',
    },
    state,
  );
}

export function pmChecklistTone(status?: string | null): StatusTone {
  return toneOf(
    {
      IN_PROGRESS: 'info',
      COMPLETED: 'success',
      COMPLETED_WITH_ISSUES: 'danger',
    },
    status,
  );
}

// نتیجه هر مرحله چک‌لیست PM.
export function pmStepOutcomeTone(outcome?: string | null): StatusTone {
  return toneOf(
    {
      PASSED: 'success',
      IN_RANGE: 'success',
      RECORDED: 'success',
      FAILED: 'danger',
      OUT_OF_RANGE: 'danger',
      PENDING: 'muted',
    },
    outcome,
  );
}

// نتیجه کالیبراسیون: قبول سبز، مشروط زرد، رد قرمز.
export function calibrationResultTone(result?: string | null): StatusTone {
  return toneOf({ GREEN: 'success', YELLOW: 'warning', RED: 'danger' }, result);
}

// ---- سطح خطر (AEM، پیش‌بینی خرابی، فراخوان، گزارش اشکال) ----
// بالا و بحرانی هر دو قرمزند و متن نشان آن‌ها را از هم جدا می‌کند؛
// متوسط زرد، کم سبز (در مقیاس شدت گزارش اشکال کم خاکستری است و
// آن صفحه از severityLevelTone استفاده می‌کند).
export function riskLevelTone(level?: string | null): StatusTone {
  return toneOf(
    { CRITICAL: 'danger', HIGH: 'danger', MEDIUM: 'warning', LOW: 'success' },
    level,
  );
}

export function severityLevelTone(level?: string | null): StatusTone {
  return toneOf(
    { CRITICAL: 'danger', HIGH: 'warning', MEDIUM: 'info', LOW: 'muted' },
    level,
  );
}

// ---- فراخوان (Recall) ----
export function recallStatusTone(status?: string | null): StatusTone {
  return toneOf({ OPEN: 'warning', CLOSED: 'muted' }, status);
}

export function recallActionTone(action?: string | null): StatusTone {
  return toneOf(
    {
      IDENTIFIED: 'danger',
      OUT_OF_SERVICE: 'warning',
      CORRECTED: 'info',
      RETURNED_TO_SERVICE: 'success',
    },
    action,
  );
}

// ---- قرارداد و گارانتی ----
export function contractExpiryTone(state?: string | null): StatusTone {
  return toneOf(
    {
      ACTIVE: 'success',
      EXPIRING: 'warning',
      EXPIRED: 'danger',
      UPCOMING: 'info',
      TERMINATED: 'muted',
      RENEWED: 'muted',
      NONE: 'muted',
    },
    state,
  );
}

// ---- دستگاه جایگزین ----
export function loanerStateTone(state?: string | null): StatusTone {
  return toneOf(
    {
      AVAILABLE: 'success',
      IN_USE: 'info',
      HAS_LOANER: 'info',
      OVERDUE: 'danger',
      OUT_OF_SERVICE: 'muted',
      RETURNED: 'muted',
    },
    state,
  );
}

// ---- پیدا‌نشده / UTL / اسقاط ----
export function missingStateTone(state?: string | null): StatusTone {
  return toneOf(
    {
      SEARCHING: 'warning',
      OVERDUE: 'danger',
      UTL: 'danger',
      FOUND: 'success',
      PENDING: 'info',
      DISPOSAL: 'info',
      APPROVED: 'success',
      REJECTED: 'danger',
      SCRAPPED: 'muted',
    },
    state,
  );
}

// ---- انبار قطعات ----
export function stockStateTone(state?: string | null): StatusTone {
  return toneOf({ OK: 'success', LOW: 'warning', OUT: 'danger' }, state);
}

export function partOrderTone(status?: string | null): StatusTone {
  return toneOf(
    {
      REGISTERED: 'info',
      ORDERED: 'info',
      PARTIAL: 'warning',
      FULFILLED: 'success',
      CANCELLED: 'muted',
    },
    status,
  );
}

// ---- تعمیر یا تعویض (چرخه عمر) ----
export function lifecycleTone(recommendation?: string | null): StatusTone {
  return toneOf(
    {
      CONTINUE_REPAIR: 'success',
      OVERHAUL: 'warning',
      REPLACE: 'danger',
      SCRAP: 'muted',
    },
    recommendation,
  );
}

// ---- اعتباربخشی و گزارش‌ها ----
export function accreditationTone(status?: string | null): StatusTone {
  return toneOf(
    { COMPLETE: 'success', INCOMPLETE: 'warning', OVERDUE: 'danger' },
    status?.toUpperCase(),
  );
}

// ---- اعلان و یادآوری ----
export function notificationTone(status?: string | null): StatusTone {
  return toneOf(
    {
      SENT: 'success',
      FAILED: 'danger',
      NOT_CONFIGURED: 'warning',
      DRY_RUN: 'info',
      SKIPPED: 'muted',
    },
    status,
  );
}

// ---- هشدار پیش‌بینی خرابی و کیفیت داده ----
export function predictionAlertTone(status?: string | null): StatusTone {
  return toneOf({ OPEN: 'warning', ACKNOWLEDGED: 'info' }, status);
}

export function dataQualityTone(quality?: string | null): StatusTone {
  return toneOf({ HIGH: 'success', MEDIUM: 'warning', LOW: 'muted' }, quality);
}

// ---- گزارش اشکال ----
export function bugStatusTone(status?: string | null): StatusTone {
  return toneOf(
    {
      NEW: 'info',
      IN_REVIEW: 'info',
      ANSWERED: 'success',
      CLOSED: 'muted',
    },
    status,
  );
}

// ---- کاربر و ورود داده ----
export function activeTone(active: boolean): StatusTone {
  return active ? 'success' : 'muted';
}

export function validTone(valid: boolean): StatusTone {
  return valid ? 'success' : 'danger';
}
