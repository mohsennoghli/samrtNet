// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  DisposalRecord,
  EquipmentMissing,
  MissingCase,
  MissingCaseDetail,
  MissingNotifyResult,
  MissingOptions,
  MissingReport,
} from '@/features/missing/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
// ---- «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲) ----

export function getMissingOptions(): Promise<MissingOptions> {
  return request<MissingOptions>('/api/missing/options');
}

export function listMissingCases(filters?: {
  state?: string;
  q?: string;
}): Promise<MissingCase[]> {
  const params = new URLSearchParams();
  if (filters?.state) params.set('state', filters.state);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<MissingCase[]>(
    `/api/missing/cases${query ? `?${query}` : ''}`,
  );
}

export function getMissingCase(caseId: number): Promise<MissingCaseDetail> {
  return request<MissingCaseDetail>(`/api/missing/cases/${caseId}`);
}

export function reportMissingEquipment(data: {
  equipmentId: number;
  lastKnownLocationId?: number | null;
  lastSeenDate?: string | null;
  description: string;
  searchResponsibleUserId?: number | null;
  searchDeadline?: string | null;
}): Promise<MissingCase> {
  return request<MissingCase>('/api/missing/cases', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function addSearchAttempt(
  caseId: number,
  data: {
    method: string;
    searchedLocationId?: number | null;
    searchedPlace?: string | null;
    resultNote: string;
  },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/attempts`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function extendSearchDeadline(
  caseId: number,
  data: { searchDeadline: string; note?: string | null },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/extend`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function markEquipmentFound(
  caseId: number,
  data: {
    foundLocationId: number;
    foundCondition: string;
    foundNote?: string | null;
  },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/found`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function markEquipmentUtl(
  caseId: number,
  data: { note: string },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/utl`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function reopenMissingSearch(
  caseId: number,
  data: { searchDeadline: string; note?: string | null },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/reopen`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function notifyMissingCase(
  caseId: number,
): Promise<MissingNotifyResult> {
  return request<MissingNotifyResult>(`/api/missing/cases/${caseId}/notify`, {
    method: 'POST',
  });
}

export function listDisposals(filters?: {
  state?: string;
  q?: string;
}): Promise<DisposalRecord[]> {
  const params = new URLSearchParams();
  if (filters?.state) params.set('state', filters.state);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<DisposalRecord[]>(
    `/api/missing/disposals${query ? `?${query}` : ''}`,
  );
}

export function requestDisposal(data: {
  equipmentId: number;
  reason: string;
  reasonNote: string;
}): Promise<DisposalRecord> {
  return request<DisposalRecord>('/api/missing/disposals', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function approveDisposal(
  disposalId: number,
  data: { note?: string | null },
): Promise<DisposalRecord> {
  return request<DisposalRecord>(
    `/api/missing/disposals/${disposalId}/approve`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function rejectDisposal(
  disposalId: number,
  data: { note: string },
): Promise<DisposalRecord> {
  return request<DisposalRecord>(
    `/api/missing/disposals/${disposalId}/reject`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function getMissingReport(): Promise<MissingReport> {
  return request<MissingReport>('/api/missing/report');
}

export function downloadMissingReportExcel(): Promise<void> {
  return downloadFile(
    '/api/missing/report.xlsx',
    { method: 'GET' },
    'missing-utl-report.xlsx',
  );
}

export function getEquipmentMissing(
  equipmentId: number,
): Promise<EquipmentMissing> {
  return request<EquipmentMissing>(`/api/missing/equipment/${equipmentId}`);
}
