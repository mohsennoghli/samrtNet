// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  EquipmentRecalls,
  RecallActionStatus,
  RecallCreateData,
  RecallCreateResult,
  RecallCriteria,
  RecallDetail,
  RecallOptions,
  RecallPreview,
  RecallReport,
  RecallSummary,
  RecallUpdateData,
} from '@/features/recall/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
// ---- فراخوان (Recall) دستگاه و قطعه (گام ۹) ----

export function listRecalls(filters?: {
  status?: string;
  severity?: string;
  sourceType?: string;
  q?: string;
}): Promise<RecallSummary[]> {
  const params = new URLSearchParams();
  if (filters?.status) params.set('status', filters.status);
  if (filters?.severity) params.set('severity', filters.severity);
  if (filters?.sourceType) params.set('sourceType', filters.sourceType);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<RecallSummary[]>(`/api/recalls${query ? `?${query}` : ''}`);
}

export function getRecallOptions(): Promise<RecallOptions> {
  return request<RecallOptions>('/api/recalls/options');
}

export function getRecall(recallId: number): Promise<RecallDetail> {
  return request<RecallDetail>(`/api/recalls/${recallId}`);
}

// پیش‌نمایش تطبیق خودکار معیار با دستگاه‌های موجود، بدون ثبت.
export function previewRecall(
  criteria: RecallCriteria,
): Promise<RecallPreview> {
  return request<RecallPreview>('/api/recalls/preview', {
    method: 'POST',
    body: JSON.stringify(criteria),
  });
}

export function createRecall(
  data: RecallCreateData,
): Promise<RecallCreateResult> {
  return request<RecallCreateResult>('/api/recalls', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updateRecall(
  recallId: number,
  data: RecallUpdateData,
): Promise<RecallDetail> {
  return request<RecallDetail>(`/api/recalls/${recallId}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function rematchRecall(
  recallId: number,
): Promise<RecallCreateResult> {
  return request<RecallCreateResult>(`/api/recalls/${recallId}/rematch`, {
    method: 'POST',
  });
}

export function addRecallEquipment(
  recallId: number,
  equipmentId: number,
  responsibleUserId?: number | null,
): Promise<RecallDetail> {
  return request<RecallDetail>(`/api/recalls/${recallId}/equipment`, {
    method: 'POST',
    body: JSON.stringify({ equipmentId, responsibleUserId }),
  });
}

export function removeRecallEquipment(
  recallId: number,
  itemId: number,
): Promise<RecallDetail> {
  return request<RecallDetail>(
    `/api/recalls/${recallId}/equipment/${itemId}`,
    { method: 'DELETE' },
  );
}

export function updateRecallAction(
  recallId: number,
  itemId: number,
  data: {
    actionStatus: RecallActionStatus;
    responsibleUserId?: number | null;
    note?: string | null;
  },
): Promise<RecallDetail> {
  return request<RecallDetail>(
    `/api/recalls/${recallId}/equipment/${itemId}`,
    { method: 'PUT', body: JSON.stringify(data) },
  );
}

export function notifyRecallAgain(
  recallId: number,
): Promise<RecallCreateResult> {
  return request<RecallCreateResult>(`/api/recalls/${recallId}/notify`, {
    method: 'POST',
  });
}

export function closeRecall(
  recallId: number,
  note?: string,
): Promise<RecallDetail> {
  return request<RecallDetail>(`/api/recalls/${recallId}/close`, {
    method: 'POST',
    body: JSON.stringify({ note: note || null }),
  });
}

export function reopenRecall(recallId: number): Promise<RecallDetail> {
  return request<RecallDetail>(`/api/recalls/${recallId}/reopen`, {
    method: 'POST',
  });
}

export function getRecallReport(): Promise<RecallReport> {
  return request<RecallReport>('/api/recalls/report');
}

export function downloadRecallReportExcel(): Promise<void> {
  return downloadFile(
    '/api/recalls/report.xlsx',
    { method: 'GET' },
    'recall-report.xlsx',
  );
}

export function getEquipmentRecalls(
  equipmentId: number,
): Promise<EquipmentRecalls> {
  return request<EquipmentRecalls>(`/api/recalls/equipment/${equipmentId}`);
}
