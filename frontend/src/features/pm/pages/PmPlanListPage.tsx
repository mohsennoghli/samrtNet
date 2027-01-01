import { useEffect, useState } from 'react';
import { generateDueWorkOrders, listPmPlans } from '@/features/pm/api.ts';
import type { PmPlanItem } from '@/features/pm/types.ts';
import { PM_INTERVAL_LABELS } from '@/features/work-orders/labels.ts';
import { daysUntil, isOverdue, showDate } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import DataGrid from '@/shared/components/DataGrid.tsx';
import { dueTone } from '@/shared/lib/status.ts';

interface PmPlanListPageProps {
  onOpenEquipment: (id: number) => void;
}

export default function PmPlanListPage({ onOpenEquipment }: PmPlanListPageProps) {
  const [plans, setPlans] = useState<PmPlanItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [onlyOverdue, setOnlyOverdue] = useState(false);
  const [generating, setGenerating] = useState(false);
  const [generateMessage, setGenerateMessage] = useState<string | null>(null);

  async function handleGenerateDue() {
    setGenerating(true);
    setGenerateMessage(null);
    setError(null);
    try {
      const { created } = await generateDueWorkOrders();
      setGenerateMessage(
        created > 0
          ? `${created} دستور کار ایجاد شد.`
          : 'دستور کار سررسید جدیدی برای تولید نبود.',
      );
      load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'خطایی در تولید دستور کار رخ داد.');
    } finally {
      setGenerating(false);
    }
  }

  function load() {
    setLoading(true);
    setError(null);
    listPmPlans()
      .then(setPlans)
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت برنامه‌های PM رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  const visible = onlyOverdue
    ? plans.filter((p) => p.active && isOverdue(p.nextDueDate))
    : plans;
  const overdueCount = plans.filter((p) => p.active && isOverdue(p.nextDueDate)).length;

  return (
    <div>
      <h1 className="page-title">برنامه‌های سرویس دوره‌ای (PM)</h1>
      <p className="page-subtitle">
        همه برنامه‌های سرویس دوره‌ای تجهیزات — {plans.length} برنامه
        {overdueCount > 0 && `، ${overdueCount} مورد سررسید گذشته`}
      </p>

      <div className="chip-row" role="group" aria-label="فیلتر برنامه‌ها">
        <button
          type="button"
          className={`chip${!onlyOverdue ? ' active' : ''}`}
          onClick={() => setOnlyOverdue(false)}
        >
          همه برنامه‌ها
        </button>
        <button
          type="button"
          className={`chip${onlyOverdue ? ' active' : ''}`}
          onClick={() => setOnlyOverdue(true)}
        >
          فقط سررسید گذشته ({overdueCount})
        </button>
        <button
          type="button"
          className="btn btn-gold btn-small"
          onClick={() => void handleGenerateDue()}
          disabled={generating || loading}
        >
          {generating ? 'در حال تولید…' : 'تولید دستور کار سررسید'}
        </button>
      </div>

      {generateMessage && <p className="form-success">{generateMessage}</p>}

      {loading && <p className="loading">در حال دریافت برنامه‌های PM…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && visible.length === 0 && (
        <p className="empty-state">برنامه سرویس دوره‌ای ثبت نشده است.</p>
      )}

      {!loading && !error && visible.length > 0 && (
        <DataGrid
          ariaLabel="برنامه‌های سرویس دوره‌ای"
          rows={visible}
          rowKey={(plan) => plan.id}
          searchPlaceholder="جستجو: نام یا کد تجهیز…"
          rowClassName={(plan) => (plan.active && isOverdue(plan.nextDueDate) ? 'row-alert' : '')}
          columns={[
            { key: 'equipment', title: 'تجهیز', sortValue: (plan) => plan.equipmentName,
              searchText: (plan) => `${plan.equipmentName} ${plan.equipmentCode}`,
              render: (plan) => (<>
                <button type="button" className="link-button"
                  onClick={() => onOpenEquipment(plan.equipmentId)}>{plan.equipmentName}</button>
                <div className="code">{plan.equipmentCode}</div></>) },
            { key: 'intervalType', title: 'نوع بازه',
              sortValue: (plan) => PM_INTERVAL_LABELS[plan.intervalType] ?? plan.intervalType,
              render: (plan) => PM_INTERVAL_LABELS[plan.intervalType] ?? plan.intervalType },
            { key: 'intervalValue', title: 'مقدار بازه', sortValue: (plan) => plan.intervalValue,
              render: (plan) => plan.intervalValue ?? '—' },
            { key: 'nextDueDate', title: 'سرویس بعدی (تاریخ)', sortValue: (plan) => plan.nextDueDate,
              render: (plan) => showDate(plan.nextDueDate) },
            { key: 'nextDueMeter', title: 'سرویس بعدی (کارکرد)', sortValue: (plan) => plan.nextDueMeter,
              render: (plan) => plan.nextDueMeter ?? '—' },
            { key: 'due', title: 'وضعیت سررسید', sortValue: (plan) => plan.nextDueDate,
              render: (plan) => {
                const overdue = plan.active && isOverdue(plan.nextDueDate);
                const days = daysUntil(plan.nextDueDate);
                if (!plan.active) return <StatusBadge tone="muted" label="غیرفعال" />;
                if (overdue) return <StatusBadge tone="danger" label="سررسید گذشته (معوق)" />;
                if (days !== null && days <= 30)
                  return <StatusBadge tone={dueTone(days)}
                    label={days === 0 ? 'سررسید امروز' : `${days} روز دیگر`} />;
                return <StatusBadge tone="success" label="در موعد" />;
              } },
            { key: 'active', title: 'فعال؟', sortValue: (plan) => (plan.active ? 1 : 0),
              render: (plan) => (plan.active ? 'بله' : 'خیر') },
          ]}
        />
      )}
    </div>
  );
}
