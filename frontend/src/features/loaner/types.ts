// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// ---- دستگاه جایگزین (Loaner) و جابه‌جایی بین بخش‌ها (گام ۱۱) ----

export interface LoanerPoolItem {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  categoryName?: string | null;
  status: string;
  state: string;
  stateLabel: string;
  currentLocationName?: string | null;
  homeLocationName?: string | null;
  responsibleUserName?: string | null;
  openAssignmentId?: number | null;
  loanerForEquipmentCode?: string | null;
  loanerForEquipmentName?: string | null;
  departmentName?: string | null;
  receiverName?: string | null;
  assignedAt?: string | null;
  expectedReturnDate?: string | null;
  daysLeft?: number | null;
  overdue: boolean;
  totalAssignments: number;
}

export interface LoanerAssignment {
  id: number;
  brokenEquipmentId: number;
  brokenEquipmentCode: string;
  brokenEquipmentName: string;
  loanerEquipmentId: number;
  loanerEquipmentCode: string;
  loanerEquipmentName: string;
  workOrderId?: number | null;
  workOrderNo?: string | null;
  departmentLocationId?: number | null;
  departmentName?: string | null;
  assignedAt: string;
  expectedReturnDate?: string | null;
  daysLeft?: number | null;
  overdue: boolean;
  state: string;
  stateLabel: string;
  deliveredByName?: string | null;
  receiverUserId?: number | null;
  receiverName?: string | null;
  receiverSignature?: string | null;
  handoverNote?: string | null;
  returnedAt?: string | null;
  returnedByName?: string | null;
  returnReceiverName?: string | null;
  returnSignature?: string | null;
  returnCondition?: string | null;
  returnConditionLabel?: string | null;
  returnNote?: string | null;
  durationDays?: number | null;
}

export interface EquipmentTransfer {
  id: number;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  fromLocationId?: number | null;
  fromLocationName?: string | null;
  toLocationId: number;
  toLocationName: string;
  reason: string;
  reasonLabel: string;
  reasonNote?: string | null;
  responsibleUserId?: number | null;
  responsibleUserName?: string | null;
  receiverName?: string | null;
  loanerAssignmentId?: number | null;
  transferredAt: string;
}

export interface LoanerReport {
  poolTotal: number;
  available: number;
  inUse: number;
  outOfService: number;
  openAssignments: number;
  overdueAssignments: number;
  dueInOneDay: number;
  returnedAssignments: number;
  damagedReturns: number;
  transfersTotal: number;
  overdueList: LoanerAssignment[];
  openList: LoanerAssignment[];
}

export interface LoanerNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  message?: string | null;
  createdAt?: string | null;
}

export interface LoanerAssignmentDetail {
  assignment: LoanerAssignment;
  noticeLogs: LoanerNoticeLog[];
}

export interface LoanerNotifyResult {
  assignment: LoanerAssignment;
  notice: {
    inAppCreated: number;
    logsCreated: number;
    logs: LoanerNoticeLog[];
  };
}

export interface EquipmentLoaner {
  equipmentId: number;
  loaner: boolean;
  state?: string | null;
  stateLabel?: string | null;
  homeLocationName?: string | null;
  currentLocationName?: string | null;
  openAsLoaner?: LoanerAssignment | null;
  openAsBroken?: LoanerAssignment | null;
  asLoanerHistory: LoanerAssignment[];
  asBrokenHistory: LoanerAssignment[];
  transfers: EquipmentTransfer[];
}

export interface LoanerOptions {
  equipment: {
    id: number;
    code: string;
    name: string;
    model?: string | null;
    serialNo?: string | null;
    status: string;
    locationName?: string | null;
    loaner: boolean;
    loanerState?: string | null;
  }[];
  locations: {
    id: number;
    name: string;
    parentId?: number | null;
    type: string;
  }[];
  users: { id: number; fullName: string; roleName?: string | null }[];
  workOrders: {
    id: number;
    woNo: string;
    equipmentId: number;
    equipmentCode: string;
    equipmentName: string;
    status: string;
  }[];
}
