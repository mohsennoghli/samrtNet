// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

import type { PmPlan } from '@/features/pm/types.ts';
import type { DeviceRiskClass } from '@/features/risk/types.ts';
import type { WorkOrder } from '@/features/work-orders/types.ts';
// وضعیت تجهیز
export type EquipmentStatus =
  | 'ACTIVE'
  | 'IN_REPAIR'
  | 'STOPPED'
  | 'RESERVED'
  | 'MISSING'
  | 'UNABLE_TO_LOCATE'
  | 'SCRAPPED';

// نتیجه کالیبراسیون: سبز = قبول، زرد = مشروط، قرمز = رد
export type CalibrationResult = 'GREEN' | 'YELLOW' | 'RED';

export interface EquipmentDocument {
  id: number;
  docType: string;
  filePath: string;
  expiryDate?: string;
}

// عکس و سند پیوست دستگاه یا دستور کار (گام ۴)
export type AttachmentOwnerType =
  | 'EQUIPMENT'
  | 'WORK_ORDER'
  | 'PM_TEMPLATE_STEP'
  | 'PM_EXECUTION_STEP';

export type AttachmentDocType =
  | 'EQUIPMENT_PHOTO'
  | 'WORK_PHOTO'
  | 'BEFORE_PHOTO'
  | 'AFTER_PHOTO'
  | 'MANUAL'
  | 'WARRANTY'
  | 'INVOICE'
  | 'MINUTES'
  | 'CERTIFICATE'
  | 'SERVICE_REPORT'
  | 'CONTRACT'
  | 'PM_GUIDE_PHOTO'
  | 'PM_RESULT_PHOTO'
  | 'OTHER';

export interface AttachmentItem {
  id: number;
  ownerType: AttachmentOwnerType;
  ownerId: number;
  docType: AttachmentDocType;
  description?: string | null;
  originalName: string;
  contentType: string;
  sizeBytes: number;
  image: boolean;
  expiryDate?: string | null;
  uploadedByName?: string | null;
  uploadedAt: string;
  canDelete: boolean;
}

export interface AttachmentListing {
  items: AttachmentItem[];
  canUpload: boolean;
  canDelete: boolean;
  maxSizeBytes: number;
  allowedExtensions: string[];
}

export interface StatusHistory {
  id: number;
  status: EquipmentStatus;
  changedAt: string;
  note?: string;
}

export interface Calibration {
  id: number;
  performedAt: string;
  nextDueDate?: string;
  result: CalibrationResult;
  measuredValue?: string;
  tolerance?: string;
}

export interface Equipment {
  id: number;
  code: string;
  name: string;
  categoryId: number;
  categoryName?: string | null;
  manufacturerId?: number | null;
  manufacturerName?: string | null;
  model?: string | null;
  serialNo?: string | null;
  udi?: string | null;
  locationId?: number | null;
  locationName?: string | null;
  responsibleUserId?: number | null;
  responsibleUserName?: string | null;
  status: EquipmentStatus;
  purchaseDate?: string | null;
  warrantyEnd?: string | null;
  // خلاصه کلاس خطر و AEM جاری (گام ۸) برای کارت و فهرست دستگاه‌ها
  deviceRiskClass?: DeviceRiskClass | null;
  aemScore?: number | null;
  riskClass?: string | null;
  suggestedPmIntervalDays?: number | null;
  // خلاصه فراخوان‌های باز (گام ۹) برای هشدار روی کارت دستگاه
  openRecallCount?: number;
  openRecallPendingCount?: number;
  openRecallSeverity?: string | null;
  // گارانتی و پوشش جاری (گام ۱۰) برای نشان روی کارت دستگاه
  warrantyStart?: string | null;
  warrantyProvider?: string | null;
  coverageType?: string | null;
  coverageState?: string | null;
  coverageStateLabel?: string | null;
  coverageEnd?: string | null;
  coverageDaysLeft?: number | null;
  coverageVendor?: string | null;
  // دستگاه جایگزین و جابه‌جایی (گام ۱۱) برای نشان روی کارت
  loaner?: boolean;
  loanerState?: string | null;
  loanerStateLabel?: string | null;
  loanerForEquipmentCode?: string | null;
  loanerDepartmentName?: string | null;
  loanerExpectedReturnDate?: string | null;
  loanerOverdue?: boolean;
  hasLoanerCode?: string | null;
  hasLoanerName?: string | null;
  hasLoanerOverdue?: boolean;
  // پیدا نشد و UTL و اسقاط (گام ۱۲) برای نشان روی کارت
  missingCaseId?: number | null;
  missingState?: string | null;
  missingStateLabel?: string | null;
  searchDeadline?: string | null;
  searchOverdue?: boolean;
  daysMissing?: number | null;
  pendingDisposal?: boolean;
  documents?: EquipmentDocument[];
  statusHistory?: StatusHistory[];
  workOrders?: WorkOrder[];
  calibrations?: Calibration[];
  pmPlans?: PmPlan[];
}

// داده فرم ثبت/ویرایش دستگاه — دقیقاً فیلدهای DTO بک‌اند.
// در ثبت، کد خالی یعنی کد خودکار یکتا ساخته شود.
export interface EquipmentFormData {
  code?: string;
  name: string;
  categoryId: number;
  manufacturerId?: number | null;
  model?: string | null;
  serialNo?: string | null;
  udi?: string | null;
  locationId?: number | null;
  responsibleUserId?: number | null;
  status?: EquipmentStatus;
  purchaseDate?: string | null;
  warrantyEnd?: string | null;
}

// ایمپورت دسته‌ای دستگاه‌ها از اکسل — پیش‌نمایش ردیف‌ها قبل از ثبت
export interface EquipmentImportPreviewRow {
  rowNumber: number;
  valid: boolean;
  errors: string[];
  // مقدارهای خوانده‌شده از فایل: code, name, category, manufacturer, model,
  // serialNo, udi, location, responsible, status, purchaseDate, warrantyEnd
  values: Record<string, string>;
}

export interface EquipmentImportPreview {
  fileName: string;
  totalRows: number;
  validCount: number;
  errorCount: number;
  warnings: string[];
  rows: EquipmentImportPreviewRow[];
}

// گزارش نتیجه ثبت ایمپورت: چند ثبت شد، چند رد شد و چرا
export interface EquipmentImportResult {
  createdCount: number;
  errorCount: number;
  notSelectedCount: number;
  created: { rowNumber: number; id: number; code: string; name: string }[];
  skipped: { rowNumber: number; name: string; errors: string[] }[];
}

// گزینه‌های انتخابی فرم دستگاه — پاسخ GET /api/equipment/form-options
export interface EquipmentFormOptions {
  categories: { id: number; code: string; name: string; parentId?: number | null }[];
  manufacturers: { id: number; name: string; country?: string | null }[];
  locations: { id: number; name: string; parentId?: number | null; type?: string | null }[];
  responsibleUsers: { id: number; fullName: string; roleName?: string | null }[];
}
