import { useEffect, useMemo, useState } from 'react';
import { getDashboardStats, listPmPlans } from '../api.ts';
import type { DashboardStats, PmPlanItem } from '../types.ts';
import { isOverdue, showDate } from '../labels.ts';

interface PmCalendarPageProps {
  onOpenEquipment: (id: number) => void;
}

// نام ماه‌های میلادی به فارسی؛ تقویم میلادی است (بدون کتابخانه تاریخ شمسی).
const GREGORIAN_MONTHS_FA = [
  'ژانویه',
  'فوریه',
  'مارس',
  'آوریل',
  'مه',
  'ژوئن',
  'ژوئیه',
  'اوت',
  'سپتامبر',
  'اکتبر',
  'نوامبر',
  'دسامبر',
];

// روزهای هفته از شنبه (شروع هفته در ایران)
const WEEKDAYS_FA = ['شنبه', 'یکشنبه', 'دوشنبه', 'سه‌شنبه', 'چهارشنبه', 'پنجشنبه', 'جمعه'];

function toISODate(year: number, month: number, day: number): string {
  const m = String(month + 1).padStart(2, '0');
  const d = String(day).padStart(2, '0');
  return `${year}-${m}-${d}`;
}

function daysInMonth(year: number, month: number): number {
  return new Date(year, month + 1, 0).getDate();
}

export default function PmCalendarPage({ onOpenEquipment }: PmCalendarPageProps) {
  const today = new Date();
  const [year, setYear] = useState(today.getFullYear());
  const [month, setMonth] = useState(today.getMonth());
  const [plans, setPlans] = useState<PmPlanItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [stats, setStats] = useState<DashboardStats | null>(null);

  const firstDay = toISODate(year, month, 1);
  const lastDay = toISODate(year, month, daysInMonth(year, month));

  function load() {
    setLoading(true);
    setError(null);
    listPmPlans(firstDay, lastDay)
      .then(setPlans)
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت برنامه‌های PM رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  // با تغییر ماه، برنامه‌های همان ماه از سرور گرفته می‌شوند.
  useEffect(load, [year, month]);

  // تعداد کالیبراسیون‌های سررسید در ۳۰ روز آینده (از آمار داشبورد)
  useEffect(() => {
    getDashboardStats()
      .then(setStats)
      .catch(() => setStats(null));
  }, []);

  function shiftMonth(delta: number) {
    const next = new Date(year, month + delta, 1);
    setYear(next.getFullYear());
    setMonth(next.getMonth());
  }

  function goToToday() {
    const now = new Date();
    setYear(now.getFullYear());
    setMonth(now.getMonth());
  }

  // برنامه‌ها بر اساس تاریخ سررسید گروه‌بندی می‌شوند.
  const plansByDate = useMemo(() => {
    const map = new Map<string, PmPlanItem[]>();
    for (const plan of plans) {
      if (!plan.nextDueDate) continue;
      const list = map.get(plan.nextDueDate) ?? [];
      list.push(plan);
      map.set(plan.nextDueDate, list);
    }
    return map;
  }, [plans]);

  const totalDays = daysInMonth(year, month);
  // getDay: 0=یکشنبه … 6=شنبه؛ با شروع هفته از شنبه، فاصله خانه‌های خالی اول ماه:
  const leadingBlanks = (new Date(year, month, 1).getDay() + 1) % 7;
  const cells: (number | null)[] = [
    ...Array<null>(leadingBlanks).fill(null),
    ...Array.from({ length: totalDays }, (_, i) => i + 1),
  ];
  while (cells.length % 7 !== 0) cells.push(null);

  const overdueCount = plans.filter((p) => p.active && isOverdue(p.nextDueDate)).length;
  const todayISO = today.toISOString().slice(0, 10);

  return (
    <div>
      <h1 className="page-title">تقویم نت</h1>
      <p className="page-subtitle">
        برنامه‌های سرویس دوره‌ای در {GREGORIAN_MONTHS_FA[month]} {year} — {plans.length} برنامه
        {overdueCount > 0 && `، ${overdueCount} مورد سررسید گذشته`}
      </p>

      {stats && (
        <p className="calendar-summary">
          کالیبراسیون‌های سررسید در ۳۰ روز آینده: {stats.calibrationsDueSoon} مورد
        </p>
      )}

      <div className="calendar-nav" role="group" aria-label="جابه‌جایی ماه">
        <button type="button" className="btn btn-outline btn-small" onClick={() => shiftMonth(-1)}>
          ماه قبل ‹
        </button>
        <span className="calendar-title">
          {GREGORIAN_MONTHS_FA[month]} {year}
        </span>
        <button type="button" className="btn btn-outline btn-small" onClick={() => shiftMonth(1)}>
          ماه بعد ›
        </button>
        <button type="button" className="btn btn-outline btn-small" onClick={goToToday}>
          ماه جاری
        </button>
      </div>

      {loading && <p className="loading">در حال دریافت برنامه‌های PM…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && (
        <div className="calendar" role="grid" aria-label={`تقویم ${GREGORIAN_MONTHS_FA[month]} ${year}`}>
          <div className="calendar-weekdays">
            {WEEKDAYS_FA.map((day) => (
              <div key={day} className="calendar-weekday">
                {day}
              </div>
            ))}
          </div>
          <div className="calendar-grid">
            {cells.map((day, index) => {
              if (day === null) {
                return <div key={`blank-${index}`} className="calendar-cell calendar-cell-blank" />;
              }
              const iso = toISODate(year, month, day);
              const dayPlans = plansByDate.get(iso) ?? [];
              return (
                <div
                  key={iso}
                  className={`calendar-cell${iso === todayISO ? ' calendar-cell-today' : ''}`}
                >
                  <div className="calendar-day-number">{day}</div>
                  {dayPlans.map((plan) => {
                    const overdue = plan.active && isOverdue(plan.nextDueDate);
                    return (
                      <button
                        key={plan.id}
                        type="button"
                        className={`calendar-plan${overdue ? ' calendar-plan-overdue' : ''}`}
                        onClick={() => onOpenEquipment(plan.equipmentId)}
                        title={`${plan.equipmentName} (${plan.equipmentCode}) — سررسید ${showDate(plan.nextDueDate)}`}
                      >
                        {overdue && <span className="calendar-plan-badge">سررسید گذشته</span>}
                        <span className="calendar-plan-name">{plan.equipmentName}</span>
                        <span className="calendar-plan-code">{plan.equipmentCode}</span>
                      </button>
                    );
                  })}
                </div>
              );
            })}
          </div>
        </div>
      )}

      {!loading && !error && plans.length === 0 && (
        <p className="empty-state">در این ماه برنامه سرویس دوره‌ای ثبت نشده است.</p>
      )}
    </div>
  );
}
