import { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  completeWorkOrder,
  getWorkOrder,
  listFailureCatalog,
  listRepairRequests,
} from '../api.ts';
import type { RepairRequest, WorkOrder } from '../types.ts';
import AttachmentPanel from '../components/AttachmentPanel.tsx';
import {
  WORK_ORDER_PRIORITY_LABELS,
  WORK_ORDER_STATUS_LABELS,
  WORK_ORDER_TYPE_LABELS,
  showDate,
} from '../labels.ts';

// فقط از «در حال انجام» می‌توان نتیجه کار را ثبت کرد؛ گذر به DONE در
// ALLOWED_TRANSITIONS بک‌اند فقط برای IN_PROGRESS تعریف شده است.
const COMPLETABLE = new Set(['IN_PROGRESS']);

function toLocalInput(d: Date): string {
  const pad = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}

export default function WorkOrderDetailPage({
  workOrderId,
  onBack,
  onOpenEquipment,
}: {
  workOrderId: number;
  onBack: () => void;
  onOpenEquipment: (id: number) => void;
}) {
  const [order, setOrder] = useState<WorkOrder | null>(null);
  const [request, setRequest] = useState<RepairRequest | null>(null);
  const [modeName, setModeName] = useState<string | null>(null);
  const [causeName, setCauseName] = useState<string | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);

  const [laborHours, setLaborHours] = useState('');
  const [completedAt, setCompletedAt] = useState(() => toLocalInput(new Date()));
  const [delayReason, setDelayReason] = useState('');
  const [completionNotes, setCompletionNotes] = useState('');

  function load() {
    setLoading(true);
    setError(null);
    getWorkOrder(workOrderId)
      .then((o) => {
        setOrder(o);
        if (o.requestId) {
          listRepairRequests()
            .then((rs) => setRequest(rs.find((r) => r.id === o.requestId) ?? null))
            .catch(() => setRequest(null));
        }
        listFailureCatalog()
          .then((systems) => {
            for (const system of systems) {
              for (const mode of system.modes) {
                if (mode.id === o.failureModeId) setModeName(mode.name);
                for (const cause of mode.causes) {
                  if (cause.id === o.failureCauseId) setCauseName(cause.name);
                }
              }
            }
          })
          .catch(() => {
            setModeName(null);
            setCauseName(null);
          });
      })
      .catch((err: unknown) => {
        setError(err instanceof Error ? err.message : 'خطایی در دریافت دستور کار رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, [workOrderId]);

  const canComplete = useMemo(() => (order ? COMPLETABLE.has(order.status) : false), [order]);

  async function handleComplete(event: FormEvent) {
    event.preventDefault();
    if (!order) return;
    setFormError(null);
    setNotice(null);
    const hours = Number(laborHours);
    if (Number.isNaN(hours) || hours < 0) {
      setFormError('ساعت کارکرد را درست وارد کنید.');
      return;
    }
    if (!completedAt) {
      setFormError('تاریخ انجام را وارد کنید.');
      return;
    }
    setSaving(true);
    try {
      const updated = await completeWorkOrder(order.id, {
        laborHours: hours,
        completedAt,
        delayReason: delayReason.trim() || undefined,
        completionNotes: completionNotes.trim() || undefined,
      });
      setOrder(updated);
      setNotice(`نتیجه کار دستور ${updated.woNo} ثبت شد و وضعیت آن «انجام شده» شد.`);
    } catch (err) {
      setFormError(err instanceof Error ? err.message : 'خطایی در ثبت نتیجه کار رخ داد.');
    } finally {
      setSaving(false);
    }
  }

  if (loading) return <p className="loading">در حال دریافت دستور کار…</p>;

  if (error || !order) {
    return (
      <div className="error-box">
        <p>{error ?? 'دستور کار یافت نشد.'}</p>
        <button className="btn" onClick={onBack}>
          بازگشت به فهرست
        </button>
      </div>
    );
  }

  return (
    <div>
      <button type="button" className="btn btn-outline" onClick={onBack}>
        → بازگشت به دستورهای کار
      </button>
      <h1 className="page-title">دستور کار {order.woNo}</h1>
      <p className="page-subtitle">
        {WORK_ORDER_TYPE_LABELS[order.type] ?? order.type} · {order.equipmentName}
      </p>

      {notice && <p className="form-success">{notice}</p>}

      <section className="detail-section">
        <h2>مشخصات دستور کار</h2>
        <dl className="spec-grid">
          <div>
            <dt>تجهیز</dt>
            <dd>
              <button
                type="button"
                className="link-button"
                onClick={() => onOpenEquipment(order.equipmentId)}
              >
                {order.equipmentName}
              </button>
            </dd>
          </div>
          <div>
            <dt>وضعیت</dt>
            <dd>{WORK_ORDER_STATUS_LABELS[order.status] ?? order.status}</dd>
          </div>
          <div>
            <dt>اولویت</dt>
            <dd>{WORK_ORDER_PRIORITY_LABELS[order.priority] ?? order.priority}</dd>
          </div>
          <div>
            <dt>مسئول انجام</dt>
            <dd>{order.assignedToName ?? '—'}</dd>
          </div>
          <div>
            <dt>تاریخ باز شدن</dt>
            <dd>{showDate(order.openedAt)}</dd>
          </div>
          <div>
            <dt>حالت خرابی</dt>
            <dd>{modeName ?? '—'}</dd>
          </div>
          <div>
            <dt>علت خرابی</dt>
            <dd>{causeName ?? '—'}</dd>
          </div>
          <div>
            <dt>ساعت توقف تجهیز</dt>
            <dd>{order.downtimeHours ?? '—'}</dd>
          </div>
        </dl>
        {request && (
          <p className="modal-note">درخواست مرتبط ({request.requestNo}): {request.description}</p>
        )}
      </section>

      {/* عکس و سند دستور کار: عکس قبل/بعد تعمیر، گزارش سرویس و صورت‌جلسه */}
      <section className="detail-section">
        <h2>عکس و سند دستور کار</h2>
        <AttachmentPanel ownerType="WORK_ORDER" ownerId={order.id} />
      </section>

      {(order.status === 'DONE' || order.status === 'CLOSED') && (
        <section className="detail-section">
          <h2>نتیجه ثبت‌شده کار</h2>
          <dl className="spec-grid">
            <div>
              <dt>انجام‌دهنده</dt>
              <dd>{order.assignedToName ?? '—'}</dd>
            </div>
            <div>
              <dt>ساعت کارکرد</dt>
              <dd>{order.laborHours ?? '—'}</dd>
            </div>
            <div>
              <dt>تاریخ انجام</dt>
              <dd>{showDate(order.completedAt)}</dd>
            </div>
            <div>
              <dt>تاریخ بسته شدن</dt>
              <dd>{showDate(order.closedAt)}</dd>
            </div>
            <div>
              <dt>علت تأخیر</dt>
              <dd>{order.delayReason || '—'}</dd>
            </div>
            <div>
              <dt>شرح نتیجه</dt>
              <dd>{order.completionNotes || '—'}</dd>
            </div>
          </dl>
        </section>
      )}

      {canComplete && (
        <section className="detail-section form-section">
          <h2>ثبت نتیجه کار</h2>
          <form onSubmit={handleComplete} className="form form-grid">
            <label className="field">
              <span>ساعت کارکرد (ساعت)</span>
              <input
                type="number"
                dir="ltr"
                min={0}
                step={0.5}
                value={laborHours}
                onChange={(e) => setLaborHours(e.target.value)}
                placeholder="مثلاً 2.5"
                required
              />
            </label>
            <label className="field">
              <span>تاریخ انجام</span>
              <input
                type="datetime-local"
                dir="ltr"
                value={completedAt}
                onChange={(e) => setCompletedAt(e.target.value)}
                required
              />
            </label>
            <label className="field">
              <span>علت تأخیر (در صورت تأخیر)</span>
              <input
                type="text"
                value={delayReason}
                onChange={(e) => setDelayReason(e.target.value)}
                placeholder="مثلاً انتظار برای قطعه یدکی"
              />
            </label>
            <label className="field">
              <span>شرح نتیجه کار</span>
              <textarea
                value={completionNotes}
                onChange={(e) => setCompletionNotes(e.target.value)}
                placeholder="چه کاری انجام شد؟"
                rows={3}
              />
            </label>
            {formError && <p className="form-error form-span">{formError}</p>}
            <div className="form-span">
              <button className="btn" type="submit" disabled={saving}>
                {saving ? 'در حال ثبت…' : 'ثبت نتیجه و انجام شده'}
              </button>
            </div>
          </form>
        </section>
      )}

      {!canComplete && order.status !== 'DONE' && order.status !== 'CLOSED' && (
        <p className="empty-note">
          برای ثبت نتیجه، اول وضعیت دستور کار را به «در حال انجام» تغییر دهید.
        </p>
      )}
    </div>
  );
}
