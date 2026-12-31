import { useEffect, useState } from 'react';
import { listPmChecklistExecutionsForEquipment } from '@/features/pm/api.ts';
import type { PmChecklistExecution } from '@/features/pm/types.ts';
import {
  PM_CHECKLIST_STATUS_LABELS,
  PM_STEP_OUTCOME_LABELS,
  showAllowedRange,
} from '@/features/pm/labels.ts';
import { showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import { PmPhoto } from '@/features/pm/components/PmChecklistRunner.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { pmChecklistTone, pmStepOutcomeTone } from '@/shared/lib/status.ts';

/**
 * سابقه اجرای چک‌لیست PM در پرونده دستگاه (گام ۷): هر اجرا با تاریخ شمسی،
 * انجام‌دهنده و نتیجه همه مرحله‌ها و عکس‌های نتیجه.
 */
export default function PmChecklistHistory({
  equipmentId,
}: {
  equipmentId: number;
}) {
  const [executions, setExecutions] = useState<PmChecklistExecution[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [openId, setOpenId] = useState<number | null>(null);

  useEffect(() => {
    let alive = true;
    listPmChecklistExecutionsForEquipment(equipmentId)
      .then((items) => {
        if (alive) setExecutions(items);
      })
      .catch((err: unknown) => {
        if (alive) {
          setError(
            err instanceof Error
              ? err.message
              : 'دریافت سابقه چک‌لیست PM انجام نشد.',
          );
        }
      })
      .finally(() => {
        if (alive) setLoading(false);
      });
    return () => {
      alive = false;
    };
  }, [equipmentId]);

  if (loading) return <p className="loading">در حال دریافت سابقه چک‌لیست PM…</p>;
  if (error) {
    return (
      <div className="error-box" role="alert">
        <p>{error}</p>
      </div>
    );
  }
  if (executions.length === 0) {
    return (
      <p className="empty-note">
        هنوز چک‌لیست PM برای این دستگاه اجرا نشده است.
      </p>
    );
  }

  return (
    <ul className="pm-history">
      {executions.map((execution) => (
        <li key={execution.id} className="pm-history-item">
          <button
            type="button"
            className="pm-history-head"
            aria-expanded={openId === execution.id}
            onClick={() =>
              setOpenId(openId === execution.id ? null : execution.id)
            }
          >
            <span>
              <strong>{execution.templateName}</strong>
              <span className="pm-runner-meta">
                {' '}
                · {showJalaliDateTime(execution.completedAt ?? execution.startedAt)}
                {execution.performedByName &&
                  ` · انجام‌دهنده: ${execution.performedByName}`}
                {execution.workOrderNo &&
                  ` · دستور کار ${execution.workOrderNo}`}
                {` · ${toFaDigits(execution.recordedCount)} از ${toFaDigits(execution.totalSteps)} مرحله`}
                {execution.issueCount > 0 &&
                  ` · ${toFaDigits(execution.issueCount)} ایراد`}
              </span>
            </span>
            <StatusBadge
              tone={pmChecklistTone(execution.status)}
              label={PM_CHECKLIST_STATUS_LABELS[execution.status]}
            />
          </button>
          {openId === execution.id && (
            <div className="pm-history-body">
              {execution.notes && <p>توضیح پایانی: {execution.notes}</p>}
              <ol className="pm-history-steps">
                {execution.steps.map((step) => (
                  <li
                    key={step.id}
                    className={step.warning ? 'pm-history-step-warning' : ''}
                  >
                    <div>
                      <strong>{step.title}</strong> —{' '}
                      <StatusBadge
                        tone={pmStepOutcomeTone(step.outcome)}
                        label={PM_STEP_OUTCOME_LABELS[step.outcome]}
                      />
                      {step.resultType === 'MEASUREMENT' &&
                        step.measuredValue != null &&
                        `: ${toFaDigits(step.measuredValue)}${step.unit ? ` ${step.unit}` : ''} (${showAllowedRange(step)})`}
                      {step.textValue && `: ${step.textValue}`}
                      {step.note && <div>توضیح: {step.note}</div>}
                      {step.correctiveWorkOrderNo && (
                        <div>
                          دستور کار اصلاحی: {step.correctiveWorkOrderNo}
                        </div>
                      )}
                      {step.recordedAt && (
                        <div className="pm-runner-meta">
                          {step.recordedByName} ·{' '}
                          {showJalaliDateTime(step.recordedAt)}
                        </div>
                      )}
                    </div>
                    {step.photoIds.length > 0 && (
                      <div className="pm-photo-row">
                        {step.photoIds.map((id) => (
                          <figure key={id} className="pm-photo-figure">
                            <PmPhoto
                              id={id}
                              alt={`عکس نتیجه مرحله ${step.title}`}
                            />
                            <figcaption>عکس نتیجه</figcaption>
                          </figure>
                        ))}
                      </div>
                    )}
                  </li>
                ))}
              </ol>
            </div>
          )}
        </li>
      ))}
    </ul>
  );
}
