// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// ---- کلاس خطر و AEM دستگاه‌ها (گام ۸) ----

// کلاس خطر خود دستگاه پزشکی: I کم‌خطرترین تا III پرخطرترین
export type DeviceRiskClass = 'CLASS_I' | 'CLASS_IIA' | 'CLASS_IIB' | 'CLASS_III';

export interface RiskAssessment {
  id: number;
  deviceRiskClass?: DeviceRiskClass | null;
  deviceRiskClassLabel?: string | null;
  functionScore?: number | null;
  physicalRiskScore?: number | null;
  maintenanceNeedScore?: number | null;
  failureHistoryScore?: number | null;
  aemScore?: number | null;
  riskClass: string;
  aemDecision: string;
  suggestedPmIntervalDays?: number | null;
  intervalExplanationFa?: string | null;
  note?: string | null;
  assessedByName?: string | null;
  assessedAt: string;
}

export interface RiskRow {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  categoryName?: string | null;
  locationName?: string | null;
  responsibleUserName?: string | null;
  status: string;
  assessed: boolean;
  highRisk: boolean;
  assessment?: RiskAssessment | null;
  pmPlanId?: number | null;
  currentPmIntervalDays?: number | null;
  nextPmDueDate?: string | null;
  pmOverdue: boolean;
  pmOverdueDays?: number | null;
}

export interface EquipmentRisk {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  canEdit: boolean;
  repairWorkOrdersLast12Months: number;
  suggestedFailureHistoryScore: number;
  current: RiskRow;
  history: RiskAssessment[];
}

export interface RiskAssessmentInput {
  deviceRiskClass: DeviceRiskClass;
  functionScore: number;
  physicalRiskScore: number;
  maintenanceNeedScore: number;
  failureHistoryScore: number;
  note?: string | null;
}

export interface ApplyPmIntervalResult {
  equipmentId: number;
  pmPlanId: number;
  created: boolean;
  previousIntervalDays?: number | null;
  appliedIntervalDays: number;
  nextDueDate?: string | null;
  messageFa: string;
}

export interface RiskReport {
  equipmentTotal: number;
  assessedTotal: number;
  unassessedTotal: number;
  averageAemScore?: number | null;
  deviceClassCounts: Record<string, number>;
  riskClassCounts: Record<string, number>;
  aemDecisionCounts: Record<string, number>;
  highRiskDevices: RiskRow[];
  overduePmHighRiskDevices: RiskRow[];
  unassessedDevices: RiskRow[];
}
