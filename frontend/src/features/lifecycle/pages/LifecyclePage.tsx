import { useCallback, useEffect, useState } from 'react';
import {
  downloadLifecycleReportExcel,
  getLifecycleOptions,
  getLifecycleReport,
} from '@/features/lifecycle/api.ts';
import type { LifecycleOptions, LifecycleReport } from '@/features/lifecycle/types.ts';
import LifecyclePanel, { LifecycleBadge } from '@/features/lifecycle/components/LifecyclePanel.tsx';
import { formatMoneyShort, toFaDigits } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { equipmentStatusTone, riskLevelTone } from '@/shared/lib/status.ts';

const RISK_CLASS_LABELS: Record<string, string> = {
  CLASS_I: 'کلاس I',
  CLASS_IIA: 'کلاس IIa',
  CLASS_IIB: 'کلاس IIb',
  CLASS_III: 'کلاس III',
};

function faPct(value?: number | null): string {
  if (value == null) return '—';
  return `${toFaDigits(String(value).replace('.', '٫'))}٪`;
}

function faYears(value?: number | null): string {
  if (value == null) return '—';
  return `${toFaDigits(String(value).replace('.', '٫'))} سال`;
}

/**
 * صفحه «تعمیر یا تعویض» (گام ۱۵): آمار پیشنهادها، فهرست اولویت‌دار
 * دستگاه‌ها با فیلتر پیشنهاد/بخش/کلاس خطر و جستجو، جزئیات محاسبه
 * هر دستگاه با دلیل‌های پیشنهاد و سابقه تصمیم مدیر و گزارش اکسل
 * راست‌چین چندشیتی.
 */
export default function LifecyclePage({
  canManage,
  onOpenEquipment,
}: {
  canManage?: boolean;
  onOpenEquipment?: (id: number) => void;
}) {
  const [options, setOptions] = useState<LifecycleOptions | null>(null);
  const [report, setReport] = useState<LifecycleReport | null>(null);
  const [recommendation, setRecommendation] = useState('');
  const [locationId, setLocationId] = useState('');
  const [riskClass, setRiskClass] = useState('');
  const [q, setQ] = useState('');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const result = await getLifecycleReport({
        recommendation: recommendation || undefined,
        locationId: locationId ? Number(locationId) : null,
        riskClass: riskClass || undefined,
        q: q || undefined,
      });
      setReport(result);
      setError(null);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'دریافت گزارش ممکن نشد.',
      );
    } finally {
      setLoading(false);
    }
  }, [recommendation, locationId, riskClass, q]);

  useEffect(() => {
    getLifecycleOptions()
      .then(setOptions)
      .catch(() => setOptions(null));
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const stats = report?.stats;

  return (
    <div className="lifecycle-page">
      <div className="page-head">
        <div>
          <h1>تعمیر یا تعویض</h1>
          <p className="page-subtitle">
            هزینه انباشته تعمیر هر دستگاه (قطعات خالص از برگشت + اجرت دستور
            کارها + سهم قرارداد سرویس) نسبت به قیمت خرید و قیمت جایگزینی، عمر
            باقی‌مانده و پیشنهاد ادامه تعمیر، بازسازی، تعویض یا اسقاط با
            دلیل‌های روشن. تصمیم نهایی با مدیر است و در سابقه دستگاه ثبت
            می‌شود.
          </p>
        </div>
        <div className="page-head-actions">
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => {
              downloadLifecycleReportExcel().catch((err: unknown) =>
                setError(
                  err instanceof Error ? err.message : 'دانلود اکسل ممکن نشد.',
                ),
              );
            }}
          >
            دانلود گزارش اکسل
          </button>
        </div>
      </div>

      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
        </div>
      )}

      {stats && (
        <div className="stats-strip">
          <div className="stat-card">
            <span className="stat-label">همه دستگاه‌ها</span>
            <span className="stat-value">{toFaDigits(stats.equipmentTotal)}</span>
          </div>
          <div className="stat-card">
            <span className="stat-label">ادامه تعمیر</span>
            <span className="stat-value">{toFaDigits(stats.continueRepair)}</span>
          </div>
          <div className="stat-card">
            <span className="stat-label">بازسازی / اورهال</span>
            <span className="stat-value">{toFaDigits(stats.overhaul)}</span>
          </div>
          <div className="stat-card stat-alert">
            <span className="stat-label">تعویض</span>
            <span className="stat-value">{toFaDigits(stats.replace)}</span>
          </div>
          <div className="stat-card stat-alert">
            <span className="stat-label">اسقاط / خروج از سرویس</span>
            <span className="stat-value">{toFaDigits(stats.scrap)}</span>
          </div>
          <div className="stat-card">
            <span className="stat-label">کاندید اقدام</span>
            <span className="stat-value">{toFaDigits(stats.candidates)}</span>
          </div>
          <div className="stat-card">
            <span className="stat-label">جمع هزینه انباشته تعمیر</span>
            <span className="stat-value">
              {formatMoneyShort(stats.accumulatedCostTotal)}
            </span>
          </div>
          <div className="stat-card">
            <span className="stat-label">هزینه تعمیر ۱۲ ماه اخیر</span>
            <span className="stat-value">
              {formatMoneyShort(stats.last12CostTotal)}
            </span>
          </div>
          <div className="stat-card">
            <span className="stat-label">بودجه جایگزینی کاندیدهای تعویض</span>
            <span className="stat-value">
              {formatMoneyShort(stats.replacementBudget)}
            </span>
          </div>
          <div className="stat-card">
            <span className="stat-label">تصمیم ثبت‌شده مدیر</span>
            <span className="stat-value">{toFaDigits(stats.decisionsTotal)}</span>
          </div>
        </div>
      )}

      {stats &&
        (stats.withoutPurchasePrice > 0 ||
          stats.withoutReplacementCost > 0 ||
          stats.withoutExpectedLife > 0) && (
          <p className="field-hint">
            داده ناقص: {toFaDigits(stats.withoutPurchasePrice)} دستگاه بدون
            قیمت خرید، {toFaDigits(stats.withoutReplacementCost)} دستگاه بدون
            قیمت جایگزینی و {toFaDigits(stats.withoutExpectedLife)} دستگاه
            بدون عمر مفید است؛ پیشنهاد آن‌ها بدون این عددها حساب شده است.
          </p>
        )}

      <div className="loaner-filters">
        <label className="field">
          <span>پیشنهاد</span>
          <select
            value={recommendation}
            onChange={(e) => setRecommendation(e.target.value)}
          >
            <option value="">همه پیشنهادها</option>
            {(options?.recommendations ?? []).map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        </label>
        <label className="field">
          <span>بخش</span>
          <select value={locationId} onChange={(e) => setLocationId(e.target.value)}>
            <option value="">همه بخش‌ها</option>
            {(options?.locations ?? []).map((location) => (
              <option key={location.id} value={location.id}>
                {location.name}
              </option>
            ))}
          </select>
        </label>
        <label className="field">
          <span>کلاس خطر</span>
          <select value={riskClass} onChange={(e) => setRiskClass(e.target.value)}>
            <option value="">همه کلاس‌ها</option>
            {(options?.riskClasses ?? []).map((value) => (
              <option key={value} value={value}>
                {RISK_CLASS_LABELS[value] ?? value}
              </option>
            ))}
          </select>
        </label>
        <label className="field loaner-search">
          <span>جستجو</span>
          <input
            value={q}
            onChange={(e) => setQ(e.target.value)}
            placeholder="کد، نام، مدل یا بخش"
          />
        </label>
      </div>

      {loading && !report ? (
        <p className="loading">در حال دریافت گزارش…</p>
      ) : report && report.rows.length === 0 ? (
        <p className="empty-note">دستگاهی با این فیلترها پیدا نشد.</p>
      ) : (
        report && (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>اولویت</th>
                  <th>دستگاه</th>
                  <th>بخش</th>
                  <th>سن / عمر باقی‌مانده</th>
                  <th>هزینه انباشته</th>
                  <th>شاخص به جایگزینی</th>
                  <th>هزینه ۱۲ ماه اخیر</th>
                  <th>خرابی ۱۲ ماه (روند)</th>
                  <th>کلاس خطر / AEM</th>
                  <th>پیشنهاد</th>
                  <th>آخرین تصمیم مدیر</th>
                  <th>جزئیات</th>
                </tr>
              </thead>
              <tbody>
                {report.rows.map((row, index) => (
                  <tr key={row.equipmentId}>
                    <td>
                      {toFaDigits(index + 1)} ({toFaDigits(row.priorityScore)})
                    </td>
                    <td>
                      <strong>{row.name}</strong>
                      <br />
                      {row.code}
                      {row.manufacturerName || row.model
                        ? ` — ${row.manufacturerName ?? ''} ${row.model ?? ''}`
                        : ''}
                      <br />
                      <StatusBadge
                        tone={equipmentStatusTone(row.status)}
                        label={row.statusLabel}
                      />
                    </td>
                    <td>{row.locationName ?? '—'}</td>
                    <td>
                      {faYears(row.ageYears)} /{' '}
                      {row.remainingLifeYears != null &&
                      row.remainingLifeYears < 0
                        ? `${faYears(-row.remainingLifeYears)} گذشته از عمر مفید`
                        : faYears(row.remainingLifeYears)}
                    </td>
                    <td>{formatMoneyShort(row.accumulatedCost)}</td>
                    <td>
                      <strong>{faPct(row.ratioReplacementPct)}</strong>
                      <br />
                      <span className="field-hint">
                        {faPct(row.ratioPurchasePct)} قیمت خرید
                      </span>
                    </td>
                    <td>
                      {formatMoneyShort(row.last12Cost)}
                      <br />
                      <span className="field-hint">
                        {faPct(row.last12RatioPct)} جایگزینی
                      </span>
                    </td>
                    <td>
                      {toFaDigits(row.failures12)} ({row.trendLabel})
                    </td>
                    <td>
                      {row.riskClassLabel ? (
                        <StatusBadge
                          tone={riskLevelTone(row.riskClass)}
                          label={`${row.riskClassLabel}${row.aemScore != null ? ` / AEM ${toFaDigits(row.aemScore)}` : ''}`}
                        />
                      ) : (
                        '—'
                      )}
                    </td>
                    <td>
                      <LifecycleBadge
                        value={row.recommendation}
                        label={row.recommendationLabel}
                      />
                    </td>
                    <td>
                      {row.latestDecision ? (
                        <LifecycleBadge
                          value={row.latestDecision.decision}
                          label={row.latestDecision.decisionLabel}
                        />
                      ) : (
                        'ثبت نشده'
                      )}
                    </td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-outline"
                        onClick={() =>
                          setSelectedId(
                            selectedId === row.equipmentId
                              ? null
                              : row.equipmentId,
                          )
                        }
                      >
                        {selectedId === row.equipmentId ? 'بستن' : 'محاسبه'}
                      </button>{' '}
                      {onOpenEquipment && (
                        <button
                          type="button"
                          className="btn btn-outline"
                          onClick={() => onOpenEquipment(row.equipmentId)}
                        >
                          پرونده
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )
      )}

      {selectedId != null && (
        <section className="detail-section">
          <h2>جزئیات محاسبه دستگاه</h2>
          <LifecyclePanel
            equipmentId={selectedId}
            canManage={canManage}
            onChanged={() => void load()}
          />
        </section>
      )}
    </div>
  );
}
