// نوع‌های جست‌وجوی سراسری بالای صفحه (ظاهر کاربرپسند ۲).

export type SearchHitType =
  | 'EQUIPMENT'
  | 'WORK_ORDER'
  | 'REPAIR_REQUEST'
  | 'PART';

export type SearchStatusTone =
  | 'success'
  | 'warning'
  | 'danger'
  | 'info'
  | 'muted';

export interface SearchHit {
  type: SearchHitType;
  id: number;
  code: string;
  title: string;
  subtitle: string;
  status: string;
  statusLabel: string;
  statusTone: SearchStatusTone;
}

export interface GlobalSearchResult {
  query: string;
  equipment: SearchHit[];
  workOrders: SearchHit[];
  repairRequests: SearchHit[];
  parts: SearchHit[];
  total: number;
}
