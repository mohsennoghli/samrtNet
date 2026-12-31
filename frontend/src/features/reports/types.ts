// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// آمار داشبورد — پاسخ GET /api/dashboard/stats
export interface DashboardStats {
  equipmentTotal: number;
  openWorkOrders: number;
  overduePmPlans: number;
  calibrationsDueSoon: number;
  newRepairRequests: number;
  // هشدار پیدا‌نشده و UTL داشبورد (گام ۱۲)
  missingSearching: number;
  missingOverdueSearches: number;
  utlEquipment: number;
  pendingDisposals: number;
}

// گزارش اعتباربخشی — پاسخ GET /api/reports/accreditation
// نگاشت‌ها string->number هستند؛ کلیدها همان مقادیری‌اند که بک‌اند می‌فرستد.
export interface AccreditationReport {
  equipmentTotal: number;
  equipmentByStatus: Record<string, number>;
  riskClassCounts: Record<string, number>;
  deviceRiskClassCounts: Record<string, number>;
  aemDecisionCounts: Record<string, number>;
  calibrationResults: Record<string, number>;
  pmTotal: number;
  pmOverdue: number;
  pmDueIn30Days: number;
  openRecalls: number;
  contractsExpiringIn90Days: number;
  openWorkOrdersByStatus: Record<string, number>;
}

// بسته اسناد اعتباربخشی (گام ۱۷) — پاسخ GET /api/reports/accreditation/pack
export interface AccreditationSettings {
  hospitalName: string;
  unitName: string;
  canEdit: boolean;
}

export interface AccreditationOption {
  id: number;
  name: string;
  equipmentCount: number;
}

export interface AccreditationOptions {
  locations: AccreditationOption[];
  categories: AccreditationOption[];
  settings: AccreditationSettings;
}

export interface AccreditationIndicator {
  key: string;
  label: string;
  value: string;
  definition: string;
  alert: boolean;
}

export type AccreditationChecklistStatus = 'COMPLETE' | 'INCOMPLETE' | 'OVERDUE';

export interface AccreditationChecklistItem {
  key: string;
  title: string;
  status: AccreditationChecklistStatus;
  total: number;
  okCount: number;
  issueCount: number;
  overdueCount: number;
  detail: string;
  fixRoute: string;
  fixLabel: string;
  samples: string[];
}

export interface AccreditationAttachment {
  id: number;
  equipmentId?: number | null;
  equipmentCode: string;
  equipmentName: string;
  ownerLabel: string;
  docType: string;
  docTypeLabel: string;
  originalName: string;
  description?: string | null;
  sizeBytes: number;
  expiryDate?: string | null;
  expired: boolean;
  uploadedAt?: string | null;
  uploadedByName?: string | null;
}

export interface AccreditationPack {
  generatedAt: string;
  generatedJalali: string;
  from: string;
  to: string;
  fromJalali: string;
  toJalali: string;
  locationName?: string | null;
  categoryName?: string | null;
  settings: AccreditationSettings;
  readinessPct: number;
  indicators: AccreditationIndicator[];
  checklist: AccreditationChecklistItem[];
  attachments: AccreditationAttachment[];
  notes: string[];
}

// ---- داشبورد مدیر (گام ۱۶) ----
export interface ManagerDashboardOption {
  id: number;
  name: string;
  equipmentCount: number;
}

export interface ManagerDashboardOptions {
  locations: ManagerDashboardOption[];
  categories: ManagerDashboardOption[];
}

export interface ManagerKpis {
  equipmentTotal: number;
  activeEquipment: number;
  inRepairEquipment: number;
  outOfServiceEquipment: number;
  scrappedEquipment: number;
  openWorkOrders: number;
  overdueWorkOrders: number;
  pendingRepairRequests: number;
  pmCompleted: number;
  pmOnTime: number;
  pmOnTimePct?: number | null;
  overduePmPlans: number;
  avgResponseHours?: number | null;
  responseSamples: number;
  avgCompletionHours?: number | null;
  completionSamples: number;
  failures: number;
  downtimeHours: number;
  uptimePct?: number | null;
  partsCost: number;
  laborCost: number;
  contractCost: number;
  totalCost: number;
}

export interface ParetoRow {
  key: string;
  label: string;
  count: number;
  pct: number;
  cumulativePct: number;
  downtimeHours: number;
  workOrderCost: number;
}

export interface ReliabilityRow {
  key: string;
  label: string;
  equipmentCount: number;
  failures: number;
  downtimeHours: number;
  mtbfHours?: number | null;
  mttrHours?: number | null;
  mttrSamples: number;
  uptimePct?: number | null;
  sufficientData: boolean;
}

export interface DashboardCostRow {
  key: string;
  label: string;
  equipmentCount: number;
  failures: number;
  partsCost: number;
  laborCost: number;
  contractCost: number;
  totalCost: number;
  sharePct: number;
}

export interface DashboardTrendRow {
  label: string;
  from: string;
  to: string;
  failures: number;
  pmCompleted: number;
  downtimeHours: number;
  partsCost: number;
  laborCost: number;
  contractCost: number;
  totalCost: number;
}

export interface FailureWorkOrderRow {
  id: number;
  woNo: string;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  locationName: string;
  categoryName: string;
  causeKey: string;
  causeLabel: string;
  modeKey: string;
  modeLabel: string;
  systemKey: string;
  systemLabel: string;
  status?: string | null;
  openedAt?: string | null;
  completedAt?: string | null;
  downtimeHours?: number | null;
  workOrderCost: number;
}

export interface ManagerDashboard {
  from: string;
  to: string;
  periodDays: number;
  kpis: ManagerKpis;
  paretoByCause: ParetoRow[];
  paretoByMode: ParetoRow[];
  paretoBySystem: ParetoRow[];
  reliabilityOverall: ReliabilityRow;
  reliabilityByCategory: ReliabilityRow[];
  reliabilityByLocation: ReliabilityRow[];
  topFailureDevices: ReliabilityRow[];
  costByLocation: DashboardCostRow[];
  costByCategory: DashboardCostRow[];
  trend: DashboardTrendRow[];
  failureWorkOrders: FailureWorkOrderRow[];
  notes: string[];
}
