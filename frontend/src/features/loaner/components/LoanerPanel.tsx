import { useCallback, useEffect, useState } from 'react';
import { getEquipmentLoaner } from '@/features/loaner/api.ts';
import type { EquipmentLoaner, LoanerAssignment } from '@/features/loaner/types.ts';
import { showJalaliDate, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import Icon from '@/shared/components/icons.tsx';

/**
 * نشان دستگاه جایگزین روی کارت دستگاه (گام ۱۱): برای خود دستگاه
 * استخر «جایگزین موجود/در استفاده/خارج از سرویس» و برای دستگاه
 * اصلی که جایگزین دارد «جایگزین دارد: کد»؛ معوق قرمز است.
 */
export function LoanerBadge({
  loaner,
  loanerState,
  loanerStateLabel,
  loanerForEquipmentCode,
  loanerDepartmentName,
  loanerOverdue,
  hasLoanerCode,
  hasLoanerOverdue,
}: {
  loaner?: boolean;
  loanerState?: string | null;
  loanerStateLabel?: string | null;
  loanerForEquipmentCode?: string | null;
  loanerDepartmentName?: string | null;
  loanerOverdue?: boolean;
  hasLoanerCode?: string | null;
  hasLoanerOverdue?: boolean;
}) {
  if (loaner && loanerState) {
    return (
      <span
        className={`loaner-badge loaner-${loanerOverdue ? 'OVERDUE' : loanerState}`}
        title={
          loanerState === 'IN_USE'
            ? `جایگزین ${loanerForEquipmentCode ?? ''} در ${loanerDepartmentName ?? ''}${loanerOverdue ? ' — برگشت معوق' : ''}`
            : loanerStateLabel ?? ''
        }
      >
        <Icon name="swap" className="loaner-badge-icon" />
        {loanerOverdue ? 'جایگزین معوق' : (loanerStateLabel ?? loanerState)}
      </span>
    );
  }
  if (hasLoanerCode) {
    return (
      <span
        className={`loaner-badge loaner-${hasLoanerOverdue ? 'OVERDUE' : 'HAS_LOANER'}`}
        title={
          hasLoanerOverdue
            ? 'برگشت دستگاه جایگزین این دستگاه معوق شده است'
            : 'برای این دستگاه در حال تعمیر، دستگاه جایگزین در بخش است'
        }
      >
        <Icon name="swap" className="loaner-badge-icon" />
        جایگزین دارد: {hasLoanerCode}
        {hasLoanerOverdue ? ' (معوق)' : ''}
      </span>
    );
  }
  return null;
}

function daysText(assignment: LoanerAssignment): string {
  if (assignment.state === 'RETURNED') {
    return assignment.durationDays == null
      ? ''
      : ` · ${toFaDigits(assignment.durationDays)} روز در بخش بود`;
  }
  if (assignment.daysLeft == null) return '';
  if (assignment.daysLeft < 0) {
    return ` · ${toFaDigits(-assignment.daysLeft)} روز معوق`;
  }
  if (assignment.daysLeft === 0) return ' · برگشت امروز';
  return ` · ${toFaDigits(assignment.daysLeft)} روز تا برگشت`;
}

/**
 * پنل دستگاه جایگزین و جابه‌جایی در پرونده دستگاه (گام ۱۱): وضعیت
 * استخر و تحویل باز، سابقه تحویل‌های جایگزین (به‌عنوان جایگزین و
 * به‌عنوان دستگاه اصلی) با امضاها و وضعیت سلامت برگشت، و سابقه کامل
 * جابه‌جایی بین بخش‌ها با دلیل، مبدأ/مقصد و مسئول.
 */
export default function LoanerPanel({
  equipmentId,
  onOpenLoaners,
}: {
  equipmentId: number;
  onOpenLoaners?: () => void;
}) {
  const [data, setData] = useState<EquipmentLoaner | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(() => {
    getEquipmentLoaner(equipmentId)
      .then(setData)
      .catch((err: unknown) => {
        setError(
          err instanceof Error
            ? err.message
            : 'دریافت سابقه جایگزین و جابه‌جایی دستگاه ممکن نشد.',
        );
      });
  }, [equipmentId]);

  useEffect(load, [load]);

  if (error) return <p className="empty-note">{error}</p>;
  if (!data) {
    return <p className="empty-note">در حال دریافت سابقه جایگزین و جابه‌جایی…</p>;
  }

  const open = data.openAsLoaner ?? data.openAsBroken;
  const history = [
    ...data.asLoanerHistory.map((a) => ({ ...a, role: 'جایگزین' })),
    ...data.asBrokenHistory.map((a) => ({ ...a, role: 'دستگاه اصلی' })),
  ].sort((a, b) => b.assignedAt.localeCompare(a.assignedAt));

  return (
    <div className="loaner-panel">
      <div className="loaner-panel-head">
        {data.loaner ? (
          <span
            className={`loaner-badge loaner-${data.openAsLoaner?.overdue ? 'OVERDUE' : data.state}`}
          >
            <Icon name="swap" className="loaner-badge-icon" />
            {data.openAsLoaner?.overdue
              ? 'جایگزین معوق — برگشت‌نشده'
              : data.stateLabel}
          </span>
        ) : data.openAsBroken ? (
          <span
            className={`loaner-badge loaner-${data.openAsBroken.overdue ? 'OVERDUE' : 'HAS_LOANER'}`}
          >
            <Icon name="swap" className="loaner-badge-icon" />
            جایگزین دارد: {data.openAsBroken.loanerEquipmentCode}
            {data.openAsBroken.overdue ? ' (برگشت معوق)' : ''}
          </span>
        ) : (
          <span className="empty-note">
            این دستگاه در استخر جایگزین نیست و الان جایگزینی هم در بخش ندارد.
          </span>
        )}
        {data.loaner && data.homeLocationName && (
          <span className="contract-previous">
            محل استقرار اصلی: {data.homeLocationName}
          </span>
        )}
        {onOpenLoaners && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={onOpenLoaners}
          >
            مدیریت جایگزین‌ها و جابه‌جایی‌ها
          </button>
        )}
      </div>

      {open && (
        <div
          className={`loaner-open-box${open.overdue ? ' loaner-open-overdue' : ''}`}
          role={open.overdue ? 'alert' : undefined}
        >
          <strong>
            {data.openAsLoaner
              ? `این دستگاه جایگزین ${open.brokenEquipmentName} (${open.brokenEquipmentCode}) در ${open.departmentName ?? 'بخش'} است.`
              : `${open.loanerEquipmentName} (${open.loanerEquipmentCode}) جایگزین این دستگاه در ${open.departmentName ?? 'بخش'} است.`}
          </strong>
          <span>
            تحویل {showJalaliDateTime(open.assignedAt)} به{' '}
            {open.receiverName ?? '—'}؛ برگشت مورد انتظار{' '}
            {open.expectedReturnDate
              ? showJalaliDate(open.expectedReturnDate)
              : '—'}
            {daysText(open)}
            {open.workOrderNo ? `؛ دستور کار ${open.workOrderNo}` : ''}
          </span>
        </div>
      )}

      <h3>سابقه تحویل دستگاه جایگزین</h3>
      {history.length === 0 ? (
        <p className="empty-note">تحویل جایگزینی برای این دستگاه ثبت نشده است.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>نقش</th>
                <th>دستگاه جایگزین</th>
                <th>دستگاه اصلی</th>
                <th>بخش</th>
                <th>تحویل</th>
                <th>برگشت مورد انتظار</th>
                <th>وضعیت</th>
                <th>تحویل‌گیرنده و امضا</th>
                <th>برگشت و وضعیت سلامت</th>
              </tr>
            </thead>
            <tbody>
              {history.map((a) => (
                <tr
                  key={`${a.role}-${a.id}`}
                  className={a.overdue ? 'contract-row-expired' : undefined}
                >
                  <td>{a.role}</td>
                  <td>
                    {a.loanerEquipmentName}
                    <div className="contract-previous">
                      {a.loanerEquipmentCode}
                    </div>
                  </td>
                  <td>
                    {a.brokenEquipmentName}
                    <div className="contract-previous">
                      {a.brokenEquipmentCode}
                      {a.workOrderNo ? ` · ${a.workOrderNo}` : ''}
                    </div>
                  </td>
                  <td>{a.departmentName ?? '—'}</td>
                  <td>{showJalaliDateTime(a.assignedAt)}</td>
                  <td>
                    {a.expectedReturnDate
                      ? showJalaliDate(a.expectedReturnDate)
                      : '—'}
                    <div className="contract-previous">{daysText(a)}</div>
                  </td>
                  <td>
                    <span className={`loaner-state-badge loaner-${a.state}`}>
                      {a.stateLabel}
                    </span>
                  </td>
                  <td>
                    {a.receiverName ?? '—'}
                    {a.receiverSignature && (
                      <img
                        className="loaner-signature"
                        src={a.receiverSignature}
                        alt={`امضای ${a.receiverName ?? 'تحویل‌گیرنده'}`}
                      />
                    )}
                  </td>
                  <td>
                    {a.returnedAt ? (
                      <>
                        {showJalaliDateTime(a.returnedAt)}
                        <div className="contract-previous">
                          {a.returnConditionLabel ?? ''}
                          {a.returnReceiverName
                            ? ` · تحویل‌گیرنده برگشت: ${a.returnReceiverName}`
                            : ''}
                        </div>
                        {a.returnNote && (
                          <div className="contract-previous">{a.returnNote}</div>
                        )}
                        {a.returnSignature && (
                          <img
                            className="loaner-signature"
                            src={a.returnSignature}
                            alt="امضای تحویل‌گیرنده برگشت"
                          />
                        )}
                      </>
                    ) : (
                      'برگشت‌نشده'
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h3>سابقه جابه‌جایی بین بخش‌ها</h3>
      {data.transfers.length === 0 ? (
        <p className="empty-note">جابه‌جایی‌ای برای این دستگاه ثبت نشده است.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>تاریخ</th>
                <th>مبدأ</th>
                <th>مقصد</th>
                <th>دلیل</th>
                <th>مسئول جابه‌جایی</th>
                <th>تحویل‌گیرنده</th>
                <th>توضیح</th>
              </tr>
            </thead>
            <tbody>
              {data.transfers.map((t) => (
                <tr key={t.id}>
                  <td>{showJalaliDateTime(t.transferredAt)}</td>
                  <td>{t.fromLocationName ?? '—'}</td>
                  <td>{t.toLocationName}</td>
                  <td>{t.reasonLabel}</td>
                  <td>{t.responsibleUserName ?? '—'}</td>
                  <td>{t.receiverName ?? '—'}</td>
                  <td>{t.reasonNote ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
