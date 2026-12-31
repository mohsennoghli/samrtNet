// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  PmChecklistExecution,
  PmChecklistTemplate,
  PmChecklistTemplateInput,
  PmPlanItem,
} from '@/features/pm/types.ts';
import { request } from '@/shared/api/client.ts';
// ---- برنامه‌های سرویس دوره‌ای (PM) ----

// برنامه‌های سرویس دوره‌ای (PM) — با from/to (YYYY-MM-DD) فقط برنامه‌هایی
// که nextDueDate آن‌ها در بازه است برمی‌گردند؛ بدون پارامتر همه برنامه‌ها.
export function listPmPlans(from?: string, to?: string): Promise<PmPlanItem[]> {
  const params = new URLSearchParams();
  if (from) params.set('from', from);
  if (to) params.set('to', to);
  const query = params.toString();
  return request<PmPlanItem[]>(`/api/pm-plans${query ? `?${query}` : ''}`);
}

// تولید دستور کار برای برنامه‌های PM سررسیدشده؛ created تعداد ساخته‌شده‌هاست.
export function generateDueWorkOrders(): Promise<{ created: number }> {
  return request<{ created: number }>('/api/pm-plans/generate-due-work-orders', {
    method: 'POST',
  });
}

// ---- چک‌لیست PM تصویری مرحله‌ای (گام ۷) ----

export function listPmChecklistTemplates(): Promise<PmChecklistTemplate[]> {
  return request<PmChecklistTemplate[]>('/api/pm-checklists/templates');
}

export function listPmChecklistTemplatesForEquipment(
  equipmentId: number,
): Promise<PmChecklistTemplate[]> {
  return request<PmChecklistTemplate[]>(
    `/api/pm-checklists/templates/for-equipment/${equipmentId}`,
  );
}

export function createPmChecklistTemplate(
  data: PmChecklistTemplateInput,
): Promise<PmChecklistTemplate> {
  return request<PmChecklistTemplate>('/api/pm-checklists/templates', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updatePmChecklistTemplate(
  id: number,
  data: PmChecklistTemplateInput,
): Promise<PmChecklistTemplate> {
  return request<PmChecklistTemplate>(`/api/pm-checklists/templates/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function deactivatePmChecklistTemplate(
  id: number,
): Promise<PmChecklistTemplate> {
  return request<PmChecklistTemplate>(`/api/pm-checklists/templates/${id}`, {
    method: 'DELETE',
  });
}

// شروع اجرای چک‌لیست؛ اجرای در جریان همان دستور کار ادامه پیدا می‌کند.
export function startPmChecklistExecution(data: {
  templateId: number;
  equipmentId: number;
  workOrderId?: number | null;
}): Promise<PmChecklistExecution> {
  return request<PmChecklistExecution>('/api/pm-checklists/executions', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function getPmChecklistExecution(
  id: number,
): Promise<PmChecklistExecution> {
  return request<PmChecklistExecution>(`/api/pm-checklists/executions/${id}`);
}

export function listPmChecklistExecutionsForEquipment(
  equipmentId: number,
): Promise<PmChecklistExecution[]> {
  return request<PmChecklistExecution[]>(
    `/api/pm-checklists/executions/by-equipment/${equipmentId}`,
  );
}

export function listPmChecklistExecutionsForWorkOrder(
  workOrderId: number,
): Promise<PmChecklistExecution[]> {
  return request<PmChecklistExecution[]>(
    `/api/pm-checklists/executions/by-work-order/${workOrderId}`,
  );
}

export function recordPmChecklistStep(
  executionId: number,
  stepResultId: number,
  data: {
    passed?: boolean | null;
    measuredValue?: number | null;
    textValue?: string | null;
    note?: string | null;
  },
): Promise<PmChecklistExecution> {
  return request<PmChecklistExecution>(
    `/api/pm-checklists/executions/${executionId}/steps/${stepResultId}`,
    { method: 'PUT', body: JSON.stringify(data) },
  );
}

export function createPmChecklistCorrectiveWorkOrder(
  executionId: number,
  stepResultId: number,
): Promise<PmChecklistExecution> {
  return request<PmChecklistExecution>(
    `/api/pm-checklists/executions/${executionId}/steps/${stepResultId}/corrective-work-order`,
    { method: 'POST' },
  );
}

export function completePmChecklistExecution(
  executionId: number,
  notes: string,
): Promise<PmChecklistExecution> {
  return request<PmChecklistExecution>(
    `/api/pm-checklists/executions/${executionId}/complete`,
    { method: 'POST', body: JSON.stringify({ notes: notes || null }) },
  );
}
