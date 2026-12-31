import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { listMyWorkOrders } from '@/features/work-orders/api.ts';
import { isNetworkError } from '@/shared/api/client.ts';
import type { WorkOrder } from '@/features/work-orders/types.ts';
import {
  QUEUE_CHANGED_EVENT,
  cacheWorkOrders,
  enqueueOperation,
  getCachedWorkOrders,
  listQueue,
  syncQueue,
} from '@/shared/lib/offline.ts';
import type { QueuedOperation } from '@/shared/lib/offline.ts';
import {
  WORK_ORDER_PRIORITY_LABELS,
  WORK_ORDER_STATUS_LABELS,
  WORK_ORDER_TYPE_LABELS,
} from '@/features/work-orders/labels.ts';
import { showDate, toLocalInput } from '@/shared/lib/format.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { priorityTone, workOrderStatusTone } from '@/shared/lib/status.ts';

const CACHE_KEY = 'my-work-orders';
const OPEN_STATUSES = new Set([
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


/**
 * «کارهای من» تکنسین برای موبایل (گام ۵): دستور کارهای ارجاع‌شده به او،
 * شروع/اتمام کار و عکس حتی بدون اتصال؛ ثبت‌ها در صف گوشی می‌مانند و با
 * برگشت اتصال خودکار همگام می‌شوند. آفلاین، آخرین نسخه ذخیره‌شده روی
 * گوشی نشان داده می‌شود.
 */
export default function MyWorkOrdersPage({
  currentUserId,
  onOpenWorkOrder,
}: {
  currentUserId: number;
  onOpenWorkOrder: (id: number) => void;
}) {
  const [orders, setOrders] = useState<WorkOrder[]>([]);
  const [queue, setQueue] = useState<QueuedOperation[]>([]);
  const [loading, setLoading] = useState(true);
  const [fromCache, setFromCache] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [filter, setFilter] = useState<'OPEN' | 'ALL'>('OPEN');
  const [completingId, setCompletingId] = useState<number | null>(null);
  const [busyId, setBusyId] = useState<number | null>(null);

  const [laborHours, setLaborHours] = useState('');
  const [completedAt, setCompletedAt] = useState(() => toLocalInput(new Date()));
  const [completionNotes, setCompletionNotes] = useState('');
  const [delayReason, setDelayReason] = useState('');
  const photoRef = useRef<HTMLInputElement>(null);
  const photoOrderRef = useRef<WorkOrder | null>(null);
  const completePhotoRef = useRef<HTMLInputElement>(null);

  const refreshQueue = useCallback(() => {
    listQueue().then(setQueue);
  }, []);

  const load = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const mine = await listMyWorkOrders();
      setOrders(mine);
      setFromCache(false);
      void cacheWorkOrders(`${CACHE_KEY}-${currentUserId}`, mine);
    } catch (err) {
      const cached = await getCachedWorkOrders(`${CACHE_KEY}-${currentUserId}`);
      if (cached) {
        setOrders(cached.orders);
        setFromCache(true);
      } else if (isNetworkError(err) || !navigator.onLine) {
        setError(
          'اتصال به سرور نیست و هنوز نسخه‌ای از کارهای شما روی این گوشی ذخیره نشده است؛ یک بار با اتصال این صفحه را باز کنید تا آفلاین هم دیده شود.',
        );
      } else {
        setError(
          err instanceof Error ? err.message : 'خطایی در دریافت کارهای شما رخ داد.',
        );
      }
    } finally {
      setLoading(false);
      refreshQueue();
    }
  }, [currentUserId, refreshQueue]);

  useEffect(() => {
    void load();
    const onQueue = () => refreshQueue();
    const onOnline = () => void load();
    window.addEventListener(QUEUE_CHANGED_EVENT, onQueue);
    window.addEventListener('online', onOnline);
    return () => {
      window.removeEventListener(QUEUE_CHANGED_EVENT, onQueue);
      window.removeEventListener('online', onOnline);
    };
  }, [load, refreshQueue]);

  // وضعیت نمایشی با ثبت‌های در صف: اتمامِ در انتظار همگام‌سازی هم دیده شود.
  const pendingByOrder = useMemo(() => {
    const map = new Map<number, QueuedOperation[]>();
    for (const op of queue) {
      const list = map.get(op.workOrderId) ?? [];
      list.push(op);
      map.set(op.workOrderId, list);
    }
    return map;
  }, [queue]);

  function displayStatus(order: WorkOrder): { label: string; pending: boolean } {
    const ops = (pendingByOrder.get(order.id) ?? []).filter(
      (o) => o.state === 'pending',
    );
    if (ops.some((o) => o.kind === 'COMPLETE')) {
      return { label: 'انجام‌شده (در انتظار همگام‌سازی)', pending: true };
    }
    if (ops.some((o) => o.kind === 'START')) {
      return { label: 'در حال انجام (در انتظار همگام‌سازی)', pending: true };
    }
    return {
      label: WORK_ORDER_STATUS_LABELS[order.status] ?? order.status,
      pending: false,
    };
  }

  const visible = orders.filter(
    (o) => filter === 'ALL' || OPEN_STATUSES.has(o.status) ||
      (pendingByOrder.get(o.id) ?? []).some((op) => op.state === 'pending'),
  );

  async function afterEnqueue(message: string) {
    setNotice(message);
    refreshQueue();
    if (navigator.onLine) {
      const summary = await syncQueue();
      if (summary.messages.length > 0) setNotice(summary.messages.join(' '));
      refreshQueue();
      if (summary.applied > 0) void load();
    }
  }

  async function handleStart(order: WorkOrder) {
    setBusyId(order.id);
    setNotice(null);
    try {
      await enqueueOperation({
        kind: 'START',
        workOrderId: order.id,
        woNo: order.woNo,
        baseStatus: order.status,
      });
      await afterEnqueue(
        navigator.onLine
          ? `شروع کار ${order.woNo} ثبت شد.`
          : `شروع کار ${order.woNo} روی گوشی ذخیره شد و با برگشت اتصال همگام می‌شود.`,
      );
    } finally {
      setBusyId(null);
    }
  }

  async function handleComplete(event: FormEvent, order: WorkOrder) {
    event.preventDefault();
    const hours = Number(laborHours);
    if (Number.isNaN(hours) || hours < 0 || !completedAt) {
      setNotice('ساعت کار و تاریخ انجام را درست وارد کنید.');
      return;
    }
    setBusyId(order.id);
    try {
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
      const photo = completePhotoRef.current?.files?.[0];
      if (photo) {
        await enqueueOperation({
          kind: 'PHOTO',
          workOrderId: order.id,
          woNo: order.woNo,
          photo: {
            blob: photo,
            name: photo.name,
            docType: 'AFTER_PHOTO',
            description: 'عکس بعد از تعمیر',
          },
        });
      }
      setCompletingId(null);
      setLaborHours('');
      setCompletionNotes('');
      setDelayReason('');
      await afterEnqueue(
        navigator.onLine
          ? `اتمام کار ${order.woNo} ثبت شد.`
          : `اتمام کار ${order.woNo} روی گوشی ذخیره شد و با برگشت اتصال همگام می‌شود.`,
      );
    } finally {
      setBusyId(null);
    }
  }

  function pickPhoto(order: WorkOrder) {
    photoOrderRef.current = order;
    photoRef.current?.click();
  }

  async function handlePhotoPicked() {
    const order = photoOrderRef.current;
    const file = photoRef.current?.files?.[0];
    if (photoRef.current) photoRef.current.value = '';
    if (!order || !file) return;
    setBusyId(order.id);
    try {
      await enqueueOperation({
        kind: 'PHOTO',
        workOrderId: order.id,
        woNo: order.woNo,
        photo: {
          blob: file,
          name: file.name,
          docType: 'WORK_PHOTO',
          description: 'عکس کار',
        },
      });
      await afterEnqueue(
        navigator.onLine
          ? `عکس دستور کار ${order.woNo} ثبت شد.`
          : `عکس دستور کار ${order.woNo} روی گوشی ذخیره شد و با برگشت اتصال آپلود می‌شود.`,
      );
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div>
      <h1 className="page-title">کارهای من</h1>
      <p className="page-subtitle">
        دستور کارهای ارجاع‌شده به شما — شروع و اتمام کار و عکس، حتی بدون اتصال
      </p>

      <div className="chip-row" role="group" aria-label="فیلتر کارها">
        <button
          type="button"
          className={`chip${filter === 'OPEN' ? ' active' : ''}`}
          onClick={() => setFilter('OPEN')}
        >
          کارهای باز
        </button>
        <button
          type="button"
          className={`chip${filter === 'ALL' ? ' active' : ''}`}
          onClick={() => setFilter('ALL')}
        >
          همه کارهای من
        </button>
        <button type="button" className="chip" onClick={() => void load()}>
          تازه‌سازی
        </button>
      </div>

      {fromCache && (
        <p className="form-note">
          اتصال به سرور نیست؛ آخرین نسخه ذخیره‌شده روی گوشی نشان داده می‌شود.
          ثبت‌های شما روی گوشی می‌ماند و با برگشت اتصال همگام می‌شود.
        </p>
      )}
      {notice && <p className="form-success">{notice}</p>}
      {loading && <p className="loading">در حال دریافت کارهای شما…</p>}
      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={() => void load()}>
            تلاش دوباره
          </button>
        </div>
      )}
      {!loading && !error && visible.length === 0 && (
        <p className="empty-state">
          {filter === 'OPEN'
            ? 'کار بازی به شما ارجاع نشده است.'
            : 'دستور کاری به شما ارجاع نشده است.'}
        </p>
      )}

      <input
        ref={photoRef}
        type="file"
        accept="image/*"
        capture="environment"
        hidden
        onChange={() => void handlePhotoPicked()}
        aria-label="گرفتن یا انتخاب عکس دستور کار"
      />

      <div className="my-orders">
        {visible.map((order) => {
          const status = displayStatus(order);
          const queued = pendingByOrder.get(order.id) ?? [];
          const isOpen = OPEN_STATUSES.has(order.status);
          return (
            <article key={order.id} className="my-order-card">
              <header className="my-order-head">
                <button
                  type="button"
                  className="link-button my-order-no"
                  onClick={() => onOpenWorkOrder(order.id)}
                >
                  {order.woNo}
                </button>
                <StatusBadge
                  tone={status.pending ? 'info' : workOrderStatusTone(order.status)}
                  label={status.label}
                />
              </header>
              <p className="my-order-equipment">{order.equipmentName}</p>
              <p className="my-order-meta">
                {WORK_ORDER_TYPE_LABELS[order.type] ?? order.type} ·{' '}
                <StatusBadge
                  tone={priorityTone(order.priority)}
                  label={`اولویت ${WORK_ORDER_PRIORITY_LABELS[order.priority] ?? order.priority}`}
                />{' '}
                · باز شده در {showDate(order.openedAt)}
              </p>
              {queued.length > 0 && (
                <p className="my-order-queued">
                  {queued.filter((o) => o.state === 'pending').length > 0 &&
                    `${queued.filter((o) => o.state === 'pending').length} ثبت در انتظار همگام‌سازی`}
                  {queued.some((o) => o.state === 'conflict') &&
                    ' · ثبت در تعارض دارید؛ از نوار وضعیت بالای صفحه ببینید'}
                </p>
              )}
              {isOpen && (
                <div className="my-order-actions">
                  {STARTABLE.has(order.status) && (
                    <button
                      type="button"
                      className="btn btn-outline"
                      disabled={busyId === order.id}
                      onClick={() => void handleStart(order)}
                    >
                      شروع کار
                    </button>
                  )}
                  <button
                    type="button"
                    className="btn"
                    disabled={busyId === order.id}
                    onClick={() =>
                      setCompletingId(completingId === order.id ? null : order.id)
                    }
                  >
                    ثبت اتمام کار
                  </button>
                  <button
                    type="button"
                    className="btn btn-outline"
                    disabled={busyId === order.id}
                    onClick={() => pickPhoto(order)}
                  >
                    عکس کار
                  </button>
                </div>
              )}
              {completingId === order.id && (
                <form
                  className="form form-grid my-order-form"
                  onSubmit={(e) => void handleComplete(e, order)}
                >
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
                  <label className="field form-span">
                    <span>شرح انجام کار</span>
                    <textarea
                      value={completionNotes}
                      onChange={(e) => setCompletionNotes(e.target.value)}
                      placeholder="چه کاری انجام شد؟"
                      rows={3}
                    />
                  </label>
                  <label className="field">
                    <span>علت تأخیر (در صورت تأخیر)</span>
                    <input
                      type="text"
                      value={delayReason}
                      onChange={(e) => setDelayReason(e.target.value)}
                    />
                  </label>
                  <label className="field">
                    <span>عکس بعد از تعمیر (اختیاری)</span>
                    <input
                      ref={completePhotoRef}
                      type="file"
                      accept="image/*"
                      capture="environment"
                    />
                  </label>
                  <div className="form-span">
                    <button className="btn" type="submit" disabled={busyId === order.id}>
                      {busyId === order.id ? 'در حال ثبت…' : 'ثبت اتمام'}
                    </button>
                  </div>
                </form>
              )}
            </article>
          );
        })}
      </div>
    </div>
  );
}
