// تایپ‌های مطابق قرارداد API بک‌اند (مایلستون ۱)

// وضعیت تجهیز
export type EquipmentStatus =
  | 'ACTIVE'
  | 'IN_REPAIR'
  | 'STOPPED'
  | 'RESERVED'
  | 'SCRAPPED';

// نتیجه کالیبراسیون: سبز = قبول، زرد = مشروط، قرمز = رد
export type CalibrationResult = 'GREEN' | 'YELLOW' | 'RED';

export interface EquipmentDocument {
  id: number;
  docType: string;
  filePath: string;
  expiryDate?: string;
}

export interface StatusHistory {
  id: number;
  status: EquipmentStatus;
  changedAt: string;
  note?: string;
}

export interface WorkOrder {
  id: number;
  woNo: string;
  equipmentId: number;
  equipmentCode?: string;
  requestId?: number;
  type: string;
  assignedTo?: string;
  priority: string;
  status: string;
  downtimeHours?: number;
  laborHours?: number;
  openedAt: string;
  closedAt?: string;
}

export interface Calibration {
  id: number;
  performedAt: string;
  nextDueDate?: string;
  result: CalibrationResult;
  measuredValue?: string;
  tolerance?: string;
}

export interface PmPlan {
  id: number;
  intervalType: string;
  intervalValue?: number;
  nextDueDate?: string;
  nextDueMeter?: number;
  isActive: boolean;
}

export interface Equipment {
  id: number;
  code: string;
  name: string;
  categoryId: number;
  categoryName?: string;
  manufacturerId: number;
  manufacturerName?: string;
  model: string;
  serialNo: string;
  udi?: string;
  locationId: number;
  locationName?: string;
  responsibleUserId?: number;
  status: EquipmentStatus;
  purchaseDate?: string;
  warrantyEnd?: string;
  documents?: EquipmentDocument[];
  statusHistory?: StatusHistory[];
  workOrders?: WorkOrder[];
  calibrations?: Calibration[];
  pmPlans?: PmPlan[];
}

// داده‌ای که برای ثبت تجهیز جدید فرستاده می‌شود (بدون id و بدون لیست‌های پرونده)
export type EquipmentCreateData = Omit<
  Equipment,
  'id' | 'documents' | 'statusHistory' | 'workOrders' | 'calibrations' | 'pmPlans'
>;

export interface RepairRequest {
  id: number;
  requestNo: string;
  equipmentId: number;
  equipmentCode?: string;
  severity: string;
  description: string;
  status: string;
  createdAt: string;
}

export type RepairRequestCreateData = Omit<RepairRequest, 'id' | 'requestNo' | 'createdAt'>;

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
