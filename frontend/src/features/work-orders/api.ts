// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  FailureSystem,
  RepairRequest,
  RepairRequestCreateData,
  WorkOrder,
  WorkOrderSyncOperation,
  WorkOrderSyncResult,
} from '@/features/work-orders/types.ts';
import { request } from '@/shared/api/client.ts';
// ---- درخواست‌های تعمیرات ----

export function listRepairRequests(): Promise<RepairRequest[]> {
  return request<RepairRequest[]>('/api/repair-requests');
}

export function createRepairRequest(data: RepairRequestCreateData): Promise<RepairRequest> {
  return request<RepairRequest>('/api/repair-requests', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function convertRepairRequest(id: number): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/repair-requests/${id}/convert`, {
    method: 'POST',
  });
}

// ---- دستورهای کار ----

export function listWorkOrders(): Promise<WorkOrder[]> {
  return request<WorkOrder[]>('/api/work-orders');
}

export function getWorkOrder(id: number): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/work-orders/${id}`);
}

export interface AcceptanceDecisionData {
  decision: 'APPROVED' | 'REJECTED';
  signerName: string;
  reason?: string;
  signatureImage?: string;
}

// تأیید یا رد تحویل کار انجام‌شده توسط بخش درخواست‌کننده با امضای دستی (گام ۶):
// تأیید دستور کار را می‌بندد؛ رد با دلیل آن را برای اصلاح برمی‌گرداند.
export function decideWorkOrderAcceptance(
  id: number,
  data: AcceptanceDecisionData,
): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/work-orders/${id}/acceptance`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

// دستور کارهای ارجاع‌شده به کاربر جاری («کارهای من» تکنسین در موبایل)
export function listMyWorkOrders(): Promise<WorkOrder[]> {
  return request<WorkOrder[]>('/api/work-orders/mine');
}

// همگام‌سازی صف آفلاین گوشی؛ نتیجه هر عملیات جدا برمی‌گردد
// (اعمال شد / قبلاً اعمال شده / تعارض / رد شد) با پیام فارسی.
export async function syncWorkOrders(
  operations: WorkOrderSyncOperation[],
): Promise<WorkOrderSyncResult[]> {
  const data = await request<{ results: WorkOrderSyncResult[] }>(
    '/api/work-orders/sync',
    { method: 'POST', body: JSON.stringify({ operations }) },
  );
  return data.results;
}

// ---- کاتالوگ خرابی‌ها (اطلاعات پایه) ----

export function listFailureCatalog(): Promise<FailureSystem[]> {
  return request<FailureSystem[]>('/api/failure-catalog/systems');
}
