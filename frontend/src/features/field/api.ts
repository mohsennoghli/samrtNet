// API حالت میدانی در برنامه اصلی: صدور بسته، فهرست بسته‌ها،
// پیش‌نمایش و ثبت نهایی اکسل نتیجه برگشتی.

import {
  API_BASE,
  HttpError,
  downloadFile,
  getStoredToken,
  handleUnauthorized,
  request,
} from '@/shared/api/client.ts';
import type {
  FieldPackageSummary,
  FieldReturnCommitResult,
  FieldReturnPreview,
} from './types.ts';

export function createFieldPackage(
  title: string,
  originHospital: string,
  equipmentIds: number[],
): Promise<void> {
  return downloadFile(
    '/api/field/packages',
    {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ title, originHospital, equipmentIds }),
    },
    'بسته-میدانی.xlsx',
  );
}

export function listFieldPackages(): Promise<FieldPackageSummary[]> {
  return request<FieldPackageSummary[]>('/api/field/packages');
}

async function uploadResult<T>(path: string, file: File): Promise<T> {
  const form = new FormData();
  form.append('file', file);
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}${path}`, {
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
  return (await response.json()) as T;
}

export function previewFieldReturn(file: File): Promise<FieldReturnPreview> {
  return uploadResult<FieldReturnPreview>('/api/field/return/preview', file);
}

export function commitFieldReturn(file: File): Promise<FieldReturnCommitResult> {
  return uploadResult<FieldReturnCommitResult>('/api/field/return/commit', file);
}
