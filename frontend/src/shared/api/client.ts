

// لایه ارتباط با API بک‌اند
// آدرس پایه از متغیر محیطی VITE_API_URL خوانده می‌شود؛ اگر تنظیم نشده باشد،
// از همان میزبانی که صفحه با آن باز شده ساخته می‌شود تا وقتی برنامه روی گوشی
// با آی‌پی شبکه محلی باز می‌شود، API هم به همان کامپیوتر برسد، نه localhost گوشی.
// داخل داکر، فرانت‌اند از مسیر /api (پراکسی nginx) استفاده می‌کند.

/**
 * خطای پاسخ سرور (HTTP) با کد وضعیت؛ از خطای شبکه (قطع اتصال، TypeError
 * از fetch) جداست تا صف آفلاین بداند «سرور رد کرد» یا «اتصال نیست».
 */
export class HttpError extends Error {
  readonly status: number;
  constructor(message: string, status: number) {
    super(message);
    this.name = 'HttpError';
    this.status = status;
  }
}

/** قطع اتصال/نرسیدن به سرور (نه پاسخ خطای سرور). */
export function isNetworkError(err: unknown): boolean {
  return err instanceof TypeError;
}

function defaultApiBase(): string {
  const { protocol, hostname, port } = window.location;
  // حالت توسعه Vite (پورت 5173/3000): بک‌اند روی همان میزبان، پورت 8080 است.
  if (port === '5173' || port === '3000') {
    return `${protocol}//${hostname}:8080`;
  }
  // حالت داکر/نصب بیمارستان: nginx مسیر /api را به بک‌اند می‌فرستد.
  return '';
}

export const API_BASE: string = import.meta.env.VITE_API_URL ?? defaultApiBase();

// توکن JWT در sessionStorage نگه داشته می‌شود (جدا از AuthUser) و با بستن
// تب/مرورگر پاک می‌شود. کلید کاربر ('negahdar-user') در App.tsx است.
export const TOKEN_KEY = 'negahdar-token';
const USER_KEY = 'negahdar-user';

export function getStoredToken(): string | null {
  try {
    return sessionStorage.getItem(TOKEN_KEY);
  } catch {
    return null;
  }
}

export function clearStoredToken(): void {
  try {
    sessionStorage.removeItem(TOKEN_KEY);
  } catch {
    // ذخیره‌سازی در دسترس نیست؛ نادیده می‌گیریم.
  }
}

// 401 یعنی توکن منقضی/نامعتبر شده است: نشست را پاک و به صفحه ورود برمی‌گردیم.
// فقط وقتی توکنی ذخیره شده بود ریلود می‌کنیم تا خطای 401 ورودِ ناموفق
// (بدون توکن) همچنان به‌صورت پیام خطا در فرم ورود نمایش داده شود.
export function handleUnauthorized(): void {
  const hadToken = getStoredToken() !== null;
  clearStoredToken();
  try {
    sessionStorage.removeItem(USER_KEY);
  } catch {
    // نادیده می‌گیریم.
  }
  if (hadToken) window.location.reload();
}

// خطای HTTP با پیام خوانا؛ پیام خطای سرور (در صورت وجود) به کاربر نمایش داده می‌شود.
export async function request<T>(path: string, options?: RequestInit): Promise<T> {
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}${path}`, {
    headers: {
      'Content-Type': 'application/json',
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(options?.headers ?? {}),
    },
    ...options,
  });

  if (response.status === 401) {
    handleUnauthorized();
  }

  if (!response.ok) {
    let message = `خطای سرور (${response.status})`;
    try {
      const body = (await response.json()) as { message?: string; error?: string };
      if (body.message) message = body.message;
      else if (body.error) message = body.error;
    } catch {
      // بدنه پاسخ JSON نیست؛ همان پیام پیش‌فرض می‌ماند.
    }
    throw new HttpError(message, response.status);
  }

  // پاسخ 204 (بدون بدنه) را هم تحمل می‌کنیم.
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

export async function downloadFile(path: string, options: RequestInit, fallbackName: string): Promise<void> {
  const token = getStoredToken();
  const response = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers: {
      ...(token ? { Authorization: `Bearer ${token}` } : {}),
      ...(options.headers ?? {}),
    },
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
  const disposition = response.headers.get('Content-Disposition') ?? '';
  const utf8Name = /filename\*=UTF-8''([^;]+)/i.exec(disposition)?.[1];
  const plainName = /filename="([^"]+)"/.exec(disposition)?.[1];
  const fileName = utf8Name ? decodeURIComponent(utf8Name) : plainName ?? fallbackName;
  const url = URL.createObjectURL(await response.blob());
  const link = document.createElement('a');
  link.href = url;
  link.download = fileName;
  link.click();
  URL.revokeObjectURL(url);
}

// ---- سرویس پایتون (ai-service): تحلیل و پیش‌بینی ----
// در توسعه از پراکسی Vite (/ai ← localhost:8000) و در داکر از پراکسی nginx
// (/ai ← ai-service:8000) می‌گذرد؛ اندپوینت‌های تحلیل عمومی‌اند (بدون توکن).
export const AI_BASE: string = import.meta.env.VITE_AI_URL ?? '/ai';

