// تایپ و سرویس اعلان‌های داخل برنامه (زنگوله بالای صفحه).

import { request } from '@/shared/api/client.ts';
import type { UserNotification } from '@/shared/types/notifications.ts';
// ---- اعلان‌های داخل برنامه (زنگوله بالای صفحه) ----

export function listMyNotifications(): Promise<{
  items: UserNotification[];
  unreadCount: number;
}> {
  return request('/api/my-notifications');
}

export function markNotificationRead(id: number): Promise<UserNotification> {
  return request<UserNotification>(`/api/my-notifications/${id}/read`, {
    method: 'POST',
  });
}
