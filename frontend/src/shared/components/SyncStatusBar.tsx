import { useCallback, useEffect, useRef, useState } from 'react';
import {
  QUEUE_CHANGED_EVENT,
  listQueue,
  queuedOperationLabel,
  removeFromQueue,
  retryConflict,
  syncQueue,
} from '@/shared/lib/offline.ts';
import type { QueuedOperation } from '@/shared/lib/offline.ts';
import { WORK_ORDER_STATUS_LABELS } from '@/features/work-orders/labels.ts';
import StatusBadge from '@/shared/components/StatusBadge.tsx';
import { workOrderStatusTone } from '@/shared/lib/status.ts';

/**
 * نشان آنلاین/آفلاین و وضعیت همگام‌سازی صف آفلاین (گام ۵).
 * با برگشت اتصال خودکار همگام می‌شود؛ ثبت‌های در تعارض با پیام فارسی
 * نشان داده می‌شوند و تا تصمیم تکنسین (تلاش دوباره/حذف) گم نمی‌شوند.
 */
export default function SyncStatusBar() {
  const [online, setOnline] = useState(() => navigator.onLine);
  const [queue, setQueue] = useState<QueuedOperation[]>([]);
  const [syncing, setSyncing] = useState(false);
  const [messages, setMessages] = useState<string[]>([]);
  const [showConflicts, setShowConflicts] = useState(false);
  const mounted = useRef(true);

  const refresh = useCallback(() => {
    listQueue().then((q) => {
      if (mounted.current) setQueue(q);
    });
  }, []);

  const runSync = useCallback(async () => {
    setSyncing(true);
    try {
      const summary = await syncQueue();
      if (!mounted.current) return;
      if (summary.messages.length > 0) setMessages(summary.messages);
      refresh();
    } finally {
      if (mounted.current) setSyncing(false);
    }
  }, [refresh]);

  useEffect(() => {
    mounted.current = true;
    refresh();
    // هنگام ورود/باز شدن برنامه، اگر صف مانده‌ای هست و اتصال برقرار است بفرست.
    void runSync();
    const onOnline = () => {
      setOnline(true);
      void runSync();
    };
    const onOffline = () => setOnline(false);
    window.addEventListener('online', onOnline);
    window.addEventListener('offline', onOffline);
    window.addEventListener(QUEUE_CHANGED_EVENT, refresh);
    return () => {
      mounted.current = false;
      window.removeEventListener('online', onOnline);
      window.removeEventListener('offline', onOffline);
      window.removeEventListener(QUEUE_CHANGED_EVENT, refresh);
    };
  }, [refresh, runSync]);

  const pending = queue.filter((o) => o.state === 'pending');
  const conflicts = queue.filter((o) => o.state === 'conflict');

  async function handleRetry(op: QueuedOperation) {
    await retryConflict(op);
    refresh();
    void runSync();
  }

  async function handleDelete(op: QueuedOperation) {
    const ok = window.confirm(
      `ثبت آفلاین «${queuedOperationLabel(op)}» حذف شود؟ این ثبت به سرور نرسیده و با حذف از بین می‌رود.`,
    );
    if (!ok) return;
    await removeFromQueue(op.clientOpId);
    refresh();
  }

  return (
    <div
      className={`sync-bar${online ? '' : ' sync-bar-offline'}`}
      role="status"
      aria-live="polite"
    >
      <span className={`sync-dot${online ? ' online' : ' offline'}`} />
      <span className="sync-text">
        {online
          ? 'آنلاین'
          : 'آفلاین — ثبت‌های شما روی گوشی ذخیره و با برگشت اتصال خودکار همگام می‌شود'}
        {pending.length > 0 &&
          ` · ${pending.length} ثبت در انتظار همگام‌سازی`}
        {conflicts.length > 0 && ` · ${conflicts.length} ثبت در تعارض`}
        {syncing && ' · در حال همگام‌سازی…'}
      </span>
      {pending.length > 0 && online && (
        <button
          type="button"
          className="btn btn-small btn-outline"
          disabled={syncing}
          onClick={() => void runSync()}
        >
          همگام‌سازی حالا
        </button>
      )}
      {conflicts.length > 0 && (
        <button
          type="button"
          className="btn btn-small sync-conflict-btn"
          onClick={() => setShowConflicts((v) => !v)}
        >
          {showConflicts ? 'بستن تعارض‌ها' : 'دیدن تعارض‌ها'}
        </button>
      )}
      {messages.length > 0 && (
        <span className="sync-messages">
          {messages.map((m, i) => (
            <span key={i} className="sync-message">
              {m}
            </span>
          ))}
          <button
            type="button"
            className="link-button"
            onClick={() => setMessages([])}
          >
            بستن پیام‌ها
          </button>
        </span>
      )}
      {showConflicts && conflicts.length > 0 && (
        <div className="sync-conflicts">
          <p className="sync-conflicts-title">
            این ثبت‌های آفلاین با وضعیت سرور نمی‌خواند و اعمال نشده‌اند؛ داده
            شما روی گوشی نگه داشته شده است:
          </p>
          {conflicts.map((op) => (
            <div key={op.clientOpId} className="sync-conflict-item">
              <strong>{queuedOperationLabel(op)}</strong>
              {op.completionNotes && <span>شرح شما: {op.completionNotes}</span>}
              {op.targetStatus && (
                <span>
                  وضعیت مقصد:{' '}
                  <StatusBadge
                    tone={workOrderStatusTone(op.targetStatus)}
                    label={
                      WORK_ORDER_STATUS_LABELS[op.targetStatus] ??
                      op.targetStatus
                    }
                  />
                </span>
              )}
              <span>{op.conflictMessage}</span>
              <span className="sync-conflict-actions">
                <button
                  type="button"
                  className="btn btn-small btn-outline"
                  onClick={() => void handleRetry(op)}
                >
                  تلاش دوباره
                </button>
                <button
                  type="button"
                  className="btn btn-small btn-outline"
                  onClick={() => void handleDelete(op)}
                >
                  حذف این ثبت
                </button>
              </span>
            </div>
          ))}
        </div>
      )}
    </div>
  );
}
