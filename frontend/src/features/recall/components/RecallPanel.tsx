import { useEffect, useState } from 'react';
import { getEquipmentRecalls } from '@/features/recall/api.ts';
import type { EquipmentRecalls } from '@/features/recall/types.ts';
import { RECALL_SEVERITY_LABELS } from '@/features/recall/labels.ts';
import { showJalaliDate, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import Icon from '@/shared/components/icons.tsx';

/**
 * نشان هشدار فراخوان روی کارت دستگاه (گام ۹): تا بسته شدن فراخوان
 * می‌ماند؛ قرمز یعنی اقدام روی همین دستگاه تمام نشده و کهربایی یعنی
 * اقدام تمام شده ولی فراخوان هنوز باز است.
 */
export function RecallBadge({
  openRecallCount,
  openRecallPendingCount,
  openRecallSeverity,
}: {
  openRecallCount?: number;
  openRecallPendingCount?: number;
  openRecallSeverity?: string | null;
}) {
  if (!openRecallCount) return null;
  const pending = (openRecallPendingCount ?? 0) > 0;
  return (
    <span
      className={`recall-badge ${pending ? 'recall-pending' : 'recall-done'} recall-sev-${openRecallSeverity ?? 'MEDIUM'}`}
      title={
        pending
          ? 'این دستگاه مشمول فراخوان باز است و اقدامش تمام نشده است'
          : 'اقدام این دستگاه تمام شده ولی فراخوان هنوز بسته نشده است'
      }
    >
      <Icon name="alert" className="recall-badge-icon" />
      فراخوان باز: {toFaDigits(openRecallCount)}
      {openRecallSeverity && (
        <> · خطر {RECALL_SEVERITY_LABELS[openRecallSeverity] ?? openRecallSeverity}</>
      )}
      {pending ? ' · اقدام تمام نشده' : ' · اقدام تمام شده'}
    </span>
  );
}

/**
 * پنل فراخوان‌های دستگاه در پرونده آن (گام ۹): هشدار فراخوان باز با
 * اقدام لازم و مهلت، و سابقه همه فراخوان‌های دستگاه.
 */
export default function RecallPanel({
  equipmentId,
  onOpenRecalls,
}: {
  equipmentId: number;
  onOpenRecalls?: () => void;
}) {
  const [data, setData] = useState<EquipmentRecalls | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    let alive = true;
    getEquipmentRecalls(equipmentId)
      .then((result) => {
        if (alive) setData(result);
      })
      .catch((err: unknown) => {
        if (alive) {
          setError(
            err instanceof Error
              ? err.message
              : 'دریافت فراخوان‌های دستگاه ممکن نشد.',
          );
        }
      });
    return () => {
      alive = false;
    };
  }, [equipmentId]);

  if (error) return <p className="empty-note">{error}</p>;
  if (!data) return <p className="empty-note">در حال دریافت فراخوان‌ها…</p>;
  if (data.items.length === 0) {
    return (
      <p className="empty-note">
        این دستگاه مشمول هیچ فراخوانی نیست.
      </p>
    );
  }

  return (
    <div className="recall-panel">
      {data.openCount > 0 && (
        <div
          className={`recall-warning${data.openPendingCount > 0 ? '' : ' recall-warning-done'}`}
          role="alert"
        >
          <Icon name="alert" />
          <span>
            این دستگاه مشمول {toFaDigits(data.openCount)} فراخوان باز است
            {data.openPendingCount > 0
              ? ` و اقدام روی آن در ${toFaDigits(data.openPendingCount)} فراخوان تمام نشده است.`
              : '؛ اقدام روی آن تمام شده ولی فراخوان هنوز بسته نشده است.'}
          </span>
          {onOpenRecalls && (
            <button type="button" className="btn btn-outline" onClick={onOpenRecalls}>
              مشاهده فراخوان‌ها
            </button>
          )}
        </div>
      )}
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>اطلاعیه</th>
              <th>عنوان فراخوان</th>
              <th>منبع</th>
              <th>شدت خطر</th>
              <th>مهلت اقدام</th>
              <th>وضعیت اقدام این دستگاه</th>
              <th>مسئول پیگیری</th>
              <th>آخرین تغییر</th>
            </tr>
          </thead>
          <tbody>
            {data.items.map((item) => (
              <tr key={item.itemId}>
                <td>{item.referenceNo}</td>
                <td>
                  {item.title}
                  {item.recallStatus === 'CLOSED' && (
                    <span className="recall-closed-tag"> (بسته‌شده)</span>
                  )}
                  {item.requiredAction && item.recallStatus === 'OPEN' && (
                    <div className="recall-required-action">
                      اقدام لازم: {item.requiredAction}
                    </div>
                  )}
                </td>
                <td>{item.sourceTypeLabel}</td>
                <td>
                  <span className={`recall-sev-badge recall-sev-${item.severity}`}>
                    {item.severityLabel}
                  </span>
                </td>
                <td>
                  {item.deadline ? showJalaliDate(item.deadline) : '—'}
                  {item.overdue && (
                    <span className="recall-overdue-tag"> معوق</span>
                  )}
                </td>
                <td>
                  <span className={`recall-action-badge recall-action-${item.actionStatus}`}>
                    {item.actionStatusLabel}
                  </span>
                </td>
                <td>{item.responsibleUserName ?? '—'}</td>
                <td>{showJalaliDateTime(item.statusChangedAt)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
