import { useEffect, useMemo, useState } from 'react';
import { listEquipment } from '@/features/equipment/api.ts';
import { getPredictionReport } from '@/features/prediction/api.ts';
import type { PredictionRow } from '@/features/prediction/types.ts';
import type { Equipment, EquipmentStatus } from '@/features/equipment/types.ts';
import EquipmentCard from '@/features/equipment/components/EquipmentCard.tsx';
import EquipmentForm from '@/features/equipment/components/EquipmentForm.tsx';
import EquipmentImport from '@/features/equipment/components/EquipmentImport.tsx';
import LabelPrintModal from '@/features/equipment/components/LabelPrintModal.tsx';
import { normalizeFa } from '@/shared/lib/format.ts';

interface EquipmentListPageProps {
  onOpenEquipment: (id: number) => void;
  onOpenScanner?: () => void;
}

type StatusFilter = 'ALL' | EquipmentStatus;

// فیلتر کلاس خطر دستگاه (گام ۸) و مرتب‌سازی بر اساس امتیاز AEM
const RISK_CLASS_FILTERS = [
  { key: '', label: 'همه کلاس‌های خطر' },
  { key: 'CLASS_I', label: 'کلاس I' },
  { key: 'CLASS_IIA', label: 'کلاس IIa' },
  { key: 'CLASS_IIB', label: 'کلاس IIb' },
  { key: 'CLASS_III', label: 'کلاس III' },
  { key: 'UNASSESSED', label: 'بدون ارزیابی خطر' },
];

const SORTS = [
  { key: 'default', label: 'مرتب‌سازی پیش‌فرض' },
  { key: 'aemDesc', label: 'امتیاز AEM: زیاد به کم' },
  { key: 'aemAsc', label: 'امتیاز AEM: کم به زیاد' },
  { key: 'failureRiskDesc', label: 'خطر خرابی: زیاد به کم' },
];

const FILTERS: { key: StatusFilter; label: string }[] = [
  { key: 'ALL', label: 'همه' },
  { key: 'ACTIVE', label: 'فعال' },
  { key: 'IN_REPAIR', label: 'در حال تعمیر' },
  { key: 'STOPPED', label: 'متوقف' },
  { key: 'RESERVED', label: 'رزرو شده' },
  { key: 'MISSING', label: 'پیدا نشد' },
  { key: 'UNABLE_TO_LOCATE', label: 'UTL — پیدا نشد' },
  { key: 'SCRAPPED', label: 'اسقاط شده' },
];


export default function EquipmentListPage({ onOpenEquipment, onOpenScanner }: EquipmentListPageProps) {
  const [equipment, setEquipment] = useState<Equipment[]>([]);
  const [filter, setFilter] = useState<StatusFilter>('ALL');
  const [riskClassFilter, setRiskClassFilter] = useState('');
  const [sort, setSort] = useState('default');
  const [search, setSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  // فرم دستگاه: بسته، ثبت جدید، یا ویرایش یک دستگاه موجود
  const [formTarget, setFormTarget] = useState<
    { mode: 'create' } | { mode: 'edit'; equipment: Equipment } | null
  >(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [importOpen, setImportOpen] = useState(false);
  // انتخاب دستگاه‌ها برای چاپ دسته‌ای برچسب و برچسب‌های در حال چاپ
  const [selectedIds, setSelectedIds] = useState<Set<number>>(new Set());
  const [labelEquipment, setLabelEquipment] = useState<Equipment[] | null>(null);
  // امتیاز خطر خرابی هر دستگاه برای نشان روی کارت (گام ۱۹)
  const [failureRisk, setFailureRisk] = useState<Map<number, PredictionRow>>(
    new Map(),
  );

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

  useEffect(() => {
    getPredictionReport()
      .then((report) =>
        setFailureRisk(
          new Map(report.rows.map((row) => [row.equipmentId, row])),
        ),
      )
      .catch(() => setFailureRisk(new Map()));
  }, []);

  const visible = useMemo(() => {
    const byStatus =
      filter === 'ALL' ? equipment : equipment.filter((e) => e.status === filter);
    const byRiskClass =
      riskClassFilter === ''
        ? byStatus
        : riskClassFilter === 'UNASSESSED'
          ? byStatus.filter((e) => !e.deviceRiskClass && e.aemScore == null)
          : byStatus.filter((e) => e.deviceRiskClass === riskClassFilter);
    const q = normalizeFa(search.trim());
    const searched = !q
      ? byRiskClass
      : byRiskClass.filter((e) =>
          [e.name, e.code, e.serialNo ?? '', e.model ?? '', e.categoryName ?? '', e.locationName ?? '']
            .some((v) => normalizeFa(v).includes(q)),
        );
    if (sort === 'failureRiskDesc') {
      return [...searched].sort(
        (a, b) =>
          (failureRisk.get(b.id)?.score ?? -1) -
            (failureRisk.get(a.id)?.score ?? -1) ||
          a.code.localeCompare(b.code),
      );
    }
    if (sort === 'aemDesc' || sort === 'aemAsc') {
      const direction = sort === 'aemDesc' ? -1 : 1;
      return [...searched].sort((a, b) => {
        const aScore = a.aemScore ?? (sort === 'aemDesc' ? -1 : Number.MAX_SAFE_INTEGER);
        const bScore = b.aemScore ?? (sort === 'aemDesc' ? -1 : Number.MAX_SAFE_INTEGER);
        return direction * (aScore - bScore) || a.code.localeCompare(b.code);
      });
    }
    return searched;
  }, [equipment, filter, riskClassFilter, sort, search, failureRisk]);

  function handleSaved(saved: Equipment, mode: 'create' | 'edit') {
    setFormTarget(null);
    setEquipment((prev) =>
      mode === 'create'
        ? [saved, ...prev]
        : prev.map((e) => (e.id === saved.id ? saved : e)),
    );
    setSuccess(
      mode === 'create'
        ? `دستگاه «${saved.name}» با کد ${saved.code} ثبت شد.`
        : `تغییرات دستگاه «${saved.name}» (کد ${saved.code}) ذخیره شد.`,
    );
  }

  return (
    <div>
      <div className="page-head">
        <div>
          <h1 className="page-title">فهرست تجهیزات</h1>
          <p className="page-subtitle">همه تجهیزات ثبت‌شده در سامانه</p>
        </div>
        <div className="page-head-actions">
          {onOpenScanner && (
            <button type="button" className="btn btn-outline" onClick={onOpenScanner}>
              اسکن QR دستگاه
            </button>
          )}
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => {
              setSuccess(null);
              setImportOpen(true);
            }}
          >
            ایمپورت اکسل
          </button>
          <button
            type="button"
            className="btn"
            onClick={() => {
              setSuccess(null);
              setFormTarget({ mode: 'create' });
            }}
          >
            + ثبت دستگاه جدید
          </button>
        </div>
      </div>

      {success && (
        <p className="form-success" role="status">
          {success}
        </p>
      )}

      <input
        className="list-search"
        type="search"
        value={search}
        onChange={(e) => setSearch(e.target.value)}
        placeholder="جست‌وجو در فهرست: نام، کد، سریال یا مدل…"
        aria-label="جست‌وجو در فهرست تجهیزات"
      />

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

      <div className="risk-filter-row">
        <div className="chip-row" role="group" aria-label="فیلتر بر اساس کلاس خطر">
          {RISK_CLASS_FILTERS.map((f) => (
            <button
              key={f.key}
              type="button"
              className={`chip${riskClassFilter === f.key ? ' active' : ''}`}
              onClick={() => setRiskClassFilter(f.key)}
            >
              {f.label}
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
        <div className="label-batch-bar">
          <span>
            {selectedIds.size === 0
              ? 'برای چاپ دسته‌ای برچسب، دستگاه‌ها را انتخاب کنید.'
              : `${selectedIds.size.toLocaleString('fa-IR')} دستگاه برای چاپ برچسب انتخاب شده است.`}
          </span>
          <button
            type="button"
            className="btn btn-outline"
            onClick={() => setSelectedIds(new Set(visible.map((e) => e.id)))}
          >
            انتخاب همه نمایش‌داده‌شده
          </button>
          {selectedIds.size > 0 && (
            <button
              type="button"
              className="btn btn-outline"
              onClick={() => setSelectedIds(new Set())}
            >
              پاک کردن انتخاب
            </button>
          )}
          <button
            type="button"
            className="btn"
            disabled={selectedIds.size === 0}
            onClick={() =>
              setLabelEquipment(equipment.filter((e) => selectedIds.has(e.id)))
            }
          >
            چاپ برچسب‌های انتخاب‌شده
          </button>
        </div>
      )}

      {!loading && !error && visible.length > 0 && (
        <div className="cards-grid">
          {visible.map((item) => (
            <EquipmentCard
              key={item.id}
              equipment={item}
              failureRisk={failureRisk.get(item.id) ?? null}
              onOpen={onOpenEquipment}
              onEdit={(eq) => {
                setSuccess(null);
                setFormTarget({ mode: 'edit', equipment: eq });
              }}
              onPrintLabel={(eq) => setLabelEquipment([eq])}
              selected={selectedIds.has(item.id)}
              onToggleSelect={(eq) =>
                setSelectedIds((prev) => {
                  const next = new Set(prev);
                  if (next.has(eq.id)) next.delete(eq.id);
                  else next.add(eq.id);
                  return next;
                })
              }
            />
          ))}
        </div>
      )}

      {labelEquipment && labelEquipment.length > 0 && (
        <LabelPrintModal
          equipment={labelEquipment}
          onClose={() => setLabelEquipment(null)}
        />
      )}

      {importOpen && (
        <EquipmentImport
          onClose={() => setImportOpen(false)}
          onImported={(createdCount) => {
            load();
            setSuccess(
              `${createdCount.toLocaleString('fa-IR')} دستگاه از فایل اکسل ثبت شد.`,
            );
          }}
        />
      )}

      {formTarget && (
        <EquipmentForm
          equipment={formTarget.mode === 'edit' ? formTarget.equipment : null}
          onClose={() => setFormTarget(null)}
          onSaved={handleSaved}
        />
      )}
    </div>
  );
}
