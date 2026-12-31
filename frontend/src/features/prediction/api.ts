// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  PredictionAlertItem,
  PredictionDetail,
  PredictionOptions,
  PredictionReport,
  PredictionScanResult,
  PredictionSettings,
} from '@/features/prediction/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';

// ---- پیش‌بینی خرابی روی داده واقعی (گام ۱۹) ----

export function getPredictionOptions(): Promise<PredictionOptions> {
  return request<PredictionOptions>('/api/prediction/options');
}

export function getPredictionReport(filters?: {
  level?: string;
  locationId?: number | null;
  categoryId?: number | null;
  q?: string;
  sort?: string;
}): Promise<PredictionReport> {
  const params = new URLSearchParams();
  if (filters?.level) params.set('level', filters.level);
  if (filters?.locationId != null) {
    params.set('locationId', String(filters.locationId));
  }
  if (filters?.categoryId != null) {
    params.set('categoryId', String(filters.categoryId));
  }
  if (filters?.q?.trim()) params.set('q', filters.q.trim());
  if (filters?.sort) params.set('sort', filters.sort);
  const query = params.toString();
  return request<PredictionReport>(
    `/api/prediction/report${query ? `?${query}` : ''}`,
  );
}

export function getEquipmentPrediction(
  equipmentId: number,
): Promise<PredictionDetail> {
  return request<PredictionDetail>(
    `/api/prediction/equipment/${equipmentId}`,
  );
}

export function updatePredictionSettings(
  data: PredictionSettings,
): Promise<PredictionSettings> {
  return request<PredictionSettings>('/api/prediction/settings', {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function getPredictionAlerts(
  status?: string,
): Promise<PredictionAlertItem[]> {
  const query = status ? `?status=${encodeURIComponent(status)}` : '';
  return request<PredictionAlertItem[]>(`/api/prediction/alerts${query}`);
}

export function scanPredictionAlerts(): Promise<PredictionScanResult> {
  return request<PredictionScanResult>('/api/prediction/alerts/scan', {
    method: 'POST',
  });
}

export function acknowledgePredictionAlert(
  alertId: number,
): Promise<PredictionAlertItem> {
  return request<PredictionAlertItem>(
    `/api/prediction/alerts/${alertId}/acknowledge`,
    { method: 'POST' },
  );
}

export function downloadPredictionReportExcel(): Promise<void> {
  return downloadFile(
    '/api/prediction/report.xlsx',
    { method: 'GET' },
    'failure-prediction-report.xlsx',
  );
}
