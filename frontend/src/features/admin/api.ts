// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  AppSettings,
  BackupItem,
  BackupsView,
  CreateUserData,
  EmailSettings,
  EmailSettingsUpdate,
  NotificationLogItem,
  PilotChecklist,
  ReminderRunResult,
  ReminderSettings,
  ReminderSettingsUpdate,
  RestoreResult,
  RoleItem,
  RolesMatrix,
  UpdateUserData,
  UserChangeItem,
  UserItem,
} from '@/features/admin/types.ts';
import { downloadFile, request } from '@/shared/api/client.ts';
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

export function updateUser(id: number, data: UpdateUserData): Promise<UserItem> {
  return request<UserItem>(`/api/users/${id}`, {
    method: 'PATCH',
    body: JSON.stringify(data),
  });
}

// بازنشانی رمز عبور کاربر توسط مدیر؛ رمز قدیمی کاربر لازم نیست.
export function resetUserPassword(id: number, newPassword: string): Promise<UserItem> {
  return request<UserItem>(`/api/users/${id}/reset-password`, {
    method: 'POST',
    body: JSON.stringify({ newPassword }),
  });
}

export function deleteUser(id: number): Promise<void> {
  return request<void>(`/api/users/${id}`, { method: 'DELETE' });
}

// یادآوری سررسید برنامه‌های نت (فقط مدیر سیستم)
export function getReminderSettings(): Promise<ReminderSettings> {
  return request<ReminderSettings>('/api/notifications/settings');
}

export function updateReminderSettings(
  data: ReminderSettingsUpdate,
): Promise<ReminderSettings> {
  return request<ReminderSettings>('/api/notifications/settings', {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

export function listNotificationLogs(
  limit = 50,
): Promise<NotificationLogItem[]> {
  return request<NotificationLogItem[]>(`/api/notifications/logs?limit=${limit}`);
}

export function sendReminderTest(): Promise<{ logs: NotificationLogItem[] }> {
  return request<{ logs: NotificationLogItem[] }>('/api/notifications/test', {
    method: 'POST',
  });
}

export function runRemindersNow(): Promise<ReminderRunResult> {
  return request<ReminderRunResult>('/api/notifications/run-now', {
    method: 'POST',
  });
}

export function getEmailSettings(): Promise<EmailSettings> {
  return request<EmailSettings>('/api/notifications/email-settings');
}

export function updateEmailSettings(
  data: EmailSettingsUpdate,
): Promise<EmailSettings> {
  return request<EmailSettings>('/api/notifications/email-settings', {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}

// آماده‌سازی پایلوت (گام ۲۰): فقط مدیر سیستم
export function getRolesMatrix(): Promise<RolesMatrix> {
  return request<RolesMatrix>('/api/pilot/roles-matrix');
}

export function getUserChanges(): Promise<UserChangeItem[]> {
  return request<UserChangeItem[]>('/api/pilot/user-changes');
}

export function getPilotChecklist(): Promise<PilotChecklist> {
  return request<PilotChecklist>('/api/pilot/checklist');
}

export function updatePilotChecklistItem(
  key: string,
  done: boolean,
  note?: string,
): Promise<PilotChecklist> {
  return request<PilotChecklist>(`/api/pilot/checklist/${key}`, {
    method: 'PUT',
    body: JSON.stringify({ done, note: note ?? null }),
  });
}

export function getBackups(): Promise<BackupsView> {
  return request<BackupsView>('/api/pilot/backups');
}

export function createBackup(): Promise<BackupItem> {
  return request<BackupItem>('/api/pilot/backups', { method: 'POST' });
}

export function downloadBackup(name: string): Promise<void> {
  return downloadFile(
    `/api/pilot/backups/${name}/download`,
    { method: 'GET' },
    `${name}.zip`,
  );
}

export function restoreBackup(
  name: string,
  confirm: string,
): Promise<RestoreResult> {
  return request<RestoreResult>(`/api/pilot/backups/${name}/restore`, {
    method: 'POST',
    body: JSON.stringify({ confirm }),
  });
}

export function getAppSettings(): Promise<AppSettings> {
  return request<AppSettings>('/api/app-settings');
}

export function updateAppSettings(data: AppSettings): Promise<AppSettings> {
  return request<AppSettings>('/api/app-settings', {
    method: 'PUT',
    body: JSON.stringify(data),
  });
}
