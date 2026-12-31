// برچسب‌های فارسی این ماژول؛ همه رشته‌های نمایشی فارسی می‌مانند.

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
