// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type { BugReport, BugReportCreateData } from '@/features/support/types.ts';
import { request } from '@/shared/api/client.ts';
// ---- اعلام اشکالات ----

// فهرست گزارش‌ها؛ q جست‌وجو در عنوان و توضیح، status فیلتر وضعیت (اختیاری).
// بک‌اند خودش دسترسی را محدود می‌کند: مدیر/سرپرست همه را می‌بینند، بقیه فقط گزارش‌های خودشان را.
export function listBugReports(q?: string, status?: string): Promise<BugReport[]> {
  const params = new URLSearchParams();
  if (q) params.set('q', q);
  if (status) params.set('status', status);
  const query = params.toString();
  return request<BugReport[]>(`/api/bug-reports${query ? `?${query}` : ''}`);
}

export function createBugReport(data: BugReportCreateData): Promise<BugReport> {
  return request<BugReport>('/api/bug-reports', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

// پاسخ مدیر/سرپرست؛ وضعیت گزارش خودکار به «پاسخ داده شد» می‌رود.
export function replyBugReport(id: number, message: string): Promise<BugReport> {
  return request<BugReport>(`/api/bug-reports/${id}/replies`, {
    method: 'POST',
    body: JSON.stringify({ message }),
  });
}

export function updateBugReportStatus(
  id: number,
  status: string,
): Promise<BugReport> {
  return request<BugReport>(`/api/bug-reports/${id}/status`, {
    method: 'PATCH',
    body: JSON.stringify({ status }),
  });
}
