// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  EquipmentParts,
  InventoryOptions,
  InventoryReport,
  PartAlertResult,
  PartDetail,
  PartOrder,
  PartSummary,
  WorkOrderParts,
} from '@/features/inventory/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
// ---- انبار قطعات کامل (گام ۱۴) ----

export function getInventoryOptions(): Promise<InventoryOptions> {
  return request<InventoryOptions>('/api/inventory/options');
}

export function listParts(
  q?: string,
  category?: string,
  stock?: string,
): Promise<PartSummary[]> {
  const params = new URLSearchParams();
  if (q?.trim()) params.set('q', q.trim());
  if (category?.trim()) params.set('category', category.trim());
  if (stock?.trim()) params.set('stock', stock.trim());
  const query = params.toString();
  return request<PartSummary[]>(
    `/api/inventory/parts${query ? `?${query}` : ''}`,
  );
}

export function getPartDetail(partId: number): Promise<PartDetail> {
  return request<PartDetail>(`/api/inventory/parts/${partId}`);
}

export interface PartSaveData {
  code?: string;
  name: string;
  category?: string;
  compatibleManufacturer?: string;
  compatibleModel?: string;
  unit?: string;
  storageLocation?: string;
  purchasePrice?: number | null;
  minStock?: number;
  initialStock?: number;
  supplierName?: string;
  warehouseResponsibleId?: number | null;
  description?: string;
  equipmentIds?: number[];
}

export function createPart(data: PartSaveData): Promise<PartDetail> {
  return request<PartDetail>('/api/inventory/parts', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updatePart(
  partId: number,
  data: PartSaveData,
): Promise<PartDetail> {
  return request<PartDetail>(`/api/inventory/parts/${partId}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function purchasePartIn(
  partId: number,
  data: { qty: number; unitPrice?: number | null; supplierName?: string; reason?: string },
): Promise<PartDetail> {
  return request<PartDetail>(`/api/inventory/parts/${partId}/purchase`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function adjustPartStock(
  partId: number,
  data: { targetStock: number; reason: string },
): Promise<PartDetail> {
  return request<PartDetail>(`/api/inventory/parts/${partId}/adjust`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function sendPartLowStockAlert(
  partId: number,
): Promise<PartAlertResult> {
  return request<PartAlertResult>(`/api/inventory/parts/${partId}/alert`, {
    method: 'POST',
  });
}

export function listPartOrders(
  status?: string,
  q?: string,
): Promise<PartOrder[]> {
  const params = new URLSearchParams();
  if (status?.trim()) params.set('status', status.trim());
  if (q?.trim()) params.set('q', q.trim());
  const query = params.toString();
  return request<PartOrder[]>(
    `/api/inventory/orders${query ? `?${query}` : ''}`,
  );
}

export interface PartOrderSaveData {
  partId: number;
  supplierName: string;
  supplierContact?: string;
  qty: number;
  unitPrice?: number | null;
  expectedDate?: string | null;
  note?: string;
  status?: string;
}

export function createPartOrder(
  data: PartOrderSaveData,
): Promise<PartOrder> {
  return request<PartOrder>('/api/inventory/orders', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updatePartOrder(
  orderId: number,
  data: PartOrderSaveData,
): Promise<PartOrder> {
  return request<PartOrder>(`/api/inventory/orders/${orderId}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function changePartOrderStatus(
  orderId: number,
  status: string,
  reason?: string,
): Promise<PartOrder> {
  return request<PartOrder>(`/api/inventory/orders/${orderId}/status`, {
    method: 'POST',
    body: JSON.stringify({ status, reason }),
  });
}

export function receivePartOrder(
  orderId: number,
  data: { qty: number; unitPrice?: number | null; note?: string },
): Promise<PartOrder> {
  return request<PartOrder>(`/api/inventory/orders/${orderId}/receive`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function getWorkOrderParts(
  workOrderId: number,
): Promise<WorkOrderParts> {
  return request<WorkOrderParts>(
    `/api/inventory/work-orders/${workOrderId}/parts`,
  );
}

export function consumePartOnWorkOrder(
  workOrderId: number,
  data: { partId: number; qty: number; note?: string },
): Promise<WorkOrderParts> {
  return request<WorkOrderParts>(
    `/api/inventory/work-orders/${workOrderId}/parts`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function returnWorkOrderPart(
  workOrderPartId: number,
  data: { qty: number; reason?: string },
): Promise<WorkOrderParts> {
  return request<WorkOrderParts>(
    `/api/inventory/work-order-parts/${workOrderPartId}/return`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function getEquipmentParts(
  equipmentId: number,
): Promise<EquipmentParts> {
  return request<EquipmentParts>(
    `/api/inventory/equipment/${equipmentId}/parts`,
  );
}

export function getInventoryReport(
  from?: string,
  to?: string,
): Promise<InventoryReport> {
  const params = new URLSearchParams();
  if (from) params.set('from', from);
  if (to) params.set('to', to);
  const query = params.toString();
  return request<InventoryReport>(
    `/api/inventory/report${query ? `?${query}` : ''}`,
  );
}

export function downloadInventoryReportExcel(
  from?: string,
  to?: string,
): Promise<void> {
  const params = new URLSearchParams();
  if (from) params.set('from', from);
  if (to) params.set('to', to);
  const query = params.toString();
  return downloadFile(
    `/api/inventory/report.xlsx${query ? `?${query}` : ''}`,
    { method: 'GET' },
    'inventory-report.xlsx',
  );
}
