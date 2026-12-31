// لایه ارتباط با API بک‌اند
// آدرس پایه از متغیر محیطی VITE_API_URL خوانده می‌شود؛
// اگر تنظیم نشده باشد، پیش‌فرض http://localhost:8080 است.
// داخل داکر، فرانت‌اند از مسیر /api (پراکسی nginx) استفاده می‌کند.

import type {
  AccreditationOptions,
  AccreditationPack,
  AccreditationReport,
  AccreditationSettings,
  AiEquipmentHistory,
  AiMtbfRow,
  AiParetoRow,
  AiPrediction,
  AssistantChatResponse,
  AssistantHistoryItem,
  AttachmentDocType,
  AttachmentItem,
  AttachmentListing,
  AttachmentOwnerType,
  AuthUser,
  BugReport,
  BugReportCreateData,
  CreateUserData,
  DashboardStats,
  Equipment,
  EquipmentFormData,
  EquipmentFormOptions,
  EquipmentImportPreview,
  EquipmentImportResult,
  FailureSystem,
  NotificationLogItem,
  PmChecklistExecution,
  PmChecklistTemplate,
  PmChecklistTemplateInput,
  PmPlanItem,
  ApplyPmIntervalResult,
  EquipmentRecalls,
  EquipmentRisk,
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
  ContractDetail,
  ContractNotifyResult,
  ContractOptions,
  ContractReport,
  ContractSaveData,
  ContractSummary,
  EquipmentContracts,
  EquipmentLoaner,
  EquipmentTransfer,
  LoanerAssignment,
  LoanerAssignmentDetail,
  LoanerNotifyResult,
  LoanerOptions,
  LoanerPoolItem,
  LoanerReport,
  DisposalRecord,
  EquipmentMissing,
  MissingCase,
  MissingCaseDetail,
  MissingNotifyResult,
  MissingOptions,
  MissingReport,
  EquipmentParts,
  EquipmentSameModelGroup,
  InventoryOptions,
  InventoryReport,
  LifecycleDetail,
  LifecycleOptions,
  LifecycleReport,
  PredictionAlertItem,
  PredictionDetail,
  PredictionOptions,
  PredictionReport,
  PredictionScanResult,
  BackupItem,
  BackupsView,
  PilotChecklist,
  RestoreResult,
  RolesMatrix,
  UserChangeItem,
  PredictionSettings,
  ManagerDashboard,
  ManagerDashboardOptions,
  PartAlertResult,
  PartDetail,
  PartOrder,
  PartSummary,
  WorkOrderParts,
  SameModelActionResult,
  SameModelAlertPreview,
  SameModelAlertResult,
  SameModelGroupDetail,
  SameModelGroupKey,
  SameModelGroupSummary,
  SameModelOptions,
  SameModelPreview,
  SameModelReport,
  WarrantyNotifyResult,
  WarrantyUpdateData,
  RiskAssessmentInput,
  RiskReport,
  RiskRow,
  RepairRequest,
  ReminderRunResult,
  ReminderSettings,
  ReminderSettingsUpdate,
  EmailSettings,
  EmailSettingsUpdate,
  RepairRequestCreateData,
  RoleItem,
  TranscribeResponse,
  VoiceStatus,
  UpdateUserData,
  UserNotification,
  UserItem,
  WorkOrder,
  WorkOrderSyncOperation,
  WorkOrderSyncResult,
} from './types.ts';

/**
 * خطای پاسخ سرور (HTTP) با کد وضعیت؛ از خطای شبکه (قطع اتصال، TypeError
 * از fetch) جداست تا صف آفلاین بداند «سرور رد کرد» یا «اتصال نیست».
 */
export class HttpError extends Error {
  readonly status: number;
  constructor(message: string, status: number) {
    super(message);
    this.name = 'HttpError';
    this.status = status;
  }
}

/** قطع اتصال/نرسیدن به سرور (نه پاسخ خطای سرور). */
export function isNetworkError(err: unknown): boolean {
  return err instanceof TypeError;
}

const API_BASE: string =
  import.meta.env.VITE_API_URL ?? 'http://localhost:8080';

// توکن JWT در sessionStorage نگه داشته می‌شود (جدا از AuthUser) و با بستن
// تب/مرورگر پاک می‌شود. کلید کاربر ('negahdar-user') در App.tsx است.
export const TOKEN_KEY = 'negahdar-token';
const USER_KEY = 'negahdar-user';

function getStoredToken(): string | null {
  try {
    return sessionStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function clearStoredToken(): void {
  try {
    sessionStorage.removeItem(TOKEN_KEY);
  } catch {
    // ذخیره‌سازی در دسترس نیست؛ نادیده می‌گیریم.
  }
}

// 401 یعنی توکن منقضی/نامعتبر شده است: نشست را پاک و به صفحه ورود برمی‌گردیم.
// فقط وقتی توکنی ذخیره شده بود ریلود می‌کنیم تا خطای 401 ورودِ ناموفق
// (بدون توکن) همچنان به‌صورت پیام خطا در فرم ورود نمایش داده شود.
function handleUnauthorized(): void {
  const hadToken = getStoredToken() !== null;
  clearStoredToken();
  try {
    sessionStorage.removeItem(USER_KEY);
  } catch {
    // نادیده می‌گیریم.
  }
  if (hadToken) window.location.reload();
}

// خطای HTTP با پیام خوانا؛ پیام خطای سرور (در صورت وجود) به کاربر نمایش داده می‌شود.
async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}${path}`, {
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(options?.headers ?? {}),
    },
    ...options,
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

  // پاسخ 204 (بدون بدنه) را هم تحمل می‌کنیم.
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

// ---- تجهیزات ----

export function searchEquipment(q: string): Promise<Equipment[]> {
  return request<Equipment[]>(`/api/equipment/search?q=${encodeURIComponent(q)}`);
}

export function getEquipment(id: number): Promise<Equipment> {
  return request<Equipment>(`/api/equipment/${id}`);
}

// پیدا کردن دستگاه با کد (اسکن QR/بارکد برچسب یا ورود دستی کد)؛
// کد ناموجود خطای فارسی «پیدا نشد» از سرور می‌گیرد.
export function getEquipmentByCode(code: string): Promise<Equipment> {
  return request<Equipment>(`/api/equipment/by-code/${encodeURIComponent(code)}`);
}

// ---- دستیار هوشمند فاز ۲ (چت) ----

export function sendAssistantMessage(message: string): Promise<AssistantChatResponse> {
  return request<AssistantChatResponse>('/api/assistant/chat', {
    method: 'POST',
    body: JSON.stringify({ message }),
  });
}

// سابقه تغییر اقدام‌های مهم دستیار چتی (ساخت/تخصیص/تبدیل/ویرایش).
export function getAssistantHistory(): Promise<AssistantHistoryItem[]> {
  return request<AssistantHistoryItem[]>('/api/assistant/history');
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
async function downloadFile(path: string, options: RequestInit, fallbackName: string): Promise<void> {
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers: {
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(options.headers ?? {}),
    },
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
  const disposition = response.headers.get('Content-Disposition') ?? '';
  const utf8Name = /filename\*=UTF-8''([^;]+)/i.exec(disposition)?.[1];
  const plainName = /filename="([^"]+)"/.exec(disposition)?.[1];
  const fileName = utf8Name ? decodeURIComponent(utf8Name) : plainName ?? fallbackName;
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  URL.revokeObjectURL(url);
}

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

// ---- عکس و سند دستگاه و دستور کار ----

export function listAttachments(
  ownerType: AttachmentOwnerType,
  ownerId: number,
): Promise<AttachmentListing> {
  return request<AttachmentListing>(
    `/api/attachments?ownerType=${ownerType}&ownerId=${ownerId}`,
  );
}

export async function uploadAttachment(
  ownerType: AttachmentOwnerType,
  ownerId: number,
  docType: AttachmentDocType,
  description: string,
  expiryDate: string,
  file: File,
): Promise<AttachmentItem> {
  const form = new FormData();
  form.append('ownerType', ownerType);
  form.append('ownerId', String(ownerId));
  form.append('docType', docType);
  if (description.trim()) form.append('description', description.trim());
  if (expiryDate) form.append('expiryDate', expiryDate);
  form.append('file', file);
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}/api/attachments`, {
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
  return (await response.json()) as AttachmentItem;
}

// فایل پیوست با توکن خوانده می‌شود و نشانی موقت (blob) برمی‌گردد؛
// برای پیش‌نمایش عکس/PDF داخل برنامه استفاده می‌شود.
export async function attachmentPreviewUrl(id: number): Promise<string> {
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}/api/attachments/${id}/preview`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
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
  return URL.createObjectURL(await response.blob());
}

export function downloadAttachment(item: AttachmentItem): Promise<void> {
  return downloadFile(
    `/api/attachments/${item.id}/download`,
    { method: 'GET' },
    item.originalName,
  );
}

export function deleteAttachment(id: number): Promise<void> {
  return request<void>(`/api/attachments/${id}`, { method: 'DELETE' });
}

// ---- درخواست‌های تعمیرات ----

export function listRepairRequests(): Promise<RepairRequest[]> {
  return request<RepairRequest[]>('/api/repair-requests');
}

export function createRepairRequest(data: RepairRequestCreateData): Promise<RepairRequest> {
  return request<RepairRequest>('/api/repair-requests', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function convertRepairRequest(id: number): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/repair-requests/${id}/convert`, {
    method: 'POST',
  });
}

// ---- دستورهای کار ----

export function listWorkOrders(): Promise<WorkOrder[]> {
  return request<WorkOrder[]>('/api/work-orders');
}

export function getWorkOrder(id: number): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/work-orders/${id}`);
}

export interface CompleteWorkOrderData {
  laborHours: number;
  completedAt: string;
  delayReason?: string;
  completionNotes?: string;
}

// ثبت نتیجه کار: ساعت کارکرد، تاریخ انجام، علت تأخیر و شرح نتیجه؛ وضعیت به «انجام شده» می‌رود.
export function completeWorkOrder(id: number, data: CompleteWorkOrderData): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/work-orders/${id}/complete`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updateWorkOrderStatus(id: number, status: string): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/work-orders/${id}/status`, {
    method: 'PATCH',
    body: JSON.stringify({ status }),
  });
}

export interface AcceptanceDecisionData {
  decision: 'APPROVED' | 'REJECTED';
  signerName: string;
  reason?: string;
  signatureImage?: string;
}

// تأیید یا رد تحویل کار انجام‌شده توسط بخش درخواست‌کننده با امضای دستی (گام ۶):
// تأیید دستور کار را می‌بندد؛ رد با دلیل آن را برای اصلاح برمی‌گرداند.
export function decideWorkOrderAcceptance(
  id: number,
  data: AcceptanceDecisionData,
): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/work-orders/${id}/acceptance`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

// ---- اعلان‌های داخل برنامه (زنگوله بالای صفحه) ----

export function listMyNotifications(): Promise<{
  items: UserNotification[];
  unreadCount: number;
}> {
  return request('/api/my-notifications');
}

export function markNotificationRead(id: number): Promise<UserNotification> {
  return request<UserNotification>(`/api/my-notifications/${id}/read`, {
    method: 'POST',
  });
}

// دستور کارهای ارجاع‌شده به کاربر جاری («کارهای من» تکنسین در موبایل)
export function listMyWorkOrders(): Promise<WorkOrder[]> {
  return request<WorkOrder[]>('/api/work-orders/mine');
}

// همگام‌سازی صف آفلاین گوشی؛ نتیجه هر عملیات جدا برمی‌گردد
// (اعمال شد / قبلاً اعمال شده / تعارض / رد شد) با پیام فارسی.
export async function syncWorkOrders(
  operations: WorkOrderSyncOperation[],
): Promise<WorkOrderSyncResult[]> {
  const data = await request<{ results: WorkOrderSyncResult[] }>(
    '/api/work-orders/sync',
    { method: 'POST', body: JSON.stringify({ operations }) },
  );
  return data.results;
}

// ---- کاتالوگ خرابی‌ها (اطلاعات پایه) ----

export function listFailureCatalog(): Promise<FailureSystem[]> {
  return request<FailureSystem[]>('/api/failure-catalog/systems');
}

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

// ---- قرارداد سرویس و گارانتی (گام ۱۰) ----

export function listContracts(filters?: {
  status?: string;
  expiry?: string;
  q?: string;
}): Promise<ContractSummary[]> {
  const params = new URLSearchParams();
  if (filters?.status) params.set('status', filters.status);
  if (filters?.expiry) params.set('expiry', filters.expiry);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<ContractSummary[]>(`/api/contracts${query ? `?${query}` : ''}`);
}

export function getContractOptions(): Promise<ContractOptions> {
  return request<ContractOptions>('/api/contracts/options');
}

export function getContract(contractId: number): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}`);
}

export function createContract(data: ContractSaveData): Promise<ContractDetail> {
  return request<ContractDetail>('/api/contracts', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updateContract(
  contractId: number,
  data: ContractSaveData,
): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function renewContract(
  contractId: number,
  data: ContractSaveData,
): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}/renew`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function terminateContract(
  contractId: number,
  reason: string,
): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}/terminate`, {
    method: 'POST',
    body: JSON.stringify({ reason }),
  });
}

export function reactivateContract(
  contractId: number,
): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}/reactivate`, {
    method: 'POST',
  });
}

export function updateContractInstallment(
  contractId: number,
  installmentId: number,
  data: { paid: boolean; paidDate?: string | null; note?: string | null },
): Promise<ContractDetail> {
  return request<ContractDetail>(
    `/api/contracts/${contractId}/installments/${installmentId}`,
    { method: 'PUT', body: JSON.stringify(data) },
  );
}

export function notifyContractExpiry(
  contractId: number,
): Promise<ContractNotifyResult> {
  return request<ContractNotifyResult>(`/api/contracts/${contractId}/notify`, {
    method: 'POST',
  });
}

export function getContractReport(): Promise<ContractReport> {
  return request<ContractReport>('/api/contracts/report');
}

export function downloadContractReportExcel(): Promise<void> {
  return downloadFile(
    '/api/contracts/report.xlsx',
    { method: 'GET' },
    'contract-warranty-report.xlsx',
  );
}

export function getEquipmentContracts(
  equipmentId: number,
): Promise<EquipmentContracts> {
  return request<EquipmentContracts>(`/api/contracts/equipment/${equipmentId}`);
}

export function updateEquipmentWarranty(
  equipmentId: number,
  data: WarrantyUpdateData,
): Promise<EquipmentContracts> {
  return request<EquipmentContracts>(`/api/contracts/warranty/${equipmentId}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function notifyWarrantyExpiry(
  equipmentId: number,
): Promise<WarrantyNotifyResult> {
  return request<WarrantyNotifyResult>(
    `/api/contracts/warranty/${equipmentId}/notify`,
    { method: 'POST' },
  );
}


// ---- دستگاه جایگزین (Loaner) و جابه‌جایی بین بخش‌ها (گام ۱۱) ----

export function getLoanerOptions(): Promise<LoanerOptions> {
  return request<LoanerOptions>('/api/loaners/options');
}

export function listLoanerPool(filters?: {
  state?: string;
  q?: string;
}): Promise<LoanerPoolItem[]> {
  const params = new URLSearchParams();
  if (filters?.state) params.set('state', filters.state);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<LoanerPoolItem[]>(
    `/api/loaners/pool${query ? `?${query}` : ''}`,
  );
}

export function registerLoaner(data: {
  equipmentId: number;
  homeLocationId: number;
}): Promise<LoanerPoolItem> {
  return request<LoanerPoolItem>('/api/loaners/pool', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function removeLoanerFromPool(
  equipmentId: number,
): Promise<LoanerPoolItem> {
  return request<LoanerPoolItem>(`/api/loaners/pool/${equipmentId}/remove`, {
    method: 'POST',
  });
}

export function listLoanerAssignments(filters?: {
  state?: string;
  q?: string;
}): Promise<LoanerAssignment[]> {
  const params = new URLSearchParams();
  if (filters?.state) params.set('state', filters.state);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<LoanerAssignment[]>(
    `/api/loaners/assignments${query ? `?${query}` : ''}`,
  );
}

export function getLoanerAssignment(
  assignmentId: number,
): Promise<LoanerAssignmentDetail> {
  return request<LoanerAssignmentDetail>(
    `/api/loaners/assignments/${assignmentId}`,
  );
}

export function deliverLoaner(data: {
  brokenEquipmentId: number;
  loanerEquipmentId: number;
  workOrderId?: number | null;
  departmentLocationId: number;
  expectedReturnDate: string;
  receiverUserId?: number | null;
  receiverName: string;
  receiverSignature: string;
  handoverNote?: string | null;
}): Promise<LoanerAssignment> {
  return request<LoanerAssignment>('/api/loaners/assignments', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function returnLoaner(
  assignmentId: number,
  data: {
    returnCondition: string;
    returnReceiverName: string;
    returnSignature: string;
    returnNote?: string | null;
  },
): Promise<LoanerAssignment> {
  return request<LoanerAssignment>(
    `/api/loaners/assignments/${assignmentId}/return`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function extendLoanerReturn(
  assignmentId: number,
  data: { expectedReturnDate: string; note?: string | null },
): Promise<LoanerAssignment> {
  return request<LoanerAssignment>(
    `/api/loaners/assignments/${assignmentId}/extend`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function notifyLoanerReturn(
  assignmentId: number,
): Promise<LoanerNotifyResult> {
  return request<LoanerNotifyResult>(
    `/api/loaners/assignments/${assignmentId}/notify`,
    { method: 'POST' },
  );
}

export function listEquipmentTransfers(filters?: {
  reason?: string;
  q?: string;
}): Promise<EquipmentTransfer[]> {
  const params = new URLSearchParams();
  if (filters?.reason) params.set('reason', filters.reason);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<EquipmentTransfer[]>(
    `/api/loaners/transfers${query ? `?${query}` : ''}`,
  );
}

export function createEquipmentTransfer(data: {
  equipmentId: number;
  toLocationId: number;
  reason: string;
  reasonNote?: string | null;
  responsibleUserId?: number | null;
  receiverName?: string | null;
}): Promise<EquipmentTransfer> {
  return request<EquipmentTransfer>('/api/loaners/transfers', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function getLoanerReport(): Promise<LoanerReport> {
  return request<LoanerReport>('/api/loaners/report');
}

export function downloadLoanerReportExcel(): Promise<void> {
  return downloadFile(
    '/api/loaners/report.xlsx',
    { method: 'GET' },
    'loaner-transfer-report.xlsx',
  );
}

export function getEquipmentLoaner(
  equipmentId: number,
): Promise<EquipmentLoaner> {
  return request<EquipmentLoaner>(`/api/loaners/equipment/${equipmentId}`);
}

// ---- «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲) ----

export function getMissingOptions(): Promise<MissingOptions> {
  return request<MissingOptions>('/api/missing/options');
}

export function listMissingCases(filters?: {
  state?: string;
  q?: string;
}): Promise<MissingCase[]> {
  const params = new URLSearchParams();
  if (filters?.state) params.set('state', filters.state);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<MissingCase[]>(
    `/api/missing/cases${query ? `?${query}` : ''}`,
  );
}

export function getMissingCase(caseId: number): Promise<MissingCaseDetail> {
  return request<MissingCaseDetail>(`/api/missing/cases/${caseId}`);
}

export function reportMissingEquipment(data: {
  equipmentId: number;
  lastKnownLocationId?: number | null;
  lastSeenDate?: string | null;
  description: string;
  searchResponsibleUserId?: number | null;
  searchDeadline?: string | null;
}): Promise<MissingCase> {
  return request<MissingCase>('/api/missing/cases', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function addSearchAttempt(
  caseId: number,
  data: {
    method: string;
    searchedLocationId?: number | null;
    searchedPlace?: string | null;
    resultNote: string;
  },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/attempts`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function extendSearchDeadline(
  caseId: number,
  data: { searchDeadline: string; note?: string | null },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/extend`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function markEquipmentFound(
  caseId: number,
  data: {
    foundLocationId: number;
    foundCondition: string;
    foundNote?: string | null;
  },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/found`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function markEquipmentUtl(
  caseId: number,
  data: { note: string },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/utl`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function reopenMissingSearch(
  caseId: number,
  data: { searchDeadline: string; note?: string | null },
): Promise<MissingCase> {
  return request<MissingCase>(`/api/missing/cases/${caseId}/reopen`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function notifyMissingCase(
  caseId: number,
): Promise<MissingNotifyResult> {
  return request<MissingNotifyResult>(`/api/missing/cases/${caseId}/notify`, {
    method: 'POST',
  });
}

export function listDisposals(filters?: {
  state?: string;
  q?: string;
}): Promise<DisposalRecord[]> {
  const params = new URLSearchParams();
  if (filters?.state) params.set('state', filters.state);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<DisposalRecord[]>(
    `/api/missing/disposals${query ? `?${query}` : ''}`,
  );
}

export function requestDisposal(data: {
  equipmentId: number;
  reason: string;
  reasonNote: string;
}): Promise<DisposalRecord> {
  return request<DisposalRecord>('/api/missing/disposals', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function approveDisposal(
  disposalId: number,
  data: { note?: string | null },
): Promise<DisposalRecord> {
  return request<DisposalRecord>(
    `/api/missing/disposals/${disposalId}/approve`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function rejectDisposal(
  disposalId: number,
  data: { note: string },
): Promise<DisposalRecord> {
  return request<DisposalRecord>(
    `/api/missing/disposals/${disposalId}/reject`,
    { method: 'POST', body: JSON.stringify(data) },
  );
}

export function getMissingReport(): Promise<MissingReport> {
  return request<MissingReport>('/api/missing/report');
}

export function downloadMissingReportExcel(): Promise<void> {
  return downloadFile(
    '/api/missing/report.xlsx',
    { method: 'GET' },
    'missing-utl-report.xlsx',
  );
}

export function getEquipmentMissing(
  equipmentId: number,
): Promise<EquipmentMissing> {
  return request<EquipmentMissing>(`/api/missing/equipment/${equipmentId}`);
}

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

// ---- ورود و مدیریت کاربران ----

// پاسخ ورود شامل توکن JWT است؛ توکن جدا از AuthUser در sessionStorage
// ذخیره می‌شود و AuthUser بدون تغییر شکل برمی‌گردد.
interface LoginResponse extends AuthUser {
  token: string;
}

export async function login(username: string, password: string): Promise<AuthUser> {
  const data = await request<LoginResponse>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  });
  const { token, ...user } = data;
  if (token) {
    try {
      sessionStorage.setItem(TOKEN_KEY, token);
    } catch {
      // ذخیره‌سازی در دسترس نیست؛ ادامه می‌دهیم.
    }
  }
  return user;
}

// خروج: توکن جاری در سرور باطل می‌شود؛ خطا نادیده گرفته می‌شود چون نشست محلی
// در هر صورت پاک می‌شود.
export async function logout(): Promise<void> {
  try {
    await request<{ message: string }>('/api/auth/logout', { method: 'POST' });
  } catch {
    // نادیده می‌گیریم؛ خروج محلی انجام می‌شود.
  }
}

// تغییر رمز عبور کاربر جاری؛ newPassword باید حداقل ۶ کاراکتر باشد.
export function changePassword(
  oldPassword: string,
  newPassword: string,
): Promise<AuthUser> {
  return request<AuthUser>('/api/auth/change-password', {
    method: 'PATCH',
    body: JSON.stringify({ oldPassword, newPassword }),
  });
}

export function listUsers(): Promise<UserItem[]> {
  return request<UserItem[]>('/api/users');
}

export function listRoles(): Promise<RoleItem[]> {
  return request<RoleItem[]>('/api/users/roles');
}

export function createUser(data: CreateUserData): Promise<UserItem> {
  return request<UserItem>('/api/users', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function setUserActive(id: number, active: boolean): Promise<UserItem> {
  return request<UserItem>(`/api/users/${id}/active`, {
    method: 'PATCH',
    body: JSON.stringify({ active }),
  });
}

export function updateUser(id: number, data: UpdateUserData): Promise<UserItem> {
  return request<UserItem>(`/api/users/${id}`, {
    method: 'PATCH',
    body: JSON.stringify(data),
  });
}

// بازنشانی رمز عبور کاربر توسط مدیر؛ رمز قدیمی کاربر لازم نیست.
export function resetUserPassword(id: number, newPassword: string): Promise<UserItem> {
  return request<UserItem>(`/api/users/${id}/reset-password`, {
    method: 'POST',
    body: JSON.stringify({ newPassword }),
  });
}

export function deleteUser(id: number): Promise<void> {
  return request<void>(`/api/users/${id}`, { method: 'DELETE' });
}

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

export function getBugReport(id: number): Promise<BugReport> {
  return request<BugReport>(`/api/bug-reports/${id}`);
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

// ---- سرویس پایتون (ai-service): تحلیل و پیش‌بینی ----
// در توسعه از پراکسی Vite (/ai ← localhost:8000) و در داکر از پراکسی nginx
// (/ai ← ai-service:8000) می‌گذرد؛ اندپوینت‌های تحلیل عمومی‌اند (بدون توکن).
const AI_BASE: string = import.meta.env.VITE_AI_URL ?? '/ai';

async function requestAi<T>(path: string): Promise<T> {
  const response = await fetch(`${AI_BASE}${path}`, {
    headers: { 'Content-Type': 'application/json' },
  });
  if (!response.ok) {
    throw new Error(`خطای سرویس تحلیل (${response.status})`);
  }
  return (await response.json()) as T;
}

// ---- فرمان صوتی آفلاین: تبدیل صدا به متن با مدل محلی ai-service ----
// صدا در مرورگر ضبط و فایلش به سرویس پایتون روی همان سرور فرستاده می‌شود؛
// هنگام استفاده اینترنت لازم نیست. متن برگشتی فقط در کادر چت نوشته می‌شود.

export async function getVoiceStatus(): Promise<VoiceStatus> {
  const response = await fetch(`${AI_BASE}/api/assistant/voice-status`);
  if (!response.ok) {
    throw new Error(`خطای سرویس صدا (${response.status})`);
  }
  return (await response.json()) as VoiceStatus;
}

export async function transcribeAudio(
  audio: Blob,
  filename: string,
): Promise<TranscribeResponse> {
  const form = new FormData();
  form.append('file', audio, filename);
  const token = getStoredToken();
  const response = await fetch(`${AI_BASE}/api/assistant/transcribe`, {
    method: 'POST',
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    body: form,
  });
  if (response.status === 401) {
    handleUnauthorized();
  }
  if (!response.ok) {
    let message = `خطای تبدیل صدا (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string };
      if (body.message) message = body.message;
    } catch {
      // بدنه پاسخ JSON نیست؛ همان پیام پیش‌فرض می‌ماند.
    }
    throw new HttpError(message, response.status);
  }
  return (await response.json()) as TranscribeResponse;
}

export function getMtbfStats(): Promise<AiMtbfRow[]> {
  return requestAi<AiMtbfRow[]>('/stats/mtbf');
}

export function getParetoStats(): Promise<AiParetoRow[]> {
  return requestAi<AiParetoRow[]>('/stats/pareto');
}

export function getNextServicePrediction(
  equipmentId: number,
): Promise<AiPrediction> {
  return requestAi<AiPrediction>(`/predict/next-service/${equipmentId}`);
}

export function getEquipmentHistory(
  equipmentId: number,
): Promise<AiEquipmentHistory> {
  return requestAi<AiEquipmentHistory>(`/equipment/${equipmentId}/history`);
}

// یادآوری سررسید برنامه‌های نت (فقط مدیر سیستم)
export function getReminderSettings(): Promise<ReminderSettings> {
  return request<ReminderSettings>('/api/notifications/settings');
}

export function updateReminderSettings(
  data: ReminderSettingsUpdate,
): Promise<ReminderSettings> {
  return request<ReminderSettings>('/api/notifications/settings', {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function listNotificationLogs(
  limit = 50,
): Promise<NotificationLogItem[]> {
  return request<NotificationLogItem[]>(`/api/notifications/logs?limit=${limit}`);
}

export function sendReminderTest(): Promise<{ logs: NotificationLogItem[] }> {
  return request<{ logs: NotificationLogItem[] }>('/api/notifications/test', {
    method: 'POST',
  });
}

export function runRemindersNow(): Promise<ReminderRunResult> {
  return request<ReminderRunResult>('/api/notifications/run-now', {
    method: 'POST',
  });
}

export function getEmailSettings(): Promise<EmailSettings> {
  return request<EmailSettings>('/api/notifications/email-settings');
}

export function updateEmailSettings(
  data: EmailSettingsUpdate,
): Promise<EmailSettings> {
  return request<EmailSettings>('/api/notifications/email-settings', {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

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

// آماده‌سازی پایلوت (گام ۲۰): فقط مدیر سیستم
export function getRolesMatrix(): Promise<RolesMatrix> {
  return request<RolesMatrix>('/api/pilot/roles-matrix');
}

export function getUserChanges(): Promise<UserChangeItem[]> {
  return request<UserChangeItem[]>('/api/pilot/user-changes');
}

export function getPilotChecklist(): Promise<PilotChecklist> {
  return request<PilotChecklist>('/api/pilot/checklist');
}

export function updatePilotChecklistItem(
  key: string,
  done: boolean,
  note?: string,
): Promise<PilotChecklist> {
  return request<PilotChecklist>(`/api/pilot/checklist/${key}`, {
    method: 'PUT',
    body: JSON.stringify({ done, note: note ?? null }),
  });
}

export function getBackups(): Promise<BackupsView> {
  return request<BackupsView>('/api/pilot/backups');
}

export function createBackup(): Promise<BackupItem> {
  return request<BackupItem>('/api/pilot/backups', { method: 'POST' });
}

export function downloadBackup(name: string): Promise<void> {
  return downloadFile(
    `/api/pilot/backups/${name}/download`,
    { method: 'GET' },
    `${name}.zip`,
  );
}

export function restoreBackup(
  name: string,
  confirm: string,
): Promise<RestoreResult> {
  return request<RestoreResult>(`/api/pilot/backups/${name}/restore`, {
    method: 'POST',
    body: JSON.stringify({ confirm }),
  });
}
