import { useEffect, useState } from 'react';
import {
  completePmChecklistExecution,
  createPmChecklistCorrectiveWorkOrder,
  getPmChecklistExecution,
  recordPmChecklistStep,
} from '@/features/pm/api.ts';
import { attachmentPreviewUrl, uploadAttachment } from '@/shared/api/attachments.ts';
import type { PmChecklistExecution, PmChecklistStepResult } from '@/features/pm/types.ts';
import {
  PM_CHECKLIST_STATUS_LABELS,
  PM_STEP_OUTCOME_LABELS,
  showAllowedRange,
} from '@/features/pm/labels.ts';
import { showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { pmChecklistTone, pmStepOutcomeTone } from '@/shared/lib/status.ts';

/** عکس پیوست (راهنما/نتیجه) با توکن خوانده و نمایش داده می‌شود. */
export function PmPhoto({ id, alt }: { id: number; alt: string }) {
  const [url, setUrl] = useState<string | null>(null);
  useEffect(() => {
    let alive = true;
    attachmentPreviewUrl(id)
      .then((u) => {
        if (alive) setUrl(u);
      })
      .catch(() => undefined);
    return () => {
      alive = false;
    };
  }, [id]);
  if (!url) return <span className="pm-photo-loading">در حال دریافت عکس…</span>;
  return <img className="pm-photo" src={url} alt={alt} />;
}

interface StepInput {
  passed: string;
  measured: string;
  text: string;
  note: string;
}

function inputOf(step: PmChecklistStepResult): StepInput {
  return {
    passed:
      step.passed === true ? 'yes' : step.passed === false ? 'no' : '',
    measured: step.measuredValue != null ? String(step.measuredValue) : '',
    text: step.textValue ?? '',
    note: step.note ?? '',
  };
}

/**
 * اجرای مرحله‌به‌مرحله چک‌لیست PM تصویری (گام ۷): تکنسین هر مرحله را با
 * عکس راهنما می‌بیند، نتیجه (انجام شد/نشد، عدد اندازه‌گیری با محدوده
 * مجاز، یا متن) و عکس نتیجه را ثبت می‌کند؛ مرحله ناموفق یا خارج از
 * محدوده همان‌جا هشدار می‌دهد و دکمه ساخت دستور کار اصلاحی دارد.
 */
export default function PmChecklistRunner({
  execution,
  onChange,
  onOpenWorkOrder,
}: {
  execution: PmChecklistExecution;
  onChange: (execution: PmChecklistExecution) => void;
  onOpenWorkOrder?: (id: number) => void;
}) {
  const [current, setCurrent] = useState(() => {
    const firstPending = execution.steps.findIndex(
      (s) => s.outcome === 'PENDING',
    );
    return firstPending >= 0 ? firstPending : 0;
  });
  const [inputs, setInputs] = useState<Record<number, StepInput>>(() =>
    Object.fromEntries(execution.steps.map((s) => [s.id, inputOf(s)])),
  );
  const [notes, setNotes] = useState('');
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const step = execution.steps[current];
  const inProgress = execution.status === 'IN_PROGRESS';
  const input = inputs[step.id] ?? inputOf(step);

  function setInput(patch: Partial<StepInput>) {
    setInputs((prev) => ({
      ...prev,
      [step.id]: { ...(prev[step.id] ?? inputOf(step)), ...patch },
    }));
  }

  async function handleRecord() {
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const updated = await recordPmChecklistStep(execution.id, step.id, {
        passed:
          step.resultType === 'PASS_FAIL'
            ? input.passed === 'yes'
              ? true
              : input.passed === 'no'
                ? false
                : null
            : null,
        measuredValue:
          step.resultType === 'MEASUREMENT'
            ? input.measured.trim() === ''
              ? null
              : Number(input.measured.replace(',', '.'))
            : null,
        textValue: step.resultType === 'TEXT' ? input.text : null,
        note: input.note || null,
      });
      onChange(updated);
      const recorded = updated.steps[current];
      if (recorded.warning) {
        setNotice(
          `هشدار: مرحله «${recorded.title}» ${
            recorded.outcome === 'FAILED'
              ? 'انجام نشد'
              : 'خارج از محدوده مجاز است'
          }؛ به سرپرست نت اعلان رفت. می‌توانید برای همین مرحله دستور کار اصلاحی بسازید.`,
        );
      } else if (current < updated.steps.length - 1) {
        setCurrent(current + 1);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'ثبت نتیجه مرحله انجام نشد.');
    } finally {
      setSaving(false);
    }
  }

  async function handlePhoto(file: File | null) {
    if (!file) return;
    setSaving(true);
    setError(null);
    try {
      await uploadAttachment(
        'PM_EXECUTION_STEP',
        step.id,
        'PM_RESULT_PHOTO',
        `عکس نتیجه مرحله «${step.title}»`,
        '',
        file,
      );
      onChange(await getPmChecklistExecution(execution.id));
      setNotice('عکس نتیجه این مرحله ثبت شد.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'آپلود عکس انجام نشد.');
    } finally {
      setSaving(false);
    }
  }

  async function handleCorrective() {
    setSaving(true);
    setError(null);
    try {
      const updated = await createPmChecklistCorrectiveWorkOrder(
        execution.id,
        step.id,
      );
      onChange(updated);
      setNotice(
        `دستور کار اصلاحی ${updated.steps[current].correctiveWorkOrderNo} ساخته شد.`,
      );
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'ساخت دستور کار اصلاحی انجام نشد.',
      );
    } finally {
      setSaving(false);
    }
  }

  async function handleComplete() {
    setSaving(true);
    setError(null);
    setNotice(null);
    try {
      const updated = await completePmChecklistExecution(execution.id, notes);
      onChange(updated);
      setNotice(
        updated.status === 'COMPLETED_WITH_ISSUES'
          ? `چک‌لیست با ${toFaDigits(updated.issueCount)} مرحله ناموفق/خارج از محدوده تمام شد و در پرونده دستگاه ثبت شد.`
          : 'چک‌لیست PM کامل و بدون ایراد تمام شد و در پرونده دستگاه ثبت شد.',
      );
    } catch (err) {
      setError(err instanceof Error ? err.message : 'تمام‌کردن چک‌لیست انجام نشد.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div className="pm-runner">
      <div className="pm-runner-head">
        <div>
          <strong>{execution.templateName}</strong>
          <div className="pm-runner-meta">
            {execution.equipmentName} ({execution.equipmentCode})
            {execution.workOrderNo && ` · دستور کار ${execution.workOrderNo}`}
            {execution.performedByName &&
              ` · انجام‌دهنده: ${execution.performedByName}`}
            {' · '}
            {showJalaliDateTime(execution.startedAt)}
          </div>
        </div>
        <StatusBadge
          tone={pmChecklistTone(execution.status)}
          label={PM_CHECKLIST_STATUS_LABELS[execution.status]}
        />
      </div>

      <div
        className="pm-progress"
        role="progressbar"
        aria-valuenow={execution.recordedCount}
        aria-valuemax={execution.totalSteps}
      >
        <div
          className="pm-progress-bar"
          style={{
            width: `${execution.totalSteps === 0 ? 0 : (execution.recordedCount / execution.totalSteps) * 100}%`,
          }}
        />
      </div>
      <p className="pm-progress-text">
        {toFaDigits(execution.recordedCount)} از {toFaDigits(execution.totalSteps)}{' '}
        مرحله ثبت شده
        {execution.issueCount > 0 &&
          ` · ${toFaDigits(execution.issueCount)} مرحله ناموفق/خارج از محدوده`}
      </p>

      <div className="chip-row" role="group" aria-label="مرحله‌های چک‌لیست">
        {execution.steps.map((s, index) => (
          <button
            key={s.id}
            type="button"
            className={`chip${index === current ? ' active' : ''}${s.warning ? ' chip-warning' : ''}`}
            onClick={() => setCurrent(index)}
          >
            {toFaDigits(index + 1)}. {s.title}
            {s.outcome !== 'PENDING' &&
              ` — ${PM_STEP_OUTCOME_LABELS[s.outcome]}`}
          </button>
        ))}
      </div>

      {notice && (
        <p className={step.warning ? 'pm-warning-box' : 'form-success'} role="alert">
          {notice}
        </p>
      )}
      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
        </div>
      )}

      <section className="pm-step-card">
        <h3>
          مرحله {toFaDigits(current + 1)} از {toFaDigits(execution.totalSteps)}:{' '}
          {step.title}
        </h3>
        {step.description && <p className="pm-step-desc">{step.description}</p>}
        {step.resultType === 'MEASUREMENT' && (
          <p className="pm-step-range">{showAllowedRange(step)}</p>
        )}

        {step.guidePhotoIds.length > 0 && (
          <div className="pm-photo-row">
            {step.guidePhotoIds.map((id) => (
              <figure key={id} className="pm-photo-figure">
                <PmPhoto id={id} alt={`عکس راهنمای مرحله ${step.title}`} />
                <figcaption>عکس راهنما</figcaption>
              </figure>
            ))}
          </div>
        )}

        {step.outcome !== 'PENDING' && (
          <p
            className={step.warning ? 'pm-warning-box' : 'form-success'}
            role={step.warning ? 'alert' : undefined}
          >
            نتیجه ثبت‌شده:{' '}
            <StatusBadge
              tone={pmStepOutcomeTone(step.outcome)}
              label={PM_STEP_OUTCOME_LABELS[step.outcome]}
            />
            {step.resultType === 'MEASUREMENT' &&
              step.measuredValue != null &&
              ` — ${toFaDigits(step.measuredValue)}${step.unit ? ` ${step.unit}` : ''} (${showAllowedRange(step)})`}
            {step.textValue && ` — ${step.textValue}`}
            {step.recordedByName && ` · ${step.recordedByName}`}
            {step.recordedAt && ` · ${showJalaliDateTime(step.recordedAt)}`}
          </p>
        )}

        {inProgress && execution.canExecute && (
          <div className="form form-grid">
            {step.resultType === 'PASS_FAIL' && (
              <div className="field form-span">
                <span>نتیجه مرحله</span>
                <div className="chip-row">
                  <button
                    type="button"
                    className={`chip${input.passed === 'yes' ? ' active' : ''}`}
                    onClick={() => setInput({ passed: 'yes' })}
                  >
                    انجام شد
                  </button>
                  <button
                    type="button"
                    className={`chip${input.passed === 'no' ? ' active chip-warning' : ''}`}
                    onClick={() => setInput({ passed: 'no' })}
                  >
                    انجام نشد
                  </button>
                </div>
              </div>
            )}
            {step.resultType === 'MEASUREMENT' && (
              <label className="field">
                <span>عدد اندازه‌گیری{step.unit ? ` (${step.unit})` : ''}</span>
                <input
                  type="number"
                  dir="ltr"
                  step="any"
                  value={input.measured}
                  onChange={(e) => setInput({ measured: e.target.value })}
                  placeholder={showAllowedRange(step)}
                />
              </label>
            )}
            {step.resultType === 'TEXT' && (
              <label className="field form-span">
                <span>متن مشاهده</span>
                <textarea
                  rows={2}
                  value={input.text}
                  onChange={(e) => setInput({ text: e.target.value })}
                  placeholder="مشاهده خود را بنویسید"
                />
              </label>
            )}
            <label className="field form-span">
              <span>توضیح (اختیاری)</span>
              <input
                type="text"
                value={input.note}
                onChange={(e) => setInput({ note: e.target.value })}
                placeholder="مثلاً قطعه تعویض شد"
              />
            </label>
            <div className="form-span pm-step-actions">
              <button
                type="button"
                className="btn"
                disabled={saving}
                onClick={() => void handleRecord()}
              >
                {saving ? 'در حال ثبت…' : 'ثبت نتیجه این مرحله'}
              </button>
              <label className="btn btn-outline pm-photo-upload">
                عکس نتیجه{step.photoRequired ? ' (الزامی)' : ''}
                <input
                  type="file"
                  accept="image/*"
                  capture="environment"
                  hidden
                  disabled={saving}
                  onChange={(e) => {
                    void handlePhoto(e.target.files?.[0] ?? null);
                    e.target.value = '';
                  }}
                />
              </label>
            </div>
          </div>
        )}

        {step.photoIds.length > 0 && (
          <div className="pm-photo-row">
            {step.photoIds.map((id) => (
              <figure key={id} className="pm-photo-figure">
                <PmPhoto id={id} alt={`عکس نتیجه مرحله ${step.title}`} />
                <figcaption>عکس نتیجه</figcaption>
              </figure>
            ))}
          </div>
        )}
        {step.photoRequired && step.photoIds.length === 0 && inProgress && (
          <p className="pm-warning-box" role="alert">
            عکس نتیجه این مرحله الزامی است؛ قبل از تمام‌کردن چک‌لیست عکس بگیرید.
          </p>
        )}

        {step.warning && (
          <div className="pm-warning-box" role="alert">
            <p>
              هشدار: این مرحله{' '}
              {step.outcome === 'FAILED'
                ? 'انجام نشد'
                : `خارج از محدوده مجاز است (${showAllowedRange(step)})`}
              .
            </p>
            {step.correctiveWorkOrderNo ? (
              <p>
                دستور کار اصلاحی ساخته شده است:{' '}
                {onOpenWorkOrder && step.correctiveWorkOrderId ? (
                  <button
                    type="button"
                    className="link-button"
                    onClick={() => onOpenWorkOrder(step.correctiveWorkOrderId!)}
                  >
                    {step.correctiveWorkOrderNo}
                  </button>
                ) : (
                  step.correctiveWorkOrderNo
                )}
              </p>
            ) : (
              inProgress &&
              execution.canExecute && (
                <button
                  type="button"
                  className="btn btn-gold"
                  disabled={saving}
                  onClick={() => void handleCorrective()}
                >
                  ساخت دستور کار اصلاحی برای این مرحله
                </button>
              )
            )}
          </div>
        )}

        <div className="pm-step-nav">
          <button
            type="button"
            className="btn btn-outline btn-small"
            disabled={current === 0}
            onClick={() => setCurrent(current - 1)}
          >
            مرحله قبل
          </button>
          <button
            type="button"
            className="btn btn-outline btn-small"
            disabled={current >= execution.steps.length - 1}
            onClick={() => setCurrent(current + 1)}
          >
            مرحله بعد
          </button>
        </div>
      </section>

      {inProgress && execution.canExecute && (
        <section className="pm-complete-box">
          <label className="field">
            <span>توضیح پایانی چک‌لیست (اختیاری)</span>
            <textarea
              rows={2}
              value={notes}
              onChange={(e) => setNotes(e.target.value)}
              placeholder="جمع‌بندی سرویس دوره‌ای"
            />
          </label>
          <button
            type="button"
            className="btn btn-gold"
            disabled={saving}
            onClick={() => void handleComplete()}
          >
            تمام‌کردن چک‌لیست و ثبت در پرونده دستگاه
          </button>
          {execution.recordedCount < execution.totalSteps && (
            <p className="form-note">
              هنوز {toFaDigits(execution.totalSteps - execution.recordedCount)}{' '}
              مرحله ثبت نشده است.
            </p>
          )}
        </section>
      )}
      {!inProgress && execution.notes && (
        <p className="form-note">توضیح پایانی: {execution.notes}</p>
      )}
    </div>
  );
}
