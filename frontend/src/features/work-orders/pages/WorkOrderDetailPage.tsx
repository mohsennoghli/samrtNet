import { useEffect, useMemo, useState } from 'react';
import type { FormEvent } from 'react';
import {
  getWorkOrder,
  listFailureCatalog,
  listRepairRequests,
} from '@/features/work-orders/api.ts';
import { isNetworkError } from '@/shared/api/client.ts';
import {
  cacheWorkOrders,
  enqueueOperation,
  getCachedWorkOrders,
  syncQueue,
} from '@/shared/lib/offline.ts';
import type { AuthUser } from '@/features/admin/types.ts';
import type { RepairRequest, WorkOrder } from '@/features/work-orders/types.ts';
import AttachmentPanel from '@/shared/components/AttachmentPanel.tsx';
import AcceptancePanel from '@/features/work-orders/components/AcceptancePanel.tsx';
import PmChecklistPanel from '@/features/pm/components/PmChecklistPanel.tsx';
import WorkOrderPartsPanel from '@/features/work-orders/components/WorkOrderPartsPanel.tsx';
import {
  WORK_ORDER_PRIORITY_LABELS,
  WORK_ORDER_TYPE_LABELS,
  workOrderStatusLabel,
} from '@/features/work-orders/labels.ts';
import { showDate, toLocalInput } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { priorityTone, workOrderStatusTone } from '@/shared/lib/status.ts';

// ثبت اتمام از هر وضعیت باز ممکن است؛ ثبت از راه صف آفلاین می‌رود و
// همگام‌سازی سرور (گام ۵) اگر دستور کار در سرور بسته/انجام شده باشد
// تعارض را با پیام فارسی برمی‌گرداند و داده روی گوشی می‌ماند.
const COMPLETABLE = new Set([
  'NEW',
  'ASSIGNED',
  'IN_PROGRESS',
  'WAITING_PART',
  'WAITING_DECISION',
  'RETURNED',
]);
const STARTABLE = new Set([
  'NEW',
  'ASSIGNED',
  'WAITING_PART',
  'WAITING_DECISION',
  'RETURNED',
]);


export default function WorkOrderDetailPage({
  workOrderId,
  currentUser,
  onBack,
  onOpenEquipment,
  onOpenWorkOrder,
}: {
  workOrderId: number;
  currentUser: AuthUser;
  onBack: () => void;
  onOpenEquipment: (id: number) => void;
  onOpenWorkOrder?: (id: number) => void;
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
  const [fromCache, setFromCache] = useState(false);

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
        setFromCache(false);
        void cacheWorkOrders(`work-order-${o.id}`, [o]);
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
      .catch(async (err: unknown) => {
        // آفلاین: آخرین نسخه ذخیره‌شده روی گوشی نشان داده می‌شود.
        const cached =
          (await getCachedWorkOrders(`work-order-${workOrderId}`))?.orders[0] ??
          null;
        if (cached && (isNetworkError(err) || !navigator.onLine)) {
          setOrder(cached);
          setFromCache(true);
          return;
        }
        setError(err instanceof Error ? err.message : 'خطایی در دریافت دستور کار رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, [workOrderId]);

  const canComplete = useMemo(() => (order ? COMPLETABLE.has(order.status) : false), [order]);

  async function handleStart() {
    if (!order) return;
    setSaving(true);
    setNotice(null);
    try {
      await enqueueOperation({
        kind: 'START',
        workOrderId: order.id,
        woNo: order.woNo,
        baseStatus: order.status,
      });
      if (navigator.onLine) {
        const summary = await syncQueue();
        setNotice(summary.messages.join(' ') || `شروع کار ${order.woNo} ثبت شد.`);
        load();
      } else {
        setNotice(
          `شروع کار ${order.woNo} روی گوشی ذخیره شد و با برگشت اتصال همگام می‌شود.`,
        );
      }
    } finally {
      setSaving(false);
    }
  }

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
      // ثبت اتمام همیشه از صف آفلاین می‌رود: آنلاین همان لحظه همگام
      // می‌شود، آفلاین روی گوشی می‌ماند تا برگشت اتصال.
      await enqueueOperation({
        kind: 'COMPLETE',
        workOrderId: order.id,
        woNo: order.woNo,
        baseStatus: order.status,
        laborHours: hours,
        completedAt,
        delayReason: delayReason.trim() || undefined,
        completionNotes: completionNotes.trim() || undefined,
      });
      if (navigator.onLine) {
        const summary = await syncQueue();
        setNotice(
          summary.messages.join(' ') ||
            `نتیجه کار دستور ${order.woNo} ثبت شد.`,
        );
        load();
      } else {
        setNotice(
          `اتمام کار دستور ${order.woNo} روی گوشی ذخیره شد و با برگشت اتصال خودکار همگام می‌شود.`,
        );
      }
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
      {fromCache && (
        <p className="form-note">
          اتصال به سرور نیست؛ آخرین نسخه ذخیره‌شده روی گوشی نشان داده می‌شود و
          ثبت‌های شما با برگشت اتصال همگام می‌شود.
        </p>
      )}
      {STARTABLE.has(order.status) && (
        <p>
          <button
            type="button"
            className="btn btn-outline"
            disabled={saving}
            onClick={() => void handleStart()}
          >
            شروع کار
          </button>
        </p>
      )}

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
            <dd>
              <StatusBadge
                tone={workOrderStatusTone(order.status)}
                label={workOrderStatusLabel(order)}
              />
            </dd>
          </div>
          <div>
            <dt>اولویت</dt>
            <dd>
              <StatusBadge
                tone={priorityTone(order.priority)}
                label={`اولویت ${WORK_ORDER_PRIORITY_LABELS[order.priority] ?? order.priority}`}
              />
            </dd>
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

      {/* چک‌لیست PM تصویری مرحله‌ای روی دستور کار سرویس دوره‌ای (گام ۷) */}
      {order.type === 'PM' && (
        <section className="detail-section">
          <h2>چک‌لیست PM تصویری</h2>
          <PmChecklistPanel order={order} onOpenWorkOrder={onOpenWorkOrder} />
        </section>
      )}

      {/* قطعات مصرفی دستور کار از انبار و هزینه آن‌ها (گام ۱۴) */}
      <section className="detail-section">
        <h2>قطعات مصرفی دستور کار</h2>
        <WorkOrderPartsPanel
          workOrderId={order.id}
          canOperate={
            currentUser.roleName === 'مدیر سیستم' ||
            currentUser.roleName === 'سرپرست نت' ||
            currentUser.roleName === 'تکنسین'
          }
        />
      </section>

      {/* عکس و سند دستور کار: عکس قبل/بعد تعمیر، گزارش سرویس و صورت‌جلسه */}
      <section className="detail-section">
        <h2>عکس و سند دستور کار</h2>
        <AttachmentPanel ownerType="WORK_ORDER" ownerId={order.id} ownerLabel={order.woNo} />
      </section>

      {(order.status === 'DONE' ||
        order.status === 'CLOSED' ||
        order.status === 'RETURNED') && (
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

      {/* تأیید تحویل بخش درخواست‌کننده با امضای دستی و سابقه تأیید/رد (گام ۶) */}
      <AcceptancePanel
        order={order}
        currentUser={currentUser}
        onDecided={(updated) => {
          setOrder(updated);
          setNotice(
            updated.status === 'CLOSED'
              ? `تحویل دستور کار ${updated.woNo} تأیید و دستور کار بسته شد.`
              : `تحویل دستور کار ${updated.woNo} رد شد و برای اصلاح برگشت.`,
          );
        }}
      />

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
                {saving ? 'در حال ثبت…' : 'ثبت نتیجه و ارسال برای تأیید بخش'}
              </button>
            </div>
          </form>
        </section>
      )}

      {!canComplete && order.status !== 'DONE' && order.status !== 'CLOSED' && order.status !== 'RETURNED' && (
        <p className="empty-note">برای این دستور کار ثبت نتیجه ممکن نیست.</p>
      )}
    </div>
  );
}
