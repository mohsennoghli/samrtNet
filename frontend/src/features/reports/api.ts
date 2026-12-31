// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  AccreditationOptions,
  AccreditationPack,
  AccreditationReport,
  AccreditationSettings,
  DashboardStats,
  ManagerDashboard,
  ManagerDashboardOptions,
} from '@/features/reports/types.ts';
import {
  API_BASE,
  HttpError,
  downloadFile,
  getStoredToken,
  handleUnauthorized,
  request,
} from '@/shared/api/client.ts';
// ---- داشبورد ----

export function getDashboardStats(): Promise<DashboardStats> {
  return request<DashboardStats>('/api/dashboard/stats');
}

// ---- گزارش اعتباربخشی ----

export function getAccreditationReport(): Promise<AccreditationReport> {
  return request<AccreditationReport>('/api/reports/accreditation');
}

// دانلود CSV گزارش اعتباربخشی؛ توکن باید در هدر برود، پس window.open
// (بدون هدر) استفاده نمی‌شود.
export async function downloadAccreditationCsv(): Promise<void> {
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}/api/reports/accreditation.csv`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });

  if (response.status === 401) {
    handleUnauthorized();
  }

  if (!response.ok) {
    let message = `خطای سرور (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string; error?: string };
      if (body.message) message = body.message;
      else if (body.error) message = body.error;
    } catch {
      // بدنه پاسخ JSON نیست؛ همان پیام پیش‌فرض می‌ماند.
    }
    throw new HttpError(message, response.status);
  }

  const blob = await response.blob();
  const url = URL.createObjectURL(blob);
  const link = document.createElement('a');
  link.href = url;
  link.download = 'accreditation-report.csv';
  document.body.appendChild(link);
  link.click();
  link.remove();
  URL.revokeObjectURL(url);
}

// ---- بسته اسناد اعتباربخشی (گام ۱۷) ----

export interface AccreditationFilters {
  from: string;
  to: string;
  locationId?: number | null;
  categoryId?: number | null;
}

function accreditationQuery(filters: AccreditationFilters): string {
  const params = new URLSearchParams();
  params.set('from', filters.from);
  params.set('to', filters.to);
  if (filters.locationId != null) {
    params.set('locationId', String(filters.locationId));
  }
  if (filters.categoryId != null) {
    params.set('categoryId', String(filters.categoryId));
  }
  return params.toString();
}

export function getAccreditationOptions(): Promise<AccreditationOptions> {
  return request<AccreditationOptions>('/api/reports/accreditation/options');
}

export function updateAccreditationSettings(
  hospitalName: string,
  unitName: string,
): Promise<AccreditationSettings> {
  return request<AccreditationSettings>(
    '/api/reports/accreditation/settings',
    { method: 'PUT', body: JSON.stringify({ hospitalName, unitName }) },
  );
}

export function getAccreditationPack(
  filters: AccreditationFilters,
): Promise<AccreditationPack> {
  return request<AccreditationPack>(
    `/api/reports/accreditation/pack?${accreditationQuery(filters)}`,
  );
}

export function downloadAccreditationPackExcel(
  filters: AccreditationFilters,
): Promise<void> {
  return downloadFile(
    `/api/reports/accreditation/pack.xlsx?${accreditationQuery(filters)}`,
    { method: 'GET' },
    'accreditation-pack.xlsx',
  );
}

export function downloadAccreditationPackPdf(
  filters: AccreditationFilters,
): Promise<void> {
  return downloadFile(
    `/api/reports/accreditation/pack.pdf?${accreditationQuery(filters)}`,
    { method: 'GET' },
    'accreditation-pack.pdf',
  );
}

export function downloadAccreditationDocumentsZip(
  attachmentIds: number[],
): Promise<void> {
  return downloadFile(
    '/api/reports/accreditation/attachments.zip',
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ attachmentIds }),
    },
    'accreditation-documents.zip',
  );
}

// دانلود تکی یک سند پیوست از مسیر موجود پیوست‌ها (گام ۴).
export function downloadAttachmentFile(
  attachmentId: number,
  fileName: string,
): Promise<void> {
  return downloadFile(
    `/api/attachments/${attachmentId}/download`,
    { method: 'GET' },
    fileName,
  );
}

// ---- داشبورد مدیر (گام ۱۶) ----
export interface ManagerDashboardFilters {
  from: string;
  to: string;
  locationId?: number | null;
  categoryId?: number | null;
}

function managerDashboardQuery(filters: ManagerDashboardFilters): string {
  const params = new URLSearchParams();
  params.set('from', filters.from);
  params.set('to', filters.to);
  if (filters.locationId != null) {
    params.set('locationId', String(filters.locationId));
  }
  if (filters.categoryId != null) {
    params.set('categoryId', String(filters.categoryId));
  }
  return params.toString();
}

export function getManagerDashboardOptions(): Promise<ManagerDashboardOptions> {
  return request<ManagerDashboardOptions>('/api/dashboard/manager/options');
}

export function getManagerDashboard(
  filters: ManagerDashboardFilters,
): Promise<ManagerDashboard> {
  return request<ManagerDashboard>(
    `/api/dashboard/manager?${managerDashboardQuery(filters)}`,
  );
}

export function downloadManagerDashboardExcel(
  filters: ManagerDashboardFilters,
): Promise<void> {
  return downloadFile(
    `/api/dashboard/manager.xlsx?${managerDashboardQuery(filters)}`,
    { method: 'GET' },
    'manager-dashboard.xlsx',
  );
}
