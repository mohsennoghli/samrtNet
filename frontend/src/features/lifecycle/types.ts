// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// ---- تعمیر در برابر تعویض و بازسازی (گام ۱۵) ----

export type LifecycleDecisionType =
  | 'CONTINUE_REPAIR'
  | 'OVERHAUL'
  | 'REPLACE'
  | 'SCRAP';

export interface LifecycleOptions {
  locations: { id: number; name: string }[];
  recommendations: { value: LifecycleDecisionType; label: string }[];
  riskClasses: string[];
}

export interface LifecycleStats {
  equipmentTotal: number;
  continueRepair: number;
  overhaul: number;
  replace: number;
  scrap: number;
  candidates: number;
  accumulatedCostTotal: number;
  last12CostTotal: number;
  replacementBudget: number;
  decisionsTotal: number;
  withoutPurchasePrice: number;
  withoutReplacementCost: number;
  withoutExpectedLife: number;
}

export interface LifecycleDecisionItem {
  id: number;
  decision: LifecycleDecisionType;
  decisionLabel: string;
  suggestedDecision?: LifecycleDecisionType | null;
  suggestedDecisionLabel?: string | null;
  reason: string;
  decidedByName?: string | null;
  decidedAt: string;
}

export interface LifecycleRow {
  equipmentId: number;
  code: string;
  name: string;
  manufacturerName?: string | null;
  model?: string | null;
  locationId?: number | null;
  locationName?: string | null;
  status: string;
  statusLabel: string;
  purchaseDate?: string | null;
  purchasePrice?: number | null;
  expectedLifeYears?: number | null;
  replacementCost?: number | null;
  ageYears?: number | null;
  remainingLifeYears?: number | null;
  partsCost: number;
  laborCost: number;
  contractCost: number;
  accumulatedCost: number;
  last12Cost: number;
  last12PartsCost: number;
  last12LaborCost: number;
  last12ContractCost: number;
  ratioPurchasePct?: number | null;
  ratioReplacementPct?: number | null;
  last12RatioPct?: number | null;
  failuresTotal: number;
  failures12: number;
  failuresPrev12: number;
  trendLabel: string;
  downtimeHours: number;
  downtime12Hours: number;
  riskClass?: string | null;
  riskClassLabel?: string | null;
  aemScore?: number | null;
  warrantyActive: boolean;
  warrantyEnd?: string | null;
  activeContract: boolean;
  lowStockParts: string[];
  sameModelCount: number;
  recommendation: LifecycleDecisionType;
  recommendationLabel: string;
  priorityScore: number;
  reasons: string[];
  explanation: string;
  latestDecision?: LifecycleDecisionItem | null;
}

export interface LifecycleDetail {
  row: LifecycleRow;
  contractShares: {
    contractNo: string;
    title?: string | null;
    vendorName?: string | null;
    status: string;
    statusLabel: string;
    startDate?: string | null;
    endDate?: string | null;
    shareAmount: number;
    last12ShareAmount: number;
  }[];
  repairCosts: {
    woNo: string;
    statusLabel?: string | null;
    openedAt: string;
    laborCost?: number | null;
    partsCost: number;
    downtimeHours?: number | null;
  }[];
  decisions: LifecycleDecisionItem[];
}

export interface LifecycleReport {
  stats: LifecycleStats;
  rows: LifecycleRow[];
}
