// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  LifecycleDetail,
  LifecycleOptions,
  LifecycleReport,
} from '@/features/lifecycle/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
// ---- تعمیر در برابر تعویض و بازسازی (گام ۱۵) ----

export function getLifecycleOptions(): Promise<LifecycleOptions> {
  return request<LifecycleOptions>('/api/lifecycle/options');
}

export function getLifecycleReport(filters?: {
  recommendation?: string;
  locationId?: number | null;
  riskClass?: string;
  q?: string;
}): Promise<LifecycleReport> {
  const params = new URLSearchParams();
  if (filters?.recommendation) params.set('recommendation', filters.recommendation);
  if (filters?.locationId != null) params.set('locationId', String(filters.locationId));
  if (filters?.riskClass) params.set('riskClass', filters.riskClass);
  if (filters?.q?.trim()) params.set('q', filters.q.trim());
  const query = params.toString();
  return request<LifecycleReport>(
    `/api/lifecycle/report${query ? `?${query}` : ''}`,
  );
}

export function getEquipmentLifecycle(
  equipmentId: number,
): Promise<LifecycleDetail> {
  return request<LifecycleDetail>(`/api/lifecycle/equipment/${equipmentId}`);
}

export function updateLifecycleSettings(
  equipmentId: number,
  data: {
    purchasePrice?: number | null;
    expectedLifeYears?: number | null;
    replacementCost?: number | null;
  },
): Promise<LifecycleDetail> {
  return request<LifecycleDetail>(
    `/api/lifecycle/equipment/${equipmentId}/settings`,
    { method: 'PUT', body: JSON.stringify(data) },
  );
}

export function addLifecycleDecision(
  equipmentId: number,
  data: { decision: string; reason: string },
): Promise<LifecycleDetail> {
  return request<LifecycleDetail>(
    `/api/lifecycle/equipment/${equipmentId}/decisions`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function downloadLifecycleReportExcel(): Promise<void> {
  return downloadFile(
    '/api/lifecycle/report.xlsx',
    { method: 'GET' },
    'repair-vs-replace-report.xlsx',
  );
}
