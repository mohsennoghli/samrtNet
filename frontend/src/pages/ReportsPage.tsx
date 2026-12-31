import { useEffect, useState } from 'react';
import { downloadAccreditationCsv, getAccreditationReport } from '../api.ts';
import type { AccreditationReport } from '../types.ts';
import {
  AEM_DECISION_LABELS,
  AEM_RISK_CLASS_LABELS,
  DEVICE_RISK_CLASS_LABELS,
  EQUIPMENT_STATUS_LABELS,
  WORK_ORDER_STATUS_LABELS,
} from '../labels.ts';

const CALIBRATION_RESULT_LABELS: Record<string, string> = {
  GREEN: 'قبول',
  YELLOW: 'مشروط',
  RED: 'رد',
};

function MapTable({
  title,
  data,
  labelFor,
}: {
  title: string;
  data: Record<string, number>;
  labelFor?: (key: string) => string;
}) {
  const entries = Object.entries(data);
  return (
    <section className="detail-section">
      <h2>{title}</h2>
      {entries.length === 0 ? (
        <p className="empty-note">موردی ثبت نشده است.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>عنوان</th>
                <th>تعداد</th>
              </tr>
            </thead>
            <tbody>
              {entries.map(([key, value]) => (
                <tr key={key}>
                  <td>{labelFor ? labelFor(key) : key}</td>
                  <td>{value}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

export default function ReportsPage() {
  const [report, setReport] = useState<AccreditationReport | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [downloading, setDownloading] = useState(false);
  const [downloadError, setDownloadError] = useState<string | null>(null);

  function load() {
    setLoading(true);
    setError(null);
    getAccreditationReport()
      .then(setReport)
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت گزارش رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  async function handleDownloadCsv() {
    setDownloading(true);
    setDownloadError(null);
    try {
      await downloadAccreditationCsv();
    } catch (err) {
      setDownloadError(err instanceof Error ? err.message : 'دانلود فایل CSV ناموفق بود.');
    } finally {
      setDownloading(false);
    }
  }

  return (
    <div>
      <h1 className="page-title">گزارش‌ها — بسته اعتباربخشی</h1>
      <p className="page-subtitle">
        خلاصه وضعیت تجهیزات، کالیبراسیون، سرویس دوره‌ای و قراردادها برای ارائه به ارزیابان اعتباربخشی
      </p>

      <div className="chip-row">
        <button
          type="button"
          className="btn btn-gold"
          onClick={() => void handleDownloadCsv()}
          disabled={loading || downloading || !report}
        >
          {downloading ? 'در حال دانلود…' : 'دانلود CSV'}
        </button>
      </div>
      {downloadError && <p className="form-error">{downloadError}</p>}

      {loading && <p className="loading">در حال دریافت گزارش…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && report && (
        <div className="detail-sections">
          <section className="stats-strip" aria-label="خلاصه گزارش اعتباربخشی">
            <div className="stat-card">
              <span className="stat-value">{report.equipmentTotal}</span>
              <span className="stat-label">کل تجهیزات</span>
            </div>
            <div className="stat-card">
              <span className="stat-value">{report.pmTotal}</span>
              <span className="stat-label">کل برنامه‌های PM</span>
            </div>
            <div className="stat-card stat-alert">
              <span className="stat-value">{report.pmOverdue}</span>
              <span className="stat-label">PM سررسید گذشته</span>
            </div>
            <div className="stat-card">
              <span className="stat-value">{report.pmDueIn30Days}</span>
              <span className="stat-label">PM سررسید در ۳۰ روز آینده</span>
            </div>
            <div className="stat-card stat-alert">
              <span className="stat-value">{report.openRecalls}</span>
              <span className="stat-label">فراخوان (ریکال) باز</span>
            </div>
            <div className="stat-card">
              <span className="stat-value">{report.contractsExpiringIn90Days}</span>
              <span className="stat-label">قرارداد منقضی در ۹۰ روز آینده</span>
            </div>
          </section>

          <MapTable
            title="تجهیزات بر اساس وضعیت"
            data={report.equipmentByStatus}
            labelFor={(key) =>
              (EQUIPMENT_STATUS_LABELS as Record<string, string>)[key] ?? key
            }
          />

          <MapTable
            title="تجهیزات بر اساس کلاس خطر دستگاه"
            data={report.deviceRiskClassCounts ?? {}}
            labelFor={(key) => DEVICE_RISK_CLASS_LABELS[key] ?? key}
          />

          <MapTable
            title="تجهیزات بر اساس سطح خطر AEM"
            data={report.riskClassCounts}
            labelFor={(key) => AEM_RISK_CLASS_LABELS[key] ?? key}
          />

          <MapTable
            title="تصمیم AEM (نگهداری جایگزین تجهیزات)"
            data={report.aemDecisionCounts}
            labelFor={(key) => AEM_DECISION_LABELS[key] ?? key}
          />

          <MapTable
            title="نتایج کالیبراسیون"
            data={report.calibrationResults}
            labelFor={(key) => CALIBRATION_RESULT_LABELS[key] ?? key}
          />

          <MapTable
            title="دستورهای کار باز بر اساس وضعیت"
            data={report.openWorkOrdersByStatus}
            labelFor={(key) =>
              (WORK_ORDER_STATUS_LABELS as Record<string, string>)[key] ?? key
            }
          />
        </div>
      )}
    </div>
  );
}
