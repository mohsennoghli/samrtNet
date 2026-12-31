// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// سابقه تأیید/رد تحویل دستور کار توسط بخش درخواست‌کننده (گام ۶)
export interface WorkOrderAcceptance {
  id: number;
  decision: 'APPROVED' | 'REJECTED';
  decidedById: number;
  decidedByName: string;
  signerName: string;
  reason?: string | null;
  signatureImage?: string | null;
  decidedAt: string;
}

export interface WorkOrder {
  id: number;
  woNo: string;
  equipmentId: number;
  equipmentName: string;
  requestId?: number;
  requesterId?: number;
  requesterName?: string;
  type: string;
  assignedToId?: number;
  assignedToName?: string;
  supervisorId?: number;
  supervisorName?: string;
  failureModeId?: number;
  failureCauseId?: number;
  priority: string;
  status: string;
  downtimeHours?: number;
  laborHours?: number;
  openedAt: string;
  closedAt?: string;
  completedAt?: string;
  delayReason?: string;
  completionNotes?: string;
  acceptances?: WorkOrderAcceptance[];
}

// همگام‌سازی آفلاین دستور کار (گام ۵) — مطابق DTOهای بک‌اند
export interface WorkOrderSyncOperation {
  clientOpId: string;
  workOrderId: number;
  action: 'START' | 'COMPLETE' | 'STATUS';
  baseStatus?: string;
  targetStatus?: string;
  occurredAt?: string;
  laborHours?: number;
  completedAt?: string;
  delayReason?: string;
  completionNotes?: string;
}

export interface WorkOrderSyncResult {
  clientOpId: string;
  workOrderId: number;
  outcome: 'APPLIED' | 'ALREADY_APPLIED' | 'CONFLICT' | 'REJECTED';
  message: string;
  serverStatus?: string | null;
  workOrder?: WorkOrder | null;
}

export interface RepairRequest {
  id: number;
  requestNo: string;
  equipmentId: number;
  equipmentName: string;
  requesterId: number;
  requesterName: string;
  supervisorId?: number;
  systemId?: number;
  modeId?: number;
  causeId?: number;
  severity: string;
  description: string;
  status: string;
  rejectionReason?: string;
  createdAt: string;
}

export interface RepairRequestCreateData {
  equipmentId: number;
  requesterId: number;
  supervisorId?: number;
  systemId?: number;
  modeId?: number;
  causeId?: number;
  severity: string;
  description: string;
}

export interface FailureCause {
  id: number;
  code: string;
  name: string;
}

export interface FailureMode {
  id: number;
  code: string;
  name: string;
  causes: FailureCause[];
}

export interface FailureSystem {
  id: number;
  code: string;
  name: string;
  modes: FailureMode[];
}
