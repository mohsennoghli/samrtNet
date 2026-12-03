import { useEffect, useMemo, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import {
  getAccreditationReport,
  getDashboardStats,
  searchEquipment,
} from '../api.ts';
import type { AccreditationReport, DashboardStats, Equipment } from '../types.ts';
import EquipmentCard from '../components/EquipmentCard.tsx';
import Icon from '../components/icons.tsx';
import hospitalBanner from '../assets/hospital-banner.webp';

const ABOUT_FEATURES = [
  {
    icon: 'monitor' as const,
    title: 'پرونده کامل تجهیز',
    text: 'مشخصات، وضعیت، تاریخچه و اسناد هر دستگاه در یک صفحه',
  },
  {
    icon: 'calendarCheck' as const,
    title: 'سرویس دوره‌ای',
    text: 'برنامه‌های نگهداشت پیشگیرانه و تقویم سررسیدها',
  },
  {
    icon: 'filePlus' as const,
    title: 'درخواست تعمیر',
    text: 'ثبت خرابی با کاتالوگ ساخت‌یافته علت و شدت',
  },
  {
    icon: 'wrench' as const,
    title: 'دستور کار',
    text: 'پیگیری تعمیر از ثبت تا تحویل و بستن کار',
  },
  {
    icon: 'chart' as const,
    title: 'گزارش اعتباربخشی',
    text: 'گزارش آماده بازرسی، با خروجی اکسل',
  },
  {
    icon: 'users' as const,
    title: 'کاربران و نقش‌ها',
    text: 'دسترسی هر نقش، از مدیر سیستم تا درخواست‌کننده',
  },
];
import { BarChart, DonutChart, RingGauge } from '../components/Charts.tsx';
import {
  EQUIPMENT_STATUS_LABELS,
  toFaDigits,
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

interface HomePageProps {
  onOpenEquipment: (id: number) => void;
}

// تجهیزات نمونه‌ای که در داده‌های اولیه (seed) بک‌اند وجود دارند
const SAMPLE_DEVICES = ['ونتیلاتور ICU', 'مانیتور بیمار', 'سی‌تی‌اسکن'];

export default function HomePage({ onOpenEquipment }: HomePageProps) {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<Equipment[] | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [searched, setSearched] = useState(false);
  const [stats, setStats] = useState<DashboardStats | null>(null);
  const [report, setReport] = useState<AccreditationReport | null>(null);
  const debounceTimer = useRef<number | undefined>(undefined);

  // آمار داشبورد؛ اگر بک‌اند در دسترس نباشد، نوار آمار پنهان می‌ماند.
  useEffect(() => {
    getDashboardStats()
      .then(setStats)
      .catch(() => setStats(null));
    // داده نمودارهای مدیریتی از گزارش اعتباربخشی (داده واقعی، بدون بک‌اند جدید)
    getAccreditationReport()
      .then(setReport)
      .catch(() => setReport(null));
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

  return (
    <div>
      <section className="hero">
        <img
          className="hero-banner"
          src={hospitalBanner}
          alt="تجهیزات بیمارستانی — تخت، مانیتور علائم حیاتی و سی‌تی‌اسکن"
        />
        <h1>نگهدار سلامت</h1>
        <p>سامانه نگهداری و تعمیرات تجهیزات بیمارستانی — پرونده کامل هر تجهیز، با یک جست‌وجو</p>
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

      {stats && (
        <section className="stats-strip" aria-label="آمار سامانه">
          <div className="stat-card">
            <span className="stat-value">{stats.equipmentTotal}</span>
            <span className="stat-label">تجهیز ثبت‌شده</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{stats.openWorkOrders}</span>
            <span className="stat-label">دستور کار باز</span>
          </div>
          <div className="stat-card stat-alert">
            <span className="stat-value">{stats.overduePmPlans}</span>
            <span className="stat-label">سرویس دوره‌ای سررسید گذشته</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{stats.calibrationsDueSoon}</span>
            <span className="stat-label">کالیبراسیون در ۳۰ روز آینده</span>
          </div>
          <div className="stat-card">
            <span className="stat-value">{stats.newRepairRequests}</span>
            <span className="stat-label">درخواست تعمیر جدید</span>
          </div>
        </section>
      )}

      {report && (
        <section aria-label="نمودارهای مدیریتی">
          <h2 className="charts-title">نمودارهای مدیریتی</h2>
          <div className="charts-grid">
            <div className="detail-section chart-card">
              <h3>تجهیزات بر اساس وضعیت</h3>
              <DonutChart data={equipmentSlices} centerLabel="تجهیز" />
            </div>
            <div className="detail-section chart-card">
              <h3>دستور کارهای باز بر اساس وضعیت</h3>
              <BarChart data={workOrderSlices} />
            </div>
            <div className="detail-section chart-card">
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
            <div className="detail-section chart-card">
              <h3>نتایج کالیبراسیون</h3>
              <BarChart data={calibrationSlices} />
            </div>
          </div>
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

      <section className="about-section" aria-label="درباره برنامه">
        <h2>درباره نگهدار سلامت</h2>
        <p>
          نگهدار سلامت سامانه نگهداری و تعمیرات تجهیزات بیمارستانی است.
          پرونده کامل هر تجهیز — مشخصات، وضعیت، سرویس‌های دوره‌ای، تعمیرات،
          کالیبراسیون و قراردادها — با یک جست‌وجو در دسترس است؛ تا تجهیزات
          حیاتی بیمارستان همیشه آماده‌به‌کار بمانند.
        </p>
        <div className="about-features">
          {ABOUT_FEATURES.map((f) => (
            <div key={f.title} className="about-feature">
              <Icon name={f.icon} className="about-feature-icon" />
              <strong>{f.title}</strong>
              <span>{f.text}</span>
            </div>
          ))}
        </div>
      </section>

      <footer className="contact-section" aria-label="ارتباط با ما">
        <h2>ارتباط با ما</h2>
        <p>
          برای خرید، پشتیبانی و درخواست نمایش (دمو) با ما در ارتباط باشید.
        </p>
        <ul className="contact-list">
          <li>
            <span>تلفن</span>
            <span className="contact-value">به‌زودی</span>
          </li>
          <li>
            <span>ایمیل</span>
            <span className="contact-value">به‌زودی</span>
          </li>
        </ul>
      </footer>
    </div>
  );
}
