import { useEffect, useMemo, useRef, useState } from 'react';
import type { FormEvent, KeyboardEvent as ReactKeyboardEvent } from 'react';
import { searchEquipment } from '@/features/equipment/api.ts';
import { getAccreditationReport, getDashboardStats } from '@/features/reports/api.ts';
import { listWorkOrders } from '@/features/work-orders/api.ts';
import type { Equipment } from '@/features/equipment/types.ts';
import type { AccreditationReport, DashboardStats } from '@/features/reports/types.ts';
import type { WorkOrder } from '@/features/work-orders/types.ts';
import EquipmentCard from '@/features/equipment/components/EquipmentCard.tsx';
import Icon from '@/shared/components/icons.tsx';
import Modal from '@/shared/components/Modal.tsx';
import { BarChart, DonutChart, RingGauge } from '@/shared/components/Charts.tsx';
import ManagerDashboard from '@/features/reports/components/ManagerDashboard.tsx';
import { EQUIPMENT_STATUS_LABELS } from '@/features/equipment/labels.ts';
import {
  WORK_ORDER_PRIORITY_LABELS,
  WORK_ORDER_STATUS_LABELS,
} from '@/features/work-orders/labels.ts';
import { showJalaliDate, toFaDigits } from '@/shared/lib/format.ts';

const CALIBRATION_RESULT_LABELS: Record<string, string> = {
  GREEN: 'قبول',
  YELLOW: 'مشروط',
  RED: 'رد',
};

const EQUIPMENT_STATUS_COLORS: Record<string, string> = {
  ACTIVE: '#2fb344',
  IN_REPAIR: '#f59f00',
  STOPPED: '#d63939',
  RESERVED: '#206bc4',
  MISSING: '#d63939',
  UNABLE_TO_LOCATE: '#862e9c',
  SCRAPPED: '#6c7a91',
};

const WORK_ORDER_STATUS_COLORS: Record<string, string> = {
  NEW: '#1d273b',
  ASSIGNED: '#206bc4',
  IN_PROGRESS: '#f59f00',
  WAITING_PART: '#f76707',
  WAITING_DECISION: '#6c7a91',
  DONE: '#206bc4',
  RETURNED: '#d63939',
  CLOSED: '#2fb344',
};

const CALIBRATION_RESULT_COLORS: Record<string, string> = {
  GREEN: '#2fb344',
  YELLOW: '#f59f00',
  RED: '#d63939',
};

// رنگ برچسب اولویت؛ قرمز فقط برای فوری (هشدار)، بقیه فیروزه‌ای/کهربایی/خاکستری.
const PRIORITY_COLORS: Record<string, string> = {
  LOW: '#6c7a91',
  MEDIUM: '#206bc4',
  HIGH: '#f76707',
  URGENT: '#d63939',
};

interface HomePageProps {
  onOpenEquipment: (id: number) => void;
  onNavigate: (
    name: 'list' | 'pm' | 'workorders' | 'reports' | 'calendar' | 'missing',
  ) => void;
  currentUserName: string;
  isTechnician: boolean;
  onOpenWorkOrder: (id: number) => void;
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

export default function HomePage({ onOpenEquipment, onNavigate, currentUserName, isTechnician, onOpenWorkOrder }: HomePageProps) {
  const [view, setView] = useState<'manager' | 'technician'>(
    isTechnician ? 'technician' : 'manager',
  );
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

  // نمای تکنسین: فقط دستور کارهای بازِ تخصیص‌یافته به کاربر جاری
  const myWorkOrders = useMemo(
    () =>
      workOrders
        ? workOrders
            .filter(
              (o) =>
                o.status !== 'DONE' &&
                o.status !== 'CLOSED' &&
                o.assignedToName === currentUserName,
            )
            .sort((a, b) => (a.openedAt < b.openedAt ? 1 : -1))
        : [],
    [workOrders, currentUserName],
  );

  // نوار هفته شمسی (شنبه تا جمعه) برای نمای تکنسین
  const weekStrip = useMemo(() => {
    const now = new Date();
    const daysSinceSaturday = (now.getDay() + 1) % 7;
    const saturday = new Date(now);
    saturday.setDate(now.getDate() - daysSinceSaturday);
    const weekdayFmt = new Intl.DateTimeFormat('fa-IR', {
      weekday: 'short',
    });
    const dayFmt = new Intl.DateTimeFormat('fa-IR', { day: 'numeric' });
    return Array.from({ length: 7 }, (_, i) => {
      const d = new Date(saturday);
      d.setDate(saturday.getDate() + i);
      return {
        key: d.toDateString(),
        weekday: weekdayFmt.format(d),
        day: dayFmt.format(d),
        isToday: d.toDateString() === now.toDateString(),
      };
    });
  }, []);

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
          label: 'پیدا‌نشده و UTL',
          value: stats.missingSearching + stats.utlEquipment,
          icon: 'alert' as const,
          route: 'missing' as const,
          alert: stats.missingSearching + stats.utlEquipment > 0,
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

      <div className="view-switch" role="tablist" aria-label="نمای خانه">
        <button
          type="button"
          role="tab"
          aria-selected={view === 'manager'}
          className={view === 'manager' ? 'active' : ''}
          onClick={() => setView('manager')}
        >
          نمای مدیر
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={view === 'technician'}
          className={view === 'technician' ? 'active' : ''}
          onClick={() => setView('technician')}
        >
          نمای تکنسین
        </button>
      </div>

      {view === 'manager' && shortcuts.length > 0 && (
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

      {view === 'manager' &&
        stats &&
        (stats.missingSearching > 0 ||
          stats.utlEquipment > 0 ||
          stats.pendingDisposals > 0) && (
          <section
            className="home-section missing-home-alert"
            aria-label="هشدار دستگاه‌های پیدا‌نشده و UTL"
            role="alert"
          >
            <div className="section-head">
              <h2>
                <Icon name="alert" className="coverage-badge-icon" /> هشدار
                دستگاه‌های پیدا‌نشده و UTL
              </h2>
              <button
                type="button"
                className="link-btn"
                onClick={() => onNavigate('missing')}
              >
                پیگیری در صفحه پیدا نشد و UTL
              </button>
            </div>
            <p>
              {toFaDigits(stats.missingSearching)} دستگاه در حال جستجو
              {stats.missingOverdueSearches > 0
                ? ` (${toFaDigits(stats.missingOverdueSearches)} جستجوی معوق)`
                : ''}
              ، {toFaDigits(stats.utlEquipment)} دستگاه UTL و{' '}
              {toFaDigits(stats.pendingDisposals)} درخواست اسقاط در انتظار
              تأیید است.
            </p>
          </section>
        )}

      {view === 'manager' && workOrders !== null && (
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

      {view === 'manager' && report && (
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

      {view === 'manager' && (
        <ManagerDashboard
          onOpenEquipment={onOpenEquipment}
          onOpenWorkOrder={onOpenWorkOrder}
        />
      )}

      {view === 'technician' && (
        <>
          <section className="home-section" aria-label="هفته جاری">
            <div className="week-strip">
              {weekStrip.map((d) => (
                <div
                  key={d.key}
                  className={`week-day${d.isToday ? ' today' : ''}`}
                >
                  <span className="week-weekday">{d.weekday}</span>
                  <span className="week-date">{d.day}</span>
                </div>
              ))}
            </div>
          </section>

          <section className="home-section" aria-label="دستور کارهای من">
            <div className="section-head">
              <h2>دستور کارهای من</h2>
              <button
                type="button"
                className="link-btn"
                onClick={() => onNavigate('workorders')}
              >
                مشاهده همه
              </button>
            </div>
            {workOrders === null ? (
              <p className="empty-state">در حال دریافت دستور کارها…</p>
            ) : myWorkOrders.length === 0 ? (
              <p className="empty-state">دستور کار بازی به شما تخصیص داده نشده است.</p>
            ) : (
              myWorkOrders.map((order) => {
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

          {report && (
            <section className="shortcuts" aria-label="سرویس‌های دوره‌ای">
              <button
                type="button"
                className="shortcut-card shortcut-alert"
                onClick={() => onNavigate('calendar')}
              >
                <Icon name="calendarCheck" className="shortcut-icon" />
                <span className="shortcut-text">
                  <span className="shortcut-value">
                    {toFaDigits(report.pmOverdue)}
                  </span>
                  <span className="shortcut-label">سرویس سررسید گذشته</span>
                </span>
              </button>
              <button
                type="button"
                className="shortcut-card"
                onClick={() => onNavigate('calendar')}
              >
                <Icon name="calendar" className="shortcut-icon" />
                <span className="shortcut-text">
                  <span className="shortcut-value">
                    {toFaDigits(report.pmDueIn30Days)}
                  </span>
                  <span className="shortcut-label">
                    سررسید در ۳۰ روز آینده
                  </span>
                </span>
              </button>
            </section>
          )}
        </>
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
              { label: 'به‌موقع', value: report.pmTotal - report.pmOverdue, color: '#2fb344' },
              { label: 'سررسید گذشته', value: report.pmOverdue, color: '#d63939' },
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
