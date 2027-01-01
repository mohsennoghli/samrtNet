// توابع خالص آدرس QR دستگاه (بدون وابستگی به React یا API تا تست‌پذیر باشد).
// آدرس داخل QR هرگز نباید localhost ثابت باشد: گوشی هنگام اسکن، localhost را
// روی خودش باز می‌کند و به برنامه نمی‌رسد.

/** آدرس فعلی برنامه در مرورگر کاربر (مبدأ + مسیر صفحه) */
export function currentAppBaseUrl(
  origin: string = window.location.origin,
  pathname: string = window.location.pathname,
): string {
  return `${origin}${pathname}`.replace(/\/+$/, '');
}

/** آیا این آدرس فقط روی همین کامپیوتر باز می‌شود و روی گوشی کار نمی‌کند؟ */
export function isLocalOnlyUrl(url: string): boolean {
  try {
    const host = new URL(url).hostname.toLowerCase();
    return host === 'localhost' || host === '127.0.0.1' || host === '::1';
  } catch {
    return false;
  }
}

/**
 * آدرس پایه QR را انتخاب می‌کند: آدرس عمومی تنظیم‌شده توسط مدیر (آی‌پی شبکه
 * محلی یا دامنه بیمارستان) بر آدرس فعلی مرورگر اولویت دارد؛ اگر تنظیم نشده
 * باشد آدرس فعلی به کار می‌رود تا باز کردن برنامه با آی‌پی شبکه کافی باشد.
 */
export function resolveQrBaseUrl(
  configuredBaseUrl: string | null | undefined,
  currentBaseUrl: string,
): string {
  const configured = configuredBaseUrl?.trim().replace(/\/+$/, '');
  return configured ? configured : currentBaseUrl.replace(/\/+$/, '');
}

/** لینکی که داخل QR برچسب نوشته می‌شود: آدرس پایه برنامه + کد دستگاه */
export function equipmentQrPayload(
  code: string,
  baseUrl: string = currentAppBaseUrl(),
): string {
  return `${baseUrl.replace(/\/+$/, '')}?equipment=${encodeURIComponent(code)}`;
}
