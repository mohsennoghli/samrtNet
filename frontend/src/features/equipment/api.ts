// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  Equipment,
  EquipmentFormData,
  EquipmentFormOptions,
  EquipmentImportPreview,
  EquipmentImportResult,
} from '@/features/equipment/types.ts';
import {
  API_BASE,
  HttpError,
  downloadFile,
  getStoredToken,
  handleUnauthorized,
  request,
} from '@/shared/api/client.ts';
// ---- تجهیزات ----

export function searchEquipment(q: string): Promise<Equipment[]> {
  return request<Equipment[]>(`/api/equipment/search?q=${encodeURIComponent(q)}`);
}

// پیدا کردن دستگاه با کد (اسکن QR/بارکد برچسب یا ورود دستی کد)؛
// کد ناموجود خطای فارسی «پیدا نشد» از سرور می‌گیرد.
export function getEquipmentByCode(code: string): Promise<Equipment> {
  return request<Equipment>(`/api/equipment/by-code/${encodeURIComponent(code)}`);
}

// پرونده کامل تجهیز: بک‌اند آن را به‌صورت تودرتو برمی‌گرداند
// ({ equipment, documents, statusHistory, ... }) و اینجا به شکل تختِ Equipment تبدیل می‌شود.
interface CompleteRecordResponse {
  equipment: Equipment;
  documents: Equipment['documents'];
  statusHistory: Equipment['statusHistory'];
  workOrders: Equipment['workOrders'];
  calibrations: Equipment['calibrations'];
  pmPlans: Equipment['pmPlans'];
}

export async function getCompleteRecord(id: number): Promise<Equipment> {
  const data = await request<CompleteRecordResponse>(`/api/equipment/${id}/complete-record`);
  return {
    ...data.equipment,
    documents: data.documents,
    statusHistory: data.statusHistory,
    workOrders: data.workOrders,
    calibrations: data.calibrations,
    pmPlans: data.pmPlans,
  };
}

export function listEquipment(): Promise<Equipment[]> {
  return request<Equipment[]>('/api/equipment');
}

// ثبت دستگاه جدید؛ کد خالی یعنی کد خودکار یکتا در بک‌اند ساخته شود.
export function createEquipment(data: EquipmentFormData): Promise<Equipment> {
  return request<Equipment>('/api/equipment', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

// ویرایش دستگاه با فرم کامل؛ فیلد اختیاری خالی مقدار قبلی را پاک می‌کند.
export function updateEquipment(
  id: number,
  data: EquipmentFormData,
): Promise<Equipment> {
  return request<Equipment>(`/api/equipment/${id}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

// گزینه‌های انتخابی فرم دستگاه: دسته‌ها، سازندگان، مکان‌ها و کاربران فعال
export function getEquipmentFormOptions(): Promise<EquipmentFormOptions> {
  return request<EquipmentFormOptions>('/api/equipment/form-options');
}

// ---- ایمپورت دسته‌ای دستگاه‌ها از اکسل ----

// دانلود فایل از سرور با توکن ورود؛ نام فایل از پاسخ سرور خوانده می‌شود.

// قالب اکسل نمونه ایمپورت: ستون‌های فارسی، ردیف نمونه و راهنما
export function downloadEquipmentImportTemplate(): Promise<void> {
  return downloadFile(
    '/api/equipment/import/template',
    { method: 'GET' },
    'قالب-ایمپورت-دستگاه‌ها.xlsx',
  );
}

// پیش‌نمایش فایل ایمپورت؛ هنوز چیزی ثبت نمی‌شود و خطای هر ردیف برمی‌گردد.
export async function previewEquipmentImport(file: File): Promise<EquipmentImportPreview> {
  const form = new FormData();
  form.append('file', file);
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}/api/equipment/import/preview`, {
    method: 'POST',
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    body: form,
  });
  if (response.status === 401) handleUnauthorized();
  if (!response.ok) {
    let message = `خطای سرور (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string };
      if (body.message) message = body.message;
    } catch {
      // بدنه JSON نیست؛ پیام پیش‌فرض می‌ماند.
    }
    throw new HttpError(message, response.status);
  }
  return (await response.json()) as EquipmentImportPreview;
}

// ثبت ردیف‌های سالم انتخاب‌شده از همان فایل؛ گزارش نتیجه برمی‌گردد.
export async function commitEquipmentImport(
  file: File,
  rowNumbers: number[],
): Promise<EquipmentImportResult> {
  const form = new FormData();
  form.append('file', file);
  form.append('rowNumbers', rowNumbers.join(','));
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}/api/equipment/import/commit`, {
    method: 'POST',
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    body: form,
  });
  if (response.status === 401) handleUnauthorized();
  if (!response.ok) {
    let message = `خطای سرور (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string };
      if (body.message) message = body.message;
    } catch {
      // بدنه JSON نیست؛ پیام پیش‌فرض می‌ماند.
    }
    throw new HttpError(message, response.status);
  }
  return (await response.json()) as EquipmentImportResult;
}

// گزارش خطاهای فایل ایمپورت به‌صورت اکسل
export function downloadEquipmentImportErrorReport(file: File): Promise<void> {
  const form = new FormData();
  form.append('file', file);
  return downloadFile(
    '/api/equipment/import/error-report',
    { method: 'POST', body: form },
    'گزارش-خطاهای-ایمپورت-دستگاه‌ها.xlsx',
  );
}
