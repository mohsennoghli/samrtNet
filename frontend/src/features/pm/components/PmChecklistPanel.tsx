import { useEffect, useState } from 'react';
import {
  listPmChecklistExecutionsForWorkOrder,
  listPmChecklistTemplatesForEquipment,
  startPmChecklistExecution,
} from '@/features/pm/api.ts';
import type { PmChecklistExecution, PmChecklistTemplate } from '@/features/pm/types.ts';
import type { WorkOrder } from '@/features/work-orders/types.ts';
import PmChecklistRunner from '@/features/pm/components/PmChecklistRunner.tsx';

/**
 * چک‌لیست PM تصویری داخل دستور کار سرویس دوره‌ای (گام ۷): قالب متناسب
 * دسته/مدل دستگاه انتخاب و اجرا مرحله‌به‌مرحله پیش می‌رود؛ اجرای تمام‌شده
 * همان دستور کار هم اینجا دیده می‌شود.
 */
export default function PmChecklistPanel({
  order,
  onOpenWorkOrder,
}: {
  order: WorkOrder;
  onOpenWorkOrder?: (id: number) => void;
}) {
  const [executions, setExecutions] = useState<PmChecklistExecution[]>([]);
  const [templates, setTemplates] = useState<PmChecklistTemplate[]>([]);
  const [templateId, setTemplateId] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function load() {
    setLoading(true);
    Promise.all([
      listPmChecklistExecutionsForWorkOrder(order.id),
      listPmChecklistTemplatesForEquipment(order.equipmentId),
    ])
      .then(([execs, temps]) => {
        setExecutions(execs);
        setTemplates(temps);
        if (temps.length > 0) setTemplateId(String(temps[0].id));
      })
      .catch((err: unknown) =>
        setError(
          err instanceof Error ? err.message : 'دریافت چک‌لیست PM انجام نشد.',
        ),
      )
      .finally(() => setLoading(false));
  }

  useEffect(load, [order.id, order.equipmentId]); // eslint-disable-line react-hooks/exhaustive-deps

  async function handleStart() {
    if (!templateId) return;
    setSaving(true);
    setError(null);
    try {
      const execution = await startPmChecklistExecution({
        templateId: Number(templateId),
        equipmentId: order.equipmentId,
        workOrderId: order.id,
      });
      setExecutions((prev) => [
        execution,
        ...prev.filter((e) => e.id !== execution.id),
      ]);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'شروع چک‌لیست انجام نشد.');
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <p className="loading">در حال دریافت چک‌لیست PM…</p>;

  const inProgress = executions.find((e) => e.status === 'IN_PROGRESS');
  const ordered = [...executions].sort((a, b) =>
    a.status === 'IN_PROGRESS' ? -1 : b.status === 'IN_PROGRESS' ? 1 : 0,
  );
  const canStart =
    !inProgress && order.status !== 'DONE' && order.status !== 'CLOSED';

  return (
    <div>
      {error && (
        <div className="error-box" role="alert">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}


      {canStart && (
        <div className="form form-grid">
          {templates.length === 0 ? (
            <p className="empty-note form-span">
              برای دسته/مدل این دستگاه قالب چک‌لیست PM فعال نیست؛ سرپرست نت از
              صفحه «چک‌لیست PM» قالب می‌سازد.
            </p>
          ) : (
            <>
              <label className="field">
                <span>قالب چک‌لیست PM این دستگاه</span>
                <select
                  value={templateId}
                  onChange={(e) => setTemplateId(e.target.value)}
                >
                  {templates.map((t) => (
                    <option key={t.id} value={t.id}>
                      {t.name}
                      {t.model ? ` — مدل ${t.model}` : ''}
                    </option>
                  ))}
                </select>
              </label>
              <div className="field">
                <span>&nbsp;</span>
                <button
                  type="button"
                  className="btn"
                  disabled={saving || !templateId}
                  onClick={() => void handleStart()}
                >
                  {saving ? 'در حال شروع…' : 'شروع چک‌لیست PM تصویری'}
                </button>
              </div>
            </>
          )}
        </div>
      )}

      {ordered.map((execution) => (
        <PmChecklistRunner
          key={execution.id}
          execution={execution}
          onOpenWorkOrder={onOpenWorkOrder}
          onChange={(updated) =>
            setExecutions((prev) =>
              prev.map((e) => (e.id === updated.id ? updated : e)),
            )
          }
        />
      ))}
    </div>
  );
}
