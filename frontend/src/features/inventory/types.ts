// تایپ‌های مطابق قرارداد API بک‌اند؛ نام فیلدها دقیقاً با DTOهای بک‌اند هم‌خوان است.

// ---- انبار قطعات کامل (گام ۱۴) ----

export interface InventoryOptions {
  users: { id: number; fullName: string; roleName?: string | null }[];
  equipment: {
    id: number;
    code: string;
    name: string;
    locationName?: string | null;
  }[];
  categories: string[];
  units: string[];
}

export interface PartSummary {
  id: number;
  code: string;
  name: string;
  category?: string | null;
  compatibleManufacturer?: string | null;
  compatibleModel?: string | null;
  unit: string;
  storageLocation?: string | null;
  purchasePrice?: number | null;
  averagePrice?: number | null;
  minStock: number;
  currentStock: number;
  stockValue: number;
  stockState: string;
  stockStateLabel: string;
  supplierName?: string | null;
  warehouseResponsibleId?: number | null;
  warehouseResponsibleName?: string | null;
  description?: string | null;
  equipmentCount: number;
  equipmentCodes: string[];
  openOrderQty: number;
  lastMovementAt?: string | null;
}

export interface PartEquipmentLink {
  equipmentId: number;
  code: string;
  name: string;
  locationName?: string | null;
  note?: string | null;
}

export interface InventoryMovement {
  id: number;
  type: string;
  typeLabel: string;
  qty: number;
  unitPrice?: number | null;
  balanceAfter?: number | null;
  reason?: string | null;
  workOrderId?: number | null;
  workOrderNo?: string | null;
  orderNo?: string | null;
  createdByName?: string | null;
  createdAt: string;
}

export interface PartConsumption {
  id: number;
  workOrderId: number;
  workOrderNo: string;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  locationName?: string | null;
  partId: number;
  partCode: string;
  partName: string;
  unit: string;
  qty: number;
  returnedQty: number;
  netQty: number;
  unitPrice?: number | null;
  netCost: number;
  note?: string | null;
  createdByName?: string | null;
  createdAt?: string | null;
}

export interface InventoryNoticeLog {
  id: number;
  triggerKey: string;
  recipientName?: string | null;
  destination?: string | null;
  channel: string;
  status: string;
  message?: string | null;
  createdAt: string;
}

export interface PartOrder {
  id: number;
  orderNo: string;
  partId: number;
  partCode: string;
  partName: string;
  unit: string;
  supplierName: string;
  supplierContact?: string | null;
  orderedQty: number;
  receivedQty: number;
  remainingQty: number;
  unitPrice?: number | null;
  totalAmount: number;
  expectedDate?: string | null;
  status: string;
  statusLabel: string;
  overdue: boolean;
  note?: string | null;
  createdByName?: string | null;
  createdAt: string;
}

export interface PartDetail {
  part: PartSummary;
  equipment: PartEquipmentLink[];
  movements: InventoryMovement[];
  orders: PartOrder[];
  consumptions: PartConsumption[];
  noticeLogs: InventoryNoticeLog[];
}

export interface PartAlertResult {
  partId: number;
  partCode: string;
  inAppCount: number;
  logs: InventoryNoticeLog[];
  message: string;
}

export interface WorkOrderParts {
  workOrderId: number;
  workOrderNo: string;
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  status: string;
  items: PartConsumption[];
  totalCost: number;
}

export interface EquipmentParts {
  equipmentId: number;
  equipmentCode: string;
  equipmentName: string;
  relatedParts: PartSummary[];
  consumptions: PartConsumption[];
  totalCost: number;
}

export interface InventoryReport {
  from: string;
  to: string;
  partCount: number;
  lowCount: number;
  outCount: number;
  stockValue: number;
  openOrderCount: number;
  openOrderQty: number;
  openOrderAmount: number;
  periodConsumedQty: number;
  periodReturnedQty: number;
  periodNetQty: number;
  periodNetCost: number;
  periodPurchaseAmount: number;
  valueByCategory: {
    category: string;
    partCount: number;
    stockValue: number;
  }[];
  consumption: {
    partId: number;
    partCode: string;
    partName: string;
    unit: string;
    consumedQty: number;
    returnedQty: number;
    netQty: number;
    netCost: number;
  }[];
  topConsumed: InventoryReport['consumption'];
  costByEquipment: {
    equipmentId: number;
    equipmentCode: string;
    equipmentName: string;
    locationName?: string | null;
    consumptionCount: number;
    netQty: number;
    netCost: number;
  }[];
  costByLocation: {
    locationName: string;
    consumptionCount: number;
    netQty: number;
    netCost: number;
  }[];
  lowStock: PartSummary[];
  openOrders: PartOrder[];
}
