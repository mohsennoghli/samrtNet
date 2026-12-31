import { useEffect, useState } from 'react';
import {
  addLifecycleDecision,
  getEquipmentLifecycle,
  updateLifecycleSettings,
} from '@/features/lifecycle/api.ts';
import type { LifecycleDetail } from '@/features/lifecycle/types.ts';
import { workOrderStatusLabel } from '@/features/work-orders/labels.ts';
import {
  formatMoney,
  showJalaliDate,
  showJalaliDateTime,
  toFaDigits,
} from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import {
  contractExpiryTone,
  lifecycleTone,
  workOrderStatusTone,
} from '@/shared/lib/status.ts';

/** نشان پیشنهاد چرخه عمر با همان رنگ‌های یکدست وضعیت‌ها. */
export function LifecycleBadge({ value, label }: { value: string; label: string }) {
  return <StatusBadge tone={lifecycleTone(value)} label={label} />;
}

function faNumber(value?: number | null, suffix = ''): string {
  if (value == null) return '—';
  return `${toFaDigits(String(value).replace('.', '٫'))}${suffix}`;
}

function faPct(value?: number | null): string {
  if (value == null) return '—';
  return `${toFaDigits(String(value).replace('.', '٫'))}٪`;
}

const DECISION_OPTIONS = [
  { value: 'CONTINUE_REPAIR', label: 'ادامه تعمیر' },
  { value: 'OVERHAUL', label: 'بازسازی / اورهال' },
  { value: 'REPLACE', label: 'تعویض' },
  { value: 'SCRAP', label: 'اسقاط / خروج از سرویس' },
];

/**
 * پنل تعمیر یا تعویض یک دستگاه (گام ۱۵): شاخص و پیشنهاد با دلیل،
 * تفکیک هزینه انباشته و ۱۲ ماه اخیر، سهم قراردادها و دستور کارهای
 * تعمیری، سابقه تصمیم‌های مدیر و فرم ویرایش عمر مفید/قیمت جایگزینی
 * و ثبت تصمیم برای سرپرست و مدیر.
 */
export default function LifecyclePanel({
  equipmentId,
  canManage,
  onChanged,
}: {
  equipmentId: number;
  canManage?: boolean;
  onChanged?: () => void;
}) {
  const [detail, setDetail] = useState<LifecycleDetail | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [purchasePrice, setPurchasePrice] = useState('');
  const [expectedLife, setExpectedLife] = useState('');
  const [replacementCost, setReplacementCost] = useState('');
  const [decision, setDecision] = useState('CONTINUE_REPAIR');
  const [reason, setReason] = useState('');

  function applyDetail(result: LifecycleDetail) {
    setDetail(result);
    setPurchasePrice(
      result.row.purchasePrice != null ? String(Math.round(result.row.purchasePrice)) : '',
    );
    setExpectedLife(
      result.row.expectedLifeYears != null ? String(result.row.expectedLifeYears) : '',
    );
    setReplacementCost(
      result.row.replacementCost != null
        ? String(Math.round(result.row.replacementCost))
        : '',
    );
    setDecision(result.row.recommendation);
  }

  useEffect(() => {
    let alive = true;
    setDetail(null);
    setError(null);
    getEquipmentLifecycle(equipmentId)
      .then((result) => {
        if (alive) applyDetail(result);
      })
      .catch((err: unknown) => {
        if (alive) {
          setError(
            err instanceof Error
              ? err.message
              : 'دریافت محاسبه تعمیر یا تعویض ممکن نشد.',
          );
        }
      });
    return () => {
      alive = false;
    };
  }, [equipmentId]);

  async function saveSettings() {
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      const result = await updateLifecycleSettings(equipmentId, {
        purchasePrice: purchasePrice.trim() ? Number(purchasePrice) : null,
        expectedLifeYears: expectedLife.trim() ? Number(expectedLife) : null,
        replacementCost: replacementCost.trim()
          ? Number(replacementCost)
          : null,
      });
      applyDetail(result);
      setMessage('قیمت خرید، عمر مفید و قیمت جایگزینی ذخیره و پیشنهاد دوباره حساب شد.');
      onChanged?.();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'ذخیره ممکن نشد.');
    } finally {
      setBusy(false);
    }
  }

  async function saveDecision() {
    if (!reason.trim()) {
      setError('دلیل تصمیم را بنویسید.');
      return;
    }
    setBusy(true);
    setError(null);
    setMessage(null);
    try {
      const result = await addLifecycleDecision(equipmentId, {
        decision,
        reason: reason.trim(),
      });
      applyDetail(result);
      setReason('');
      setMessage('تصمیم مدیر با دلیل و تاریخ در سابقه دستگاه ثبت شد.');
      onChanged?.();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'ثبت تصمیم ممکن نشد.');
    } finally {
      setBusy(false);
    }
  }

  if (error && !detail) return <p className="empty-note">{error}</p>;
  if (!detail) return <p className="loading">در حال حساب‌کردن هزینه و پیشنهاد…</p>;
  const row = detail.row;

  return (
    <div className="lifecycle-panel">
      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
        </div>
      )}
      {message && (
        <div className="success-box" role="status">
          <p>{message}</p>
        </div>
      )}
      <p className="lifecycle-headline">
        پیشنهاد سامانه:{' '}
        <LifecycleBadge value={row.recommendation} label={row.recommendationLabel} />{' '}
        شاخص تعمیر/تعویض <strong>{faPct(row.ratioReplacementPct)}</strong> قیمت
        جایگزینی ({faPct(row.ratioPurchasePct)} قیمت خرید)، امتیاز اولویت{' '}
        {toFaDigits(row.priorityScore)} از ۱۰۰.
      </p>
      <p className="field-hint">{row.explanation}</p>

      <div className="lifecycle-grid">
        <div>
          <h3>عمر دستگاه</h3>
          <ul className="lifecycle-facts">
            <li>تاریخ خرید: {row.purchaseDate ? showJalaliDate(row.purchaseDate) : '—'}</li>
            <li>قیمت خرید: {formatMoney(row.purchasePrice)}</li>
            <li>عمر مفید مورد انتظار: {faNumber(row.expectedLifeYears, ' سال')}</li>
            <li>سن دستگاه: {faNumber(row.ageYears, ' سال')}</li>
            <li>
              عمر باقی‌مانده:{' '}
              {row.remainingLifeYears == null
                ? '—'
                : row.remainingLifeYears < 0
                  ? `${faNumber(-row.remainingLifeYears, ' سال')} از پایان عمر مفید گذشته`
                  : faNumber(row.remainingLifeYears, ' سال')}
            </li>
            <li>قیمت جایگزینی تخمینی: {formatMoney(row.replacementCost)}</li>
            <li>
              کلاس خطر: {row.riskClassLabel ?? '—'}
              {row.aemScore != null ? `، AEM ${toFaDigits(row.aemScore)}` : ''}
            </li>
            <li>
              پوشش: {row.warrantyActive ? 'گارانتی فعال' : 'بدون گارانتی فعال'}
              {'، '}
              {row.activeContract ? 'قرارداد سرویس فعال' : 'بدون قرارداد فعال'}
            </li>
            {row.sameModelCount > 1 && (
              <li>{toFaDigits(row.sameModelCount)} دستگاه هم‌مدل در سامانه هست.</li>
            )}
          </ul>
        </div>
        <div>
          <h3>هزینه انباشته تعمیر</h3>
          <ul className="lifecycle-facts">
            <li>قطعات خالص از برگشت: {formatMoney(row.partsCost)}</li>
            <li>اجرت دستور کارها: {formatMoney(row.laborCost)}</li>
            <li>سهم قرارداد سرویس: {formatMoney(row.contractCost)}</li>
            <li>
              <strong>جمع هزینه انباشته: {formatMoney(row.accumulatedCost)}</strong>
            </li>
            <li>
              هزینه ۱۲ ماه اخیر: {formatMoney(row.last12Cost)} (
              {faPct(row.last12RatioPct)} قیمت جایگزینی)
            </li>
            <li>
              از آن: قطعه {formatMoney(row.last12PartsCost)}، اجرت{' '}
              {formatMoney(row.last12LaborCost)}، قرارداد{' '}
              {formatMoney(row.last12ContractCost)}
            </li>
          </ul>
        </div>
        <div>
          <h3>خرابی و زمان خواب</h3>
          <ul className="lifecycle-facts">
            <li>
              خرابی: {toFaDigits(row.failuresTotal)} مورد در کل،{' '}
              {toFaDigits(row.failures12)} در ۱۲ ماه اخیر،{' '}
              {toFaDigits(row.failuresPrev12)} در ۱۲ ماه پیش از آن
            </li>
            <li>روند خرابی: {row.trendLabel}</li>
            <li>
              زمان خواب ثبت‌شده: {faNumber(row.downtimeHours, ' ساعت')} در کل،{' '}
              {faNumber(row.downtime12Hours, ' ساعت')} در ۱۲ ماه اخیر
            </li>
            {row.lowStockParts.length > 0 && (
              <li>
                قطعه مرتبط زیر حداقل موجودی: {row.lowStockParts.join('، ')}
              </li>
            )}
          </ul>
        </div>
      </div>

      <h3>دلیل‌های پیشنهاد</h3>
      <ul className="lifecycle-reasons">
        {row.reasons.map((item) => (
          <li key={item}>{item}</li>
        ))}
      </ul>

      {detail.contractShares.length > 0 && (
        <>
          <h3>سهم قراردادهای سرویس در هزینه</h3>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>قرارداد</th>
                  <th>شرکت</th>
                  <th>وضعیت</th>
                  <th>بازه</th>
                  <th>سهم دستگاه</th>
                  <th>سهم ۱۲ ماه اخیر</th>
                </tr>
              </thead>
              <tbody>
                {detail.contractShares.map((share) => (
                  <tr key={share.contractNo}>
                    <td>
                      {share.contractNo}
                      {share.title ? ` — ${share.title}` : ''}
                    </td>
                    <td>{share.vendorName ?? '—'}</td>
                    <td>
                      <StatusBadge
                        tone={contractExpiryTone(share.status)}
                        icon="shield"
                        label={share.statusLabel}
                      />
                    </td>
                    <td>
                      {share.startDate ? showJalaliDate(share.startDate) : '—'} تا{' '}
                      {share.endDate ? showJalaliDate(share.endDate) : '—'}
                    </td>
                    <td>{formatMoney(share.shareAmount)}</td>
                    <td>{formatMoney(share.last12ShareAmount)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}

      {detail.repairCosts.length > 0 && (
        <>
          <h3>دستور کارهای تعمیری و هزینه‌شان</h3>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>دستور کار</th>
                  <th>تاریخ</th>
                  <th>وضعیت</th>
                  <th>اجرت</th>
                  <th>هزینه قطعات</th>
                  <th>زمان خواب (ساعت)</th>
                </tr>
              </thead>
              <tbody>
                {detail.repairCosts.map((cost) => (
                  <tr key={cost.woNo}>
                    <td>{cost.woNo}</td>
                    <td>{showJalaliDate(cost.openedAt.slice(0, 10))}</td>
                    <td>
                      {cost.statusLabel ? (
                        <StatusBadge
                          tone={workOrderStatusTone(cost.statusLabel)}
                          label={workOrderStatusLabel({
                            status: cost.statusLabel,
                          })}
                        />
                      ) : (
                        '—'
                      )}
                    </td>
                    <td>{formatMoney(cost.laborCost)}</td>
                    <td>{formatMoney(cost.partsCost)}</td>
                    <td>{faNumber(cost.downtimeHours)}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}

      <h3>سابقه تصمیم‌های مدیر</h3>
      {detail.decisions.length === 0 ? (
        <p className="empty-note">
          هنوز تصمیمی برای این دستگاه ثبت نشده است؛ پیشنهاد خودکار بالا جای
          تصمیم مدیر را نمی‌گیرد.
        </p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>تصمیم مدیر</th>
                <th>پیشنهاد خودکار همان لحظه</th>
                <th>دلیل</th>
                <th>تصمیم‌گیرنده</th>
                <th>تاریخ</th>
              </tr>
            </thead>
            <tbody>
              {detail.decisions.map((item) => (
                <tr key={item.id}>
                  <td>
                    <LifecycleBadge value={item.decision} label={item.decisionLabel} />
                  </td>
                  <td>{item.suggestedDecisionLabel ?? '—'}</td>
                  <td>{item.reason}</td>
                  <td>{item.decidedByName ?? '—'}</td>
                  <td>{showJalaliDateTime(item.decidedAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {canManage && (
        <div className="lifecycle-forms">
          <div className="missing-form">
            <h3>ویرایش قیمت خرید، عمر مفید و قیمت جایگزینی</h3>
            <div className="loaner-form-grid">
              <label className="field">
                <span>قیمت خرید (تومان)</span>
                <input
                  inputMode="numeric"
                  value={purchasePrice}
                  onChange={(e) => setPurchasePrice(e.target.value.replace(/[^\d]/g, ''))}
                  placeholder="مثلاً 2500000000"
                />
              </label>
              <label className="field">
                <span>عمر مفید مورد انتظار (سال)</span>
                <input
                  inputMode="numeric"
                  value={expectedLife}
                  onChange={(e) => setExpectedLife(e.target.value.replace(/[^\d]/g, ''))}
                  placeholder="مثلاً 10"
                />
              </label>
              <label className="field">
                <span>قیمت جایگزینی تخمینی (تومان)</span>
                <input
                  inputMode="numeric"
                  value={replacementCost}
                  onChange={(e) =>
                    setReplacementCost(e.target.value.replace(/[^\d]/g, ''))
                  }
                  placeholder="مثلاً 4000000000"
                />
              </label>
            </div>
            <button type="button" className="btn" disabled={busy} onClick={saveSettings}>
              ذخیره و حساب دوباره پیشنهاد
            </button>
          </div>

          <div className="missing-form">
            <h3>ثبت تصمیم مدیر</h3>
            <div className="loaner-form-grid">
              <label className="field">
                <span>تصمیم انتخاب‌شده</span>
                <select value={decision} onChange={(e) => setDecision(e.target.value)}>
                  {DECISION_OPTIONS.map((option) => (
                    <option key={option.value} value={option.value}>
                      {option.label}
                    </option>
                  ))}
                </select>
              </label>
              <label className="field">
                <span>دلیل تصمیم (الزامی)</span>
                <input
                  value={reason}
                  onChange={(e) => setReason(e.target.value)}
                  placeholder="چرا این تصمیم گرفته شد؟"
                />
              </label>
            </div>
            <button type="button" className="btn" disabled={busy} onClick={saveDecision}>
              ثبت تصمیم در سابقه دستگاه
            </button>
          </div>
        </div>
      )}
    </div>
  );
}
