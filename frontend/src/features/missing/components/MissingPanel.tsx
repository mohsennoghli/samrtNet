import { useCallback, useEffect, useState } from 'react';
import { getEquipmentMissing } from '@/features/missing/api.ts';
import type { EquipmentMissing, MissingCase } from '@/features/missing/types.ts';
import { showJalaliDate, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import Icon from '@/shared/components/icons.tsx';

/**
 * نشان پیدا نشد/UTL روی کارت دستگاه (گام ۱۲): پرونده باز جستجو یا
 * UTL با مهلت و معوق بودن، و درخواست اسقاط در انتظار تأیید.
 */
export function MissingBadge({
  missingState,
  searchDeadline,
  searchOverdue,
  daysMissing,
  pendingDisposal,
}: {
  missingState?: string | null;
  searchDeadline?: string | null;
  searchOverdue?: boolean;
  daysMissing?: number | null;
  pendingDisposal?: boolean;
}) {
  if (missingState === 'UTL') {
    return (
      <span
        className="missing-badge missing-UTL"
        title="UTL (Unable To Locate) — دستگاه بعد از جستجوی کامل پیدا نشده است"
      >
        <Icon name="alert" className="missing-badge-icon" />
        UTL — پیدا نشد
        {daysMissing != null ? ` (${toFaDigits(daysMissing)} روز)` : ''}
        {pendingDisposal ? ' · اسقاط در انتظار تأیید' : ''}
      </span>
    );
  }
  if (missingState === 'SEARCHING') {
    return (
      <span
        className={`missing-badge missing-${searchOverdue ? 'OVERDUE' : 'SEARCHING'}`}
        title={
          searchDeadline
            ? `مهلت جستجو: ${showJalaliDate(searchDeadline)}`
            : 'در حال جستجو'
        }
      >
        <Icon name="alert" className="missing-badge-icon" />
        {searchOverdue ? 'پیدا نشد — جستجوی معوق' : 'پیدا نشد — در حال جستجو'}
        {daysMissing != null ? ` (${toFaDigits(daysMissing)} روز)` : ''}
      </span>
    );
  }
  if (pendingDisposal) {
    return (
      <span
        className="missing-badge missing-DISPOSAL"
        title="درخواست اسقاط این دستگاه در انتظار تأیید سرپرست است"
      >
        <Icon name="alert" className="missing-badge-icon" />
        اسقاط در انتظار تأیید
      </span>
    );
  }
  return null;
}

function daysText(item: MissingCase): string {
  if (item.state === 'UTL') {
    return ` · ${toFaDigits(item.daysMissing)} روز از گزارش گذشته`;
  }
  if (item.daysLeft == null) return '';
  if (item.daysLeft < 0) {
    return ` · ${toFaDigits(-item.daysLeft)} روز معوق`;
  }
  if (item.daysLeft === 0) return ' · مهلت جستجو امروز';
  return ` · ${toFaDigits(item.daysLeft)} روز تا مهلت جستجو`;
}

/**
 * پنل پیدا نشد/UTL و اسقاط در پرونده دستگاه (گام ۱۲): پرونده باز
 * با آخرین محل و مسئول و مهلت جستجو، سابقه پرونده‌های پیدا نشد و
 * درخواست‌های اسقاط با دلیل و تأیید/رد؛ سابقه دستگاه پاک نمی‌شود.
 */
export default function MissingPanel({
  equipmentId,
  onOpenMissing,
}: {
  equipmentId: number;
  onOpenMissing?: () => void;
}) {
  const [data, setData] = useState<EquipmentMissing | null>(null);
  const [error, setError] = useState<string | null>(null);

  const load = useCallback(() => {
    getEquipmentMissing(equipmentId)
      .then(setData)
      .catch((err: unknown) => {
        setError(
          err instanceof Error
            ? err.message
            : 'دریافت سابقه پیدا نشد و اسقاط دستگاه ممکن نشد.',
        );
      });
  }, [equipmentId]);

  useEffect(load, [load]);

  if (error) return <p className="empty-note">{error}</p>;
  if (!data) {
    return <p className="empty-note">در حال دریافت سابقه پیدا نشد و اسقاط…</p>;
  }

  const open = data.openCase;

  return (
    <div className="missing-panel">
      <div className="loaner-panel-head">
        {open ? (
          <span
            className={`missing-badge missing-${
              open.state === 'UTL' ? 'UTL' : open.overdue ? 'OVERDUE' : 'SEARCHING'
            }`}
          >
            <Icon name="alert" className="missing-badge-icon" />
            {open.stateLabel}
            {daysText(open)}
          </span>
        ) : data.equipmentStatus === 'SCRAPPED' ? (
          <span className="missing-badge missing-SCRAPPED">
            اسقاط‌شده و حذف‌شده از دارایی — سابقه نگه داشته شده است
          </span>
        ) : (
          <span className="empty-note">
            پرونده پیدا نشد بازی برای این دستگاه نیست.
          </span>
        )}
        {onOpenMissing && (
          <button
            type="button"
            className="btn btn-outline"
            onClick={onOpenMissing}
          >
            مدیریت پیدا نشد، UTL و اسقاط
          </button>
        )}
      </div>

      {open && (
        <div
          className={`loaner-open-box${open.overdue || open.state === 'UTL' ? ' loaner-open-overdue' : ''}`}
          role="alert"
        >
          <strong>
            {open.state === 'UTL'
              ? 'این دستگاه UTL است (Unable To Locate) و هنوز پیدا نشده است.'
              : 'این دستگاه پیدا نشده و جستجوی آن در جریان است.'}
          </strong>
          <span>
            آخرین محل مشاهده: {open.lastKnownLocationName ?? '—'}
            {open.lastSeenDate
              ? ` در ${showJalaliDate(open.lastSeenDate)}`
              : ''}
            ؛ گزارش‌دهنده {open.reportedByName ?? '—'} در{' '}
            {showJalaliDateTime(open.reportedAt)}؛ مسئول جستجو{' '}
            {open.searchResponsibleName ?? '—'}؛ مهلت جستجو{' '}
            {showJalaliDate(open.searchDeadline)}
            {daysText(open)}؛ {toFaDigits(open.attemptCount)} تلاش جستجو
            ثبت شده است.
          </span>
          {open.description && <span>{open.description}</span>}
          {open.utlNote && <span>دلیل تأیید UTL: {open.utlNote}</span>}
        </div>
      )}

      <h3>سابقه پرونده‌های پیدا نشد</h3>
      {data.cases.length === 0 ? (
        <p className="empty-note">پرونده پیدا نشدی برای این دستگاه ثبت نشده است.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>وضعیت پرونده</th>
                <th>آخرین محل و مشاهده</th>
                <th>گزارش‌دهنده و تاریخ</th>
                <th>مسئول و مهلت جستجو</th>
                <th>تلاش جستجو</th>
                <th>نتیجه</th>
              </tr>
            </thead>
            <tbody>
              {data.cases.map((item) => (
                <tr
                  key={item.id}
                  className={
                    item.overdue || item.state === 'UTL'
                      ? 'contract-row-expired'
                      : undefined
                  }
                >
                  <td>
                    <span
                      className={`missing-badge missing-${
                        item.state === 'SEARCHING' && item.overdue
                          ? 'OVERDUE'
                          : item.state
                      }`}
                    >
                      {item.stateLabel}
                    </span>
                  </td>
                  <td>
                    {item.lastKnownLocationName ?? '—'}
                    <div className="contract-previous">
                      {item.lastSeenDate
                        ? showJalaliDate(item.lastSeenDate)
                        : '—'}
                    </div>
                  </td>
                  <td>
                    {item.reportedByName ?? '—'}
                    <div className="contract-previous">
                      {showJalaliDateTime(item.reportedAt)}
                    </div>
                  </td>
                  <td>
                    {item.searchResponsibleName ?? '—'}
                    <div className="contract-previous">
                      مهلت: {showJalaliDate(item.searchDeadline)}
                      {daysText(item)}
                    </div>
                  </td>
                  <td>{toFaDigits(item.attemptCount)}</td>
                  <td>
                    {item.state === 'FOUND' ? (
                      <>
                        پیدا شد در {item.foundLocationName ?? '—'}
                        <div className="contract-previous">
                          {item.foundConditionLabel ?? ''}
                          {item.foundAt
                            ? ` · ${showJalaliDateTime(item.foundAt)}`
                            : ''}
                        </div>
                        {item.foundNote && (
                          <div className="contract-previous">
                            {item.foundNote}
                          </div>
                        )}
                      </>
                    ) : item.state === 'UTL' ? (
                      <>
                        تأیید UTL: {item.utlApprovedByName ?? '—'}
                        <div className="contract-previous">
                          {item.utlNote ?? ''}
                        </div>
                      </>
                    ) : item.state === 'SCRAPPED' ? (
                      'با تأیید اسقاط از دارایی حذف شد'
                    ) : (
                      'در حال جستجو'
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h3>سابقه اسقاط و حذف از دارایی</h3>
      {data.disposals.length === 0 ? (
        <p className="empty-note">درخواست اسقاطی برای این دستگاه ثبت نشده است.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>وضعیت درخواست</th>
                <th>دلیل اسقاط</th>
                <th>درخواست‌دهنده و تاریخ</th>
                <th>تصمیم‌گیرنده و تاریخ</th>
                <th>توضیح تصمیم</th>
              </tr>
            </thead>
            <tbody>
              {data.disposals.map((item) => (
                <tr key={item.id}>
                  <td>
                    <span className={`missing-badge missing-${item.state}`}>
                      {item.stateLabel}
                    </span>
                  </td>
                  <td>
                    {item.reasonLabel}
                    <div className="contract-previous">{item.reasonNote}</div>
                  </td>
                  <td>
                    {item.requestedByName ?? '—'}
                    <div className="contract-previous">
                      {showJalaliDateTime(item.requestedAt)}
                    </div>
                  </td>
                  <td>
                    {item.decidedByName ?? '—'}
                    <div className="contract-previous">
                      {item.decidedAt
                        ? showJalaliDateTime(item.decidedAt)
                        : 'در انتظار تأیید'}
                    </div>
                  </td>
                  <td>{item.decisionNote ?? '—'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
