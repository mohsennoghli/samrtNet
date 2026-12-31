// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// ---- پیش‌بینی خرابی روی داده واقعی (گام ۱۹) ----

export type FailureRiskLevel = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';

export interface PredictionOptions {
  locations: { id: number; name: string }[];
  categories: { id: number; name: string }[];
}

export interface PredictionFactor {
  key: string;
  label: string;
  points: number;
  max: number;
  detail: string;
}

export interface PredictionAction {
  code: string;
  label: string;
  detail: string;
  route: string;
}

export interface PredictionRow {
  equipmentId: number;
  code: string;
  name: string;
  manufacturerName?: string | null;
  model?: string | null;
  locationId?: number | null;
  locationName?: string | null;
  categoryId?: number | null;
  categoryName?: string | null;
  status: string;
  statusLabel: string;
  responsibleName?: string | null;
  score: number;
  level: FailureRiskLevel;
  levelLabel: string;
  ageYears?: number | null;
  expectedLifeYears?: number | null;
  remainingLifeYears?: number | null;
  failuresTotal: number;
  failures12: number;
  failuresPrev12: number;
  failures90: number;
  trendLabel: string;
  mtbfDays?: number | null;
  lastFailureDate?: string | null;
  daysSinceLastFailure?: number | null;
  lastPmDate?: string | null;
  daysSinceLastPm?: number | null;
  nextPmDue?: string | null;
  pmOverdueDays?: number | null;
  hasActivePmPlan: boolean;
  deviceRiskClass?: string | null;
  deviceRiskClassLabel?: string | null;
  aemScore?: number | null;
  cost12: number;
  costRatio12Pct?: number | null;
  sameModelCount: number;
  sameModelFailures90: number;
  repeatCauseCount12: number;
  lowStockParts: string[];
  dataQuality: string;
  dataQualityLabel: string;
  factors: PredictionFactor[];
  reasons: string[];
  actions: PredictionAction[];
}

export interface PredictionStats {
  equipmentTotal: number;
  low: number;
  medium: number;
  high: number;
  critical: number;
  highOrCritical: number;
  frequentFailures: number;
  pmOverdue: number;
  openAlerts: number;
  averageScore: number;
  failures12Total: number;
  withoutFailureHistory: number;
}

export interface PredictionSettings {
  criticalThreshold: number;
  highThreshold: number;
  mediumThreshold: number;
  alertsEnabled: boolean;
  sameModelFailureThreshold: number;
  sameModelWindowDays: number;
  alertCooldownDays: number;
}

export interface PredictionReport {
  stats: PredictionStats;
  rows: PredictionRow[];
  trend: { label: string; failures: number; cost: number }[];
  pareto: {
    cause: string;
    failures: number;
    sharePct: number;
    cumulativePct: number;
  }[];
  engine: string;
  engineLabel: string;
  methodNote: string;
  settings: PredictionSettings;
}

export interface PredictionAlertItem {
  id: number;
  alertType: string;
  alertTypeLabel: string;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  sourceEquipmentId?: number | null;
  sourceEquipmentCode?: string | null;
  sourceEquipmentName?: string | null;
  level: FailureRiskLevel;
  levelLabel: string;
  score: number;
  title: string;
  message: string;
  status: string;
  statusLabel: string;
  createdAt: string;
  acknowledgedByName?: string | null;
  acknowledgedAt?: string | null;
  logs: {
    recipientName?: string | null;
    channel?: string | null;
    status?: string | null;
    destination?: string | null;
    createdAt: string;
  }[];
}

export interface PredictionDetail {
  row: PredictionRow;
  alerts: PredictionAlertItem[];
  recentFailures: {
    woNo: string;
    openedAt: string;
    status?: string | null;
    causeName?: string | null;
  }[];
  engine: string;
  engineLabel: string;
  methodNote: string;
}

export interface PredictionScanResult {
  alertsCreated: number;
  notificationsCreated: number;
  noticesSent: number;
  skippedCooldown: number;
  message: string;
}
