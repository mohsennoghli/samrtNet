// سرویس API این ماژول؛ فراخوانی‌ها از کلاینت مشترک (shared/api/client) می‌گذرند.

import type { AuthUser } from '@/features/admin/types.ts';
import { TOKEN_KEY, request } from '@/shared/api/client.ts';
// ---- ورود و مدیریت کاربران ----

// پاسخ ورود شامل توکن JWT است؛ توکن جدا از AuthUser در sessionStorage
// ذخیره می‌شود و AuthUser بدون تغییر شکل برمی‌گردد.
interface LoginResponse extends AuthUser {
  token: string;
}

export async function login(username: string, password: string): Promise<AuthUser> {
  const data = await request<LoginResponse>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify({ username, password }),
  });
  const { token, ...user } = data;
  if (token) {
    try {
      sessionStorage.setItem(TOKEN_KEY, token);
    } catch {
      // ذخیره‌سازی در دسترس نیست؛ ادامه می‌دهیم.
    }
  }
  return user;
}

// خروج: توکن جاری در سرور باطل می‌شود؛ خطا نادیده گرفته می‌شود چون نشست محلی
// در هر صورت پاک می‌شود.
export async function logout(): Promise<void> {
  try {
    await request<{ message: string }>('/api/auth/logout', { method: 'POST' });
  } catch {
    // نادیده می‌گیریم؛ خروج محلی انجام می‌شود.
  }
}

// تغییر رمز عبور کاربر جاری؛ newPassword باید حداقل ۶ کاراکتر باشد.
export function changePassword(
  oldPassword: string,
  newPassword: string,
): Promise<AuthUser> {
  return request<AuthUser>('/api/auth/change-password', {
    method: 'PATCH',
    body: JSON.stringify({ oldPassword, newPassword }),
  });
}
