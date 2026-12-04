import { useEffect, useMemo, useState } from 'react';
import {
  getEquipmentHistory,
  getMtbfStats,
  getNextServicePrediction,
  getParetoStats,
} from '../api.ts';
import type {
  AiEquipmentHistory,
  AiMtbfRow,
  AiParetoRow,
  AiPrediction,
} from '../types.ts';
import { BarChart, RingGauge } from '../components/Charts.tsx';
import ComboBox from '../components/ComboBox.tsx';
import {
  showJalaliDate,
  toFaDigits,
  WORK_ORDER_STATUS_LABELS,
} from '../labels.ts';

// داده نمایشی — وقتی سرویس پایتون (ai-service) در دسترس نیست، همین داده
// نشان داده می‌شود و بنر بالای صفحه می‌گوید داده نمایشی است.
// شکل داده‌ها دقیقاً شکل پاسخ‌های API پایتون است.

const MOCK_MTBF: AiMtbfRow[] = [
  { equipment_id: 1, equipment_name: 'ونتیلاتور ICU', failures: 6, mtbf_days: 42.5 },
  { equipment_id: 2, equipment_name: 'مانیتور بیمار', failures: 4, mtbf_days: 61 },
  { equipment_id: 3, equipment_name: 'سی‌تی‌اسکن', failures: 2, mtbf_days: 128 },
  { equipment_id: 4, equipment_name: 'دستگاه بیهوشی', failures: 1, mtbf_days: 210 },
  { equipment_id: 5, equipment_name: 'پمپ سرم', failures: 0, mtbf_days: null },
];

const MOCK_PARETO: AiParetoRow[] = [
  { cause: 'خرابی سنسور', failures: 14, share_pct: 38.9, cumulative_pct: 38.9 },
  { cause: 'فرسودگی قطعه', failures: 9, share_pct: 25, cumulative_pct: 63.9 },
  { cause: 'خطای نرم‌افزار', failures: 6, share_pct: 16.7, cumulative_pct: 80.6 },
  { cause: 'مشکل برق', failures: 4, share_pct: 11.1, cumulative_pct: 91.7 },
  { cause: 'کالیبراسیون', failures: 3, share_pct: 8.3, cumulative_pct: 100 },
];

function isoInDays(days: number): string {
  const d = new Date();
  d.setDate(d.getDate() + days);
  return d.toISOString().slice(0, 10);
}

function mockPrediction(row: AiMtbfRow): AiPrediction {
  const overdue = row.equipment_id === 1;
  const daysUntil = overdue ? -4 : 6 + row.equipment_id * 3;
  const risk = Math.min(95, row.failures * 12 + (overdue ? 30 : 0));
  return {
    equipment_id: row.equipment_id,
    equipment_name: row.equipment_name,
    next_service_date: isoInDays(daysUntil),
    overdue,
    days_until_service: daysUntil,
    risk_score: risk,
    explanation: overdue
      ? `سرویس این تجهیز ${-daysUntil} روز از سررسید گذشته است. در ۹۰ روز اخیر ${Math.min(row.failures, 2)} خرابی ثبت شده است.`
      : `سرویس بعدی ${daysUntil} روز دیگر سررسید می‌شود.`,
  };
}

function mockHistory(row: AiMtbfRow): AiEquipmentHistory {
  const done = Math.max(0, row.failures - 2);
  const inProgress = Math.min(row.failures, 1);
  const open = Math.max(0, row.failures - done - inProgress);
  const byStatus: Record<string, number> = {};
  if (done > 0) byStatus.DONE = done;
  if (inProgress > 0) byStatus.IN_PROGRESS = inProgress;
  if (open > 0) byStatus.NEW = open;
  const recent = Array.from(
    { length: Math.min(row.failures, 5) },
    (_, i) => ({
      wo_no: `WO-1405-${100 + row.equipment_id * 10 + i}`,
      opened_at: isoInDays(-(i * 17 + 3)),
      status:
        i === 0 && inProgress > 0
          ? 'IN_PROGRESS'
          : i === 1 && open > 0
            ? 'NEW'
            : 'DONE',
    }),
  );
  return {
    equipment_id: row.equipment_id,
    equipment_name: row.equipment_name,
    total_work_orders: row.failures,
    by_status: byStatus,
    recent,
  };
}

const HISTORY_STATUS_COLORS: Record<string, string> = {
  NEW: '#1d273b',
  ASSIGNED: '#206bc4',
  IN_PROGRESS: '#f59f00',
  WAITING_PART: '#f76707',
  WAITING_DECISION: '#6c7a91',
  DONE: '#2fb344',
  CLOSED: '#6c7a91',
};

export default function PredictionPage() {
  const [mtbf, setMtbf] = useState<AiMtbfRow[] | null>(null);
  const [pareto, setPareto] = useState<AiParetoRow[] | null>(null);
  const [mockMode, setMockMode] = useState(false);
  const [loading, setLoading] = useState(true);
  const [selectedId, setSelectedId] = useState('');
  const [prediction, setPrediction] = useState<AiPrediction | null>(null);
  const [history, setHistory] = useState<AiEquipmentHistory | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);

  // اول داده واقعی از سرویس پایتون؛ اگر در دسترس نبود، داده نمایشی.
  useEffect(() => {
    setLoading(true);
    Promise.all([getMtbfStats(), getParetoStats()])
      .then(([mtbfRows, paretoRows]) => {
        setMtbf(mtbfRows);
        setPareto(paretoRows);
        setMockMode(false);
        const sorted = sortMtbf(mtbfRows);
        if (sorted.length > 0) setSelectedId(String(sorted[0].equipment_id));
      })
      .catch(() => {
        setMtbf(MOCK_MTBF);
        setPareto(MOCK_PARETO);
        setMockMode(true);
        setSelectedId(String(MOCK_MTBF[0].equipment_id));
      })
      .finally(() => setLoading(false));
  }, []);

  // پیش‌بینی و سابقه تجهیز انتخاب‌شده
  useEffect(() => {
    if (!selectedId) return;
    const id = Number(selectedId);
    const row = mtbf?.find((r) => r.equipment_id === id);
    setDetailLoading(true);
    if (mockMode || !row) {
      const fallback =
        row ?? MOCK_MTBF.find((r) => r.equipment_id === id) ?? MOCK_MTBF[0];
      setPrediction(mockPrediction(fallback));
      setHistory(mockHistory(fallback));
      setDetailLoading(false);
      return;
    }
    Promise.all([getNextServicePrediction(id), getEquipmentHistory(id)])
      .then(([pred, hist]) => {
        setPrediction(pred);
        setHistory(hist);
      })
      .catch(() => {
        setPrediction(mockPrediction(row));
        setHistory(mockHistory(row));
      })
      .finally(() => setDetailLoading(false));
  }, [selectedId, mtbf, mockMode]);

  const sortedMtbf = useMemo(() => (mtbf ? sortMtbf(mtbf) : []), [mtbf]);

  const paretoChart = useMemo(
    () =>
      (pareto ?? []).map((p) => ({
        label: p.cause,
        value: p.failures,
        color: '#206bc4',
      })),
    [pareto],
  );

  return (
    <div>
      <h1 className="page-title">پیش‌بینی و تحلیل</h1>
      <p className="page-subtitle">
        تحلیل خرابی‌ها و پیش‌بینی سرویس بعدی — داده از سرویس پایتون (ai-service)
      </p>

      {mockMode && !loading && (
        <p className="mock-banner">
          سرویس پایتون در دسترس نیست؛ داده نمایشی نشان داده می‌شود. برای داده
          واقعی، سرویس را اجرا کنید: <code>docker compose up ai-service</code>
        </p>
      )}

      {loading && <p className="loading">در حال دریافت تحلیل‌ها…</p>}

      {!loading && pareto && (
        <section className="detail-section">
          <h2>علت‌های خرابی — تحلیل پارتو</h2>
          <BarChart data={paretoChart} />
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
                {pareto.map((p) => (
                  <tr key={p.cause}>
                    <td>{p.cause}</td>
                    <td>{toFaDigits(p.failures)}</td>
                    <td>{toFaDigits(p.share_pct)}٪</td>
                    <td>{toFaDigits(p.cumulative_pct)}٪</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {!loading && mtbf && (
        <section className="detail-section">
          <h2>MTBF — میانگین زمان بین خرابی‌ها</h2>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>تجهیز</th>
                  <th>تعداد خرابی</th>
                  <th>MTBF (روز)</th>
                </tr>
              </thead>
              <tbody>
                {sortedMtbf.map((row) => (
                  <tr key={row.equipment_id}>
                    <td>{row.equipment_name}</td>
                    <td>{toFaDigits(row.failures)}</td>
                    <td>
                      {row.mtbf_days === null
                        ? 'بدون خرابی'
                        : toFaDigits(Math.round(row.mtbf_days * 10) / 10)}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      )}

      {!loading && mtbf && (
        <section className="detail-section">
          <h2>پیش‌بینی سرویس بعدی</h2>
          <label className="field">
            <span>تجهیز</span>
            <ComboBox
              value={selectedId}
              onChange={setSelectedId}
              options={sortedMtbf.map((r) => ({
                value: String(r.equipment_id),
                label: r.equipment_name,
              }))}
              placeholder="— انتخاب تجهیز —"
              ariaLabel="تجهیز"
            />
          </label>
          {detailLoading && <p className="loading">در حال دریافت پیش‌بینی…</p>}
          {!detailLoading && prediction && (
            <div className="prediction-grid">
              <RingGauge
                percent={prediction.risk_score}
                centerTop={`${toFaDigits(prediction.risk_score)}٪`}
                centerBottom="امتیاز ریسک"
              />
              <div>
                <p>
                  <strong>{prediction.equipment_name}</strong>
                </p>
                <p>
                  سرویس بعدی:{' '}
                  {prediction.next_service_date
                    ? showJalaliDate(prediction.next_service_date)
                    : 'برنامه سرویس فعالی ثبت نشده است'}
                </p>
                {prediction.days_until_service !== null && (
                  <p>
                    <span
                      className="pill"
                      style={{
                        backgroundColor: prediction.overdue
                          ? '#d639391a'
                          : '#206bc41a',
                        color: prediction.overdue ? '#d63939' : '#206bc4',
                      }}
                    >
                      {prediction.overdue
                        ? `${toFaDigits(-prediction.days_until_service)} روز عقب‌افتاده`
                        : `${toFaDigits(prediction.days_until_service)} روز تا سرویس`}
                    </span>
                  </p>
                )}
                <p>{prediction.explanation}</p>
              </div>
            </div>
          )}
          {!detailLoading && history && (
            <div>
              <h3>
                سابقه {history.equipment_name} —{' '}
                {toFaDigits(history.total_work_orders)} دستور کار
              </h3>
              <p>
                {Object.entries(history.by_status).map(([status, count]) => (
                  <span
                    key={status}
                    className="pill"
                    style={{
                      backgroundColor: `${HISTORY_STATUS_COLORS[status] ?? '#6b7280'}1a`,
                      color: HISTORY_STATUS_COLORS[status] ?? '#6b7280',
                    }}
                  >
                    {(WORK_ORDER_STATUS_LABELS as Record<string, string>)[
                      status
                    ] ?? status}
                    : {toFaDigits(count)}
                  </span>
                ))}
              </p>
              {history.recent.length > 0 && (
                <div className="table-wrap">
                  <table>
                    <thead>
                      <tr>
                        <th>شماره دستور کار</th>
                        <th>تاریخ ثبت</th>
                        <th>وضعیت</th>
                      </tr>
                    </thead>
                    <tbody>
                      {history.recent.map((wo) => (
                        <tr key={wo.wo_no}>
                          <td>{wo.wo_no}</td>
                          <td>
                            {wo.opened_at
                              ? showJalaliDate(wo.opened_at.slice(0, 10))
                              : '—'}
                          </td>
                          <td>
                            {(WORK_ORDER_STATUS_LABELS as Record<string, string>)[
                              wo.status
                            ] ?? wo.status}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              )}
            </div>
          )}
        </section>
      )}
    </div>
  );
}

function sortMtbf(rows: AiMtbfRow[]): AiMtbfRow[] {
  return [...rows].sort(
    (a, b) => (a.mtbf_days ?? Infinity) - (b.mtbf_days ?? Infinity),
  );
}
