import { useCallback, useEffect, useState } from 'react';
import type { FormEvent } from 'react';
import {
  getEquipmentContracts,
  notifyWarrantyExpiry,
  updateEquipmentWarranty,
} from '@/features/contracts/api.ts';
import type { EquipmentContracts } from '@/features/contracts/types.ts';
import { formatMoney, showJalaliDate, toFaDigits } from '@/shared/lib/format.ts';
import Icon from '@/shared/components/icons.tsx';
import { coverageText } from '@/features/contracts/labels.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { contractExpiryTone } from '@/shared/lib/status.ts';

/**
 * نشان پوشش قرارداد/گارانتی روی کارت دستگاه (گام ۱۰): سبز یعنی پوشش
 * فعال، زرد رو به انقضا (۹۰ روز آینده)، قرمز منقضی (معوق) و خاکستری
 * بدون پوشش فعال.
 */
export function CoverageBadge({
  coverageType,
  coverageState,
  coverageStateLabel,
  coverageEnd,
  coverageDaysLeft,
}: {
  coverageType?: string | null;
  coverageState?: string | null;
  coverageStateLabel?: string | null;
  coverageEnd?: string | null;
  coverageDaysLeft?: number | null;
}) {
  if (!coverageState) return null;
  const daysText =
    coverageDaysLeft == null
      ? ''
      : coverageDaysLeft < 0
        ? ` · ${toFaDigits(-coverageDaysLeft)} روز گذشته`
        : coverageDaysLeft === 0
          ? ' · امروز'
          : ` · ${toFaDigits(coverageDaysLeft)} روز مانده`;
  return (
    <StatusBadge
      tone={contractExpiryTone(coverageState)}
      icon="shield"
      title={
        coverageEnd
          ? `پایان پوشش: ${showJalaliDate(coverageEnd)}`
          : 'برای این دستگاه قرارداد یا گارانتی فعالی ثبت نشده است'
      }
      label={
        <>
          {coverageStateLabel ?? coverageType}
          {coverageState !== 'NONE' && daysText}
        </>
      }
    />
  );
}


/**
 * پنل قرارداد سرویس و گارانتی در پرونده دستگاه (گام ۱۰): پوشش جاری و
 * هشدار انقضا، هزینه سالانه جاری و کل هزینه قراردادهای دستگاه، جدول
 * قراردادها با سهم هزینه این دستگاه، و گارانتی با شروع/پایان، شرکت و
 * شرایط و امکان ویرایش و ارسال هشدار برای سرپرست نت/مدیر سیستم.
 */
export default function ContractPanel({
  equipmentId,
  onOpenContracts,
}: {
  equipmentId: number;
  onOpenContracts?: () => void;
}) {
  const [data, setData] = useState<EquipmentContracts | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [warrantyForm, setWarrantyForm] = useState<{
    start: string;
    end: string;
    provider: string;
    terms: string;
  } | null>(null);

  const load = useCallback(() => {
    getEquipmentContracts(equipmentId)
      .then(setData)
      .catch((err: unknown) => {
        setError(
          err instanceof Error
            ? err.message
            : 'دریافت قرارداد و گارانتی دستگاه ممکن نشد.',
        );
      });
  }, [equipmentId]);

  useEffect(load, [load]);

  if (error) return <p className="empty-note">{error}</p>;
  if (!data) return <p className="empty-note">در حال دریافت قرارداد و گارانتی…</p>;

  const warranty = data.warranty;
  const warning =
    data.coverageState === 'EXPIRING' || data.coverageState === 'EXPIRED';

  async function submitWarranty(event: FormEvent) {
    event.preventDefault();
    if (!warrantyForm) return;
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      const next = await updateEquipmentWarranty(equipmentId, {
        warrantyStart: warrantyForm.start || null,
        warrantyEnd: warrantyForm.end || null,
        warrantyProvider: warrantyForm.provider || null,
        warrantyTerms: warrantyForm.terms || null,
      });
      setData(next);
      setWarrantyForm(null);
      setMessage('گارانتی دستگاه ذخیره شد.');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'ذخیره گارانتی ممکن نشد.');
    } finally {
      setBusy(false);
    }
  }

  async function sendWarrantyNotice() {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      const result = await notifyWarrantyExpiry(equipmentId);
      setData(result.equipment);
      setMessage(`هشدار انقضای گارانتی فرستاده شد. ${result.notice.summary}`);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'ارسال هشدار گارانتی ممکن نشد.',
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="contract-panel">
      {warning && (
        <div
          className={`contract-warning${data.coverageState === 'EXPIRED' ? ' contract-warning-expired' : ''}`}
          role="alert"
        >
          <Icon name="alert" />
          <span>
            {data.coverageStateLabel}
            {data.coverageVendor ? ` (${data.coverageVendor})` : ''}
            {data.coverageEnd
              ? ` — پایان پوشش ${showJalaliDate(data.coverageEnd)}`
              : ''}
            {data.daysLeft != null && data.daysLeft < 0
              ? `، ${toFaDigits(-data.daysLeft)} روز گذشته است.`
              : data.daysLeft != null
                ? `، ${toFaDigits(data.daysLeft)} روز مانده است.`
                : ''}
          </span>
          {onOpenContracts && (
            <button
              type="button"
              className="btn btn-outline"
              onClick={onOpenContracts}
            >
              مشاهده قراردادها
            </button>
          )}
        </div>
      )}

      <dl className="spec-grid contract-cost-grid">
        <dt>پوشش جاری</dt>
        <dd>
          <StatusBadge
            tone={contractExpiryTone(data.coverageState)}
            icon="shield"
            label={data.coverageStateLabel}
          />
          {data.coverageVendor ? ` — ${data.coverageVendor}` : ''}
          {data.coverageEnd
            ? ` تا ${showJalaliDate(data.coverageEnd)}`
            : ''}
        </dd>
        <dt>هزینه سالانه جاری قرارداد</dt>
        <dd>{formatMoney(data.currentAnnualCost)}</dd>
        <dt>کل هزینه قراردادهای این دستگاه</dt>
        <dd>{formatMoney(data.totalContractCost)}</dd>
      </dl>

      {message && (
        <p className="form-success" role="status">
          {message}
        </p>
      )}

      <h3 className="contract-panel-subtitle">قراردادهای سرویس این دستگاه</h3>
      {data.contracts.length === 0 ? (
        <p className="empty-note">
          این دستگاه تحت پوشش هیچ قرارداد سرویسی نیست.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>شماره قرارداد</th>
                <th>شرکت طرف قرارداد</th>
                <th>سطح خدمت و پاسخ</th>
                <th>پوشش</th>
                <th>شروع تا پایان</th>
                <th>وضعیت</th>
                <th>سهم هزینه دستگاه</th>
                <th>هزینه سالانه سهم</th>
              </tr>
            </thead>
            <tbody>
              {data.contracts.map((contract) => (
                <tr key={contract.contractId}>
                  <td>
                    {contract.contractNo}
                    {contract.previousContractNo && (
                      <div className="contract-previous">
                        تمدید {contract.previousContractNo}
                      </div>
                    )}
                  </td>
                  <td>
                    {contract.vendorName}
                    {contract.title && (
                      <div className="contract-previous">{contract.title}</div>
                    )}
                  </td>
                  <td>
                    {contract.serviceLevelLabel}
                    {contract.responseTimeHours != null
                      ? ` · پاسخ ${toFaDigits(contract.responseTimeHours)} ساعته`
                      : ''}
                  </td>
                  <td>{coverageText(contract)}</td>
                  <td>
                    {showJalaliDate(contract.startDate)} تا{' '}
                    {showJalaliDate(contract.endDate)}
                    <div className="contract-previous">
                      {contract.daysLeft < 0
                        ? `${toFaDigits(-contract.daysLeft)} روز گذشته`
                        : `${toFaDigits(contract.daysLeft)} روز مانده`}
                    </div>
                  </td>
                  <td>
                    <StatusBadge
                      tone={contractExpiryTone(contract.expiryState)}
                      icon="shield"
                      label={contract.expiryStateLabel}
                    />
                  </td>
                  <td>{formatMoney(contract.shareAmount)}</td>
                  <td>{formatMoney(contract.annualShare)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      <h3 className="contract-panel-subtitle">گارانتی دستگاه</h3>
      <dl className="spec-grid">
        <dt>وضعیت گارانتی</dt>
        <dd>
          <StatusBadge
            tone={contractExpiryTone(warranty.state)}
            icon="shield"
            label={warranty.stateLabel}
          />
        </dd>
        <dt>شروع گارانتی</dt>
        <dd>
          {warranty.warrantyStart
            ? showJalaliDate(warranty.warrantyStart)
            : '—'}
        </dd>
        <dt>پایان گارانتی</dt>
        <dd>
          {warranty.warrantyEnd ? showJalaliDate(warranty.warrantyEnd) : '—'}
          {warranty.daysLeft != null && warranty.warrantyEnd
            ? warranty.daysLeft < 0
              ? ` (${toFaDigits(-warranty.daysLeft)} روز گذشته)`
              : ` (${toFaDigits(warranty.daysLeft)} روز مانده)`
            : ''}
        </dd>
        <dt>شرکت گارانتی‌کننده</dt>
        <dd>{warranty.provider ?? '—'}</dd>
        <dt>شرایط گارانتی</dt>
        <dd>{warranty.terms ?? '—'}</dd>
      </dl>

      {data.canManage && !warrantyForm && (
        <div className="contract-panel-actions">
          <button
            type="button"
            className="btn btn-outline"
            disabled={busy}
            onClick={() =>
              setWarrantyForm({
                start: warranty.warrantyStart ?? '',
                end: warranty.warrantyEnd ?? '',
                provider: warranty.provider ?? '',
                terms: warranty.terms ?? '',
              })
            }
          >
            ویرایش گارانتی
          </button>
          {warranty.warrantyEnd && (
            <button
              type="button"
              className="btn btn-outline"
              disabled={busy}
              onClick={() => void sendWarrantyNotice()}
            >
              ارسال هشدار انقضای گارانتی
            </button>
          )}
        </div>
      )}

      {warrantyForm && (
        <form className="contract-warranty-form" onSubmit={submitWarranty}>
          <div className="form-grid">
            <label className="field">
              <span>شروع گارانتی</span>
              <input
                type="date"
                value={warrantyForm.start}
                onChange={(e) =>
                  setWarrantyForm({ ...warrantyForm, start: e.target.value })
                }
              />
              {warrantyForm.start && (
                <span className="field-hint">
                  {showJalaliDate(warrantyForm.start)}
                </span>
              )}
            </label>
            <label className="field">
              <span>پایان گارانتی</span>
              <input
                type="date"
                value={warrantyForm.end}
                onChange={(e) =>
                  setWarrantyForm({ ...warrantyForm, end: e.target.value })
                }
              />
              {warrantyForm.end && (
                <span className="field-hint">
                  {showJalaliDate(warrantyForm.end)}
                </span>
              )}
            </label>
            <label className="field">
              <span>شرکت گارانتی‌کننده</span>
              <input
                value={warrantyForm.provider}
                onChange={(e) =>
                  setWarrantyForm({
                    ...warrantyForm,
                    provider: e.target.value,
                  })
                }
                placeholder="مثلاً نماینده سازنده"
              />
            </label>
            <label className="field">
              <span>شرایط گارانتی</span>
              <input
                value={warrantyForm.terms}
                onChange={(e) =>
                  setWarrantyForm({ ...warrantyForm, terms: e.target.value })
                }
                placeholder="مثلاً قطعه و اجرت؛ باتری شامل نمی‌شود"
              />
            </label>
          </div>
          <div className="contract-panel-actions">
            <button type="submit" className="btn" disabled={busy}>
              ذخیره گارانتی
            </button>
            <button
              type="button"
              className="btn btn-outline"
              disabled={busy}
              onClick={() => setWarrantyForm(null)}
            >
              انصراف
            </button>
          </div>
        </form>
      )}
    </div>
  );
}
