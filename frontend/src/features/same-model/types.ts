// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// اقدام گروهی روی دستگاه‌های هم‌مدل (گام ۱۳)
export interface SameModelGroupKey {
  manufacturerId?: number | null;
  model: string;
  categoryId?: number | null;
}

export interface SameModelGroupSummary {
  manufacturerId?: number | null;
  manufacturerName?: string | null;
  model: string;
  categoryId?: number | null;
  categoryName?: string | null;
  equipmentCount: number;
  locationNames: string[];
  statusCounts: { status: string; statusLabel: string; count: number }[];
  pmOverdue: number;
  pmDueSoon: number;
  pmWithoutPlan: number;
  openPmWorkOrders: number;
  recentFailures90d: number;
  totalFailures: number;
  partsCostTotal: number;
  lastFailureAt?: string | null;
}

export interface SameModelMember {
  equipmentId: number;
  code: string;
  name: string;
  serialNo?: string | null;
  status: string;
  statusLabel: string;
  locationName?: string | null;
  responsibleUserId?: number | null;
  responsibleName?: string | null;
  pmPlanId?: number | null;
  pmIntervalDays?: number | null;
  pmNextDueDate?: string | null;
  pmDaysLeft?: number | null;
  pmState: string;
  pmStateLabel: string;
  openPmWorkOrderNo?: string | null;
  failures12m: number;
  lastFailureAt?: string | null;
  partsCost: number;
}

export interface SameModelRecentFailure {
  workOrderId: number;
  woNo: string;
  equipmentCode: string;
  equipmentName: string;
  failureModeName?: string | null;
  failureCauseName?: string | null;
  status: string;
  openedAt: string;
  partsCost: number;
}

export interface SameModelAction {
  id: number;
  actionType: string;
  actionTypeLabel: string;
  manufacturerId?: number | null;
  manufacturerName?: string | null;
  model: string;
  categoryId?: number | null;
  categoryName?: string | null;
  title?: string | null;
  message?: string | null;
  summary?: string | null;
  equipmentCodes?: string | null;
  inAppCount: number;
  noticeCount: number;
  actorName?: string | null;
  createdAt: string;
}

export interface SameModelNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  message?: string | null;
  createdAt: string;
}

export interface SameModelGroupDetail {
  summary: SameModelGroupSummary;
  members: SameModelMember[];
  recentFailures: SameModelRecentFailure[];
  actions: SameModelAction[];
  noticeLogs: SameModelNoticeLog[];
  defaultAlertTitle: string;
  defaultAlertMessage: string;
}

export interface EquipmentSameModelGroup {
  hasGroup: boolean;
  summary?: SameModelGroupSummary | null;
  peers: SameModelMember[];
}

export interface SameModelPreviewRow {
  equipmentId: number;
  code: string;
  name: string;
  status: string;
  statusLabel: string;
  locationName?: string | null;
  action: string;
  actionLabel: string;
  reason: string;
}

export interface SameModelPreview {
  summary: SameModelGroupSummary;
  rows: SameModelPreviewRow[];
  willApply: number;
  willSkip: number;
}

export interface SameModelRecipient {
  userId: number;
  fullName: string;
  roleName?: string | null;
  hasMobile: boolean;
  hasEmail: boolean;
  equipmentCodes: string[];
}

export interface SameModelAlertPreview {
  summary: SameModelGroupSummary;
  rows: SameModelPreviewRow[];
  recipients: SameModelRecipient[];
  willApply: number;
  willSkip: number;
}

export interface SameModelActionResult {
  action: SameModelAction;
  rows: SameModelPreviewRow[];
  applied: number;
  skipped: number;
  createdWorkOrderNos: string[];
}

export interface SameModelAlertResult {
  action: SameModelAction;
  rows: SameModelPreviewRow[];
  inAppCount: number;
  noticeLogs: SameModelNoticeLog[];
}

export interface SameModelReport {
  groupCount: number;
  multiGroupCount: number;
  equipmentInGroups: number;
  pmOverdue: number;
  pmDueSoon: number;
  pmWithoutPlan: number;
  recentFailures90d: number;
  partsCostTotal: number;
  groups: SameModelGroupSummary[];
  recentActions: SameModelAction[];
}

export interface SameModelOptions {
  technicians: { id: number; fullName: string; roleName?: string | null }[];
}
