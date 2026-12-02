import { useEffect, useMemo, useState } from 'react';
import { listEquipment } from '../api.ts';
import type { Equipment, EquipmentStatus } from '../types.ts';
import EquipmentCard from '../components/EquipmentCard.tsx';

interface EquipmentListPageProps {
  onOpenEquipment: (id: number) => void;
}

type StatusFilter = 'ALL' | EquipmentStatus;

const FILTERS: { key: StatusFilter; label: string }[] = [
  { key: 'ALL', label: 'همه' },
  { key: 'ACTIVE', label: 'فعال' },
  { key: 'IN_REPAIR', label: 'در حال تعمیر' },
  { key: 'STOPPED', label: 'متوقف' },
  { key: 'RESERVED', label: 'رزرو شده' },
  { key: 'SCRAPPED', label: 'اسقاط شده' },
];

export default function EquipmentListPage({ onOpenEquipment }: EquipmentListPageProps) {
  const [equipment, setEquipment] = useState<Equipment[]>([]);
  const [filter, setFilter] = useState<StatusFilter>('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  function load() {
    setLoading(true);
    setError(null);
    listEquipment()
      .then(setEquipment)
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت فهرست تجهیزات رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  const visible = useMemo(
    () => (filter === 'ALL' ? equipment : equipment.filter((e) => e.status === filter)),
    [equipment, filter],
  );

  return (
    <div>
      <h1 className="page-title">فهرست تجهیزات</h1>
      <p className="page-subtitle">همه تجهیزات ثبت‌شده در سامانه</p>

      <div className="chip-row" role="group" aria-label="فیلتر بر اساس وضعیت">
        {FILTERS.map((f) => (
          <button
            key={f.key}
            type="button"
            className={`chip${filter === f.key ? ' active' : ''}`}
            onClick={() => setFilter(f.key)}
          >
            {f.label}
          </button>
        ))}
      </div>

      {loading && <p className="loading">در حال دریافت فهرست تجهیزات…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && visible.length === 0 && (
        <p className="empty-state">تجهیزی با این وضعیت ثبت نشده است.</p>
      )}

      {!loading && !error && visible.length > 0 && (
        <div className="cards-grid">
          {visible.map((item) => (
            <EquipmentCard key={item.id} equipment={item} onOpen={onOpenEquipment} />
          ))}
        </div>
      )}
    </div>
  );
}
