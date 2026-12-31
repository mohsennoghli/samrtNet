// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type {
  AssistantChatResponse,
  AssistantHistoryItem,
  TranscribeResponse,
  VoiceStatus,
} from '@/features/assistant/types.ts';
import {
  AI_BASE,
  HttpError,
  getStoredToken,
  handleUnauthorized,
  request,
} from '@/shared/api/client.ts';
// ---- دستیار هوشمند فاز ۲ (چت) ----

export function sendAssistantMessage(message: string): Promise<AssistantChatResponse> {
  return request<AssistantChatResponse>('/api/assistant/chat', {
    method: 'POST',
    body: JSON.stringify({ message }),
  });
}

// سابقه تغییر اقدام‌های مهم دستیار چتی (ساخت/تخصیص/تبدیل/ویرایش).
export function getAssistantHistory(): Promise<AssistantHistoryItem[]> {
  return request<AssistantHistoryItem[]>('/api/assistant/history');
}

// ---- فرمان صوتی آفلاین: تبدیل صدا به متن با مدل محلی ai-service ----
// صدا در مرورگر ضبط و فایلش به سرویس پایتون روی همان سرور فرستاده می‌شود؛
// هنگام استفاده اینترنت لازم نیست. متن برگشتی فقط در کادر چت نوشته می‌شود.

export async function getVoiceStatus(): Promise<VoiceStatus> {
  const response = await fetch(`${AI_BASE}/api/assistant/voice-status`);
  if (!response.ok) {
    throw new Error(`خطای سرویس صدا (${response.status})`);
  }
  return (await response.json()) as VoiceStatus;
}

export async function transcribeAudio(
  audio: Blob,
  filename: string,
): Promise<TranscribeResponse> {
  const form = new FormData();
  form.append('file', audio, filename);
  const token = getStoredToken();
  const response = await fetch(`${AI_BASE}/api/assistant/transcribe`, {
    method: 'POST',
    headers: token ? { Authorization: `Bearer ${token}` } : {},
    body: form,
  });
  if (response.status === 401) {
    handleUnauthorized();
  }
  if (!response.ok) {
    let message = `خطای تبدیل صدا (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string };
      if (body.message) message = body.message;
    } catch {
      // بدنه پاسخ JSON نیست؛ همان پیام پیش‌فرض می‌ماند.
    }
    throw new HttpError(message, response.status);
  }
  return (await response.json()) as TranscribeResponse;
}
