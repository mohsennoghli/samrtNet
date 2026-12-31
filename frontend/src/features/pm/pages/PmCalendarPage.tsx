import { useEffect, useMemo, useState } from 'react';
import { jalaaliMonthLength, toGregorian, toJalaali } from 'jalaali-js';
import { listPmPlans } from '@/features/pm/api.ts';
import { getDashboardStats } from '@/features/reports/api.ts';
import type { PmPlanItem } from '@/features/pm/types.ts';
import type { DashboardStats } from '@/features/reports/types.ts';
import { daysUntil, isOverdue, JALALI_MONTHS_FA, showJalaliDate, toFaDigits } from '@/shared/lib/format.ts';
import Icon from '@/shared/components/icons.tsx';

interface PmCalendarPageProps {
  onOpenEquipment: (id: number) => void;
}

// روزهای هفته از شنبه (شروع هفته در ایران)
const WEEKDAYS_FA = ['شنبه', 'یکشنبه', 'دوشنبه', 'سه‌شنبه', 'چهارشنبه', 'پنجشنبه', 'جمعه'];

// تقویم شمسی است؛ سرور تاریخ را میلادی نگه می‌دارد و فقط نمایش شمسی است.
function toISODate(year: number, month: number, day: number): string {
  const m = String(month + 1).padStart(2, '0');
  const d = String(day).padStart(2, '0');
  return `${year}-${m}-${d}`;
}

function gregorianISOOf(jy: number, jm: number, jd: number): string {
  const g = toGregorian(jy, jm, jd);
  return toISODate(g.gy, g.gm - 1, g.gd);
}

export default function PmCalendarPage({ onOpenEquipment }: PmCalendarPageProps) {
  const todayJ = toJalaali(new Date());
  const [jy, setJy] = useState(todayJ.jy);
  const [jm, setJm] = useState(todayJ.jm);
  const [plans, setPlans] = useState<PmPlanItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [stats, setStats] = useState<DashboardStats | null>(null);

  const totalDays = jalaaliMonthLength(jy, jm);
  // بازه میلادی همین ماه شمسی برای گرفتن برنامه‌ها از سرور
  const firstDay = gregorianISOOf(jy, jm, 1);
  const lastDay = gregorianISOOf(jy, jm, totalDays);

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
  useEffect(load, [jy, jm]);

  // تعداد کالیبراسیون‌های سررسید در ۳۰ روز آینده (از آمار داشبورد)
  useEffect(() => {
    getDashboardStats()
      .then(setStats)
      .catch(() => setStats(null));
  }, []);

  function shiftMonth(delta: number) {
    const g = toGregorian(jy, jm, 1);
    const d = new Date(g.gy, g.gm - 1 + delta, 1);
    const j = toJalaali(d);
    setJy(j.jy);
    setJm(j.jm);
  }

  function goToToday() {
    const now = toJalaali(new Date());
    setJy(now.jy);
    setJm(now.jm);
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

  // getDay: 0=یکشنبه … 6=شنبه؛ با شروع هفته از شنبه، فاصله خانه‌های خالی اول ماه:
  const firstGregorian = toGregorian(jy, jm, 1);
  const leadingBlanks =
    (new Date(firstGregorian.gy, firstGregorian.gm - 1, firstGregorian.gd).getDay() + 1) % 7;
  const cells: (number | null)[] = [
    ...Array<null>(leadingBlanks).fill(null),
    ...Array.from({ length: totalDays }, (_, i) => i + 1),
  ];
  while (cells.length % 7 !== 0) cells.push(null);

  const overdueCount = plans.filter((p) => p.active && isOverdue(p.nextDueDate)).length;
  const monthTitle = `${JALALI_MONTHS_FA[jm - 1]} ${toFaDigits(jy)}`;

  return (
    <div>
      <h1 className="page-title">تقویم نت</h1>
      <p className="page-subtitle">
        برنامه‌های سرویس دوره‌ای در {monthTitle} — {toFaDigits(plans.length)} برنامه
        {overdueCount > 0 && `، ${toFaDigits(overdueCount)} مورد سررسید گذشته`}
      </p>

      {stats && (
        <p className="calendar-summary">
          کالیبراسیون‌های سررسید در ۳۰ روز آینده: {toFaDigits(stats.calibrationsDueSoon)} مورد
        </p>
      )}

      <div className="calendar-nav" role="group" aria-label="جابه‌جایی ماه">
        <button type="button" className="btn btn-outline btn-small" onClick={() => shiftMonth(-1)}>
          ماه قبل ‹
        </button>
        <span className="calendar-title">{monthTitle}</span>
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
        <div className="calendar" role="grid" aria-label={`تقویم ${monthTitle}`}>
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
              const iso = gregorianISOOf(jy, jm, day);
              const dayPlans = plansByDate.get(iso) ?? [];
              const isToday = todayJ.jy === jy && todayJ.jm === jm && todayJ.jd === day;
              return (
                <div key={iso} className={`calendar-cell${isToday ? ' calendar-cell-today' : ''}`}>
                  <div className="calendar-day-number">{toFaDigits(day)}</div>
                  {dayPlans.map((plan) => {
                    const overdue = plan.active && isOverdue(plan.nextDueDate);
                    const days = daysUntil(plan.nextDueDate);
                    const soon =
                      plan.active && !overdue && days !== null && days <= 7;
                    return (
                      <button
                        key={plan.id}
                        type="button"
                        className={`calendar-plan${
                          overdue
                            ? ' calendar-plan-overdue'
                            : soon
                              ? ' calendar-plan-soon'
                              : !plan.active
                                ? ' calendar-plan-inactive'
                                : ''
                        }`}
                        onClick={() => onOpenEquipment(plan.equipmentId)}
                        title={`${plan.equipmentName} (${plan.equipmentCode}) — سررسید ${showJalaliDate(plan.nextDueDate)}`}
                      >
                        {(overdue || soon || !plan.active) && (
                          <span className="calendar-plan-badge">
                            <Icon
                              name={overdue ? 'alert' : soon ? 'clock' : 'minus'}
                              className="status-badge-icon"
                            />{' '}
                            {overdue
                              ? 'سررسید گذشته (معوق)'
                              : soon
                                ? days === 0
                                  ? 'سررسید امروز'
                                  : 'نزدیک سررسید'
                                : 'غیرفعال'}
                          </span>
                        )}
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
