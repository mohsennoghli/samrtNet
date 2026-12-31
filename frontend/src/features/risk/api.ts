// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  ApplyPmIntervalResult,
  EquipmentRisk,
  RiskAssessmentInput,
  RiskReport,
  RiskRow,
} from '@/features/risk/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
// ---- کلاس خطر و AEM دستگاه‌ها (گام ۸) ----

// فهرست دستگاه‌ها با ارزیابی جاری؛ فیلتر کلاس خطر و مرتب‌سازی AEM در سرور.
export function listRiskAssessments(
  deviceClass?: string,
  sort?: string,
): Promise<RiskRow[]> {
  const params = new URLSearchParams();
  if (deviceClass) params.set('deviceClass', deviceClass);
  if (sort) params.set('sort', sort);
  const query = params.toString();
  return request<RiskRow[]>(`/api/risk/assessments${query ? `?${query}` : ''}`);
}

export function getEquipmentRisk(equipmentId: number): Promise<EquipmentRisk> {
  return request<EquipmentRisk>(`/api/risk/equipment/${equipmentId}`);
}

// ثبت ارزیابی تازه توسط سرپرست؛ سابقه قبلی در پرونده دستگاه می‌ماند.
export function updateEquipmentRisk(
  equipmentId: number,
  data: RiskAssessmentInput,
): Promise<EquipmentRisk> {
  return request<EquipmentRisk>(`/api/risk/equipment/${equipmentId}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

// اعمال فاصله PM پیشنهادی AEM روی برنامه سرویس دوره‌ای دستگاه.
export function applySuggestedPmInterval(
  equipmentId: number,
): Promise<ApplyPmIntervalResult> {
  return request<ApplyPmIntervalResult>(
    `/api/risk/equipment/${equipmentId}/apply-pm-interval`,
    { method: 'POST' },
  );
}

export function getRiskReport(): Promise<RiskReport> {
  return request<RiskReport>('/api/risk/report');
}

export function downloadRiskReportExcel(): Promise<void> {
  return downloadFile(
    '/api/risk/report.xlsx',
    { method: 'GET' },
    'risk-aem-report.xlsx',
  );
}
