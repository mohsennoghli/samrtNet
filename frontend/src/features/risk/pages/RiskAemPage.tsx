import { useEffect, useMemo, useState } from 'react';
import {
  downloadRiskReportExcel,
  getEquipmentRisk,
  getRiskReport,
  listRiskAssessments,
} from '@/features/risk/api.ts';
import type { EquipmentRisk, RiskReport, RiskRow } from '@/features/risk/types.ts';
import { EQUIPMENT_STATUS_LABELS } from '@/features/equipment/labels.ts';
import {
  AEM_DECISION_LABELS,
  AEM_RISK_CLASS_LABELS,
  DEVICE_RISK_CLASS_LABELS,
} from '@/features/risk/labels.ts';
import { showJalaliDate, toFaDigits, normalizeFa } from '@/shared/lib/format.ts';
import { RiskBadge, RiskEditModal } from '@/features/risk/components/RiskPanel.tsx';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { equipmentStatusTone, riskLevelTone } from '@/shared/lib/status.ts';

interface RiskAemPageProps {
  canEdit: boolean;
  onOpenEquipment: (id: number) => void;
}

const CLASS_FILTERS = [
  { key: '', label: 'همه کلاس‌ها' },
  { key: 'CLASS_I', label: 'کلاس I' },
  { key: 'CLASS_IIA', label: 'کلاس IIa' },
  { key: 'CLASS_IIB', label: 'کلاس IIb' },
  { key: 'CLASS_III', label: 'کلاس III' },
  { key: 'UNASSESSED', label: 'بدون ارزیابی' },
];

const SORTS = [
  { key: 'aemDesc', label: 'امتیاز AEM: زیاد به کم' },
  { key: 'aemAsc', label: 'امتیاز AEM: کم به زیاد' },
  { key: 'name', label: 'نام دستگاه' },
];


function RiskTable({
  rows,
  canEdit,
  onOpenEquipment,
  onEdit,
}: {
  rows: RiskRow[];
  canEdit: boolean;
  onOpenEquipment: (id: number) => void;
  onEdit: (row: RiskRow) => void;
}) {
  if (rows.length === 0) {
    return <p className="empty-note">دستگاهی در این فهرست نیست.</p>;
  }
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>دستگاه</th>
            <th>محل استقرار</th>
            <th>کلاس خطر و AEM</th>
            <th>سطح خطر</th>
            <th>تصمیم AEM</th>
            <th>فاصله PM پیشنهادی / فعلی</th>
            <th>سررسید PM بعدی</th>
            <th>عملیات</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((row) => {
            const a = row.assessment;
            return (
              <tr key={row.equipmentId} className={row.highRisk ? 'risk-row-high' : ''}>
                <td>
                  <button
                    type="button"
                    className="link-button"
                    onClick={() => onOpenEquipment(row.equipmentId)}
                  >
                    {row.equipmentName}
                  </button>
                  <div className="code">{row.equipmentCode}</div>
                  <StatusBadge
                    tone={equipmentStatusTone(row.status)}
                    label={
                      EQUIPMENT_STATUS_LABELS[
                        row.status as keyof typeof EQUIPMENT_STATUS_LABELS
                      ] ?? row.status
                    }
                  />
                </td>
                <td>{row.locationName ?? '—'}</td>
                <td>
                  <RiskBadge
                    deviceRiskClass={a?.deviceRiskClass}
                    aemScore={a?.aemScore}
                    riskClass={a?.riskClass}
                  />
                </td>
                <td>
                  {a ? (
                    <StatusBadge
                      tone={riskLevelTone(a.riskClass)}
                      label={`خطر ${AEM_RISK_CLASS_LABELS[a.riskClass] ?? a.riskClass}`}
                    />
                  ) : (
                    '—'
                  )}
                </td>
                <td>
                  {a ? (AEM_DECISION_LABELS[a.aemDecision] ?? a.aemDecision) : '—'}
                </td>
                <td>
                  {a?.suggestedPmIntervalDays != null
                    ? `هر ${toFaDigits(a.suggestedPmIntervalDays)} روز`
                    : '—'}
                  {' / '}
                  {row.currentPmIntervalDays != null
                    ? `هر ${toFaDigits(row.currentPmIntervalDays)} روز`
                    : 'بدون برنامه'}
                </td>
                <td>
                  {row.nextPmDueDate ? showJalaliDate(row.nextPmDueDate) : '—'}
                  {row.pmOverdue && (
                    <div>
                      <StatusBadge
                        tone="danger"
                        label={`معوق (${toFaDigits(row.pmOverdueDays ?? 0)} روز تأخیر)`}
                      />
                    </div>
                  )}
                </td>
                <td>
                  {canEdit && (
                    <button
                      type="button"
                      className="btn btn-outline btn-small"
                      onClick={() => onEdit(row)}
                    >
                      {row.assessed ? 'ویرایش ارزیابی' : 'ثبت ارزیابی'}
                    </button>
                  )}
                </td>
              </tr>
            );
          })}
        </tbody>
      </table>
    </div>
  );
}

export default function RiskAemPage({ canEdit, onOpenEquipment }: RiskAemPageProps) {
  const [rows, setRows] = useState<RiskRow[]>([]);
  const [report, setReport] = useState<RiskReport | null>(null);
  const [classFilter, setClassFilter] = useState('');
  const [sort, setSort] = useState('aemDesc');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [downloading, setDownloading] = useState(false);
  const [editing, setEditing] = useState<EquipmentRisk | null>(null);

  function load() {
    setLoading(true);
    setError(null);
    Promise.all([
      listRiskAssessments(classFilter || undefined, sort),
      getRiskReport(),
    ])
      .then(([list, reportData]) => {
        setRows(list);
        setReport(reportData);
      })
      .catch((err: unknown) =>
        setError(
          err instanceof Error
            ? err.message
            : 'خطایی در دریافت فهرست کلاس خطر و AEM رخ داد.',
        ),
      )
      .finally(() => setLoading(false));
  }

  useEffect(load, [classFilter, sort]);

  const visible = useMemo(() => {
    const q = normalizeFa(search.trim());
    if (!q) return rows;
    return rows.filter((row) =>
      [row.equipmentName, row.equipmentCode, row.locationName ?? '', row.categoryName ?? '']
        .some((v) => normalizeFa(v).includes(q)),
    );
  }, [rows, search]);

  async function handleEdit(row: RiskRow) {
    setError(null);
    try {
      setEditing(await getEquipmentRisk(row.equipmentId));
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'دریافت ارزیابی دستگاه ناموفق بود.',
      );
    }
  }

  async function handleDownload() {
    setDownloading(true);
    setError(null);
    try {
      await downloadRiskReportExcel();
    } catch (err) {
      setError(
        err instanceof Error ? err.message : 'دانلود گزارش اکسل ناموفق بود.',
      );
    } finally {
      setDownloading(false);
    }
  }

  return (
    <div>
      <div className="page-head">
        <div>
          <h1 className="page-title">کلاس خطر و AEM دستگاه‌ها</h1>
          <p className="page-subtitle">
            کلاس خطر دستگاه (I تا III) و امتیاز AEM از کارکرد، خطر فیزیکی، نیاز
            نگهداری و سابقه خرابی؛ فاصله PM بر اساس همین امتیاز و کلاس پیشنهاد
            می‌شود.
          </p>
        </div>
        <div className="page-head-actions">
          <button
            type="button"
            className="btn btn-gold"
            onClick={() => void handleDownload()}
            disabled={loading || downloading}
          >
            {downloading ? 'در حال دانلود…' : 'دانلود گزارش اکسل'}
          </button>
        </div>
      </div>

      {success && (
        <p className="form-success" role="status">
          {success}
        </p>
      )}

      {report && (
        <section className="stats-strip" aria-label="خلاصه کلاس خطر و AEM">
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.equipmentTotal)}</span>
            <span className="stat-label">کل دستگاه‌ها</span>
          </div>
          {Object.entries(DEVICE_RISK_CLASS_LABELS).map(([key, label]) => (
            <div
              key={key}
              className={`stat-card${key === 'CLASS_III' ? ' stat-alert' : ''}`}
            >
              <span className="stat-value">
                {toFaDigits(report.deviceClassCounts[key] ?? 0)}
              </span>
              <span className="stat-label">{label}</span>
            </div>
          ))}
          <div className="stat-card stat-alert">
            <span className="stat-value">
              {toFaDigits(report.highRiskDevices.length)}
            </span>
            <span className="stat-label">دستگاه پرخطر</span>
          </div>
          <div className="stat-card stat-alert">
            <span className="stat-value">
              {toFaDigits(report.overduePmHighRiskDevices.length)}
            </span>
            <span className="stat-label">PM معوق پرخطرها</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">
              {report.averageAemScore != null
                ? toFaDigits(report.averageAemScore)
                : '—'}
            </span>
            <span className="stat-label">میانگین امتیاز AEM</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{toFaDigits(report.unassessedTotal)}</span>
            <span className="stat-label">بدون ارزیابی</span>
          </div>
        </section>
      )}

      <input
        className="list-search"
        type="search"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        placeholder="جست‌وجو: نام، کد، دسته یا محل استقرار…"
        aria-label="جست‌وجو در فهرست کلاس خطر و AEM"
      />

      <div className="risk-filter-row">
        <div className="chip-row" role="group" aria-label="فیلتر بر اساس کلاس خطر">
          {CLASS_FILTERS.map((filter) => (
            <button
              key={filter.key}
              type="button"
              className={`chip${classFilter === filter.key ? ' active' : ''}`}
              onClick={() => setClassFilter(filter.key)}
            >
              {filter.label}
            </button>
          ))}
        </div>
        <label className="field risk-sort">
          <span>مرتب‌سازی</span>
          <select value={sort} onChange={(e) => setSort(e.target.value)}>
            {SORTS.map((item) => (
              <option key={item.key} value={item.key}>
                {item.label}
              </option>
            ))}
          </select>
        </label>
      </div>

      {loading && <p className="loading">در حال دریافت کلاس خطر و AEM دستگاه‌ها…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && (
        <>
          <section className="detail-section">
            <h2>
              فهرست دستگاه‌ها ({toFaDigits(visible.length)} دستگاه)
            </h2>
            <RiskTable
              rows={visible}
              canEdit={canEdit}
              onOpenEquipment={onOpenEquipment}
              onEdit={(row) => void handleEdit(row)}
            />
          </section>

          {report && (
            <div className="detail-sections">
              <section className="detail-section">
                <h2>
                  دستگاه‌های پرخطر ({toFaDigits(report.highRiskDevices.length)})
                </h2>
                <p className="form-note">
                  امتیاز AEM هفتاد به بالا یا کلاس خطر III.
                </p>
                <RiskTable
                  rows={report.highRiskDevices}
                  canEdit={canEdit}
                  onOpenEquipment={onOpenEquipment}
                  onEdit={(row) => void handleEdit(row)}
                />
              </section>
              <section className="detail-section">
                <h2>
                  PM معوق دستگاه‌های پرخطر (
                  {toFaDigits(report.overduePmHighRiskDevices.length)})
                </h2>
                <RiskTable
                  rows={report.overduePmHighRiskDevices}
                  canEdit={canEdit}
                  onOpenEquipment={onOpenEquipment}
                  onEdit={(row) => void handleEdit(row)}
                />
              </section>
            </div>
          )}
        </>
      )}

      {editing && (
        <RiskEditModal
          risk={editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            setSuccess('ارزیابی کلاس خطر و AEM ثبت شد.');
            load();
          }}
        />
      )}
    </div>
  );
}
