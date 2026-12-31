// سرویس عکس و سند پیوست دستگاه و دستور کار.

import type {
  AttachmentDocType,
  AttachmentItem,
  AttachmentListing,
  AttachmentOwnerType,
} from '@/features/equipment/types.ts';
import {
  API_BASE,
  HttpError,
  downloadFile,
  getStoredToken,
  handleUnauthorized,
  request,
} from '@/shared/api/client.ts';
// ---- عکس و سند دستگاه و دستور کار ----

export function listAttachments(
  ownerType: AttachmentOwnerType,
  ownerId: number,
): Promise<AttachmentListing> {
  return request<AttachmentListing>(
    `/api/attachments?ownerType=${ownerType}&ownerId=${ownerId}`,
  );
}

export async function uploadAttachment(
  ownerType: AttachmentOwnerType,
  ownerId: number,
  docType: AttachmentDocType,
  description: string,
  expiryDate: string,
  file: File,
): Promise<AttachmentItem> {
  const form = new FormData();
  form.append('ownerType', ownerType);
  form.append('ownerId', String(ownerId));
  form.append('docType', docType);
  if (description.trim()) form.append('description', description.trim());
  if (expiryDate) form.append('expiryDate', expiryDate);
  form.append('file', file);
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}/api/attachments`, {
    method: 'POST',
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    body: form,
  });
  if (response.status === 401) handleUnauthorized();
  if (!response.ok) {
    let message = `خطای سرور (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string };
      if (body.message) message = body.message;
    } catch {
      // بدنه JSON نیست؛ پیام پیش‌فرض می‌ماند.
    }
    throw new HttpError(message, response.status);
  }
  return (await response.json()) as AttachmentItem;
}

// فایل پیوست با توکن خوانده می‌شود و نشانی موقت (blob) برمی‌گردد؛
// برای پیش‌نمایش عکس/PDF داخل برنامه استفاده می‌شود.
export async function attachmentPreviewUrl(id: number): Promise<string> {
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}/api/attachments/${id}/preview`, {
    headers: token ? { Authorization: `Bearer ${token}` } : {},
  });
  if (response.status === 401) handleUnauthorized();
  if (!response.ok) {
    let message = `خطای سرور (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string };
      if (body.message) message = body.message;
    } catch {
      // بدنه JSON نیست؛ پیام پیش‌فرض می‌ماند.
    }
    throw new HttpError(message, response.status);
  }
  return URL.createObjectURL(await response.blob());
}

export function downloadAttachment(item: AttachmentItem): Promise<void> {
  return downloadFile(
    `/api/attachments/${item.id}/download`,
    { method: 'GET' },
    item.originalName,
  );
}

export function deleteAttachment(id: number): Promise<void> {
  return request<void>(`/api/attachments/${id}`, { method: 'DELETE' });
}
