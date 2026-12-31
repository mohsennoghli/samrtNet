// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// ---- فراخوان (Recall) دستگاه و قطعه (گام ۹) ----

export type RecallSourceType = 'MANUFACTURER' | 'MINISTRY' | 'INTERNAL';
export type RecallSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type RecallActionStatus =
  | 'IDENTIFIED'
  | 'OUT_OF_SERVICE'
  | 'CORRECTED'
  | 'RETURNED_TO_SERVICE';

export interface RecallCriteria {
  manufacturerId?: number | null;
  model?: string | null;
  serialNos?: string | null;
  serialFrom?: string | null;
  serialTo?: string | null;
  partId?: number | null;
  affectedPartName?: string | null;
  equipmentIds?: number[];
}

export interface RecallCreateData {
  referenceNo: string;
  sourceType: RecallSourceType;
  source?: string | null;
  title: string;
  description?: string | null;
  severity: RecallSeverity;
  requiredAction: string;
  issuedDate?: string | null;
  deadline: string;
  criteria: RecallCriteria;
}

export interface RecallUpdateData {
  referenceNo: string;
  sourceType: RecallSourceType;
  source?: string | null;
  title: string;
  description?: string | null;
  severity: RecallSeverity;
  requiredAction: string;
  issuedDate?: string | null;
  deadline: string;
}

export interface RecallMatchItem {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  locationName?: string | null;
  responsibleUserName?: string | null;
  equipmentStatus: string;
  matchReason: string;
}

export interface RecallPreview {
  matches: RecallMatchItem[];
  summary: string;
}

export interface RecallHistoryItem {
  id: number;
  actionStatus: RecallActionStatus;
  actionStatusLabel: string;
  changedByName?: string | null;
  changedAt: string;
  note?: string | null;
}

export interface RecallEquipmentItem {
  id: number;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  locationName?: string | null;
  equipmentStatus: string;
  actionStatus: RecallActionStatus;
  actionStatusLabel: string;
  responsibleUserId?: number | null;
  responsibleUserName?: string | null;
  matchReason?: string | null;
  identifiedAt: string;
  statusChangedAt: string;
  statusChangedByName?: string | null;
  note?: string | null;
  workOrderId?: number | null;
  history: RecallHistoryItem[];
}

export interface RecallNoticeSummary {
  inAppCount: number;
  emailSmsLogCount: number;
  logStatusCounts: Record<string, number>;
  summary: string;
}

export interface RecallSummary {
  id: number;
  referenceNo: string;
  sourceType: RecallSourceType;
  sourceTypeLabel: string;
  source?: string | null;
  manufacturerId?: number | null;
  manufacturerName?: string | null;
  model?: string | null;
  serialNos?: string | null;
  serialFrom?: string | null;
  serialTo?: string | null;
  partId?: number | null;
  partName?: string | null;
  affectedPartName?: string | null;
  title: string;
  description?: string | null;
  severity: RecallSeverity;
  severityLabel: string;
  requiredAction?: string | null;
  issuedAt: string;
  deadline?: string | null;
  status: 'OPEN' | 'CLOSED';
  statusLabel: string;
  overdue: boolean;
  daysLeft?: number | null;
  equipmentCount: number;
  identifiedCount: number;
  outOfServiceCount: number;
  correctedCount: number;
  returnedCount: number;
  pendingCount: number;
  createdByName?: string | null;
  createdAt: string;
  closedByName?: string | null;
  closedAt?: string | null;
  closeNote?: string | null;
}

export interface RecallNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  errorMessage?: string | null;
  createdAt: string;
}

export interface RecallDetail {
  recall: RecallSummary;
  equipment: RecallEquipmentItem[];
  noticeLogs: RecallNoticeLog[];
  canManage: boolean;
}

export interface RecallCreateResult {
  detail: RecallDetail;
  notice: RecallNoticeSummary;
}

export interface RecallReport {
  totalRecalls: number;
  openRecalls: number;
  closedRecalls: number;
  overdueOpenRecalls: number;
  dueWithin7Days: number;
  pendingEquipment: number;
  outOfServiceEquipment: number;
  openBySeverity: Record<string, number>;
  openBySource: Record<string, number>;
  equipmentByActionStatus: Record<string, number>;
  openList: RecallSummary[];
  overdueList: RecallSummary[];
}

export interface RecallOptions {
  manufacturers: { id: number; name: string; country?: string | null }[];
  parts: { id: number; code: string; name: string; currentStock: number }[];
  users: { id: number; fullName: string; roleName?: string | null }[];
  equipment: {
    id: number;
    code: string;
    name: string;
    model?: string | null;
    serialNo?: string | null;
    status: string;
  }[];
}

export interface EquipmentRecallItem {
  recallId: number;
  itemId: number;
  referenceNo: string;
  title: string;
  severity: RecallSeverity;
  severityLabel: string;
  sourceTypeLabel: string;
  deadline?: string | null;
  overdue: boolean;
  recallStatus: 'OPEN' | 'CLOSED';
  actionStatus: RecallActionStatus;
  actionStatusLabel: string;
  requiredAction?: string | null;
  responsibleUserName?: string | null;
  statusChangedAt: string;
}

export interface EquipmentRecalls {
  equipmentId: number;
  openCount: number;
  openPendingCount: number;
  highestOpenSeverity?: string | null;
  items: EquipmentRecallItem[];
}
