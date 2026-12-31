// تایپ و سرویس اعلان‌های داخل برنامه (زنگوله بالای صفحه).

// اعلان داخل برنامه (زنگوله بالای صفحه)
export interface UserNotification {
  id: number;
  title: string;
  message?: string | null;
  workOrderId?: number | null;
  recallId?: number | null;
  serviceContractId?: number | null;
  equipmentId?: number | null;
  loanerAssignmentId?: number | null;
  missingCaseId?: number | null;
  groupActionId?: number | null;
  partId?: number | null;
  read: boolean;
  createdAt: string;
}
