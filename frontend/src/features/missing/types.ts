// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// ---- «دستگاه پیدا نشد» و UTL با گردش کار پیدا شدن/اسقاط (گام ۱۲) ----

export interface MissingCase {
  id: number;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  categoryName?: string | null;
  equipmentStatus: string;
  state: string;
  stateLabel: string;
  previousStatus?: string | null;
  lastKnownLocationId?: number | null;
  lastKnownLocationName?: string | null;
  lastSeenDate?: string | null;
  reportedById?: number | null;
  reportedByName?: string | null;
  reportedAt: string;
  description?: string | null;
  searchResponsibleId?: number | null;
  searchResponsibleName?: string | null;
  searchDeadline: string;
  daysLeft?: number | null;
  overdue: boolean;
  daysMissing: number;
  attemptCount: number;
  foundAt?: string | null;
  foundByName?: string | null;
  foundLocationName?: string | null;
  foundCondition?: string | null;
  foundConditionLabel?: string | null;
  foundNote?: string | null;
  utlAt?: string | null;
  utlApprovedByName?: string | null;
  utlNote?: string | null;
  responsibleUserName?: string | null;
}

export interface SearchAttempt {
  id: number;
  caseId: number;
  attemptedByName?: string | null;
  attemptedAt: string;
  method: string;
  methodLabel: string;
  searchedLocationName?: string | null;
  searchedPlace?: string | null;
  resultNote?: string | null;
}

export interface MissingHistoryItem {
  id: number;
  eventType: string;
  eventLabel: string;
  actorName?: string | null;
  note?: string | null;
  createdAt: string;
}

export interface MissingNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  message?: string | null;
  createdAt?: string | null;
}

export interface MissingCaseDetail {
  missingCase: MissingCase;
  attempts: SearchAttempt[];
  history: MissingHistoryItem[];
  noticeLogs: MissingNoticeLog[];
}

export interface DisposalRecord {
  id: number;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  missingCaseId?: number | null;
  state: string;
  stateLabel: string;
  reason: string;
  reasonLabel: string;
  reasonNote?: string | null;
  requestedById?: number | null;
  requestedByName?: string | null;
  requestedAt: string;
  decidedByName?: string | null;
  decidedAt?: string | null;
  decisionNote?: string | null;
}

export interface MissingReport {
  searching: number;
  overdueSearches: number;
  dueInOneDay: number;
  utl: number;
  found: number;
  scrappedFromMissing: number;
  pendingDisposals: number;
  approvedDisposals: number;
  rejectedDisposals: number;
  totalCases: number;
  alertList: MissingCase[];
  openList: MissingCase[];
}

export interface MissingNotifyResult {
  missingCase: MissingCase;
  notice: {
    inAppCreated: number;
    logsCreated: number;
    logs: MissingNoticeLog[];
  };
}

export interface EquipmentMissing {
  equipmentId: number;
  equipmentStatus: string;
  openCase?: MissingCase | null;
  cases: MissingCase[];
  disposals: DisposalRecord[];
}

export interface MissingOptions {
  equipment: {
    id: number;
    code: string;
    name: string;
    model?: string | null;
    serialNo?: string | null;
    status: string;
    locationName?: string | null;
    responsibleUserName?: string | null;
  }[];
  locations: {
    id: number;
    name: string;
    parentId?: number | null;
    type: string;
  }[];
  users: { id: number; fullName: string; roleName?: string | null }[];
}
