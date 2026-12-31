// برچسب‌های فارسی این ماژول؛ همه رشته‌های نمایشی فارسی می‌مانند.

import { toFaDigits } from '@/shared/lib/format.ts';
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
