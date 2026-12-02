import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { getDashboardStats, searchEquipment } from '../api.ts';
import type { DashboardStats, Equipment } from '../types.ts';
import EquipmentCard from '../components/EquipmentCard.tsx';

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
  const debounceTimer = useRef<number | undefined>(undefined);

  // آمار داشبورد؛ اگر بک‌اند در دسترس نباشد، نوار آمار پنهان می‌ماند.
  useEffect(() => {
    getDashboardStats()
      .then(setStats)
      .catch(() => setStats(null));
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

  return (
    <div>
      <section className="hero">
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
    </div>
  );
}
