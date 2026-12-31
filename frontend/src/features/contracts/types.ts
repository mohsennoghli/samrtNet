// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// ---- قرارداد سرویس و گارانتی (گام ۱۰) ----

export type ServiceLevel = 'BASIC' | 'STANDARD' | 'PREMIUM' | 'FULL';
export type ContractStatus = 'ACTIVE' | 'TERMINATED' | 'RENEWED';

export interface ContractEquipmentInput {
  equipmentId: number;
  allocatedAmount?: number | null;
}

export interface ContractSaveData {
  contractNo: string;
  title?: string | null;
  vendorName: string;
  vendorContactName?: string | null;
  vendorPhone?: string | null;
  vendorEmail?: string | null;
  startDate: string;
  endDate: string;
  amount: number;
  serviceLevel?: string | null;
  responseTimeHours?: number | null;
  coversParts?: boolean;
  coversLabor?: boolean;
  coversLoaner?: boolean;
  coversPm?: boolean;
  installmentCount?: number | null;
  notes?: string | null;
  equipment: ContractEquipmentInput[];
}

export interface ContractSummary {
  id: number;
  contractNo: string;
  title?: string | null;
  vendorName: string;
  vendorContactName?: string | null;
  vendorPhone?: string | null;
  vendorEmail?: string | null;
  startDate: string;
  endDate: string;
  amount: number;
  annualCost: number;
  serviceLevel: ServiceLevel;
  serviceLevelLabel: string;
  responseTimeHours?: number | null;
  coversParts: boolean;
  coversLabor: boolean;
  coversLoaner: boolean;
  coversPm: boolean;
  installmentCount: number;
  paidInstallments: number;
  unpaidInstallments: number;
  overdueInstallments: number;
  paidAmount: number;
  unpaidAmount: number;
  status: ContractStatus;
  statusLabel: string;
  expiryState: string;
  expiryStateLabel: string;
  daysLeft: number;
  equipmentCount: number;
  equipmentCodes: string[];
  previousContractId?: number | null;
  previousContractNo?: string | null;
  nextContractId?: number | null;
  nextContractNo?: string | null;
  notes?: string | null;
  createdByName?: string | null;
  createdAt: string;
  terminatedByName?: string | null;
  terminatedAt?: string | null;
  terminationReason?: string | null;
}

export interface ContractEquipmentItem {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  serialNo?: string | null;
  locationName?: string | null;
  responsibleUserName?: string | null;
  coverFrom?: string | null;
  coverTo?: string | null;
  allocatedAmount?: number | null;
  shareAmount: number;
  annualShare: number;
}

export interface ContractInstallment {
  id: number;
  installmentNo: number;
  dueDate: string;
  amount: number;
  paid: boolean;
  paidDate?: string | null;
  overdue: boolean;
  note?: string | null;
}

export interface ContractHistoryItem {
  id: number;
  action: string;
  actionLabel: string;
  relatedContractId?: number | null;
  relatedContractNo?: string | null;
  changedByName?: string | null;
  changedAt: string;
  note?: string | null;
}

export interface ContractNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  errorMessage?: string | null;
  createdAt: string;
}

export interface ContractDetail {
  contract: ContractSummary;
  equipment: ContractEquipmentItem[];
  installments: ContractInstallment[];
  history: ContractHistoryItem[];
  noticeLogs: ContractNoticeLog[];
  canManage: boolean;
}

export interface ContractNoticeSummary {
  inAppCount: number;
  emailSmsLogCount: number;
  logStatusCounts: Record<string, number>;
  summary: string;
}

export interface ContractNotifyResult {
  detail: ContractDetail;
  notice: ContractNoticeSummary;
}

export interface WarrantyItem {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  model?: string | null;
  locationName?: string | null;
  responsibleUserName?: string | null;
  warrantyStart?: string | null;
  warrantyEnd?: string | null;
  provider?: string | null;
  terms?: string | null;
  daysLeft?: number | null;
  state: string;
  stateLabel: string;
}

export interface EquipmentContractItem {
  contractId: number;
  contractNo: string;
  title?: string | null;
  vendorName: string;
  startDate: string;
  endDate: string;
  amount: number;
  shareAmount: number;
  annualShare: number;
  serviceLevelLabel: string;
  responseTimeHours?: number | null;
  coversParts: boolean;
  coversLabor: boolean;
  coversLoaner: boolean;
  coversPm: boolean;
  status: ContractStatus;
  statusLabel: string;
  expiryState: string;
  expiryStateLabel: string;
  daysLeft: number;
  previousContractNo?: string | null;
}

export interface EquipmentContracts {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  coverageType: string;
  coverageState: string;
  coverageStateLabel: string;
  coverageEnd?: string | null;
  daysLeft?: number | null;
  coverageVendor?: string | null;
  currentAnnualCost: number;
  totalContractCost: number;
  warranty: WarrantyItem;
  contracts: EquipmentContractItem[];
  warrantyNoticeLogs: ContractNoticeLog[];
  canManage: boolean;
}

export interface WarrantyNotifyResult {
  equipment: EquipmentContracts;
  notice: ContractNoticeSummary;
}

export interface WarrantyUpdateData {
  warrantyStart?: string | null;
  warrantyEnd?: string | null;
  warrantyProvider?: string | null;
  warrantyTerms?: string | null;
}

export interface ContractYearCost {
  year: number;
  amount: number;
  contractCount: number;
}

export interface ContractReport {
  totalContracts: number;
  activeContracts: number;
  terminatedContracts: number;
  renewedContracts: number;
  expiringIn90: number;
  expiringIn30: number;
  expiringIn7: number;
  expiredContracts: number;
  upcomingContracts: number;
  totalActiveAmount: number;
  annualCostActive: number;
  unpaidInstallments: number;
  overdueInstallments: number;
  unpaidAmount: number;
  warrantiesTotal: number;
  warrantiesActive: number;
  warrantiesExpiringIn90: number;
  warrantiesExpired: number;
  annualCostByVendor: Record<string, number>;
  annualCosts: ContractYearCost[];
  expiringList: ContractSummary[];
  expiredList: ContractSummary[];
  warrantyExpiringList: WarrantyItem[];
}

export interface ContractOptions {
  equipment: {
    id: number;
    code: string;
    name: string;
    model?: string | null;
    serialNo?: string | null;
    status: string;
    locationName?: string | null;
  }[];
}
