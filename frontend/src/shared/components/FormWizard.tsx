import { useState } from 'react';
import type { FormEvent, ReactNode } from 'react';
import { toFaDigits } from '@/shared/lib/format.ts';

export interface WizardStep {
  title: string;
  hint?: string;
  /** محتوای همین مرحله؛ داده‌ها در فرم والد نگه داشته می‌شوند تا رفت‌وبرگشت چیزی را پاک نکند. */
  content: ReactNode;
}

export interface SummaryItem {
  label: string;
  value?: string | null;
}

interface FormWizardProps {
  steps: WizardStep[];
  /** خلاصه مرحله آخر؛ مقدار خالی «—» نشان داده می‌شود. */
  summary: SummaryItem[];
  summaryHint?: string;
  /** اعتبارسنجی همان مرحله؛ پیام خطای فارسی یا null. شماره مرحله از صفر است. */
  validateStep?: (step: number) => string | null;
  onSubmit: () => void | Promise<void>;
  submitLabel: string;
  savingLabel?: string;
  saving?: boolean;
  onCancel?: () => void;
  cancelLabel?: string;
  /** خطای سرور/فرم که بالای فرم و در مرحله آخر کنار دکمه ثبت دیده می‌شود. */
  error?: string | null;
  success?: string | null;
  ariaLabel: string;
}

/**
 * فرم کوتاه مرحله‌ای (ظاهر کاربرپسند ۳): نوار پیشرفت، مرحله‌های روشن فارسی،
 * قبلی/بعدی با اعتبارسنجی همان مرحله و خلاصه و تأیید در مرحله آخر.
 * فیلدهای کم‌کاربرد را والد داخل <MoreDetails> می‌گذارد؛ هیچ فیلدی حذف نمی‌شود.
 */
export default function FormWizard({
  steps,
  summary,
  summaryHint,
  validateStep,
  onSubmit,
  submitLabel,
  savingLabel = 'در حال ذخیره…',
  saving = false,
  onCancel,
  cancelLabel = 'انصراف',
  error,
  success,
  ariaLabel,
}: FormWizardProps) {
  const total = steps.length + 1; // + مرحله خلاصه و تأیید
  const [step, setStep] = useState(0);
  const [stepError, setStepError] = useState<string | null>(null);
  const isSummary = step === steps.length;

  function goTo(target: number) {
    if (target === step || saving) return;
    if (target < step) {
      setStepError(null);
      setStep(target);
      return;
    }
    // رفتن به جلو فقط با گذشتن از اعتبارسنجی مرحله‌های میانی
    for (let i = step; i < target && i < steps.length; i += 1) {
      const problem = validateStep?.(i) ?? null;
      if (problem) {
        setStep(i);
        setStepError(problem);
        return;
      }
    }
    setStepError(null);
    setStep(target);
  }

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    if (saving) return;
    if (!isSummary) {
      // Enter در مرحله‌های میانی یعنی «بعدی»، نه ثبت زودهنگام
      goTo(step + 1);
      return;
    }
    for (let i = 0; i < steps.length; i += 1) {
      const problem = validateStep?.(i) ?? null;
      if (problem) {
        setStep(i);
        setStepError(problem);
        return;
      }
    }
    setStepError(null);
    void onSubmit();
  }

  const titles = [...steps.map((s) => s.title), 'خلاصه و تأیید'];
  const percent = Math.round(((step + 1) / total) * 100);

  return (
    <form className="form wizard" onSubmit={handleSubmit} noValidate aria-label={ariaLabel}>
      <div className="wizard-head">
        <ol className="wizard-steps">
          {titles.map((title, i) => (
            <li key={title}>
              <button
                type="button"
                className={`wizard-step${i === step ? ' is-current' : ''}${i < step ? ' is-done' : ''}`}
                aria-current={i === step ? 'step' : undefined}
                disabled={saving}
                onClick={() => goTo(i)}
              >
                <span className="wizard-step-num">{i < step ? '✓' : toFaDigits(i + 1)}</span>
                <span className="wizard-step-title">{title}</span>
              </button>
            </li>
          ))}
        </ol>
        <div
          className="wizard-progress"
          role="progressbar"
          aria-valuemin={0}
          aria-valuemax={100}
          aria-valuenow={percent}
          aria-label={`مرحله ${toFaDigits(step + 1)} از ${toFaDigits(total)}: ${titles[step]}`}
        >
          <span style={{ width: `${percent}%` }} />
        </div>
        <p className="wizard-progress-note">
          مرحله {toFaDigits(step + 1)} از {toFaDigits(total)} — {titles[step]}
        </p>
      </div>

      {error && (
        <p className="form-error" role="alert">
          {error}
        </p>
      )}
      {success && <p className="form-success">{success}</p>}
      {stepError && (
        <p className="form-error" role="alert">
          {stepError}
        </p>
      )}

      {!isSummary && (
        <div className="wizard-body" key={step}>
          {steps[step].hint && <p className="wizard-hint">{steps[step].hint}</p>}
          <div className="form-grid">{steps[step].content}</div>
        </div>
      )}

      {isSummary && (
        <div className="wizard-body">
          <p className="wizard-hint">
            {summaryHint ?? 'اطلاعات واردشده را بررسی کنید؛ برای اصلاح، با «قبلی» برگردید — چیزی پاک نمی‌شود.'}
          </p>
          <dl className="wizard-summary">
            {summary.map((item) => (
              <div key={item.label} className="wizard-summary-row">
                <dt>{item.label}</dt>
                <dd>{item.value?.trim() ? item.value : '—'}</dd>
              </div>
            ))}
          </dl>
        </div>
      )}

      <div className="wizard-actions">
        {step > 0 && (
          <button
            type="button"
            className="btn btn-outline"
            disabled={saving}
            onClick={() => goTo(step - 1)}
          >
            قبلی
          </button>
        )}
        {!isSummary && (
          <button type="submit" className="btn" disabled={saving}>
            بعدی
          </button>
        )}
        {isSummary && (
          <button type="submit" className="btn" disabled={saving}>
            {saving ? savingLabel : submitLabel}
          </button>
        )}
        {onCancel && (
          <button type="button" className="btn btn-outline" disabled={saving} onClick={onCancel}>
            {cancelLabel}
          </button>
        )}
      </div>
    </form>
  );
}

/** بخش بازشونده فیلدهای کم‌کاربرد؛ پیش‌فرض بسته، ولی اگر مقداری از قبل پر شده باشد باز می‌شود. */
export function MoreDetails({
  children,
  defaultOpen = false,
}: {
  children: ReactNode;
  defaultOpen?: boolean;
}) {
  const [open, setOpen] = useState(defaultOpen);
  return (
    <details
      className="wizard-more form-span"
      open={open}
      onToggle={(e) => setOpen(e.currentTarget.open)}
    >
      <summary>جزئیات بیشتر</summary>
      <div className="form-grid wizard-more-grid">{children}</div>
    </details>
  );
}
