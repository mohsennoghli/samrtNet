import { useEffect, useState } from 'react';
import { generateDueWorkOrders, listPmPlans } from '@/features/pm/api.ts';
import type { PmPlanItem } from '@/features/pm/types.ts';
import { PM_INTERVAL_LABELS } from '@/features/work-orders/labels.ts';
import { daysUntil, isOverdue, showDate } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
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
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>تجهیز</th>
                <th>نوع بازه</th>
                <th>مقدار بازه</th>
                <th>سرویس بعدی (تاریخ)</th>
                <th>سرویس بعدی (کارکرد)</th>
                <th>وضعیت سررسید</th>
                <th>فعال؟</th>
              </tr>
            </thead>
            <tbody>
              {visible.map((plan) => {
                const overdue = plan.active && isOverdue(plan.nextDueDate);
                const days = daysUntil(plan.nextDueDate);
                return (
                  <tr key={plan.id} className={overdue ? 'row-alert' : ''}>
                    <td>
                      <button
                        type="button"
                        className="link-button"
                        onClick={() => onOpenEquipment(plan.equipmentId)}
                      >
                        {plan.equipmentName}
                      </button>
                      <div className="code">{plan.equipmentCode}</div>
                    </td>
                    <td>{PM_INTERVAL_LABELS[plan.intervalType] ?? plan.intervalType}</td>
                    <td>{plan.intervalValue ?? '—'}</td>
                    <td>{showDate(plan.nextDueDate)}</td>
                    <td>{plan.nextDueMeter ?? '—'}</td>
                    <td>
                      {!plan.active ? (
                        <StatusBadge tone="muted" label="غیرفعال" />
                      ) : overdue ? (
                        <StatusBadge tone="danger" label="سررسید گذشته (معوق)" />
                      ) : days !== null && days <= 30 ? (
                        <StatusBadge
                          tone={dueTone(days)}
                          label={days === 0 ? 'سررسید امروز' : `${days} روز دیگر`}
                        />
                      ) : (
                        <StatusBadge tone="success" label="در موعد" />
                      )}
                    </td>
                    <td>{plan.active ? 'بله' : 'خیر'}</td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
