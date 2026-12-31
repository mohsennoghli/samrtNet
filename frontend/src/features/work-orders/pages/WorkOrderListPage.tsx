import { useEffect, useState } from 'react';
import { listWorkOrders } from '@/features/work-orders/api.ts';
import { isNetworkError } from '@/shared/api/client.ts';
import {
  cacheWorkOrders,
  enqueueOperation,
  getCachedWorkOrders,
  syncQueue,
} from '@/shared/lib/offline.ts';
import type { WorkOrder } from '@/features/work-orders/types.ts';
import {
  WORK_ORDER_PRIORITY_LABELS,
  WORK_ORDER_STATUSES,
  WORK_ORDER_STATUS_LABELS,
  WORK_ORDER_TYPE_LABELS,
  workOrderStatusLabel,
} from '@/features/work-orders/labels.ts';
import { showDate } from '@/shared/lib/format.ts';

type StatusFilter = 'ALL' | string;

export default function WorkOrderListPage({
  onOpenWorkOrder,
}: {
  onOpenWorkOrder: (id: number) => void;
}) {
  const [orders, setOrders] = useState<WorkOrder[]>([]);
  const [filter, setFilter] = useState<StatusFilter>('ALL');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [updatingId, setUpdatingId] = useState<number | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  function load() {
    setLoading(true);
    setError(null);
    listWorkOrders()
      .then((orders) => {
        setOrders(orders);
        void cacheWorkOrders('all-work-orders', orders);
      })
      .catch(async (err: unknown) => {
        const cached = await getCachedWorkOrders('all-work-orders');
        if (cached && (isNetworkError(err) || !navigator.onLine)) {
          setOrders(cached.orders);
          setNotice(
            'اتصال به سرور نیست؛ آخرین نسخه ذخیره‌شده روی گوشی نشان داده می‌شود.',
          );
          return;
        }
        setError(err instanceof Error ? err.message : 'خطایی در دریافت دستورهای کار رخ داد.');
      })
      .finally(() => setLoading(false));
  }

  useEffect(load, []);

  const visible = filter === 'ALL' ? orders : orders.filter((o) => o.status === filter);

  async function handleStatusChange(order: WorkOrder, newStatus: string) {
    if (newStatus === order.status) return;
    // «انجام شده» بدون ثبت نتیجه معنا ندارد؛ به صفحه جزئیات می‌رویم تا
    // ساعت کارکرد، تاریخ انجام و علت تأخیر ثبت شود.
    if (newStatus === 'DONE') {
      onOpenWorkOrder(order.id);
      return;
    }
    setUpdatingId(order.id);
    setNotice(null);
    setError(null);
    try {
      // تغییر وضعیت از صف آفلاین می‌رود: آنلاین همان لحظه همگام می‌شود،
      // آفلاین روی گوشی می‌ماند؛ تعارض با پیام فارسی در نوار وضعیت می‌آید.
      await enqueueOperation({
        kind: newStatus === 'IN_PROGRESS' ? 'START' : 'STATUS',
        workOrderId: order.id,
        woNo: order.woNo,
        baseStatus: order.status,
        targetStatus: newStatus,
      });
      if (navigator.onLine) {
        const summary = await syncQueue();
        setNotice(
          summary.messages.join(' ') ||
            `وضعیت دستور کار ${order.woNo} به «${WORK_ORDER_STATUS_LABELS[newStatus]}» تغییر کرد.`,
        );
        load();
      } else {
        setOrders((prev) =>
          prev.map((o) => (o.id === order.id ? { ...o, status: newStatus } : o)),
        );
        setNotice(
          `تغییر وضعیت دستور کار ${order.woNo} روی گوشی ذخیره شد و با برگشت اتصال همگام می‌شود.`,
        );
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'خطایی در تغییر وضعیت رخ داد.');
    } finally {
      setUpdatingId(null);
    }
  }

  return (
    <div>
      <h1 className="page-title">دستورهای کار</h1>
      <p className="page-subtitle">فهرست دستورهای کار و تغییر وضعیت آن‌ها — {orders.length} دستور کار</p>

      <div className="chip-row" role="group" aria-label="فیلتر بر اساس وضعیت">
        <button
          type="button"
          className={`chip${filter === 'ALL' ? ' active' : ''}`}
          onClick={() => setFilter('ALL')}
        >
          همه
        </button>
        {WORK_ORDER_STATUSES.map((status) => (
          <button
            key={status}
            type="button"
            className={`chip${filter === status ? ' active' : ''}`}
            onClick={() => setFilter(status)}
          >
            {WORK_ORDER_STATUS_LABELS[status]}
          </button>
        ))}
      </div>

      {notice && <p className="form-success">{notice}</p>}

      {loading && <p className="loading">در حال دریافت دستورهای کار…</p>}

      {error && (
        <div className="error-box">
          <p>{error}</p>
          <button className="btn" onClick={load}>
            تلاش دوباره
          </button>
        </div>
      )}

      {!loading && !error && visible.length === 0 && (
        <p className="empty-state">دستور کاری با این وضعیت ثبت نشده است.</p>
      )}

      {!loading && !error && visible.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>شماره</th>
                <th>تجهیز</th>
                <th>نوع</th>
                <th>اولویت</th>
                <th>وضعیت</th>
                <th>مسئول</th>
                <th>تاریخ باز شدن</th>
                <th>تغییر وضعیت</th>
              </tr>
            </thead>
            <tbody>
              {visible.map((order) => (
                <tr
                  key={order.id}
                  className="row-clickable"
                  onClick={() => onOpenWorkOrder(order.id)}
                >
                  <td>
                    <button
                      type="button"
                      className="link-button"
                      onClick={(e) => {
                        e.stopPropagation();
                        onOpenWorkOrder(order.id);
                      }}
                    >
                      {order.woNo}
                    </button>
                  </td>
                  <td>{order.equipmentName}</td>
                  <td>{WORK_ORDER_TYPE_LABELS[order.type] ?? order.type}</td>
                  <td>
                    <span
                      className={`status-badge ${
                        order.priority === 'URGENT'
                          ? 'status-STOPPED'
                          : order.priority === 'HIGH'
                            ? 'status-IN_REPAIR'
                            : 'status-RESERVED'
                      }`}
                    >
                      {WORK_ORDER_PRIORITY_LABELS[order.priority] ?? order.priority}
                    </span>
                  </td>
                  <td>
                    <span
                      className={`status-badge ${
                        order.status === 'CLOSED'
                          ? 'status-ACTIVE'
                          : order.status === 'RETURNED'
                            ? 'status-STOPPED'
                            : order.status === 'NEW'
                              ? 'status-RESERVED'
                              : 'status-IN_REPAIR'
                      }`}
                    >
                      {workOrderStatusLabel(order)}
                    </span>
                  </td>
                  <td>{order.assignedToName ?? '—'}</td>
                  <td>{showDate(order.openedAt)}</td>
                  <td onClick={(e) => e.stopPropagation()}>
                    <select
                      className="status-select"
                      value={order.status}
                      disabled={
                        updatingId === order.id ||
                        order.status === 'CLOSED' ||
                        order.status === 'DONE'
                      }
                      title={
                        order.status === 'DONE'
                          ? 'در انتظار تأیید تحویل بخش است؛ از صفحه دستور کار تأیید یا رد می‌شود'
                          : undefined
                      }
                      onChange={(e) => void handleStatusChange(order, e.target.value)}
                      aria-label={`تغییر وضعیت دستور کار ${order.woNo}`}
                    >
                      {WORK_ORDER_STATUSES.filter(
                        (status) =>
                          status !== 'RETURNED' || order.status === 'RETURNED',
                      ).map((status) => (
                        <option key={status} value={status}>
                          {WORK_ORDER_STATUS_LABELS[status]}
                        </option>
                      ))}
                    </select>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
