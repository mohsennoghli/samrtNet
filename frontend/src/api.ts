// لایه ارتباط با API بک‌اند
// آدرس پایه از متغیر محیطی VITE_API_URL خوانده می‌شود؛
// اگر تنظیم نشده باشد، پیش‌فرض http://localhost:8080 است.
// داخل داکر، فرانت‌اند از مسیر /api (پراکسی nginx) استفاده می‌کند.

import type {
  AuthUser,
  CreateUserData,
  DashboardStats,
  Equipment,
  EquipmentCreateData,
  FailureSystem,
  PmPlanItem,
  RepairRequest,
  RepairRequestCreateData,
  RoleItem,
  UserItem,
  WorkOrder,
} from './types.ts';

const API_BASE: string =
  import.meta.env.VITE_API_URL ?? 'http://localhost:8080';

// خطای HTTP با پیام خوانا؛ پیام خطای سرور (در صورت وجود) به کاربر نمایش داده می‌شود.
async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const response = await fetch(`${API_BASE}${path}`, {
    headers: { 'Content-Type': 'application/json', ...(options?.headers ?? {}) },
    ...options,
  });

  if (!response.ok) {
    let message = `خطای سرور (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string; error?: string };
      if (body.message) message = body.message;
      else if (body.error) message = body.error;
    } catch {
      // بدنه پاسخ JSON نیست؛ همان پیام پیش‌فرض می‌ماند.
    }
    throw new Error(message);
  }

  // پاسخ 204 (بدون بدنه) را هم تحمل می‌کنیم.
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

// ---- تجهیزات ----

export function searchEquipment(q: string): Promise<Equipment[]> {
  return request<Equipment[]>(`/api/equipment/search?q=${encodeURIComponent(q)}`);
}

export function getEquipment(id: number): Promise<Equipment> {
  return request<Equipment>(`/api/equipment/${id}`);
}

// پرونده کامل تجهیز: بک‌اند آن را به‌صورت تودرتو برمی‌گرداند
// ({ equipment, documents, statusHistory, ... }) و اینجا به شکل تختِ Equipment تبدیل می‌شود.
interface CompleteRecordResponse {
  equipment: Equipment;
  documents: Equipment['documents'];
  statusHistory: Equipment['statusHistory'];
  workOrders: Equipment['workOrders'];
  calibrations: Equipment['calibrations'];
  pmPlans: Equipment['pmPlans'];
}

export async function getCompleteRecord(id: number): Promise<Equipment> {
  const data = await request<CompleteRecordResponse>(`/api/equipment/${id}/complete-record`);
  return {
    ...data.equipment,
    documents: data.documents,
    statusHistory: data.statusHistory,
    workOrders: data.workOrders,
    calibrations: data.calibrations,
    pmPlans: data.pmPlans,
  };
}

export function listEquipment(): Promise<Equipment[]> {
  return request<Equipment[]>('/api/equipment');
}

export function createEquipment(data: EquipmentCreateData): Promise<Equipment> {
  return request<Equipment>('/api/equipment', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

// ---- درخواست‌های تعمیرات ----

export function listRepairRequests(): Promise<RepairRequest[]> {
  return request<RepairRequest[]>('/api/repair-requests');
}

export function createRepairRequest(data: RepairRequestCreateData): Promise<RepairRequest> {
  return request<RepairRequest>('/api/repair-requests', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function convertRepairRequest(id: number): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/repair-requests/${id}/convert`, {
    method: 'POST',
  });
}

// ---- دستورهای کار ----

export function listWorkOrders(): Promise<WorkOrder[]> {
  return request<WorkOrder[]>('/api/work-orders');
}

export function updateWorkOrderStatus(id: number, status: string): Promise<WorkOrder> {
  return request<WorkOrder>(`/api/work-orders/${id}/status`, {
    method: 'PATCH',
    body: JSON.stringify({ status }),
  });
}

// ---- کاتالوگ خرابی‌ها (اطلاعات پایه) ----

export function listFailureCatalog(): Promise<FailureSystem[]> {
  return request<FailureSystem[]>('/api/failure-catalog/systems');
}

// ---- برنامه‌های سرویس دوره‌ای (PM) ----

export function listPmPlans(): Promise<PmPlanItem[]> {
  return request<PmPlanItem[]>('/api/pm-plans');
}

// ---- داشبورد ----

export function getDashboardStats(): Promise<DashboardStats> {
  return request<DashboardStats>('/api/dashboard/stats');
}

// ---- ورود و مدیریت کاربران ----

export function login(mobile: string, password: string): Promise<AuthUser> {
  return request<AuthUser>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify({ mobile, password }),
  });
}

export function listUsers(): Promise<UserItem[]> {
  return request<UserItem[]>('/api/users');
}

export function listRoles(): Promise<RoleItem[]> {
  return request<RoleItem[]>('/api/users/roles');
}

export function createUser(data: CreateUserData): Promise<UserItem> {
  return request<UserItem>('/api/users', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function setUserActive(id: number, active: boolean): Promise<UserItem> {
  return request<UserItem>(`/api/users/${id}/active`, {
    method: 'PATCH',
    body: JSON.stringify({ active }),
  });
}
