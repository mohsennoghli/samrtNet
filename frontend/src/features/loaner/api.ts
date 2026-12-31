// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  EquipmentLoaner,
  EquipmentTransfer,
  LoanerAssignment,
  LoanerAssignmentDetail,
  LoanerNotifyResult,
  LoanerOptions,
  LoanerPoolItem,
  LoanerReport,
} from '@/features/loaner/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
// ---- دستگاه جایگزین (Loaner) و جابه‌جایی بین بخش‌ها (گام ۱۱) ----

export function getLoanerOptions(): Promise<LoanerOptions> {
  return request<LoanerOptions>('/api/loaners/options');
}

export function listLoanerPool(filters?: {
  state?: string;
  q?: string;
}): Promise<LoanerPoolItem[]> {
  const params = new URLSearchParams();
  if (filters?.state) params.set('state', filters.state);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<LoanerPoolItem[]>(
    `/api/loaners/pool${query ? `?${query}` : ''}`,
  );
}

export function registerLoaner(data: {
  equipmentId: number;
  homeLocationId: number;
}): Promise<LoanerPoolItem> {
  return request<LoanerPoolItem>('/api/loaners/pool', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function removeLoanerFromPool(
  equipmentId: number,
): Promise<LoanerPoolItem> {
  return request<LoanerPoolItem>(`/api/loaners/pool/${equipmentId}/remove`, {
    method: 'POST',
  });
}

export function listLoanerAssignments(filters?: {
  state?: string;
  q?: string;
}): Promise<LoanerAssignment[]> {
  const params = new URLSearchParams();
  if (filters?.state) params.set('state', filters.state);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<LoanerAssignment[]>(
    `/api/loaners/assignments${query ? `?${query}` : ''}`,
  );
}

export function getLoanerAssignment(
  assignmentId: number,
): Promise<LoanerAssignmentDetail> {
  return request<LoanerAssignmentDetail>(
    `/api/loaners/assignments/${assignmentId}`,
  );
}

export function deliverLoaner(data: {
  brokenEquipmentId: number;
  loanerEquipmentId: number;
  workOrderId?: number | null;
  departmentLocationId: number;
  expectedReturnDate: string;
  receiverUserId?: number | null;
  receiverName: string;
  receiverSignature: string;
  handoverNote?: string | null;
}): Promise<LoanerAssignment> {
  return request<LoanerAssignment>('/api/loaners/assignments', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function returnLoaner(
  assignmentId: number,
  data: {
    returnCondition: string;
    returnReceiverName: string;
    returnSignature: string;
    returnNote?: string | null;
  },
): Promise<LoanerAssignment> {
  return request<LoanerAssignment>(
    `/api/loaners/assignments/${assignmentId}/return`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function extendLoanerReturn(
  assignmentId: number,
  data: { expectedReturnDate: string; note?: string | null },
): Promise<LoanerAssignment> {
  return request<LoanerAssignment>(
    `/api/loaners/assignments/${assignmentId}/extend`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function notifyLoanerReturn(
  assignmentId: number,
): Promise<LoanerNotifyResult> {
  return request<LoanerNotifyResult>(
    `/api/loaners/assignments/${assignmentId}/notify`,
    { method: 'POST' },
  );
}

export function listEquipmentTransfers(filters?: {
  reason?: string;
  q?: string;
}): Promise<EquipmentTransfer[]> {
  const params = new URLSearchParams();
  if (filters?.reason) params.set('reason', filters.reason);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<EquipmentTransfer[]>(
    `/api/loaners/transfers${query ? `?${query}` : ''}`,
  );
}

export function createEquipmentTransfer(data: {
  equipmentId: number;
  toLocationId: number;
  reason: string;
  reasonNote?: string | null;
  responsibleUserId?: number | null;
  receiverName?: string | null;
}): Promise<EquipmentTransfer> {
  return request<EquipmentTransfer>('/api/loaners/transfers', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function getLoanerReport(): Promise<LoanerReport> {
  return request<LoanerReport>('/api/loaners/report');
}

export function downloadLoanerReportExcel(): Promise<void> {
  return downloadFile(
    '/api/loaners/report.xlsx',
    { method: 'GET' },
    'loaner-transfer-report.xlsx',
  );
}

export function getEquipmentLoaner(
  equipmentId: number,
): Promise<EquipmentLoaner> {
  return request<EquipmentLoaner>(`/api/loaners/equipment/${equipmentId}`);
}
