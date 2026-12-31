// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  ContractDetail,
  ContractNotifyResult,
  ContractOptions,
  ContractReport,
  ContractSaveData,
  ContractSummary,
  EquipmentContracts,
  WarrantyNotifyResult,
  WarrantyUpdateData,
} from '@/features/contracts/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
// ---- قرارداد سرویس و گارانتی (گام ۱۰) ----

export function listContracts(filters?: {
  status?: string;
  expiry?: string;
  q?: string;
}): Promise<ContractSummary[]> {
  const params = new URLSearchParams();
  if (filters?.status) params.set('status', filters.status);
  if (filters?.expiry) params.set('expiry', filters.expiry);
  if (filters?.q) params.set('q', filters.q);
  const query = params.toString();
  return request<ContractSummary[]>(`/api/contracts${query ? `?${query}` : ''}`);
}

export function getContractOptions(): Promise<ContractOptions> {
  return request<ContractOptions>('/api/contracts/options');
}

export function getContract(contractId: number): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}`);
}

export function createContract(data: ContractSaveData): Promise<ContractDetail> {
  return request<ContractDetail>('/api/contracts', {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function updateContract(
  contractId: number,
  data: ContractSaveData,
): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function renewContract(
  contractId: number,
  data: ContractSaveData,
): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}/renew`, {
    method: 'POST',
    body: JSON.stringify(data),
  });
}

export function terminateContract(
  contractId: number,
  reason: string,
): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}/terminate`, {
    method: 'POST',
    body: JSON.stringify({ reason }),
  });
}

export function reactivateContract(
  contractId: number,
): Promise<ContractDetail> {
  return request<ContractDetail>(`/api/contracts/${contractId}/reactivate`, {
    method: 'POST',
  });
}

export function updateContractInstallment(
  contractId: number,
  installmentId: number,
  data: { paid: boolean; paidDate?: string | null; note?: string | null },
): Promise<ContractDetail> {
  return request<ContractDetail>(
    `/api/contracts/${contractId}/installments/${installmentId}`,
    { method: 'PUT', body: JSON.stringify(data) },
  );
}

export function notifyContractExpiry(
  contractId: number,
): Promise<ContractNotifyResult> {
  return request<ContractNotifyResult>(`/api/contracts/${contractId}/notify`, {
    method: 'POST',
  });
}

export function getContractReport(): Promise<ContractReport> {
  return request<ContractReport>('/api/contracts/report');
}

export function downloadContractReportExcel(): Promise<void> {
  return downloadFile(
    '/api/contracts/report.xlsx',
    { method: 'GET' },
    'contract-warranty-report.xlsx',
  );
}

export function getEquipmentContracts(
  equipmentId: number,
): Promise<EquipmentContracts> {
  return request<EquipmentContracts>(`/api/contracts/equipment/${equipmentId}`);
}

export function updateEquipmentWarranty(
  equipmentId: number,
  data: WarrantyUpdateData,
): Promise<EquipmentContracts> {
  return request<EquipmentContracts>(`/api/contracts/warranty/${equipmentId}`, {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function notifyWarrantyExpiry(
  equipmentId: number,
): Promise<WarrantyNotifyResult> {
  return request<WarrantyNotifyResult>(
    `/api/contracts/warranty/${equipmentId}/notify`,
    { method: 'POST' },
  );
}
