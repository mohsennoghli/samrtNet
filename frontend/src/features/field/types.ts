// حالت میدانی/بیمارستان صحرایی: داده بسته اعزام و رویدادهای آفلاین.
// قالب فایل اکسل بسته و نتیجه یکی است: شیت‌های فارسی برای انسان و
// شیت _field_data با JSON دقیق برای برنامه (نسخه قالب ۱).

export interface FieldDevice {
  code: string;
  name: string;
  category: string;
  manufacturer: string;
  model: string;
  serialNo: string;
  udi: string;
  location: string;
  responsible: string;
  status: string;
  warrantyEnd: string;
  pmDue: string;
  calibrationDue: string;
  qrText: string;
}

export interface FieldOpenWorkOrder {
  woNo: string;
  equipmentCode: string;
  type: string;
  priority: string;
  status: string;
  openedAt: string;
}

export interface FieldPart {
  code: string;
  name: string;
  unit: string;
  stock: number;
  equipmentCodes: string[];
}

export interface FieldChecklistStep {
  stepId: number;
  order: number;
  title: string;
  resultType: string;
  unit: string;
  min: string;
  max: string;
  photoRequired: boolean;
}

export interface FieldChecklist {
  equipmentCode: string;
  templateId: number;
  templateName: string;
  steps: FieldChecklistStep[];
}

export interface FieldHistoryItem {
  equipmentCode: string;
  at: string;
  kind: string;
  summary: string;
}

export interface FieldPackage {
  kind: 'FIELD_PACKAGE';
  version: number;
  packageCode: string;
  title: string;
  originHospital: string;
  createdAt: string;
  createdByName: string;
  devices: FieldDevice[];
  openWorkOrders: FieldOpenWorkOrder[];
  parts: FieldPart[];
  checklists: FieldChecklist[];
  history: FieldHistoryItem[];
}

export type FieldEventType =
  | 'FAILURE'
  | 'WORK_ORDER_DONE'
  | 'PM_DONE'
  | 'CALIBRATION'
  | 'TRANSFER'
  | 'STATUS'
  | 'NOTE';

export interface FieldEvent {
  uid: string;
  type: FieldEventType;
  equipmentCode: string;
  at: string;
  summary: string;
  severity?: string;
  description?: string;
  woNo?: string;
  laborHours?: number;
  downtimeHours?: number;
  resultNotes?: string;
  parts?: { partCode: string; qty: number }[];
  templateId?: number;
  checklistResults?: { stepId: number; title: string; result: string; value: string }[];
  nextPmDue?: string;
  calibrationResult?: string;
  measuredValue?: string;
  nextCalibrationDue?: string;
  toLocation?: string;
  receiverName?: string;
  finalStatus?: string;
  note?: string;
  photoName?: string;
  photoDataUrl?: string;
}

/** وضعیت ذخیره‌شده روی تبلت/پی‌سی: بسته + رویدادهای ثبت‌شده آفلاین. */
export interface FieldState {
  pkg: FieldPackage;
  operatorName: string;
  events: FieldEvent[];
  savedAt: string;
}

export interface FieldPackageSummary {
  packageCode: string;
  title: string;
  originHospital: string;
  status: string;
  deviceCount: number;
  createdAt: string;
  returnedAt: string;
}

export interface FieldPreviewRow {
  row: number;
  uid: string;
  type: string;
  typeLabel: string;
  equipmentCode: string;
  summary: string;
  status: 'OK' | 'CONFLICT' | 'ERROR';
  messages: string[];
}

export interface FieldReturnPreview {
  packageCode: string;
  title: string;
  originHospital: string;
  packageFound: boolean;
  alreadyImported: boolean;
  rows: FieldPreviewRow[];
  okCount: number;
  conflictCount: number;
  errorCount: number;
}

export interface FieldReturnCommitResult {
  packageCode: string;
  appliedCount: number;
  skippedCount: number;
  messages: string[];
}

export const FIELD_EVENT_LABELS: Record<FieldEventType, string> = {
  FAILURE: 'ثبت خرابی/درخواست تعمیر',
  WORK_ORDER_DONE: 'اتمام دستور کار',
  PM_DONE: 'سرویس دوره‌ای و چک‌لیست PM',
  CALIBRATION: 'کالیبراسیون',
  TRANSFER: 'جابه‌جایی/تحویل دستگاه',
  STATUS: 'وضعیت نهایی دستگاه',
  NOTE: 'یادداشت و عکس',
};

export const FIELD_STATUS_LABELS: Record<string, string> = {
  ACTIVE: 'فعال',
  IN_REPAIR: 'در حال تعمیر',
  STOPPED: 'متوقف',
  RESERVED: 'رزرو',
  MISSING: 'پیدا نشد',
  UNABLE_TO_LOCATE: 'UTL',
  SCRAPPED: 'اسقاط',
};
