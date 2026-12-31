// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  EquipmentSameModelGroup,
  SameModelActionResult,
  SameModelAlertPreview,
  SameModelAlertResult,
  SameModelGroupDetail,
  SameModelGroupKey,
  SameModelGroupSummary,
  SameModelOptions,
  SameModelPreview,
  SameModelReport,
} from '@/features/same-model/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
// ---- اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳) ----

export function getSameModelOptions(): Promise<SameModelOptions> {
  return request<SameModelOptions>('/api/same-model/options');
}

export function listSameModelGroups(
  multiOnly: boolean,
  q?: string,
): Promise<SameModelGroupSummary[]> {
  const params = new URLSearchParams({ multiOnly: String(multiOnly) });
  if (q?.trim()) params.set('q', q.trim());
  return request<SameModelGroupSummary[]>(
    `/api/same-model/groups?${params.toString()}`,
  );
}

export function getSameModelGroup(
  key: SameModelGroupKey,
): Promise<SameModelGroupDetail> {
  const params = new URLSearchParams({ model: key.model });
  if (key.manufacturerId != null)
    params.set('manufacturerId', String(key.manufacturerId));
  if (key.categoryId != null)
    params.set('categoryId', String(key.categoryId));
  return request<SameModelGroupDetail>(
    `/api/same-model/group?${params.toString()}`,
  );
}

export function getEquipmentSameModelGroup(
  equipmentId: number,
): Promise<EquipmentSameModelGroup> {
  return request<EquipmentSameModelGroup>(
    `/api/same-model/equipment/${equipmentId}`,
  );
}

export interface SameModelPmPlanData {
  group: SameModelGroupKey;
  intervalDays: number;
  firstDueDate: string;
  onlyWithoutPlan: boolean;
  equipmentIds?: number[];
}

export function previewSameModelPmPlan(
  data: SameModelPmPlanData,
): Promise<SameModelPreview> {
  return request<SameModelPreview>('/api/same-model/pm-plan/preview', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function applySameModelPmPlan(
  data: SameModelPmPlanData,
): Promise<SameModelActionResult> {
  return request<SameModelActionResult>('/api/same-model/pm-plan', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export interface SameModelPmWorkOrdersData {
  group: SameModelGroupKey;
  assignedToId?: number | null;
  priority?: string;
  note?: string;
  equipmentIds?: number[];
}

export function previewSameModelPmWorkOrders(
  data: SameModelPmWorkOrdersData,
): Promise<SameModelPreview> {
  return request<SameModelPreview>(
    '/api/same-model/pm-work-orders/preview',
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function createSameModelPmWorkOrders(
  data: SameModelPmWorkOrdersData,
): Promise<SameModelActionResult> {
  return request<SameModelActionResult>('/api/same-model/pm-work-orders', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export interface SameModelAlertData {
  group: SameModelGroupKey;
  title: string;
  message: string;
  includeSupervisors: boolean;
  equipmentIds?: number[];
}

export function previewSameModelAlert(
  data: SameModelAlertData,
): Promise<SameModelAlertPreview> {
  return request<SameModelAlertPreview>('/api/same-model/alert/preview', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function sendSameModelAlert(
  data: SameModelAlertData,
): Promise<SameModelAlertResult> {
  return request<SameModelAlertResult>('/api/same-model/alert', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function getSameModelReport(): Promise<SameModelReport> {
  return request<SameModelReport>('/api/same-model/report');
}

export function downloadSameModelReportExcel(
  key?: SameModelGroupKey,
): Promise<void> {
  const params = new URLSearchParams();
  if (key) {
    params.set('model', key.model);
    if (key.manufacturerId != null)
      params.set('manufacturerId', String(key.manufacturerId));
    if (key.categoryId != null)
      params.set('categoryId', String(key.categoryId));
  }
  const query = params.toString();
  return downloadFile(
    `/api/same-model/report.xlsx${query ? `?${query}` : ''}`,
    { method: 'GET' },
    'same-model-report.xlsx',
  );
}
