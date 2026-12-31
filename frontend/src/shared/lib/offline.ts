// دستور کار موبایل آفلاین (گام ۵): صف ثبت‌های تکنسین روی گوشی (IndexedDB)
// و همگام‌سازی خودکار با برگشت اتصال.
//
// - شروع کار، اتمام کار (ساعت کار + شرح) و تغییر وضعیت به‌صورت عملیات
//   با شناسه یکتا (clientOpId) در صف می‌مانند؛ عکس هم خود فایل (Blob)
//   در IndexedDB نگه داشته می‌شود تا با اتصال آپلود شود.
// - هیچ ثبتی گم نمی‌شود: عملیات فقط بعد از تأیید سرور از صف حذف می‌شود؛
//   در تعارض (مثلاً دستور کار در سرور بسته شده) با پیام فارسی در صف
//   می‌ماند تا تکنسین ببیند و خودش تصمیم بگیرد (تلاش دوباره/حذف).
// - فهرست «کارهای من» و جزئیات دستور کار هم کش می‌شوند تا آفلاین دیده شوند.

import { syncWorkOrders } from '@/features/work-orders/api.ts';
import { uploadAttachment } from '@/shared/api/attachments.ts';
import { HttpError, isNetworkError } from '@/shared/api/client.ts';
import type { AttachmentDocType } from '@/features/equipment/types.ts';
import type { WorkOrder, WorkOrderSyncOperation } from '@/features/work-orders/types.ts';

export type QueuedKind = 'START' | 'COMPLETE' | 'STATUS' | 'PHOTO';

export interface QueuedOperation {
  clientOpId: string;
  kind: QueuedKind;
  workOrderId: number;
  woNo: string;
  /** زمان ثبت روی گوشی (ISO)؛ ترتیب همگام‌سازی بر اساس همین است. */
  createdAt: string;
  baseStatus?: string;
  targetStatus?: string;
  laborHours?: number;
  completedAt?: string;
  delayReason?: string;
  completionNotes?: string;
  /** فقط برای عکس: خود فایل و مشخصاتش. */
  photo?: {
    blob: Blob;
    name: string;
    docType: AttachmentDocType;
    description: string;
  };
  state: 'pending' | 'conflict';
  /** پیام فارسی تعارض/رد شدن از سرور؛ داده نگه داشته می‌شود. */
  conflictMessage?: string;
}

export interface SyncSummary {
  applied: number;
  conflicts: number;
  remaining: number;
  messages: string[];
  /** اتصال نبود و همگام‌سازی اصلاً انجام نشد. */
  offline: boolean;
}

const DB_NAME = 'negahdar-offline';
const DB_VERSION = 1;
export const QUEUE_CHANGED_EVENT = 'negahdar-queue-changed';

function openDb(): Promise<IDBDatabase> {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains('queue')) {
        db.createObjectStore('queue', { keyPath: 'clientOpId' });
      }
      if (!db.objectStoreNames.contains('cache')) {
        db.createObjectStore('cache', { keyPath: 'key' });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

function tx<T>(
  store: 'queue' | 'cache',
  mode: IDBTransactionMode,
  run: (s: IDBObjectStore) => IDBRequest<T>,
): Promise<T> {
  return openDb().then(
    (db) =>
      new Promise<T>((resolve, reject) => {
        const transaction = db.transaction(store, mode);
        const request = run(transaction.objectStore(store));
        request.onsuccess = () => resolve(request.result);
        request.onerror = () => reject(request.error);
        transaction.oncomplete = () => db.close();
        transaction.onerror = () => reject(transaction.error);
      }),
  );
}

function notifyQueueChanged(): void {
  window.dispatchEvent(new Event(QUEUE_CHANGED_EVENT));
}

export function newClientOpId(): string {
  if (typeof crypto !== 'undefined' && 'randomUUID' in crypto) {
    return crypto.randomUUID();
  }
  return `op-${Date.now()}-${Math.random().toString(36).slice(2, 10)}`;
}

export async function enqueueOperation(
  op: Omit<QueuedOperation, 'clientOpId' | 'createdAt' | 'state'>,
): Promise<QueuedOperation> {
  const queued: QueuedOperation = {
    ...op,
    clientOpId: newClientOpId(),
    createdAt: new Date().toISOString(),
    state: 'pending',
  };
  await tx('queue', 'readwrite', (s) => s.put(queued));
  notifyQueueChanged();
  return queued;
}

export async function listQueue(): Promise<QueuedOperation[]> {
  try {
    const all = await tx<QueuedOperation[]>('queue', 'readonly', (s) =>
      s.getAll(),
    );
    return all.sort((a, b) => a.createdAt.localeCompare(b.createdAt));
  } catch {
    return [];
  }
}

export async function removeFromQueue(clientOpId: string): Promise<void> {
  await tx('queue', 'readwrite', (s) => s.delete(clientOpId));
  notifyQueueChanged();
}

async function saveQueued(op: QueuedOperation): Promise<void> {
  await tx('queue', 'readwrite', (s) => s.put(op));
  notifyQueueChanged();
}

/**
 * تلاش دوباره برای ثبتِ در تعارض: شناسه تازه می‌گیرد، چون سرور نتیجه
 * عملیات قبلی را با همان شناسه نگه داشته و دوباره اعمالش نمی‌کند.
 */
export async function retryConflict(op: QueuedOperation): Promise<void> {
  await tx('queue', 'readwrite', (s) => s.delete(op.clientOpId));
  await saveQueued({
    ...op,
    clientOpId: newClientOpId(),
    state: 'pending',
    conflictMessage: undefined,
  });
}

// ---- کش دستور کارها برای دیدن آفلاین ----

interface CacheEntry {
  key: string;
  savedAt: string;
  orders: WorkOrder[];
}

export async function cacheWorkOrders(
  key: string,
  orders: WorkOrder[],
): Promise<void> {
  try {
    const entry: CacheEntry = {
      key,
      savedAt: new Date().toISOString(),
      orders,
    };
    await tx('cache', 'readwrite', (s) => s.put(entry));
  } catch {
    // کش نشدن نباید کار آنلاین را خراب کند.
  }
}

export async function getCachedWorkOrders(
  key: string,
): Promise<CacheEntry | null> {
  try {
    const entry = await tx<CacheEntry | undefined>('cache', 'readonly', (s) =>
      s.get(key),
    );
    return entry ?? null;
  } catch {
    return null;
  }
}

/** یک دستور کار را در همه کش‌ها به‌روز می‌کند (بعد از همگام‌سازی موفق). */
export async function updateCachedWorkOrder(order: WorkOrder): Promise<void> {
  try {
    const all = await tx<CacheEntry[]>('cache', 'readonly', (s) => s.getAll());
    for (const entry of all) {
      if (entry.orders.some((o) => o.id === order.id)) {
        entry.orders = entry.orders.map((o) => (o.id === order.id ? order : o));
        await tx('cache', 'readwrite', (s) => s.put(entry));
      }
    }
  } catch {
    // نادیده می‌گیریم؛ کش فقط برای آفلاین است.
  }
}

// ---- موتور همگام‌سازی ----

let syncing = false;

/**
 * صف را به ترتیب ثبت همگام می‌کند. عملیات‌های غیرعکس یکجا به اندپوینت
 * همگام‌سازی می‌روند و عکس‌ها با همان آپلود پیوست گام ۴ فرستاده می‌شوند؛
 * ترتیب کلی حفظ می‌شود (شروع، بعد اتمام، بعد عکس).
 * با قطع اتصال وسط کار، بقیه صف دست‌نخورده می‌ماند.
 */
export async function syncQueue(): Promise<SyncSummary> {
  const summary: SyncSummary = {
    applied: 0,
    conflicts: 0,
    remaining: 0,
    messages: [],
    offline: false,
  };
  if (syncing) {
    summary.remaining = (await listQueue()).filter(
      (o) => o.state === 'pending',
    ).length;
    return summary;
  }
  if (!navigator.onLine) {
    summary.offline = true;
    summary.remaining = (await listQueue()).filter(
      (o) => o.state === 'pending',
    ).length;
    return summary;
  }
  syncing = true;
  try {
    const queue = (await listQueue()).filter((o) => o.state === 'pending');
    let i = 0;
    while (i < queue.length) {
      const op = queue[i];
      if (op.kind === 'PHOTO') {
        const done = await syncPhoto(op, summary);
        if (!done) break; // اتصال قطع شد؛ بقیه صف می‌ماند
        i += 1;
        continue;
      }
      // دسته پیوسته عملیات‌های غیرعکس
      const batch: QueuedOperation[] = [];
      while (i < queue.length && queue[i].kind !== 'PHOTO') {
        batch.push(queue[i]);
        i += 1;
      }
      const done = await syncBatch(batch, summary);
      if (!done) break;
    }
  } finally {
    syncing = false;
  }
  summary.remaining = (await listQueue()).filter(
    (o) => o.state === 'pending',
  ).length;
  notifyQueueChanged();
  return summary;
}

/** false یعنی اتصال قطع شد و باید متوقف شد؛ بقیه صف نگه داشته می‌شود. */
async function syncBatch(
  batch: QueuedOperation[],
  summary: SyncSummary,
): Promise<boolean> {
  const operations: WorkOrderSyncOperation[] = batch.map((op) => ({
    clientOpId: op.clientOpId,
    workOrderId: op.workOrderId,
    action: op.kind as 'START' | 'COMPLETE' | 'STATUS',
    baseStatus: op.baseStatus,
    targetStatus: op.targetStatus,
    occurredAt: op.createdAt,
    laborHours: op.laborHours,
    completedAt: op.completedAt,
    delayReason: op.delayReason,
    completionNotes: op.completionNotes,
  }));
  let results;
  try {
    results = await syncWorkOrders(operations);
  } catch (err) {
    if (isNetworkError(err)) {
      summary.offline = true;
      return false;
    }
    // خطای سرور برای کل دسته (مثلاً توکن منقضی): صف می‌ماند تا بعداً تلاش شود.
    summary.messages.push(
      err instanceof Error
        ? `همگام‌سازی انجام نشد: ${err.message} ثبت‌های شما روی گوشی نگه داشته شد.`
        : 'همگام‌سازی انجام نشد؛ ثبت‌های شما روی گوشی نگه داشته شد.',
    );
    return false;
  }
  for (const result of results) {
    const op = batch.find((o) => o.clientOpId === result.clientOpId);
    if (!op) continue;
    if (result.outcome === 'APPLIED' || result.outcome === 'ALREADY_APPLIED') {
      await removeFromQueue(op.clientOpId);
      summary.applied += 1;
      summary.messages.push(result.message);
      if (result.workOrder) await updateCachedWorkOrder(result.workOrder);
    } else {
      // تعارض/رد: داده گم نمی‌شود؛ با پیام فارسی در صف می‌ماند.
      await saveQueued({
        ...op,
        state: 'conflict',
        conflictMessage: result.message,
      });
      summary.conflicts += 1;
      summary.messages.push(result.message);
      if (result.workOrder) await updateCachedWorkOrder(result.workOrder);
    }
  }
  return true;
}

async function syncPhoto(
  op: QueuedOperation,
  summary: SyncSummary,
): Promise<boolean> {
  if (!op.photo) {
    await removeFromQueue(op.clientOpId);
    return true;
  }
  const file = new File([op.photo.blob], op.photo.name, {
    type: op.photo.blob.type,
  });
  try {
    await uploadAttachment(
      'WORK_ORDER',
      op.workOrderId,
      op.photo.docType,
      op.photo.description,
      '',
      file,
    );
    await removeFromQueue(op.clientOpId);
    summary.applied += 1;
    summary.messages.push(
      `عکس «${op.photo.name}» دستور کار ${op.woNo} همگام شد.`,
    );
    return true;
  } catch (err) {
    if (isNetworkError(err)) {
      summary.offline = true;
      return false;
    }
    if (err instanceof HttpError && err.status === 401) {
      // نشست منقضی شده؛ عکس می‌ماند تا بعد از ورود دوباره فرستاده شود.
      return false;
    }
    // سرور عکس را رد کرد (نوع/حجم/دستور کار ناموجود): با پیام در صف می‌ماند.
    const message =
      err instanceof Error
        ? `عکس «${op.photo.name}» دستور کار ${op.woNo} را سرور نپذیرفت: ${err.message} عکس روی گوشی نگه داشته شد.`
        : `عکس دستور کار ${op.woNo} را سرور نپذیرفت؛ روی گوشی نگه داشته شد.`;
    await saveQueued({ ...op, state: 'conflict', conflictMessage: message });
    summary.conflicts += 1;
    summary.messages.push(message);
    return true;
  }
}

/** برچسب فارسی کوتاه هر عملیات صف برای نمایش به تکنسین. */
export function queuedOperationLabel(op: QueuedOperation): string {
  switch (op.kind) {
    case 'START':
      return `شروع کار ${op.woNo}`;
    case 'COMPLETE':
      return `اتمام کار ${op.woNo}${op.laborHours != null ? ` (${op.laborHours} ساعت)` : ''}`;
    case 'STATUS':
      return `تغییر وضعیت ${op.woNo}`;
    case 'PHOTO':
      return `عکس ${op.woNo}${op.photo ? ` «${op.photo.name}»` : ''}`;
    default:
      return op.woNo;
  }
}
