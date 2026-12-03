import { useEffect, useMemo, useRef, useState } from 'react';
import type { FormEvent, KeyboardEvent as ReactKeyboardEvent } from 'react';
import {
  getAccreditationReport,
  getDashboardStats,
  listWorkOrders,
  searchEquipment,
} from '../api.ts';
import type { AccreditationReport, DashboardStats, Equipment, WorkOrder } from '../types.ts';
import EquipmentCard from '../components/EquipmentCard.tsx';
import Icon from '../components/icons.tsx';
import Modal from '../components/Modal.tsx';
import { BarChart, DonutChart, RingGauge } from '../components/Charts.tsx';
import {
  EQUIPMENT_STATUS_LABELS,
  showJalaliDate,
  toFaDigits,
  WORK_ORDER_PRIORITY_LABELS,
  WORK_ORDER_STATUS_LABELS,
} from '../labels.ts';

const CALIBRATION_RESULT_LABELS: Record<string, string> = {
  GREEN: 'قبول',
  YELLOW: 'مشروط',
  RED: 'رد',
};

const EQUIPMENT_STATUS_COLORS: Record<string, string> = {
  ACTIVE: '#0c7566',
  IN_REPAIR: '#b45309',
  STOPPED: '#b91c1c',
  RESERVED: '#1d4ed8',
  SCRAPPED: '#6b7280',
};

const WORK_ORDER_STATUS_COLORS: Record<string, string> = {
  NEW: '#1b2a4a',
  ASSIGNED: '#0c7566',
  IN_PROGRESS: '#c9a227',
  WAITING_PART: '#b45309',
  WAITING_DECISION: '#6b7280',
};

const CALIBRATION_RESULT_COLORS: Record<string, string> = {
  GREEN: '#0c7566',
  YELLOW: '#c9a227',
  RED: '#b91c1c',
};

// رنگ برچسب اولویت؛ قرمز فقط برای فوری (هشدار)، بقیه فیروزه‌ای/کهربایی/خاکستری.
const PRIORITY_COLORS: Record<string, string> = {
  LOW: '#6b7280',
  MEDIUM: '#0c7566',
  HIGH: '#b45309',
  URGENT: '#b91c1c',
};

interface HomePageProps {
  onOpenEquipment: (id: number) => void;
  onNavigate: (name: 'list' | 'pm' | 'workorders' | 'reports') => void;
}

type ChartModalKey = 'equipment' | 'workorders' | 'pm' | 'calibration';

// ردیف‌های جزئیات داخل مودال نمودار: نقطه رنگی + برچسب + تعداد + درصد
function DetailRows({
  data,
  total,
}: {
  data: { label: string; value: number; color: string }[];
  total: number;
}) {
  return (
    <ul className="modal-detail-list">
      {data.map((d) => (
        <li key={d.label} className="modal-detail-row">
          <span className="modal-dot" style={{ backgroundColor: d.color }} />
          <span className="modal-detail-label">{d.label}</span>
          <span className="modal-detail-value">{toFaDigits(d.value)}</span>
          <span className="modal-detail-pct">
            {total > 0
              ? `${toFaDigits(Math.round((d.value / total) * 100))}٪`
              : '—'}
          </span>
        </li>
      ))}
    </ul>
  );
}

// تجهیزات نمونه‌ای که در داده‌های اولیه (seed) بک‌اند وجود دارند
const SAMPLE_DEVICES = ['ونتیلاتور ICU', 'مانیتور بیمار', 'سی‌تی‌اسکن'];

export default function HomePage({ onOpenEquipment, onNavigate }: HomePageProps) {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<Equipment[] | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [searched, setSearched] = useState(false);
  const [stats, setStats] = useState<DashboardStats | null>(null);
  const [report, setReport] = useState<AccreditationReport | null>(null);
  const [workOrders, setWorkOrders] = useState<WorkOrder[] | null>(null);
  const [chartModal, setChartModal] = useState<ChartModalKey | null>(null);
  const debounceTimer = useRef<number | undefined>(undefined);

  // آمار داشبورد؛ اگر بک‌اند در دسترس نباشد، نوار میان‌بر پنهان می‌ماند.
  useEffect(() => {
    getDashboardStats()
      .then(setStats)
      .catch(() => setStats(null));
    // داده نمودارهای مدیریتی از گزارش اعتباربخشی (داده واقعی، بدون بک‌اند جدید)
    getAccreditationReport()
      .then(setReport)
      .catch(() => setReport(null));
    // دستور کارهای باز برای بخش «کارهای امروز من»
    listWorkOrders()
      .then(setWorkOrders)
      .catch(() => setWorkOrders(null));
  }, []);

  // دستور کارهای باز (انجام‌شده و بسته‌شده کنار گذاشته می‌شوند)، جدیدترین‌ها اول
  const openWorkOrders = useMemo(
    () =>
      workOrders
        ? workOrders
            .filter((o) => o.status !== 'DONE' && o.status !== 'CLOSED')
            .sort((a, b) => (a.openedAt < b.openedAt ? 1 : -1))
            .slice(0, 6)
        : [],
    [workOrders],
  );

  // برش‌های نمودارها از داده واقعی گزارش
  const equipmentSlices = useMemo(
    () =>
      report
        ? Object.keys(EQUIPMENT_STATUS_COLORS).map((key) => ({
            label:
              (EQUIPMENT_STATUS_LABELS as Record<string, string>)[key] ?? key,
            value: report.equipmentByStatus[key] ?? 0,
            color: EQUIPMENT_STATUS_COLORS[key],
          }))
        : [],
    [report],
  );

  const workOrderSlices = useMemo(
    () =>
      report
        ? Object.keys(WORK_ORDER_STATUS_COLORS).map((key) => ({
            label:
              (WORK_ORDER_STATUS_LABELS as Record<string, string>)[key] ?? key,
            value: report.openWorkOrdersByStatus[key] ?? 0,
            color: WORK_ORDER_STATUS_COLORS[key],
          }))
        : [],
    [report],
  );

  const calibrationSlices = useMemo(
    () =>
      report
        ? Object.keys(CALIBRATION_RESULT_COLORS).map((key) => ({
            label: CALIBRATION_RESULT_LABELS[key] ?? key,
            value: report.calibrationResults[key] ?? 0,
            color: CALIBRATION_RESULT_COLORS[key],
          }))
        : [],
    [report],
  );

  const pmCompliance = useMemo(() => {
    if (!report || report.pmTotal === 0) return 100;
    return Math.round(
      ((report.pmTotal - report.pmOverdue) / report.pmTotal) * 100,
    );
  }, [report]);

  const workOrderTotal = useMemo(
    () => workOrderSlices.reduce((sum, s) => sum + s.value, 0),
    [workOrderSlices],
  );

  const calibrationTotal = useMemo(
    () => calibrationSlices.reduce((sum, s) => sum + s.value, 0),
    [calibrationSlices],
  );

  function handleChartCardKey(e: ReactKeyboardEvent, key: ChartModalKey) {
    if (e.key === 'Enter' || e.key === ' ') {
      e.preventDefault();
      setChartModal(key);
    }
  }

  function closeModalAndGoReports() {
    setChartModal(null);
    onNavigate('reports');
  }

  const today = useMemo(() => {
    const now = new Date();
    const iso = `${now.getFullYear()}-${String(now.getMonth() + 1).padStart(2, '0')}-${String(now.getDate()).padStart(2, '0')}`;
    return showJalaliDate(iso);
  }, []);

  async function runSearch(q: string) {
    const trimmed = q.trim();
    if (!trimmed) {
      setResults(null);
      setSearched(false);
      setError(null);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const data = await searchEquipment(trimmed);
      setResults(data);
      setSearched(true);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'خطایی در جست‌وجو رخ داد.');
      setResults(null);
      setSearched(true);
    } finally {
      setLoading(false);
    }
  }

  // جست‌وجوی خودکار با کمی تاخیر هنگام تایپ (debounce)
  function handleChange(value: string) {
    setQuery(value);
    window.clearTimeout(debounceTimer.current);
    debounceTimer.current = window.setTimeout(() => {
      void runSearch(value);
    }, 500);
  }

  // پاک کردن تایمر هنگام خروج از صفحه
  useEffect(() => {
    return () => window.clearTimeout(debounceTimer.current);
  }, []);

  function handleSubmit(event: FormEvent) {
    event.preventDefault();
    window.clearTimeout(debounceTimer.current);
    void runSearch(query);
  }

  // نوار میان‌بر: به‌جای بنر بزرگ؛ هر کارت مستقیم به لیست مربوط می‌رود.
  // قرمز فقط برای سررسید گذشته مصرف می‌شود.
  const shortcuts = stats
    ? [
        {
          label: 'دستور کار باز',
          value: stats.openWorkOrders,
          icon: 'clipboard' as const,
          route: 'workorders' as const,
          alert: false,
        },
        {
          label: 'سرویس سررسید گذشته',
          value: stats.overduePmPlans,
          icon: 'calendarCheck' as const,
          route: 'pm' as const,
          alert: true,
        },
        {
          label: 'تجهیز ثبت‌شده',
          value: stats.equipmentTotal,
          icon: 'monitor' as const,
          route: 'list' as const,
          alert: false,
        },
        {
          label: 'کالیبراسیون در ۳۰ روز آینده',
          value: stats.calibrationsDueSoon,
          icon: 'calendar' as const,
          route: 'reports' as const,
          alert: false,
        },
      ]
    : [];

  return (
    <div>
      <section className="hero">
        <h1>نگهدار سلامت</h1>
        <p>سامانه نگهداری و تعمیرات تجهیزات بیمارستانی — پرونده کامل هر تجهیز، با یک جست‌وجو</p>
        <p className="hero-date">امروز {today}</p>
        <form className="search-form" onSubmit={handleSubmit} role="search">
          <input
            className="search-input"
            type="search"
            value={query}
            onChange={(e) => handleChange(e.target.value)}
            placeholder="کد، نام یا شماره سریال تجهیز را جست‌وجو کنید…"
            aria-label="جست‌وجوی تجهیز"
          />
          <button className="btn" type="submit" disabled={loading}>
            جست‌وجو
          </button>
        </form>
        <p className="sample-hint">
          تجهیزات نمونه:{' '}
          {SAMPLE_DEVICES.map((name, index) => (
            <span key={name}>
              {index > 0 && '، '}
              <button type="button" onClick={() => {
                setQuery(name);
                void runSearch(name);
              }}>
                {name}
              </button>
            </span>
          ))}
        </p>
      </section>

      {shortcuts.length > 0 && (
        <section className="shortcuts" aria-label="میان‌برها">
          {shortcuts.map((s) => (
            <button
              key={s.label}
              type="button"
              className={`shortcut-card${s.alert ? ' shortcut-alert' : ''}`}
              onClick={() => onNavigate(s.route)}
            >
              <Icon name={s.icon} className="shortcut-icon" />
              <span className="shortcut-text">
                <span className="shortcut-value">{toFaDigits(s.value)}</span>
                <span className="shortcut-label">{s.label}</span>
              </span>
            </button>
          ))}
        </section>
      )}

      {loading && <p className="loading">در حال جست‌وجو…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={() => void runSearch(query)}>
            تلاش دوباره
          </button>
        </div>
      )}

      {searched && !loading && !error && results && results.length === 0 && (
        <p className="empty-state">تجهیزی با این مشخصات پیدا نشد.</p>
      )}

      {results && results.length > 0 && (
        <>
          <p className="result-count">{results.length} تجهیز پیدا شد.</p>
          <div className="cards-grid">
            {results.map((equipment) => (
              <EquipmentCard
                key={equipment.id}
                equipment={equipment}
                onOpen={onOpenEquipment}
              />
            ))}
          </div>
        </>
      )}

      {workOrders !== null && (
        <section className="home-section" aria-label="کارهای امروز من">
          <div className="section-head">
            <h2>کارهای امروز من</h2>
            <button
              type="button"
              className="link-btn"
              onClick={() => onNavigate('workorders')}
            >
              مشاهده همه
            </button>
          </div>
          {openWorkOrders.length === 0 ? (
            <p className="empty-state">دستور کار بازی نیست.</p>
          ) : (
            openWorkOrders.map((order) => {
              const statusColor =
                WORK_ORDER_STATUS_COLORS[order.status] ?? '#6b7280';
              const priorityColor =
                PRIORITY_COLORS[order.priority] ?? '#6b7280';
              return (
                <button
                  key={order.id}
                  type="button"
                  className="task-row"
                  onClick={() => onOpenEquipment(order.equipmentId)}
                >
                  <span className="task-main">
                    <span className="task-title">
                      {order.equipmentName} — {order.woNo}
                    </span>
                    <span className="task-meta">
                      {order.assignedToName
                        ? `${order.assignedToName} • `
                        : ''}
                      {showJalaliDate(order.openedAt.slice(0, 10))}
                    </span>
                  </span>
                  <span
                    className="pill"
                    style={{
                      backgroundColor: `${priorityColor}1a`,
                      color: priorityColor,
                    }}
                  >
                    {WORK_ORDER_PRIORITY_LABELS[order.priority] ??
                      order.priority}
                  </span>
                  <span
                    className="pill"
                    style={{
                      backgroundColor: `${statusColor}1a`,
                      color: statusColor,
                    }}
                  >
                    {WORK_ORDER_STATUS_LABELS[order.status] ?? order.status}
                  </span>
                </button>
              );
            })
          )}
        </section>
      )}

      {report && (
        <section className="home-section" aria-label="نمودارهای مدیریتی">
          <h2 className="charts-title">نمودارهای مدیریتی</h2>
          <div className="charts-grid">
            <div
              className="detail-section chart-card chart-card-clickable"
              role="button"
              tabIndex={0}
              aria-label="مشاهده جزئیات تجهیزات بر اساس وضعیت"
              onClick={() => setChartModal('equipment')}
              onKeyDown={(e) => handleChartCardKey(e, 'equipment')}
            >
              <h3>تجهیزات بر اساس وضعیت</h3>
              <DonutChart data={equipmentSlices} centerLabel="تجهیز" />
            </div>
            <div
              className="detail-section chart-card chart-card-clickable"
              role="button"
              tabIndex={0}
              aria-label="مشاهده جزئیات دستور کارهای باز بر اساس وضعیت"
              onClick={() => setChartModal('workorders')}
              onKeyDown={(e) => handleChartCardKey(e, 'workorders')}
            >
              <h3>دستور کارهای باز بر اساس وضعیت</h3>
              <BarChart data={workOrderSlices} />
            </div>
            <div
              className="detail-section chart-card chart-card-clickable"
              role="button"
              tabIndex={0}
              aria-label="مشاهده جزئیات انطباق سرویس دوره‌ای"
              onClick={() => setChartModal('pm')}
              onKeyDown={(e) => handleChartCardKey(e, 'pm')}
            >
              <h3>انطباق سرویس دوره‌ای</h3>
              <RingGauge
                percent={pmCompliance}
                centerTop={`${toFaDigits(pmCompliance)}٪`}
                centerBottom="به‌موقع"
              />
              <p className="chart-note">
                {toFaDigits(report.pmTotal - report.pmOverdue)} از{' '}
                {toFaDigits(report.pmTotal)} برنامه به‌موقع •{' '}
                {toFaDigits(report.pmDueIn30Days)} سررسید در ۳۰ روز آینده
              </p>
            </div>
            <div
              className="detail-section chart-card chart-card-clickable"
              role="button"
              tabIndex={0}
              aria-label="مشاهده جزئیات نتایج کالیبراسیون"
              onClick={() => setChartModal('calibration')}
              onKeyDown={(e) => handleChartCardKey(e, 'calibration')}
            >
              <h3>نتایج کالیبراسیون</h3>
              <BarChart data={calibrationSlices} />
            </div>
          </div>
        </section>
      )}

      {chartModal === 'equipment' && report && (
        <Modal title="تجهیزات بر اساس وضعیت" onClose={() => setChartModal(null)}>
          <DetailRows
            data={equipmentSlices}
            total={report.equipmentTotal}
          />
          <button className="btn modal-action" onClick={closeModalAndGoReports}>
            مشاهده گزارش کامل
          </button>
        </Modal>
      )}
      {chartModal === 'workorders' && report && (
        <Modal title="دستور کارهای باز بر اساس وضعیت" onClose={() => setChartModal(null)}>
          <DetailRows data={workOrderSlices} total={workOrderTotal} />
          <button className="btn modal-action" onClick={closeModalAndGoReports}>
            مشاهده گزارش کامل
          </button>
        </Modal>
      )}
      {chartModal === 'pm' && report && (
        <Modal title="انطباق سرویس دوره‌ای" onClose={() => setChartModal(null)}>
          <DetailRows
            data={[
              { label: 'به‌موقع', value: report.pmTotal - report.pmOverdue, color: '#2e7d32' },
              { label: 'سررسید گذشته', value: report.pmOverdue, color: '#c62828' },
            ]}
            total={report.pmTotal}
          />
          <p className="modal-note">
            سررسید در ۳۰ روز آینده: {toFaDigits(report.pmDueIn30Days)} سرویس · انطباق: {toFaDigits(pmCompliance)}٪
          </p>
          <button className="btn modal-action" onClick={closeModalAndGoReports}>
            مشاهده گزارش کامل
          </button>
        </Modal>
      )}
      {chartModal === 'calibration' && report && (
        <Modal title="نتایج کالیبراسیون" onClose={() => setChartModal(null)}>
          <DetailRows data={calibrationSlices} total={calibrationTotal} />
          <button className="btn modal-action" onClick={closeModalAndGoReports}>
            مشاهده گزارش کامل
          </button>
        </Modal>
      )}
    </div>
  );
}
