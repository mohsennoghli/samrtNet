// نوع‌های جست‌وجوی سراسری بالای صفحه (ظاهر کاربرپسند ۲).
import type { StatusTone } from '@/shared/lib/status.ts';

export type SearchHitType =
  | 'EQUIPMENT'
  | 'WORK_ORDER'
  | 'REPAIR_REQUEST'
  | 'PART';

// همان پنج لحن یکدست وضعیت‌ها در کل برنامه (ظاهر کاربرپسند ۴).
export type SearchStatusTone = StatusTone;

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
