import { useCallback, useEffect, useState } from 'react';
import {
  acknowledgePredictionAlert,
  downloadPredictionReportExcel,
  getPredictionAlerts,
  getPredictionOptions,
  getPredictionReport,
  scanPredictionAlerts,
  updatePredictionSettings,
} from '@/features/prediction/api.ts';
import type {
  PredictionAlertItem,
  PredictionOptions,
  PredictionReport,
  PredictionSettings,
} from '@/features/prediction/types.ts';
import { BarChart } from '@/shared/components/Charts.tsx';
import PredictionPanel, {
  FailureRiskBadge,
} from '@/features/prediction/components/PredictionPanel.tsx';
import { formatMoneyShort, showJalaliDateTime, toFaDigits } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import {
  STATUS_TONE_COLORS,
  dataQualityTone,
  predictionAlertTone,
  riskLevelTone,
} from '@/shared/lib/status.ts';

const LEVEL_FILTERS = [
  { key: '', label: 'همه سطح‌ها' },
  { key: 'CRITICAL', label: 'بحرانی' },
  { key: 'HIGH', label: 'بالا' },
  { key: 'MEDIUM', label: 'متوسط' },
  { key: 'LOW', label: 'کم' },
];

const SORT_OPTIONS = [
  { key: 'scoreDesc', label: 'امتیاز خطر: زیاد به کم' },
  { key: 'scoreAsc', label: 'امتیاز خطر: کم به زیاد' },
  { key: 'failuresDesc', label: 'خرابی ۱۲ ماه اخیر: زیاد به کم' },
  { key: 'mtbfAsc', label: 'MTBF: کم به زیاد' },
];

function faNum(value?: number | null): string {
  if (value == null) return '—';
  return toFaDigits(String(value).replace('.', '٫'));
}

/**
 * صفحه «پیش‌بینی خرابی» (گام ۱۹): امتیاز خطر هر دستگاه روی داده
 * واقعی برنامه با عامل‌های شفاف و دلیل فارسی، آمار سطح‌ها، نمودار
 * توزیع خطر و روند خرابی و پارتو علت‌ها، فهرست پرخرابی و پرخطر با
 * فیلتر بخش/دسته/سطح و جستجو و مرتب‌سازی، پیشنهاد اقدام با لینک
 * صفحه مرتبط، هشدار هم‌مدل‌ها و پرخطرها با لاگ ارسال، تنظیم
 * آستانه‌ها برای سرپرست/مدیر و گزارش اکسل راست‌چین. روش و
 * محدودیت داده در خود صفحه نوشته می‌شود و دقت مدل ادعا نمی‌شود.
 */
export default function PredictionPage({
  canManage,
  onOpenEquipment,
  onNavigate,
}: {
  canManage?: boolean;
  onOpenEquipment?: (id: number) => void;
  onNavigate?: (route: string) => void;
}) {
  const [options, setOptions] = useState<PredictionOptions | null>(null);
  const [report, setReport] = useState<PredictionReport | null>(null);
  const [alerts, setAlerts] = useState<PredictionAlertItem[]>([]);
  const [level, setLevel] = useState('');
  const [locationId, setLocationId] = useState('');
  const [categoryId, setCategoryId] = useState('');
  const [q, setQ] = useState('');
  const [sort, setSort] = useState('scoreDesc');
  const [selectedId, setSelectedId] = useState<number | null>(null);
  const [settingsForm, setSettingsForm] =
    useState<PredictionSettings | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [message, setMessage] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    try {
      const [result, alertRows] = await Promise.all([
        getPredictionReport({
          level: level || undefined,
          locationId: locationId ? Number(locationId) : null,
          categoryId: categoryId ? Number(categoryId) : null,
          q: q || undefined,
          sort,
        }),
        getPredictionAlerts(),
      ]);
      setReport(result);
      setAlerts(alertRows);
      setSettingsForm((prev) => prev ?? result.settings);
      setError(null);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'دریافت پیش‌بینی ممکن نشد.',
      );
    } finally {
      setLoading(false);
    }
  }, [level, locationId, categoryId, q, sort]);

  useEffect(() => {
    getPredictionOptions()
      .then(setOptions)
      .catch(() => setOptions(null));
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  const stats = report?.stats;

  async function runScan() {
    setBusy(true);
    setMessage(null);
    try {
      const result = await scanPredictionAlerts();
      setMessage(result.message);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'بررسی هشدار ممکن نشد.');
    } finally {
      setBusy(false);
    }
  }

  async function saveSettings() {
    if (!settingsForm) return;
    setBusy(true);
    setMessage(null);
    try {
      const saved = await updatePredictionSettings(settingsForm);
      setSettingsForm(saved);
      setMessage('تنظیمات پیش‌بینی خرابی ذخیره شد.');
      await load();
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'ذخیره تنظیمات ممکن نشد.',
      );
    } finally {
      setBusy(false);
    }
  }

  async function ack(alertId: number) {
    setBusy(true);
    try {
      await acknowledgePredictionAlert(alertId);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'ثبت دیده‌شدن ممکن نشد.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="prediction-page">
      <div className="page-head">
        <div>
          <h1>پیش‌بینی خرابی</h1>
          <p className="page-subtitle">
            دستگاه‌های پرخرابی و در خطر خرابی روی داده واقعی همین برنامه:
            امتیاز خطر از سن و عمر باقی‌مانده، تعداد و روند خرابی، MTBF، زمان
            از آخرین خرابی و PM، PM معوق، کلاس خطر و AEM، هزینه و خرابی
            تکراری هم‌مدل‌ها حساب می‌شود و دلیل هر دستگاه دیده می‌شود. وقتی
            دستگاهی خراب شود یا الگوی خرابی هم‌مدل‌ها بالا برود، برای
            هم‌مدل‌ها و مسئولانشان هشدار می‌رود.
          </p>
        </div>
        <div className="page-head-actions">
          {canManage && (
            <button
              type="button"
              className="btn btn-primary"
              disabled={busy}
              onClick={() => void runScan()}
            >
              بررسی هشدارها الان
            </button>
          )}
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => {
              downloadPredictionReportExcel().catch((err: unknown) =>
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
      {message && <p className="success-box">{message}</p>}
      {report && (
        <p className="prediction-method">
          {report.engineLabel}. {report.methodNote}
        </p>
      )}
      {loading && <p className="loading">در حال محاسبه خطر خرابی…</p>}

      {stats && (
        <div className="stats-strip">
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(stats.equipmentTotal)}</span>
            <span className="stat-label">دستگاه در پیش‌بینی</span>
          </div>
          <div className="stat-card stat-alert">
            <span className="stat-value">{toFaDigits(stats.critical)}</span>
            <span className="stat-label">خطر بحرانی</span>
          </div>
          <div className="stat-card stat-alert">
            <span className="stat-value">{toFaDigits(stats.high)}</span>
            <span className="stat-label">خطر بالا</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(stats.medium)}</span>
            <span className="stat-label">خطر متوسط</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(stats.low)}</span>
            <span className="stat-label">خطر کم</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {toFaDigits(stats.frequentFailures)}
            </span>
            <span className="stat-label">
              پرخرابی (۳ خرابی و بیشتر در ۱۲ ماه)
            </span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(stats.pmOverdue)}</span>
            <span className="stat-label">PM معوق</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(stats.openAlerts)}</span>
            <span className="stat-label">هشدار باز</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{faNum(stats.averageScore)}</span>
            <span className="stat-label">میانگین امتیاز خطر</span>
          </div>
        </div>
      )}

      {report && (
        <div className="prediction-charts">
          <section className="detail-section">
            <h2>توزیع سطح خطر</h2>
            <BarChart
              data={[
                { label: 'بحرانی', value: stats?.critical ?? 0, color: STATUS_TONE_COLORS[riskLevelTone('CRITICAL')] },
                { label: 'بالا', value: stats?.high ?? 0, color: STATUS_TONE_COLORS[riskLevelTone('HIGH')] },
                { label: 'متوسط', value: stats?.medium ?? 0, color: STATUS_TONE_COLORS[riskLevelTone('MEDIUM')] },
                { label: 'کم', value: stats?.low ?? 0, color: STATUS_TONE_COLORS[riskLevelTone('LOW')] },
              ]}
            />
          </section>
          <section className="detail-section">
            <h2>روند خرابی ماهانه (۱۲ ماه شمسی اخیر)</h2>
            <BarChart
              data={report.trend.map((month) => ({
                label: month.label,
                value: month.failures,
                color: '#206bc4',
              }))}
            />
            <p className="empty-note">
              هزینه قطعه و اجرت خرابی‌های این بازه در گزارش اکسل ماه‌به‌ماه
              آمده است.
            </p>
          </section>
          <section className="detail-section">
            <h2>علت‌های خرابی — پارتو ۱۲ ماه اخیر</h2>
            {report.pareto.length === 0 ? (
              <p className="empty-note">
                در ۱۲ ماه اخیر خرابی ثبت‌شده‌ای نیست؛ پارتو با داده کم ساخته
                نمی‌شود.
              </p>
            ) : (
              <>
                <BarChart
                  data={report.pareto.map((row) => ({
                    label: row.cause,
                    value: row.failures,
                    color: '#7048e8',
                  }))}
                />
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>علت خرابی</th>
                        <th>تعداد</th>
                        <th>سهم</th>
                        <th>تجمعی</th>
                      </tr>
                    </thead>
                    <tbody>
                      {report.pareto.map((row) => (
                        <tr key={row.cause}>
                          <td>{row.cause}</td>
                          <td>{toFaDigits(row.failures)}</td>
                          <td>{faNum(row.sharePct)}٪</td>
                          <td>{faNum(row.cumulativePct)}٪</td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </>
            )}
          </section>
        </div>
      )}

      <section className="detail-section">
        <h2>دستگاه‌های پرخرابی و پرخطر</h2>
        <div className="prediction-filters">
          <div className="chip-row" role="group" aria-label="سطح خطر">
            {LEVEL_FILTERS.map((filter) => (
              <button
                key={filter.key}
                type="button"
                className={`chip${level === filter.key ? ' active' : ''}`}
                onClick={() => setLevel(filter.key)}
              >
                {filter.label}
              </button>
            ))}
          </div>
          <label className="field">
            <span>بخش</span>
            <select
              value={locationId}
              onChange={(e) => setLocationId(e.target.value)}
            >
              <option value="">همه بخش‌ها</option>
              {options?.locations.map((option) => (
                <option key={option.id} value={option.id}>
                  {option.name}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>دسته</span>
            <select
              value={categoryId}
              onChange={(e) => setCategoryId(e.target.value)}
            >
              <option value="">همه دسته‌ها</option>
              {options?.categories.map((option) => (
                <option key={option.id} value={option.id}>
                  {option.name}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>مرتب‌سازی</span>
            <select value={sort} onChange={(e) => setSort(e.target.value)}>
              {SORT_OPTIONS.map((option) => (
                <option key={option.key} value={option.key}>
                  {option.label}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>جستجو</span>
            <input
              value={q}
              onChange={(e) => setQ(e.target.value)}
              placeholder="نام، کد، مدل، سازنده، بخش…"
            />
          </label>
        </div>

        {!loading && report && report.rows.length === 0 && (
          <p className="empty-note">با این فیلترها دستگاهی نیست.</p>
        )}
        {report && report.rows.length > 0 && (
          <div className="table-wrap">
            <table className="prediction-table">
              <thead>
                <tr>
                  <th>دستگاه</th>
                  <th>بخش / دسته</th>
                  <th>امتیاز و سطح خطر</th>
                  <th>خرابی ۱۲ ماه (روند)</th>
                  <th>MTBF</th>
                  <th>PM</th>
                  <th>هزینه ۱۲ ماه</th>
                  <th>کیفیت داده</th>
                  <th>پیشنهاد اقدام</th>
                  <th>جزئیات</th>
                </tr>
              </thead>
              <tbody>
                {report.rows.map((row) => (
                  <tr key={row.equipmentId}>
                    <td>
                      <strong>{row.name}</strong>
                      <br />
                      <span className="muted">
                        {row.code}
                        {row.model ? ` · ${row.model}` : ''}
                        {row.responsibleName
                          ? ` · مسئول: ${row.responsibleName}`
                          : ''}
                      </span>
                    </td>
                    <td>
                      {row.locationName ?? '—'}
                      <br />
                      <span className="muted">{row.categoryName ?? '—'}</span>
                    </td>
                    <td>
                      <FailureRiskBadge
                        score={row.score}
                        level={row.level}
                        levelLabel={row.levelLabel}
                      />
                    </td>
                    <td>
                      {toFaDigits(row.failures12)} از کل{' '}
                      {toFaDigits(row.failuresTotal)}
                      <br />
                      <span className="muted">{row.trendLabel}</span>
                    </td>
                    <td>
                      {row.mtbfDays == null
                        ? 'داده کافی نیست'
                        : `${faNum(row.mtbfDays)} روز`}
                    </td>
                    <td>
                      {!row.hasActivePmPlan ? (
                        <StatusBadge tone="muted" label="برنامه فعال ندارد" />
                      ) : row.pmOverdueDays && row.pmOverdueDays > 0 ? (
                        <StatusBadge
                          tone="danger"
                          label={`${toFaDigits(row.pmOverdueDays)} روز معوق`}
                        />
                      ) : (
                        <StatusBadge tone="success" label="سررسید نشده" />
                      )}
                    </td>
                    <td>{formatMoneyShort(row.cost12)} تومان</td>
                    <td>
                      <StatusBadge
                        tone={dataQualityTone(row.dataQuality)}
                        label={row.dataQualityLabel}
                      />
                    </td>
                    <td>
                      {row.actions.map((action) => (
                        <div key={action.code}>
                          {onNavigate ? (
                            <button
                              type="button"
                              className="btn btn-outline btn-sm"
                              title={action.detail}
                              onClick={() => onNavigate(action.route)}
                            >
                              {action.label}
                            </button>
                          ) : (
                            action.label
                          )}
                        </div>
                      ))}
                    </td>
                    <td>
                      <button
                        type="button"
                        className="btn btn-outline btn-sm"
                        onClick={() =>
                          setSelectedId(
                            selectedId === row.equipmentId
                              ? null
                              : row.equipmentId,
                          )
                        }
                      >
                        {selectedId === row.equipmentId
                          ? 'بستن محاسبه'
                          : 'جزئیات محاسبه'}
                      </button>
                      {onOpenEquipment && (
                        <button
                          type="button"
                          className="btn btn-outline btn-sm"
                          onClick={() => onOpenEquipment(row.equipmentId)}
                        >
                          پرونده دستگاه
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
        {selectedId != null && (
          <PredictionPanel equipmentId={selectedId} onNavigate={onNavigate} />
        )}
      </section>

      <section className="detail-section">
        <h2>هشدار هم‌مدل‌ها و دستگاه‌های پرخطر</h2>
        <p className="page-subtitle">
          هشدار هنگام خرابی یک دستگاه برای هم‌مدل‌هایش، هنگام بالا رفتن الگوی
          خرابی گروه و برای دستگاه‌های پرخطر ساخته می‌شود؛ اعلان داخل برنامه
          و ایمیل/پیامک از مسیر یادآوری موجود می‌رود (حالت تست تنظیمات
          یادآوری رعایت می‌شود) و دوره خنک‌سازی جلوی تکرار بی‌معنا را
          می‌گیرد.
        </p>
        {alerts.length === 0 ? (
          <p className="empty-note">هشداری ثبت نشده است.</p>
        ) : (
          <div className="table-wrap">
            <table className="prediction-table">
              <thead>
                <tr>
                  <th>هشدار</th>
                  <th>نوع و سطح</th>
                  <th>وضعیت</th>
                  <th>تاریخ</th>
                  <th>لاگ ارسال</th>
                  <th>اقدام</th>
                </tr>
              </thead>
              <tbody>
                {alerts.map((alert) => (
                  <tr key={alert.id}>
                    <td>
                      <strong>{alert.title}</strong>
                      <br />
                      <span className="muted">{alert.message}</span>
                    </td>
                    <td>
                      {alert.alertTypeLabel}
                      <br />
                      <FailureRiskBadge
                        score={alert.score}
                        level={alert.level}
                        levelLabel={alert.levelLabel}
                      />
                    </td>
                    <td>
                      <StatusBadge
                        tone={predictionAlertTone(alert.status)}
                        label={alert.statusLabel}
                      />
                      {alert.acknowledgedByName
                        ? ` — ${alert.acknowledgedByName}`
                        : ''}
                    </td>
                    <td>{showJalaliDateTime(alert.createdAt)}</td>
                    <td>
                      {alert.logs.length === 0
                        ? 'لاگ ارسال نیست'
                        : alert.logs.map((log, index) => (
                            <div key={index} className="muted">
                              {log.recipientName ?? '—'} · {log.channel ?? '—'}{' '}
                              · {log.status ?? '—'}
                            </div>
                          ))}
                    </td>
                    <td>
                      {alert.status === 'OPEN' && (
                        <button
                          type="button"
                          className="btn btn-outline btn-sm"
                          disabled={busy}
                          onClick={() => void ack(alert.id)}
                        >
                          دیده شد
                        </button>
                      )}
                      {onOpenEquipment && (
                        <button
                          type="button"
                          className="btn btn-outline btn-sm"
                          onClick={() => onOpenEquipment(alert.equipmentId)}
                        >
                          پرونده دستگاه
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      {canManage && settingsForm && (
        <section className="detail-section">
          <h2>تنظیم آستانه‌ها و هشدار (سرپرست نت و مدیر)</h2>
          <div className="prediction-settings">
            <label className="field">
              <span>آستانه بحرانی (امتیاز از)</span>
              <input
                type="number"
                min={1}
                max={100}
                value={settingsForm.criticalThreshold}
                onChange={(e) =>
                  setSettingsForm({
                    ...settingsForm,
                    criticalThreshold: Number(e.target.value),
                  })
                }
              />
            </label>
            <label className="field">
              <span>آستانه بالا (امتیاز از)</span>
              <input
                type="number"
                min={1}
                max={100}
                value={settingsForm.highThreshold}
                onChange={(e) =>
                  setSettingsForm({
                    ...settingsForm,
                    highThreshold: Number(e.target.value),
                  })
                }
              />
            </label>
            <label className="field">
              <span>آستانه متوسط (امتیاز از)</span>
              <input
                type="number"
                min={1}
                max={100}
                value={settingsForm.mediumThreshold}
                onChange={(e) =>
                  setSettingsForm({
                    ...settingsForm,
                    mediumThreshold: Number(e.target.value),
                  })
                }
              />
            </label>
            <label className="field">
              <span>خرابی گروه هم‌مدل برای هشدار الگو</span>
              <input
                type="number"
                min={1}
                max={50}
                value={settingsForm.sameModelFailureThreshold}
                onChange={(e) =>
                  setSettingsForm({
                    ...settingsForm,
                    sameModelFailureThreshold: Number(e.target.value),
                  })
                }
              />
            </label>
            <label className="field">
              <span>بازه بررسی الگوی هم‌مدل‌ها (روز)</span>
              <input
                type="number"
                min={7}
                max={365}
                value={settingsForm.sameModelWindowDays}
                onChange={(e) =>
                  setSettingsForm({
                    ...settingsForm,
                    sameModelWindowDays: Number(e.target.value),
                  })
                }
              />
            </label>
            <label className="field">
              <span>دوره خنک‌سازی ضدتکرار هشدار (روز)</span>
              <input
                type="number"
                min={0}
                max={365}
                value={settingsForm.alertCooldownDays}
                onChange={(e) =>
                  setSettingsForm({
                    ...settingsForm,
                    alertCooldownDays: Number(e.target.value),
                  })
                }
              />
            </label>
            <label className="field prediction-settings-check">
              <span>هشدار هم‌مدل‌ها و پرخطرها فعال باشد</span>
              <input
                type="checkbox"
                checked={settingsForm.alertsEnabled}
                onChange={(e) =>
                  setSettingsForm({
                    ...settingsForm,
                    alertsEnabled: e.target.checked,
                  })
                }
              />
            </label>
          </div>
          <button
            type="button"
            className="btn btn-primary"
            disabled={busy}
            onClick={() => void saveSettings()}
          >
            ذخیره تنظیمات
          </button>
        </section>
      )}
    </div>
  );
}
